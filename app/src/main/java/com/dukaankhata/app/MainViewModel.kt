package com.dukaankhata.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.data.repository.ReceiptData
import com.dukaankhata.app.domain.BackupCodec
import com.dukaankhata.app.domain.BackupCrypto
import com.dukaankhata.app.domain.BackupData
import com.dukaankhata.app.domain.BackupError
import com.dukaankhata.app.domain.BackupException
import com.dukaankhata.app.domain.CustomerSummary
import com.dukaankhata.app.domain.PayMethod
import com.dukaankhata.app.domain.SaveResult
import com.dukaankhata.app.domain.Summaries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ShopState {
    object Loading : ShopState
    object Missing : ShopState
    data class Ready(val shop: ShopProfileEntity) : ShopState
}

data class Snapshot(val customers: List<CustomerEntity>, val entries: List<LedgerEntryEntity>, val loaded: Boolean)

class MainViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.repo
    val pin get() = c.pin
    val settings get() = c.settings
    val lock get() = c.lock

    val shopState: StateFlow<ShopState> = repo.observeShop()
        .map { if (it == null) ShopState.Missing else ShopState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShopState.Loading)

    val snapshot: StateFlow<Snapshot> = combine(repo.observeCustomers(), repo.observeEntries()) { cu, en ->
        Snapshot(cu, en, true)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot(emptyList(), emptyList(), false))

    val summaries: StateFlow<List<CustomerSummary>> = snapshot
        .map { Summaries.build(it.customers, it.entries) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun saveShop(shop: ShopProfileEntity, newPin: String? = null, done: () -> Unit = {}) {
        viewModelScope.launch {
            if (!newPin.isNullOrEmpty()) withContext(Dispatchers.Default) { c.pin.setPin(newPin) }
            repo.saveShop(shop)
            done()
        }
    }

    fun setPin(pin: String, done: () -> Unit) {
        viewModelScope.launch { withContext(Dispatchers.Default) { c.pin.setPin(pin) }; done() }
    }

    fun verifyPin(pin: String, result: (Boolean) -> Unit) {
        viewModelScope.launch { result(withContext(Dispatchers.Default) { c.pin.verify(pin) }) }
    }

    fun addCustomer(name: String, phone: String?, note: String?, openingPaise: Long, openingTs: Long,
                    openingNote: String?, done: (String) -> Unit) {
        viewModelScope.launch { done(repo.addCustomer(name, phone, note, openingPaise, openingTs, openingNote)) }
    }

    fun updateCustomer(id: String, name: String, phone: String?, note: String?, done: () -> Unit) {
        viewModelScope.launch { repo.updateCustomer(id, name, phone, note); done() }
    }

    fun setArchived(id: String, archived: Boolean) { viewModelScope.launch { repo.setArchived(id, archived) } }

    fun giveCredit(customerId: String, amount: Long, ts: Long, note: String?, ref: String?, result: (SaveResult) -> Unit) {
        viewModelScope.launch { result(repo.giveCredit(customerId, amount, ts, note, ref)) }
    }

    fun receivePayment(customerId: String, amount: Long, ts: Long, method: PayMethod, note: String?, result: (SaveResult) -> Unit) {
        viewModelScope.launch { result(repo.receivePayment(customerId, amount, ts, method, note)) }
    }

    fun adjust(customerId: String, signed: Long, reason: String, ts: Long, result: (SaveResult) -> Unit) {
        viewModelScope.launch { result(repo.adjust(customerId, signed, reason, ts)) }
    }

    fun voidEntry(entryId: String, reason: String, result: (SaveResult) -> Unit) {
        viewModelScope.launch { result(repo.voidEntry(entryId, reason)) }
    }

    suspend fun receipt(entryId: String): ReceiptData? = repo.receipt(entryId)

    /** Plain JSON, or AES-GCM encrypted when a passphrase is given. Returns bytes plus record counts. */
    suspend fun createBackup(passphrase: String): Triple<ByteArray, Int, Int> = withContext(Dispatchers.Default) {
        val d = repo.backupData()
        val json = BackupCodec.encode(d.shop, d.customers, d.entries, d.createdAt).toByteArray()
        val bytes = if (passphrase.isEmpty()) json else BackupCrypto.encrypt(json, passphrase.toCharArray())
        Triple(bytes, d.customers.size, d.entries.size)
    }

    /** Throws BackupException with a clear reason when the file is not a valid Dukaan Khata backup. */
    suspend fun parseBackup(bytes: ByteArray, passphrase: String): BackupData = withContext(Dispatchers.Default) {
        val plain = if (BackupCrypto.isEncrypted(bytes)) {
            if (passphrase.isEmpty()) throw BackupException(BackupError.WRONG_PASSPHRASE)
            BackupCrypto.decrypt(bytes, passphrase.toCharArray())
        } else bytes
        BackupCodec.decode(String(plain))
    }

    fun restore(data: BackupData, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            done(try { repo.restore(data); true } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { false })
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DukaanApp
                MainViewModel(app.container)
            }
        }
    }
}
