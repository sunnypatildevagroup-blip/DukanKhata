package com.dukaankhata.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LedgerDao {
    @Query("SELECT * FROM customers") abstract fun observeCustomers(): Flow<List<CustomerEntity>>
    @Query("SELECT * FROM ledger_entries") abstract fun observeEntries(): Flow<List<LedgerEntryEntity>>
    @Query("SELECT * FROM shop_profile WHERE id = 1") abstract fun observeShop(): Flow<ShopProfileEntity?>

    @Query("SELECT * FROM customers") abstract suspend fun allCustomers(): List<CustomerEntity>
    @Query("SELECT * FROM ledger_entries") abstract suspend fun allEntries(): List<LedgerEntryEntity>
    @Query("SELECT * FROM shop_profile WHERE id = 1") abstract suspend fun shop(): ShopProfileEntity?
    @Query("SELECT * FROM customers WHERE id = :id") abstract suspend fun customer(id: String): CustomerEntity?
    @Query("SELECT * FROM ledger_entries WHERE customerId = :id") abstract suspend fun entriesFor(id: String): List<LedgerEntryEntity>
    @Query("SELECT * FROM ledger_entries WHERE id = :id") abstract suspend fun entry(id: String): LedgerEntryEntity?

    @Insert abstract suspend fun insertCustomer(c: CustomerEntity)
    @Update abstract suspend fun updateCustomer(c: CustomerEntity)
    @Insert abstract suspend fun insertEntry(e: LedgerEntryEntity)
    @Update abstract suspend fun updateEntry(e: LedgerEntryEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsertShop(s: ShopProfileEntity)
    @Insert abstract suspend fun insertCustomers(list: List<CustomerEntity>)
    @Insert abstract suspend fun insertEntries(list: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries") abstract suspend fun clearEntries()
    @Query("DELETE FROM customers") abstract suspend fun clearCustomers()
    @Query("DELETE FROM shop_profile") abstract suspend fun clearShop()
}
