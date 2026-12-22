package com.dukaankhata.app

import android.app.Application
import android.content.Context
import com.dukaankhata.app.data.local.AppDatabase
import com.dukaankhata.app.data.repository.LedgerRepository
import com.dukaankhata.app.export.Share
import com.dukaankhata.app.security.AppSettings
import com.dukaankhata.app.security.LockManager
import com.dukaankhata.app.security.PinManager

class AppContainer(context: Context) {
    val db = AppDatabase.create(context)
    val repo = LedgerRepository(db)
    val settings = AppSettings(context.getSharedPreferences("settings", Context.MODE_PRIVATE))
    val pin = PinManager(context.getSharedPreferences("security", Context.MODE_PRIVATE))
    val lock = LockManager(pin)
}

class DukaanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Share.cleanup(this)
    }
}
