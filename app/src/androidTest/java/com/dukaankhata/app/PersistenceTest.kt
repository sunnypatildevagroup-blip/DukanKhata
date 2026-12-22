package com.dukaankhata.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dukaankhata.app.data.local.AppDatabase
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Ledger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a device or emulator: ./gradlew connectedDebugAndroidTest (not run in the CI build). */
@RunWith(AndroidJUnit4::class)
class PersistenceTest {
    @Test fun dataSurvivesClosingAndReopeningTheDatabase() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.deleteDatabase("persist-test.db")
        var db = Room.databaseBuilder(ctx, AppDatabase::class.java, "persist-test.db").build()
        db.dao().insertCustomer(CustomerEntity("c1", "Asha", null, null, 1L))
        db.dao().insertEntry(LedgerEntryEntity("e1", "c1", EntryType.CREDIT_GIVEN.name, 250000, 1L, null, null, null, 1L))
        db.close()
        db = Room.databaseBuilder(ctx, AppDatabase::class.java, "persist-test.db").build()
        assertEquals(250000L, Ledger.outstanding(db.dao().entriesFor("c1")))
        db.close()
        ctx.deleteDatabase("persist-test.db")
    }
}
