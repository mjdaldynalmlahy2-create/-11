package com.example.core.security

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.securityDataStore by preferencesDataStore(name = "family_security_store")

data class LockoutState(
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val lockoutLevel: Int = 0
) {
    fun isLocked(nowMillis: Long = System.currentTimeMillis()): Boolean = lockedUntilMillis > nowMillis
    fun remainingMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = lockedUntilMillis - nowMillis
        if (diff <= 0) return 0
        return ((diff + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    }
}

class SecurityManager(private val context: Context) {

    private object Keys {
        val FAILED_ATTEMPTS = intPreferencesKey("sec_failed_attempts")
        val LOCKED_UNTIL = longPreferencesKey("sec_locked_until")
        val LOCKOUT_LEVEL = intPreferencesKey("sec_lockout_level")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("sec_biometric_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("sec_app_lock_enabled")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("sec_flag_secure")
        val ENCRYPTED_PIN_HASH = stringPreferencesKey("sec_pin_hash_enc")
        val ENCRYPTED_SECRET_ACCESS_HASH = stringPreferencesKey("sec_secret_access_hash_enc")
        val LAST_BACKGROUND_MS = longPreferencesKey("sec_last_bg_ms")
    }

    val lockoutFlow: Flow<LockoutState> = context.securityDataStore.data.map { prefs ->
        LockoutState(
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockedUntilMillis = prefs[Keys.LOCKED_UNTIL] ?: 0L,
            lockoutLevel = prefs[Keys.LOCKOUT_LEVEL] ?: 0
        )
    }

    val biometricEnabledFlow: Flow<Boolean> = context.securityDataStore.data.map { it[Keys.BIOMETRIC_ENABLED] ?: false }
    val appLockEnabledFlow: Flow<Boolean> = context.securityDataStore.data.map { it[Keys.APP_LOCK_ENABLED] ?: false }
    val flagSecureEnabledFlow: Flow<Boolean> = context.securityDataStore.data.map { it[Keys.FLAG_SECURE_ENABLED] ?: false }
    val hasLocalPinFlow: Flow<Boolean> = context.securityDataStore.data.map { !it[Keys.ENCRYPTED_PIN_HASH].isNullOrBlank() }

    suspend fun recordFailedAttempt(nowMillis: Long = System.currentTimeMillis()): LockoutState {
        var nextState = LockoutState()
        context.securityDataStore.edit { prefs ->
            val currentAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            val currentLevel = prefs[Keys.LOCKOUT_LEVEL] ?: 0
            if (currentAttempts >= 5) {
                val until = nowMillis + 10L * 60_000L
                prefs[Keys.FAILED_ATTEMPTS] = 0
                prefs[Keys.LOCKED_UNTIL] = until
                prefs[Keys.LOCKOUT_LEVEL] = currentLevel + 1
                nextState = LockoutState(0, until, currentLevel + 1)
            } else {
                prefs[Keys.FAILED_ATTEMPTS] = currentAttempts
                nextState = LockoutState(currentAttempts, prefs[Keys.LOCKED_UNTIL] ?: 0L, currentLevel)
            }
        }
        return nextState
    }

    suspend fun resetLockout() {
        context.securityDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKED_UNTIL] = 0L
            prefs[Keys.LOCKOUT_LEVEL] = 0
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.FLAG_SECURE_ENABLED] = enabled }
    }

    suspend fun recordBackgroundTimestamp(millis: Long = System.currentTimeMillis()) {
        context.securityDataStore.edit { it[Keys.LAST_BACKGROUND_MS] = millis }
    }

    suspend fun shouldPromptAppLock(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.securityDataStore.data.first()
        val enabled = prefs[Keys.APP_LOCK_ENABLED] ?: false
        if (!enabled) return false
        val lastBg = prefs[Keys.LAST_BACKGROUND_MS] ?: 0L
        return lastBg > 0L && (nowMillis - lastBg) > 30_000L
    }

    suspend fun saveLocalPin(pin: String) {
        val hash = sha256(pin)
        val encrypted = encryptWithKeystore(hash)
        context.securityDataStore.edit { it[Keys.ENCRYPTED_PIN_HASH] = encrypted }
    }

    suspend fun hasLocalPin(): Boolean {
        val prefs = context.securityDataStore.data.first()
        return !prefs[Keys.ENCRYPTED_PIN_HASH].isNullOrBlank()
    }

    suspend fun verifyLocalPin(pin: String): Boolean {
        val prefs = context.securityDataStore.data.first()
        val encoded = prefs[Keys.ENCRYPTED_PIN_HASH] ?: return false
        val expected = decryptWithKeystore(encoded) ?: return false
        val verified = MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            sha256(pin).toByteArray(Charsets.UTF_8)
        )

        // Older builds could store the SHA-256 digest without Android Keystore
        // encryption when the keystore was temporarily unavailable. Upgrade it
        // after a successful verification; never write new values in plaintext.
        if (verified && ':' !in encoded) {
            runCatching { encryptWithKeystore(expected) }.onSuccess { upgraded ->
                context.securityDataStore.edit { it[Keys.ENCRYPTED_PIN_HASH] = upgraded }
            }
        }
        return verified
    }

    fun verifyManagerRolePassword(password: String): Boolean {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return false
        val actualHex = iteratedSaltedSha256Hex(trimmed, MANAGER_ROLE_SALT)
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.UTF_8),
            DEFAULT_MANAGER_ROLE_DIGEST_HEX.toByteArray(Charsets.UTF_8)
        )
    }

    fun verifyViewerRolePassword(password: String): Boolean {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return false
        val actualHex = iteratedSaltedSha256Hex(trimmed, VIEWER_ROLE_SALT)
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.UTF_8),
            DEFAULT_VIEWER_ROLE_DIGEST_HEX.toByteArray(Charsets.UTF_8)
        )
    }

    suspend fun setSecretAccessPassword(password: String) {
        val digestHex = iteratedSaltedSha256Hex(password.trim())
        val encrypted = encryptWithKeystore(digestHex)
        context.securityDataStore.edit { it[Keys.ENCRYPTED_SECRET_ACCESS_HASH] = encrypted }
    }

    suspend fun verifySecretAccessPassword(password: String): Boolean {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return false
        val prefs = context.securityDataStore.data.first()
        val customEnc = prefs[Keys.ENCRYPTED_SECRET_ACCESS_HASH]
        val expectedHex = if (!customEnc.isNullOrBlank()) {
            decryptWithKeystore(customEnc) ?: return false
        } else {
            DEFAULT_SECRET_ACCESS_DIGEST_HEX
        }
        val actualHex = iteratedSaltedSha256Hex(trimmed)
        val verified = MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.UTF_8),
            expectedHex.toByteArray(Charsets.UTF_8)
        )

        // Migrate legacy digest-only values after a successful sign-in.
        if (verified && !customEnc.isNullOrBlank() && ':' !in customEnc) {
            runCatching { encryptWithKeystore(expectedHex) }.onSuccess { upgraded ->
                context.securityDataStore.edit { it[Keys.ENCRYPTED_SECRET_ACCESS_HASH] = upgraded }
            }
        }
        return verified
    }

    enum class BiometricStatus {
        AVAILABLE,
        NONE_ENROLLED,
        NO_HARDWARE,
        UNAVAILABLE
    }

    private fun allowedAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
    }

    fun getBiometricStatus(): BiometricStatus {
        val bm = BiometricManager.from(context)
        return when (bm.canAuthenticate(allowedAuthenticators())) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricStatus.NO_HARDWARE
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    fun isBiometricAvailable(): Boolean = getBiometricStatus() == BiometricStatus.AVAILABLE

    fun biometricUnavailableReason(): String = when (getBiometricStatus()) {
        BiometricStatus.AVAILABLE -> ""
        BiometricStatus.NONE_ENROLLED -> "لم يتم تسجيل بصمة أو قفل شاشة في إعدادات الجهاز بعد"
        BiometricStatus.NO_HARDWARE -> "هذا الجهاز لا يدعم مستشعر البصمة أو القياسات الحيوية"
        BiometricStatus.UNAVAILABLE -> "التحقق بالبصمة غير متاح حالياً على هذا الجهاز"
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "التحقق من الهوية",
        subtitle: String = "استخدم البصمة أو قفل الجهاز للمتابعة",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit = {},
        onAttemptFailed: () -> Unit = {}
    ) {
        if (!isBiometricAvailable()) {
            onError(biometricUnavailableReason())
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        onCancelled()
                    } else {
                        onError(errString.toString().ifBlank { "تعذر التحقق بالبصمة" })
                    }
                }

                override fun onAuthenticationFailed() {
                    onAttemptFailed()
                }
            }
        )
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(allowedAuthenticators())
        } else {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            builder.setNegativeButtonText("إلغاء")
        }
        runCatching {
            prompt.authenticate(builder.build())
        }.onFailure { err ->
            onError(err.localizedMessage ?: "تعذر تشغيل نافذة البصمة على هذا الجهاز")
        }
    }

    private fun sha256(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun iteratedSaltedSha256Hex(secret: String, salt: String = SECRET_ACCESS_SALT): String {
        val md = MessageDigest.getInstance("SHA-256")
        var bytes = md.digest("$salt:$secret".toByteArray(Charsets.UTF_8))
        repeat(9999) {
            bytes = md.digest(bytes)
        }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val SECRET_ACCESS_SALT = "fam_exp_secret_v2_salt_2026"
        private const val DEFAULT_SECRET_ACCESS_DIGEST_HEX =
            "e1ce5097f17b0e3cd38ecf08b6d6a041e35bf3561273da919cc5f4ef69a80768"
        private const val MANAGER_ROLE_SALT = "fam_exp_manager_v1_salt_2026"
        private const val DEFAULT_MANAGER_ROLE_DIGEST_HEX =
            "07ba1596bd76d7c3f7395602a92e3358858d778b473ce359ecb629dc289f5cc5"
        private const val VIEWER_ROLE_SALT = "fam_exp_viewer_v1_salt_2026"
        private const val DEFAULT_VIEWER_ROLE_DIGEST_HEX =
            "964e31ab50258b365f39dda5783fda7fe6ef3bd03096fc5473ebc54b732f40b8"
    }

    private fun getOrCreateKey(): SecretKey {
        val alias = "family_expenses_sec_key"
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    private fun encryptWithKeystore(plain: String): String {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val enc = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(enc, Base64.NO_WRAP)
        } catch (e: Exception) {
            // Fail closed. Returning the input here would persist a credential
            // digest without the at-rest encryption callers explicitly expect.
            throw IllegalStateException("تعذر استخدام مخزن مفاتيح Android الآمن", e)
        }
    }

    private fun decryptWithKeystore(encoded: String): String? {
        // Accept only a legacy 64-character digest for migration. Arbitrary
        // plaintext is never treated as a decrypted credential.
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) {
            return encoded.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
        }
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encryptedBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encryptedBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }
}

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

