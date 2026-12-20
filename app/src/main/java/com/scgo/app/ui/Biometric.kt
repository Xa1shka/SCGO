package com.scgo.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.scgo.app.data.secure.BiometricGate
import com.scgo.app.data.secure.BiometricGate.Kind
import javax.crypto.Cipher

/** Мост между Compose и BiometricPrompt. */
object BiometricUi {

    fun Context.findActivity(): FragmentActivity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is FragmentActivity) return c
            c = c.baseContext
        }
        return null
    }

    fun icon(kind: Kind): ImageVector = if (kind == Kind.FACE) Icons.Rounded.Face else Icons.Rounded.Fingerprint

    /** «Вход по отпечатку» / «Вход по лицу» / «Биометрический вход». */
    fun title(kind: Kind): String = when (kind) {
        Kind.FINGERPRINT -> "Вход по отпечатку"
        Kind.FACE -> "Вход по лицу"
        Kind.GENERIC -> "Биометрический вход"
    }

    fun offerText(kind: Kind): String = when (kind) {
        Kind.FINGERPRINT -> "Открывайте SCGO касанием пальца. PIN-код останется запасным способом."
        Kind.FACE -> "Открывайте SCGO взглядом. PIN-код останется запасным способом."
        Kind.GENERIC -> "Открывайте SCGO без ввода кода. PIN-код останется запасным способом."
    }

    /** Отмена пользователем — не ошибка, показывать её не нужно. */
    fun isSilent(code: Int): Boolean = code == BiometricPrompt.ERROR_USER_CANCELED ||
        code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
        code == BiometricPrompt.ERROR_CANCELED

    /**
     * Показывает системный диалог. [onSuccess] вызывается, только если ключ из Keystore
     * действительно разблокирован (проверяем пробным шифрованием).
     */
    fun prompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        cancelText: String,
        cipher: Cipher,
        onSuccess: () -> Unit,
        onError: (code: Int, message: String) -> Unit,
    ) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val c = result.cryptoObject?.cipher
                val ok = c != null && runCatching { c.doFinal(ByteArray(1)) }.isSuccess
                if (ok) onSuccess() else onError(-1, "Не удалось подтвердить личность. Введите PIN-код")
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errorCode, errString.toString())
            }
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(cancelText)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setConfirmationRequired(false)
            .build()
        runCatching { prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher)) }
            .onFailure { onError(-1, "Биометрия недоступна") }
    }

    /**
     * Включение биометрии: создаёт новый ключ и просит подтвердить сканированием.
     * [onDone] — после успеха, [onError] — с текстом ошибки (null, если пользователь сам отменил).
     */
    fun enable(context: Context, vm: ScgoViewModel, onDone: () -> Unit, onError: (String?) -> Unit) {
        val activity = context.findActivity() ?: return onError("Биометрия недоступна")
        if (!BiometricGate.isAvailable(context)) {
            return onError("На устройстве не настроен отпечаток или распознавание лица")
        }
        BiometricGate.deleteKey() // свежий ключ, привязанный к текущим биометрическим данным
        val cipher = BiometricGate.newCipher() ?: return onError("Не удалось создать защищённый ключ")
        prompt(
            activity, "Подтвердите вход", "Отсканируйте, чтобы включить быстрый вход", "Отмена", cipher,
            onSuccess = { vm.setBiometric(true); onDone() },
            onError = { code, msg -> onError(if (isSilent(code)) null else msg) },
        )
    }
}
