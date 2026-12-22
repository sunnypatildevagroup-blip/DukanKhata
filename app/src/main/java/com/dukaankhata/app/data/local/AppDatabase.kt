package com.dukaankhata.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Version 1. Future schema changes must add a Migration (never use destructive migration: this is financial data).
@Database(
    entities = [CustomerEntity::class, LedgerEntryEntity::class, ShopProfileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        const val FILE_NAME = "dukaan_khata.db"
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME).build()
    }
}
