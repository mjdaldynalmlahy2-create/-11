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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

private val Context.securityDataStore by preferencesDataStore(name = "family_security_store")

data class StartupLockCheckResult(
    val appLockEnabled: Boolean,
    val biometricEnabled: Boolean,
    val hasValidCredential: Boolean
)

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

    @Volatile
    private var cachedSecretKey: SecretKey? = null

    private object Keys {
        val FAILED_ATTEMPTS = intPreferencesKey("sec_failed_attempts")
        val LOCKED_UNTIL = longPreferencesKey("sec_locked_until")
        val LOCKOUT_LEVEL = intPreferencesKey("sec_lockout_level")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("sec_biometric_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("sec_app_lock_enabled")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("sec_flag_secure")
        val ENCRYPTED_PIN_HASH = stringPreferencesKey("sec_pin_hash_enc")
        val ENCRYPTED_SECRET_ACCESS_HASH = stringPreferencesKey("sec_secret_access_hash_enc")
        val ENCRYPTED_MANAGER_ROLE_HASH = stringPreferencesKey("sec_manager_role_hash_enc")
        val ENCRYPTED_VIEWER_ROLE_HASH = stringPreferencesKey("sec_viewer_role_hash_enc")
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

    /**
     * True once the owner replaced the built-in manager password with their own.
     * Until then the app still accepts the built-in password so existing installs
     * keep working, and the UI must ask the owner to set a private one.
     */
    val hasCustomManagerRolePasswordFlow: Flow<Boolean> =
        context.securityDataStore.data.map { !it[Keys.ENCRYPTED_MANAGER_ROLE_HASH].isNullOrBlank() }

    val hasCustomViewerRolePasswordFlow: Flow<Boolean> =
        context.securityDataStore.data.map { !it[Keys.ENCRYPTED_VIEWER_ROLE_HASH].isNullOrBlank() }

    suspend fun warmUp() = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.securityDataStore.data.first()
            if (prefs[Keys.APP_LOCK_ENABLED] == true) {
                runCatching { getOrCreateKey() }
            }
        }
        Unit
    }

    suspend fun recordFailedAttempt(nowMillis: Long = System.currentTimeMillis()): LockoutState {
        var nextState = LockoutState()
        context.securityDataStore.edit { prefs ->
            val currentAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            val currentLevel = prefs[Keys.LOCKOUT_LEVEL] ?: 0
            if (currentAttempts >= 3) {
                val minutes = when (currentLevel) {
                    0 -> 15L
                    1 -> 30L
                    else -> 60L
                }
                val until = nowMillis + minutes * 60_000L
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

    suspend fun recordBackgroundTimestamp(millis: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        context.securityDataStore.edit { it[Keys.LAST_BACKGROUND_MS] = millis }
    }

    suspend fun resolveStartupLockCheck(): StartupLockCheckResult = withContext(Dispatchers.IO) {
        val prefs = context.securityDataStore.data.first()
        val enabled = prefs[Keys.APP_LOCK_ENABLED] ?: false
        val biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false
        if (!enabled) {
            return@withContext StartupLockCheckResult(
                appLockEnabled = false,
                biometricEnabled = biometricEnabled,
                hasValidCredential = false
            )
        }
        val canBiometric = biometricEnabled && isBiometricAvailable()
        if (canBiometric) {
            return@withContext StartupLockCheckResult(
                appLockEnabled = true,
                biometricEnabled = true,
                hasValidCredential = true
            )
        }
        val encodedPin = prefs[Keys.ENCRYPTED_PIN_HASH]
        val hasUsablePin = !encodedPin.isNullOrBlank() && decryptWithKeystore(encodedPin) != null
        StartupLockCheckResult(
            appLockEnabled = true,
            biometricEnabled = biometricEnabled,
            hasValidCredential = hasUsablePin
        )
    }

    suspend fun hasValidUnlockCredential(): Boolean = withContext(Dispatchers.IO) {
        val prefs = context.securityDataStore.data.first()
        val biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false
        if (biometricEnabled && isBiometricAvailable()) return@withContext true
        val encodedPin = prefs[Keys.ENCRYPTED_PIN_HASH]
        // A stored value is not enough: verify that Android Keystore can still decrypt it.
        !encodedPin.isNullOrBlank() && decryptWithKeystore(encodedPin) != null
    }

    suspend fun shouldPromptAppLock(nowMillis: Long = System.currentTimeMillis()): Boolean = withContext(Dispatchers.IO) {
        val prefs = context.securityDataStore.data.first()
        val enabled = prefs[Keys.APP_LOCK_ENABLED] ?: false
        if (!enabled) return@withContext false
        val lastBg = prefs[Keys.LAST_BACKGROUND_MS] ?: 0L
        if (lastBg <= 0L || (nowMillis - lastBg) <= 30_000L) return@withContext false

        val biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false
        val hasValid = (biometricEnabled && isBiometricAvailable()) || run {
            val encodedPin = prefs[Keys.ENCRYPTED_PIN_HASH]
            !encodedPin.isNullOrBlank() && decryptWithKeystore(encodedPin) != null
        }
        if (!hasValid) {
            context.securityDataStore.edit { it[Keys.APP_LOCK_ENABLED] = false }
            return@withContext false
        }
        true
    }

    suspend fun saveLocalPin(pin: String) = withContext(Dispatchers.IO) {
        val hash = sha256(pin)
        val encrypted = encryptWithKeystore(hash)
        context.securityDataStore.edit { it[Keys.ENCRYPTED_PIN_HASH] = encrypted }
    }

    suspend fun hasLocalPin(): Boolean = withContext(Dispatchers.IO) {
        val prefs = context.securityDataStore.data.first()
        !prefs[Keys.ENCRYPTED_PIN_HASH].isNullOrBlank()
    }

    suspend fun verifyLocalPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        val prefs = context.securityDataStore.data.first()
        val encoded = prefs[Keys.ENCRYPTED_PIN_HASH] ?: return@withContext false
        val expected = decryptWithKeystore(encoded) ?: return@withContext false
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
        verified
    }

    suspend fun hasCustomManagerRolePassword(): Boolean =
        !context.securityDataStore.data.first()[Keys.ENCRYPTED_MANAGER_ROLE_HASH].isNullOrBlank()

    suspend fun hasCustomViewerRolePassword(): Boolean =
        !context.securityDataStore.data.first()[Keys.ENCRYPTED_VIEWER_ROLE_HASH].isNullOrBlank()

    /**
     * Sets (or replaces) the private manager password for this install. The value is
     * hashed with PBKDF2 and the digest is encrypted with the Android Keystore, so it
     * is never stored in plaintext and never leaves the device.
     */
    suspend fun setManagerRolePassword(password: String): Result<Unit> =
        setRolePassword(password, Keys.ENCRYPTED_MANAGER_ROLE_HASH, MANAGER_ROLE_SALT, DEFAULT_MANAGER_ROLE_DIGEST_HEX)

    suspend fun setViewerRolePassword(password: String): Result<Unit> =
        setRolePassword(password, Keys.ENCRYPTED_VIEWER_ROLE_HASH, VIEWER_ROLE_SALT, DEFAULT_VIEWER_ROLE_DIGEST_HEX)

    /** Restores the built-in manager password for this install. */
    suspend fun clearManagerRolePassword() {
        context.securityDataStore.edit { it.remove(Keys.ENCRYPTED_MANAGER_ROLE_HASH) }
    }

    suspend fun clearViewerRolePassword() {
        context.securityDataStore.edit { it.remove(Keys.ENCRYPTED_VIEWER_ROLE_HASH) }
    }

    suspend fun verifyManagerRolePassword(password: String): Boolean =
        verifyRolePassword(password, Keys.ENCRYPTED_MANAGER_ROLE_HASH, MANAGER_ROLE_SALT, DEFAULT_MANAGER_ROLE_DIGEST_HEX)

    suspend fun verifyViewerRolePassword(password: String): Boolean =
        verifyRolePassword(password, Keys.ENCRYPTED_VIEWER_ROLE_HASH, VIEWER_ROLE_SALT, DEFAULT_VIEWER_ROLE_DIGEST_HEX)

    private suspend fun setRolePassword(
        password: String,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        legacySalt: String,
        legacyDigestHex: String
    ): Result<Unit> {
        val trimmed = password.trim()
        if (trimmed.length < MIN_ROLE_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException("كلمة المرور يجب أن تكون ${MIN_ROLE_PASSWORD_LENGTH} أحرف على الأقل")
            )
        }
        if (isLegacyRolePassword(trimmed, legacySalt, legacyDigestHex)) {
            return Result.failure(
                IllegalArgumentException("لا يمكن استخدام كلمة المرور الافتراضية، اختر كلمة مرور خاصة بك")
            )
        }
        return runCatching {
            val encrypted = encryptWithKeystore(createSecretPasswordPayload(trimmed))
            context.securityDataStore.edit { it[key] = encrypted }
        }
    }

    private suspend fun verifyRolePassword(
        password: String,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        legacySalt: String,
        legacyDigestHex: String
    ): Boolean {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return false
        val stored = context.securityDataStore.data.first()[key]
        if (!stored.isNullOrBlank()) {
            // A custom password is configured: it is the only accepted value.
            val payload = decryptWithKeystore(stored) ?: return false
            if (!payload.startsWith(SECRET_PASSWORD_FORMAT_PREFIX)) return false
            return verifySecretPasswordPayload(trimmed, payload)
        }
        // No custom password yet: accept the built-in one so existing installs keep
        // working, and let the UI require the owner to replace it.
        return isLegacyRolePassword(trimmed, legacySalt, legacyDigestHex)
    }

    private fun isLegacyRolePassword(password: String, salt: String, digestHex: String): Boolean {
        val actualHex = iteratedSaltedSha256Hex(password, salt)
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.UTF_8),
            digestHex.toByteArray(Charsets.UTF_8)
        )
    }

    suspend fun hasSecretAccessPassword(): Boolean {
        val prefs = context.securityDataStore.data.first()
        return !prefs[Keys.ENCRYPTED_SECRET_ACCESS_HASH].isNullOrBlank()
    }

    suspend fun setSecretAccessPassword(password: String) {
        val trimmed = password.trim()
        require(trimmed.length >= MIN_SECRET_PASSWORD_LENGTH) {
            "يجب أن تتكون كلمة المرور من 8 أحرف على الأقل"
        }
        val payload = createSecretPasswordPayload(trimmed)
        val encrypted = encryptWithKeystore(payload)
        context.securityDataStore.edit { it[Keys.ENCRYPTED_SECRET_ACCESS_HASH] = encrypted }
    }

    suspend fun verifySecretAccessPassword(password: String): Boolean {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return false
        val prefs = context.securityDataStore.data.first()
        val customEnc = prefs[Keys.ENCRYPTED_SECRET_ACCESS_HASH] ?: return false
        if (customEnc.isBlank()) return false

        val storedPayload = decryptWithKeystore(customEnc) ?: return false
        if (storedPayload.startsWith(SECRET_PASSWORD_FORMAT_PREFIX)) {
            return verifySecretPasswordPayload(trimmed, storedPayload)
        }

        // Older app versions stored a fixed-salt SHA-256 digest. Keep existing
        // user-defined passwords working once, then migrate them to a random
        // per-password salt and PBKDF2. No built-in/default password is accepted.
        if (!storedPayload.matches(Regex("[0-9a-fA-F]{64}"))) return false
        val legacyVerified = MessageDigest.isEqual(
            legacySaltedSha256Hex(trimmed).toByteArray(Charsets.UTF_8),
            storedPayload.toByteArray(Charsets.UTF_8)
        )
        if (legacyVerified) {
            runCatching { setSecretAccessPassword(trimmed) }
        }
        return legacyVerified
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

    private fun createSecretPasswordPayload(secret: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = deriveSecretPasswordHash(secret, salt, PBKDF2_ITERATIONS)
        return listOf(
            SECRET_PASSWORD_FORMAT_PREFIX,
            PBKDF2_ITERATIONS.toString(),
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(hash, Base64.NO_WRAP)
        ).joinToString("$")
    }

    private fun verifySecretPasswordPayload(secret: String, payload: String): Boolean {
        val parts = payload.split("$")
        if (parts.size != 4 || parts[0] != SECRET_PASSWORD_FORMAT_PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) return false
        return try {
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expected = Base64.decode(parts[3], Base64.NO_WRAP)
            if (salt.size != 16 || expected.size != 32) return false
            val actual = deriveSecretPasswordHash(secret, salt, iterations)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveSecretPasswordHash(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacySaltedSha256Hex(secret: String): String =
        iteratedSaltedSha256Hex(secret, LEGACY_SECRET_ACCESS_SALT)

    private fun iteratedSaltedSha256Hex(secret: String, salt: String = LEGACY_SECRET_ACCESS_SALT): String {
        val md = MessageDigest.getInstance("SHA-256")
        var bytes = md.digest("$salt:$secret".toByteArray(Charsets.UTF_8))
        repeat(9999) {
            bytes = md.digest(bytes)
        }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MIN_SECRET_PASSWORD_LENGTH = 8
        private const val SECRET_PASSWORD_FORMAT_PREFIX = "pbkdf2-sha256"
        private const val PBKDF2_ITERATIONS = 310_000
        private const val MIN_PBKDF2_ITERATIONS = 100_000
        private const val MAX_PBKDF2_ITERATIONS = 600_000
        private const val LEGACY_SECRET_ACCESS_SALT = "fam_exp_secret_v2_salt_2026"
        private const val MIN_ROLE_PASSWORD_LENGTH = 8
        private const val MANAGER_ROLE_SALT = "fam_exp_manager_v1_salt_2026"
        private const val DEFAULT_MANAGER_ROLE_DIGEST_HEX =
            "07ba1596bd76d7c3f7395602a92e3358858d778b473ce359ecb629dc289f5cc5"
        private const val VIEWER_ROLE_SALT = "fam_exp_viewer_v1_salt_2026"
        private const val DEFAULT_VIEWER_ROLE_DIGEST_HEX =
            "964e31ab50258b365f39dda5783fda7fe6ef3bd03096fc5473ebc54b732f40b8"
    }

    private fun getOrCreateKey(): SecretKey {
        cachedSecretKey?.let { return it }
        val alias = "family_expenses_sec_key"
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { existing ->
            cachedSecretKey = existing
            return existing
        }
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
        return gen.generateKey().also { cachedSecretKey = it }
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

