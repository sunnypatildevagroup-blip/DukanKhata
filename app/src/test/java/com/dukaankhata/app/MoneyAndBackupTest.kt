package com.dukaankhata.app

import com.dukaankhata.app.TestData.customer
import com.dukaankhata.app.TestData.entry
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.BackupCodec
import com.dukaankhata.app.domain.BackupCrypto
import com.dukaankhata.app.domain.BackupError
import com.dukaankhata.app.domain.BackupException
import com.dukaankhata.app.domain.EntryType.ADJUSTMENT
import com.dukaankhata.app.domain.EntryType.CREDIT_GIVEN
import com.dukaankhata.app.domain.EntryType.PAYMENT_RECEIVED
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.security.PinHasher
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MoneyAndBackupTest {
    @Test fun currencyFormatting() {
        assertEquals("\u20B90", Money.format(0))
        assertEquals("\u20B90.05", Money.format(5))
        assertEquals("\u20B91,250", Money.format(125000))
        assertEquals("\u20B91,250.50", Money.format(125050))
        assertEquals("\u20B91,23,456.78", Money.format(12345678))
        assertEquals("-\u20B9500", Money.format(-50000))
        assertEquals("1250.50", Money.plain(125050))
    }

    @Test fun amountParsing() {
        assertEquals(125050L, Money.parse("1,250.5"))
        assertEquals(9999L, Money.parse("99.99"))
        assertEquals(500L, Money.parse("5"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse(""))
    }

    private val shop = ShopProfileEntity(1, "Sharma Store", "Ram", "9999999999", "Main Road", "Thanks", "en")
    private val customers = listOf(customer("c1", "Asha", "98765"), customer("c2", "Ravi"))
    private val entries = listOf(
        entry(CREDIT_GIVEN, 1000, ts = 1000, customer = "c1"),
        entry(PAYMENT_RECEIVED, 400, ts = 2000, customer = "c1"),
        entry(ADJUSTMENT, -50, ts = 3000, customer = "c1"),
        entry(CREDIT_GIVEN, 70, ts = 4000, customer = "c2", voided = true)
    )

    @Test fun backupRoundTripKeepsEverything() {
        val text = BackupCodec.encode(shop, customers, entries, 12345L)
        val back = BackupCodec.decode(text)
        assertEquals(customers, back.customers)
        assertEquals(entries, back.entries)
        assertEquals(shop, back.shop)
        assertEquals(12345L, back.createdAt)
    }

    private fun expect(error: BackupError, text: String) {
        try { BackupCodec.decode(text); fail("expected $error") } catch (e: BackupException) { assertEquals(error, e.error) }
    }

    @Test fun invalidBackupsAreRejectedBeforeRestore() {
        val good = BackupCodec.encode(shop, customers, entries, 1L)
        expect(BackupError.NOT_A_BACKUP, "hello")
        expect(BackupError.NOT_A_BACKUP, JSONObject(good).put("format", "other").toString())
        expect(BackupError.UNSUPPORTED_VERSION, JSONObject(good).put("version", 99).toString())
        expect(BackupError.CORRUPT, JSONObject(good).put("counts", JSONObject().put("customers", 5).put("entries", 4)).toString())
        val orphan = JSONObject(good)
        orphan.getJSONArray("entries").getJSONObject(0).put("customerId", "ghost")
        expect(BackupError.CORRUPT, orphan.toString())
        val zero = JSONObject(good)
        zero.getJSONArray("entries").getJSONObject(0).put("amountPaise", 0)
        expect(BackupError.CORRUPT, zero.toString())
    }

    @Test fun encryptedBackupNeedsTheRightPassphrase() {
        val plain = BackupCodec.encode(shop, customers, entries, 1L).toByteArray()
        val enc = BackupCrypto.encrypt(plain, "secret1".toCharArray())
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertFalse(BackupCrypto.isEncrypted(plain))
        assertEquals(String(plain), String(BackupCrypto.decrypt(enc, "secret1".toCharArray())))
        try { BackupCrypto.decrypt(enc, "wrong".toCharArray()); fail("should not decrypt") }
        catch (e: BackupException) { assertEquals(BackupError.WRONG_PASSPHRASE, e.error) }
    }

    @Test fun pinIsHashedWithSaltAndVerified() {
        val salt = PinHasher.newSalt()
        val h = PinHasher.hash("4821", salt)
        assertTrue(PinHasher.matches("4821", salt, h))
        assertFalse(PinHasher.matches("4822", salt, h))
        assertFalse(h.contentEquals("4821".toByteArray()))
        assertFalse(PinHasher.hash("4821", PinHasher.newSalt()).contentEquals(h))
    }
}
