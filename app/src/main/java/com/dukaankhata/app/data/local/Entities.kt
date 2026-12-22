package com.dukaankhata.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "customers", indices = [Index("name"), Index("phone")])
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String?,
    val addressOrNote: String?,
    val createdAt: Long,
    val isArchived: Boolean = false
)

@Entity(
    tableName = "ledger_entries",
    foreignKeys = [ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("customerId"), Index("timestamp")]
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    /** EntryType name */
    val type: String,
    /** Always integer paise. For ADJUSTMENT the value is signed (+ owes more, - owes less). */
    val amountPaise: Long,
    val timestamp: Long,
    val note: String?,
    val paymentMethod: String?,
    val referenceNumber: String?,
    val createdAt: Long,
    val updatedAt: Long? = null,
    val isVoided: Boolean = false,
    val voidReason: String? = null,
    val reversedByEntryId: String? = null
)

@Entity(tableName = "shop_profile")
data class ShopProfileEntity(
    @PrimaryKey val id: Int = 1,
    val shopName: String,
    val ownerName: String?,
    val phone: String?,
    val address: String?,
    val receiptFooter: String?,
    val preferredLanguage: String
)
