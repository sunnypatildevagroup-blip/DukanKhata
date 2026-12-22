package com.dukaankhata.app

import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.domain.EntryType

object TestData {
    private var seq = 0L

    /** Amounts are in whole rupees for readability; stored as paise. */
    fun entry(type: EntryType, rupees: Long, ts: Long? = null, voided: Boolean = false, customer: String = "c1"): LedgerEntryEntity {
        seq++
        val t = ts ?: (seq * 1000)
        return LedgerEntryEntity(
            id = "e$seq", customerId = customer, type = type.name, amountPaise = rupees * 100, timestamp = t,
            note = null, paymentMethod = null, referenceNumber = null, createdAt = t, isVoided = voided
        )
    }

    fun customer(id: String, name: String, phone: String? = null, archived: Boolean = false) =
        CustomerEntity(id, name, phone, null, 1L, archived)
}
