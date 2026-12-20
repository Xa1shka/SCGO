package com.scgo.app.data.secure

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Логика биометрического входа без UI.
 *
 * Вход привязан к ключу в Android Keystore, который можно использовать только после
 * успешной биометрии и который автоматически становится недействительным, если в системе
 * добавили новый отпечаток/лицо. Так посторонний, знающий пароль телефона, не сможет
 * добавить «свой» палец и открыть SCGO — придётся ввести PIN-код.
 */
object BiometricGate {
    enum class Kind { FINGERPRINT, FACE, GENERIC }

    private const val KEY_ALIAS = "scgo_biometric_gate"
    private const val PROVIDER = "AndroidKeyStore"

    /** Есть ли на устройстве надёжная биометрия, и настроена ли она. */
    fun isAvailable(context: Context): Boolean = runCatching {
        BiometricManager.from(context.applicationContext)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)

    /** Какую иконку показывать: отпечаток или лицо. */
    fun kind(context: Context): Kind {
        val pm = context.packageManager
        return when {
            pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) -> Kind.FINGERPRINT
            pm.hasSystemFeature("android.hardware.biometrics.face") -> Kind.FACE
            else -> Kind.GENERIC
        }
    }

    /**
     * Шифр, который BiometricPrompt «разблокирует» после успешного сканирования.
     * null — ключ больше недействителен (изменились биометрические данные) или Keystore недоступен.
     */
    fun newCipher(): Cipher? = try {
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, getOrCreateKey()) }
    } catch (e: KeyPermanentlyInvalidatedException) {
        deleteKey()
        null
    } catch (e: Exception) {
        null
    }

    fun deleteKey() {
        runCatching { KeyStore.getInstance(PROVIDER).apply { load(null) }.deleteEntry(KEY_ALIAS) }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .apply {
                if (Build.VERSION.SDK_INT >= 30) {
                    setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                } else {
                    @Suppress("DEPRECATION")
                    setUserAuthenticationValidityDurationSeconds(-1)
                }
            }
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
            .apply { init(spec) }.generateKey()
    }
}
