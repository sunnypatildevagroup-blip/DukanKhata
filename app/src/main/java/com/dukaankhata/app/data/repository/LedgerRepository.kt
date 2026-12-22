package com.dukaankhata.app.data.repository

import androidx.room.withTransaction
import com.dukaankhata.app.data.local.AppDatabase
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.BackupData
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Ledger
import com.dukaankhata.app.domain.PayMethod
import com.dukaankhata.app.domain.SaveResult
import com.dukaankhata.app.domain.ValidationError
import kotlinx.coroutines.CancellationException
import java.util.UUID

data class ReceiptData(val entry: LedgerEntryEntity, val customer: CustomerEntity, val balanceAfter: Long)

class LedgerRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    fun observeCustomers() = dao.observeCustomers()
    fun observeEntries() = dao.observeEntries()
    fun observeShop() = dao.observeShop()

    suspend fun saveShop(s: ShopProfileEntity) = dao.upsertShop(s)

    private fun blankToNull(s: String?) = s?.trim()?.ifBlank { null }

    private fun newEntry(
        customerId: String, type: EntryType, amount: Long, ts: Long,
        note: String?, method: String?, ref: String?, now: Long
    ) = LedgerEntryEntity(
        id = UUID.randomUUID().toString(), customerId = customerId, type = type.name, amountPaise = amount,
        timestamp = ts, note = blankToNull(note), paymentMethod = method, referenceNumber = blankToNull(ref), createdAt = now
    )

    /** Customer + optional opening balance (stored as an explicit ledger entry) in one transaction. */
    suspend fun addCustomer(
        name: String, phone: String?, note: String?, openingPaise: Long, openingTs: Long, openingNote: String?
    ): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            dao.insertCustomer(CustomerEntity(id, name.trim(), blankToNull(phone), blankToNull(note), now))
            if (openingPaise > 0) {
                dao.insertEntry(newEntry(id, EntryType.OPENING_BALANCE, openingPaise, openingTs, openingNote, null, null, now))
            }
        }
        return id
    }

    suspend fun updateCustomer(id: String, name: String, phone: String?, note: String?) {
        val c = dao.customer(id) ?: return
        dao.updateCustomer(c.copy(name = name.trim(), phone = blankToNull(phone), addressOrNote = blankToNull(note)))
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        val c = dao.customer(id) ?: return
        dao.updateCustomer(c.copy(isArchived = archived))
    }

    suspend fun giveCredit(customerId: String, amount: Long, ts: Long, note: String?, ref: String?): SaveResult =
        save {
            val c = dao.customer(customerId) ?: return@save SaveResult.Invalid(ValidationError.NOT_FOUND)
            if (c.isArchived) return@save SaveResult.Invalid(ValidationError.ARCHIVED)
            Ledger.validateCredit(amount)?.let { return@save SaveResult.Invalid(it.error, it.maxPaise) }
            val entries = dao.entriesFor(customerId)
            val e = newEntry(customerId, EntryType.CREDIT_GIVEN, amount, ts, note, null, ref, System.currentTimeMillis())
            dao.insertEntry(e)
            SaveResult.Ok(Ledger.outstanding(entries + e), e.id)
        }

    suspend fun receivePayment(customerId: String, amount: Long, ts: Long, method: PayMethod, note: String?): SaveResult =
        save {
            val c = dao.customer(customerId) ?: return@save SaveResult.Invalid(ValidationError.NOT_FOUND)
            if (c.isArchived) return@save SaveResult.Invalid(ValidationError.ARCHIVED)
            val entries = dao.entriesFor(customerId)
            Ledger.validatePayment(entries, amount, ts)?.let { return@save SaveResult.Invalid(it.error, it.maxPaise) }
            val e = newEntry(customerId, EntryType.PAYMENT_RECEIVED, amount, ts, note, method.name, null, System.currentTimeMillis())
            dao.insertEntry(e)
            SaveResult.Ok(Ledger.outstanding(entries + e), e.id)
        }

    suspend fun adjust(customerId: String, signedPaise: Long, reason: String, ts: Long): SaveResult =
        save {
            val c = dao.customer(customerId) ?: return@save SaveResult.Invalid(ValidationError.NOT_FOUND)
            if (c.isArchived) return@save SaveResult.Invalid(ValidationError.ARCHIVED)
            val entries = dao.entriesFor(customerId)
            Ledger.validateAdjustment(entries, signedPaise, reason, ts)?.let { return@save SaveResult.Invalid(it.error, it.maxPaise) }
            val e = newEntry(customerId, EntryType.ADJUSTMENT, signedPaise, ts, reason, null, null, System.currentTimeMillis())
            dao.insertEntry(e)
            SaveResult.Ok(Ledger.outstanding(entries + e), e.id)
        }

    /** Corrections never delete: the entry stays in the history, marked void with a reason. */
    suspend fun voidEntry(entryId: String, reason: String): SaveResult =
        save {
            val e = dao.entry(entryId) ?: return@save SaveResult.Invalid(ValidationError.NOT_FOUND)
            val entries = dao.entriesFor(e.customerId)
            Ledger.validateVoid(entries, e, reason)?.let { return@save SaveResult.Invalid(it.error, it.maxPaise) }
            val now = System.currentTimeMillis()
            dao.updateEntry(e.copy(isVoided = true, voidReason = reason.trim(), updatedAt = now))
            val after = dao.entriesFor(e.customerId)
            SaveResult.Ok(Ledger.outstanding(after), e.id)
        }

    private suspend fun save(block: suspend () -> SaveResult): SaveResult = try {
        db.withTransaction { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SaveResult.Failed
    }

    suspend fun receipt(entryId: String): ReceiptData? {
        val e = dao.entry(entryId) ?: return null
        val c = dao.customer(e.customerId) ?: return null
        val balance = Ledger.withBalances(dao.entriesFor(e.customerId)).firstOrNull { it.first.id == e.id }?.second ?: 0L
        return ReceiptData(e, c, balance)
    }

    suspend fun backupData(): BackupData =
        BackupData(System.currentTimeMillis(), dao.shop(), dao.allCustomers(), dao.allEntries())

    /** Replaces everything in one transaction, so a failed restore leaves the old data untouched. */
    suspend fun restore(data: BackupData) {
        db.withTransaction {
            dao.clearEntries()
            dao.clearCustomers()
            data.shop?.let { dao.clearShop(); dao.upsertShop(it) }
            dao.insertCustomers(data.customers)
            dao.insertEntries(data.entries)
        }
    }
}
