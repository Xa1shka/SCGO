package com.scgo.app.data.secure

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN-код приложения. Хранится не сам код, а его хэш (PBKDF2 + случайная соль).
 * Отдельно от SecureStore: отключение дневника стирает секреты, но не должно сбрасывать PIN.
 */
class PinStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("scgo_pin", Context.MODE_PRIVATE)

    fun isSet(): Boolean = prefs.contains("hash") && prefs.contains("salt")

    fun set(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", hash(salt, pin))
            .apply()
    }

    fun verify(pin: String): Boolean {
        val salt = prefs.getString("salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return false
        val expected = prefs.getString("hash", null) ?: return false
        return MessageDigest.isEqual(hash(salt, pin).toByteArray(), expected.toByteArray())
    }

    /** Включён ли вход по биометрии (PIN остаётся запасным способом). Сбрасывается вместе с PIN. */
    fun isBiometricOn(): Boolean = isSet() && prefs.getBoolean("bio", false)

    fun setBiometric(on: Boolean) { prefs.edit().putBoolean("bio", on).apply() }

    fun clear() { prefs.edit().clear().apply() }

    private fun hash(salt: ByteArray, pin: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
