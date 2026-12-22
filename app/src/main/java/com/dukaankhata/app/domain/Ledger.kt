package com.dukaankhata.app.domain

import com.dukaankhata.app.data.local.LedgerEntryEntity

enum class EntryType { OPENING_BALANCE, CREDIT_GIVEN, PAYMENT_RECEIVED, ADJUSTMENT }
enum class PayMethod { CASH, UPI, BANK_TRANSFER, OTHER }
enum class ValidationError {
    AMOUNT, OVERPAYMENT, NEGATIVE_BALANCE, REASON_REQUIRED, CUSTOMER_REQUIRED, ARCHIVED, NOT_FOUND, ALREADY_VOIDED
}

data class Validation(val error: ValidationError, val maxPaise: Long = 0L)

sealed interface SaveResult {
    data class Ok(val newBalance: Long, val entryId: String) : SaveResult
    data class Invalid(val error: ValidationError, val maxPaise: Long = 0L) : SaveResult
    object Failed : SaveResult
}

fun LedgerEntryEntity.entryType(): EntryType =
    runCatching { EntryType.valueOf(type) }.getOrDefault(EntryType.ADJUSTMENT)

/**
 * All money rules live here. Balances are always derived from ledger entries, never stored.
 *
 * Outstanding = Opening + Sum(CREDIT_GIVEN) - Sum(PAYMENT_RECEIVED) + Sum(ADJUSTMENT signed)
 * Adjustment sign convention: positive amount = customer owes MORE, negative = customer owes LESS.
 * Voided entries are ignored in every total but stay visible in the history (audit trail).
 */
object Ledger {
    fun delta(e: LedgerEntryEntity): Long =
        if (e.type == EntryType.PAYMENT_RECEIVED.name) -e.amountPaise else e.amountPaise

    private fun live(entries: List<LedgerEntryEntity>) = entries.filter { !it.isVoided }

    fun outstanding(entries: List<LedgerEntryEntity>): Long = live(entries).sumOf { delta(it) }

    fun creditTotal(entries: List<LedgerEntryEntity>): Long = live(entries)
        .filter { it.type == EntryType.CREDIT_GIVEN.name || it.type == EntryType.OPENING_BALANCE.name }
        .sumOf { it.amountPaise }

    fun receivedTotal(entries: List<LedgerEntryEntity>): Long = live(entries)
        .filter { it.type == EntryType.PAYMENT_RECEIVED.name }.sumOf { it.amountPaise }

    fun adjustmentTotal(entries: List<LedgerEntryEntity>): Long = live(entries)
        .filter { it.type == EntryType.ADJUSTMENT.name }.sumOf { it.amountPaise }

    fun ordered(entries: List<LedgerEntryEntity>): List<LedgerEntryEntity> =
        entries.sortedWith(compareBy({ it.timestamp }, { it.createdAt }))

    /** Oldest first, each with the running balance after it. Voided entries keep the previous balance. */
    fun withBalances(entries: List<LedgerEntryEntity>): List<Pair<LedgerEntryEntity, Long>> {
        var run = 0L
        return ordered(entries).map { e ->
            if (!e.isVoided) run += delta(e)
            e to run
        }
    }

    /** Balance owed just before [from] (entries strictly earlier than it). */
    fun balanceBefore(entries: List<LedgerEntryEntity>, from: Long): Long =
        outstanding(entries.filter { it.timestamp < from })

    /** Balance owed at the end of [to] (entries up to and including it). */
    fun balanceAt(entries: List<LedgerEntryEntity>, to: Long): Long =
        outstanding(entries.filter { it.timestamp <= to })

    private fun anyNegative(entries: List<LedgerEntryEntity>) = withBalances(entries).any { it.second < 0 }

    /** Largest payment that can be recorded at [ts] without the balance ever going below zero. */
    fun maxPayable(entries: List<LedgerEntryEntity>, ts: Long): Long {
        var run = 0L
        var min = Long.MAX_VALUE
        var beforeDone = false
        for (e in ordered(live(entries))) {
            if (!beforeDone && e.timestamp > ts) {
                min = minOf(min, run)
                beforeDone = true
            }
            run += delta(e)
            if (beforeDone) min = minOf(min, run)
        }
        if (!beforeDone) min = minOf(min, run)
        return maxOf(0L, min)
    }

    private fun stub(type: EntryType, amount: Long, ts: Long) = LedgerEntryEntity(
        id = "new", customerId = "", type = type.name, amountPaise = amount, timestamp = ts,
        note = null, paymentMethod = null, referenceNumber = null, createdAt = Long.MAX_VALUE
    )

    fun validateCredit(amountPaise: Long): Validation? =
        if (amountPaise <= 0L) Validation(ValidationError.AMOUNT) else null

    fun validatePayment(entries: List<LedgerEntryEntity>, amountPaise: Long, ts: Long): Validation? {
        if (amountPaise <= 0L) return Validation(ValidationError.AMOUNT)
        val max = maxPayable(entries, ts)
        return if (amountPaise > max) Validation(ValidationError.OVERPAYMENT, max) else null
    }

    fun validateAdjustment(entries: List<LedgerEntryEntity>, signedPaise: Long, reason: String, ts: Long): Validation? {
        if (signedPaise == 0L) return Validation(ValidationError.AMOUNT)
        if (reason.isBlank()) return Validation(ValidationError.REASON_REQUIRED)
        if (anyNegative(live(entries) + stub(EntryType.ADJUSTMENT, signedPaise, ts))) {
            return Validation(ValidationError.NEGATIVE_BALANCE, outstanding(entries))
        }
        return null
    }

    fun validateVoid(entries: List<LedgerEntryEntity>, entry: LedgerEntryEntity, reason: String): Validation? {
        if (entry.isVoided) return Validation(ValidationError.ALREADY_VOIDED)
        if (reason.isBlank()) return Validation(ValidationError.REASON_REQUIRED)
        val remaining = live(entries).filter { it.id != entry.id }
        return if (anyNegative(remaining)) Validation(ValidationError.NEGATIVE_BALANCE, outstanding(entries)) else null
    }
}
