package com.dukaankhata.app.domain

import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.data.local.ShopProfileEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class BackupError { NOT_A_BACKUP, UNSUPPORTED_VERSION, CORRUPT, WRONG_PASSPHRASE }
class BackupException(val error: BackupError) : Exception(error.name)

data class BackupData(
    val createdAt: Long,
    val shop: ShopProfileEntity?,
    val customers: List<CustomerEntity>,
    val entries: List<LedgerEntryEntity>
)

object BackupCodec {
    const val FORMAT = "dukaan-khata-backup"
    const val VERSION = 1

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else getString(k)
    private fun nz(v: String?): Any = v ?: JSONObject.NULL

    fun encode(shop: ShopProfileEntity?, customers: List<CustomerEntity>, entries: List<LedgerEntryEntity>, now: Long): String {
        val o = JSONObject()
        o.put("format", FORMAT).put("version", VERSION).put("createdAt", now)
        o.put("counts", JSONObject().put("customers", customers.size).put("entries", entries.size))
        if (shop != null) {
            o.put("shop", JSONObject().put("shopName", shop.shopName).put("ownerName", nz(shop.ownerName))
                .put("phone", nz(shop.phone)).put("address", nz(shop.address))
                .put("receiptFooter", nz(shop.receiptFooter)).put("preferredLanguage", shop.preferredLanguage))
        }
        val ca = JSONArray()
        customers.forEach {
            ca.put(JSONObject().put("id", it.id).put("name", it.name).put("phone", nz(it.phone))
                .put("addressOrNote", nz(it.addressOrNote)).put("createdAt", it.createdAt).put("isArchived", it.isArchived))
        }
        val ea = JSONArray()
        entries.forEach {
            ea.put(JSONObject().put("id", it.id).put("customerId", it.customerId).put("type", it.type)
                .put("amountPaise", it.amountPaise).put("timestamp", it.timestamp).put("note", nz(it.note))
                .put("paymentMethod", nz(it.paymentMethod)).put("referenceNumber", nz(it.referenceNumber))
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt ?: JSONObject.NULL)
                .put("isVoided", it.isVoided).put("voidReason", nz(it.voidReason))
                .put("reversedByEntryId", nz(it.reversedByEntryId)))
        }
        o.put("customers", ca).put("entries", ea)
        return o.toString()
    }

    /** Validates format, version, counts and references before anything is restored. */
    fun decode(text: String): BackupData {
        val o = try { JSONObject(text) } catch (e: JSONException) { throw BackupException(BackupError.NOT_A_BACKUP) }
        if (o.optString("format") != FORMAT) throw BackupException(BackupError.NOT_A_BACKUP)
        if (o.optInt("version", -1) !in 1..VERSION) throw BackupException(BackupError.UNSUPPORTED_VERSION)
        try {
            val ca = o.getJSONArray("customers")
            val ea = o.getJSONArray("entries")
            val counts = o.getJSONObject("counts")
            if (counts.getInt("customers") != ca.length() || counts.getInt("entries") != ea.length()) {
                throw BackupException(BackupError.CORRUPT)
            }
            val customers = (0 until ca.length()).map {
                val c = ca.getJSONObject(it)
                CustomerEntity(c.getString("id"), c.getString("name"), c.str("phone"), c.str("addressOrNote"),
                    c.getLong("createdAt"), c.getBoolean("isArchived"))
            }
            if (customers.any { it.id.isBlank() || it.name.isBlank() } || customers.map { it.id }.toSet().size != customers.size) {
                throw BackupException(BackupError.CORRUPT)
            }
            val ids = customers.map { it.id }.toSet()
            val types = EntryType.values().map { it.name }.toSet()
            val entries = (0 until ea.length()).map {
                val e = ea.getJSONObject(it)
                LedgerEntryEntity(
                    id = e.getString("id"), customerId = e.getString("customerId"), type = e.getString("type"),
                    amountPaise = e.getLong("amountPaise"), timestamp = e.getLong("timestamp"), note = e.str("note"),
                    paymentMethod = e.str("paymentMethod"), referenceNumber = e.str("referenceNumber"),
                    createdAt = e.getLong("createdAt"), updatedAt = if (e.isNull("updatedAt")) null else e.getLong("updatedAt"),
                    isVoided = e.getBoolean("isVoided"), voidReason = e.str("voidReason"),
                    reversedByEntryId = e.str("reversedByEntryId")
                )
            }
            val bad = entries.any {
                it.id.isBlank() || it.customerId !in ids || it.type !in types || it.timestamp <= 0 ||
                    (it.type == EntryType.ADJUSTMENT.name && it.amountPaise == 0L) ||
                    (it.type != EntryType.ADJUSTMENT.name && it.amountPaise <= 0L)
            } || entries.map { it.id }.toSet().size != entries.size
            if (bad) throw BackupException(BackupError.CORRUPT)
            val shop = if (o.isNull("shop") || !o.has("shop")) null else o.getJSONObject("shop").let {
                ShopProfileEntity(1, it.getString("shopName"), it.str("ownerName"), it.str("phone"), it.str("address"),
                    it.str("receiptFooter"), it.getString("preferredLanguage"))
            }
            return BackupData(o.optLong("createdAt"), shop, customers, entries)
        } catch (e: JSONException) {
            throw BackupException(BackupError.CORRUPT)
        }
    }
}

/** Optional passphrase encryption of backup files: AES-256-GCM, key from PBKDF2-HMAC-SHA256. */
object BackupCrypto {
    private val MAGIC = "DKENC1".toByteArray()
    private const val SALT = 16
    private const val IV = 12
    private const val ITER = 120_000

    fun isEncrypted(b: ByteArray): Boolean =
        b.size > MAGIC.size + SALT + IV && b.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    private fun key(pass: CharArray, salt: ByteArray): SecretKeySpec {
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pass, salt, ITER, 256)).encoded
        return SecretKeySpec(raw, "AES")
    }

    fun encrypt(plain: ByteArray, pass: CharArray): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(SALT).also { rnd.nextBytes(it) }
        val iv = ByteArray(IV).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv))
        return MAGIC + salt + iv + c.doFinal(plain)
    }

    fun decrypt(data: ByteArray, pass: CharArray): ByteArray {
        if (!isEncrypted(data)) throw BackupException(BackupError.NOT_A_BACKUP)
        val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT)
        val iv = data.copyOfRange(MAGIC.size + SALT, MAGIC.size + SALT + IV)
        val body = data.copyOfRange(MAGIC.size + SALT + IV, data.size)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv))
            c.doFinal(body)
        } catch (e: GeneralSecurityException) {
            throw BackupException(BackupError.WRONG_PASSPHRASE)
        }
    }
}
