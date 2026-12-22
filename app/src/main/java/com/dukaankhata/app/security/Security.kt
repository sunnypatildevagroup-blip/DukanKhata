package com.dukaankhata.app.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2 hashing. The PIN itself is never stored. */
object PinHasher {
    private const val ITER = 100_000
    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }
    fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITER, 256)).encoded
    fun matches(pin: String, salt: ByteArray, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(pin, salt), expected)
}

class PinManager(private val prefs: SharedPreferences) {
    fun hasPin(): Boolean = prefs.contains("pin_hash")

    fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(PinHasher.hash(pin, salt), Base64.NO_WRAP))
            .putInt("fails", 0).apply()
    }

    fun verify(pin: String): Boolean {
        val salt = prefs.getString("pin_salt", null) ?: return false
        val hash = prefs.getString("pin_hash", null) ?: return false
        val ok = PinHasher.matches(pin, Base64.decode(salt, Base64.NO_WRAP), Base64.decode(hash, Base64.NO_WRAP))
        if (ok) prefs.edit().putInt("fails", 0).apply() else {
            prefs.edit().putInt("fails", prefs.getInt("fails", 0) + 1).putLong("last_fail", System.currentTimeMillis()).apply()
        }
        return ok
    }

    fun clear() { prefs.edit().remove("pin_hash").remove("pin_salt").putInt("fails", 0).apply() }

    /** After 5 wrong tries in a row the PIN pad waits 30 seconds. */
    fun lockedSeconds(now: Long = System.currentTimeMillis()): Int {
        if (prefs.getInt("fails", 0) < 5) return 0
        val left = 30_000L - (now - prefs.getLong("last_fail", 0L))
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }
}

class AppSettings(private val prefs: SharedPreferences) {
    var language: String
        get() = prefs.getString("language", "en") ?: "en"
        set(v) { prefs.edit().putString("language", v).apply() }
    var autoLockMs: Long
        get() = prefs.getLong("auto_lock_ms", 60_000L)
        set(v) { prefs.edit().putLong("auto_lock_ms", v).apply() }
    var biometric: Boolean
        get() = prefs.getBoolean("biometric", false)
        set(v) { prefs.edit().putBoolean("biometric", v).apply() }

    companion object {
        fun languageOf(context: Context): String =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("language", "en") ?: "en"
    }
}

class LockManager(private val pin: PinManager) {
    val locked = MutableStateFlow(pin.hasPin())
    private var stoppedAt = 0L
    fun onStop() { stoppedAt = SystemClock.elapsedRealtime() }
    fun onStart(autoLockMs: Long) {
        if (pin.hasPin() && stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt >= autoLockMs) locked.value = true
    }
    fun unlock() { locked.value = false }
}

object Biometric {
    private const val AUTH = BiometricManager.Authenticators.BIOMETRIC_WEAK
    fun available(ctx: Context): Boolean = BiometricManager.from(ctx).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(activity: FragmentActivity, title: String, negative: String, onSuccess: () -> Unit) {
        val p = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
            })
        p.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle(title).setNegativeButtonText(negative)
                .setAllowedAuthenticators(AUTH).build()
        )
    }
}
