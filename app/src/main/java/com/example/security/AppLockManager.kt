package com.example.security

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

data class LockStatus(
    val isEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    fun remainingLockoutSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        val diff = lockoutUntilEpochMs - nowMs
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }
}

sealed interface VerifyResult {
    data object Success : VerifyResult
    data class WrongPassword(val attemptsLeftBeforeLockout: Int, val lockoutSeconds: Int) : VerifyResult
    data class LockedOut(val remainingSeconds: Int) : VerifyResult
}

/**
 * Manages the optional local app password strictly on-device.
 * - Never stores plaintext passwords or sends anything to Firestore.
 * - Computes a salted PBKDF2 hash and encrypts the stored record using an AES-256-GCM key
 *   inside AndroidKeyStore.
 * - Enforces escalating cooldown after 5 wrong attempts.
 */
class AppLockManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _status = MutableStateFlow(readStatus())
    val status: StateFlow<LockStatus> = _status.asStateFlow()

    @Volatile
    private var lastBackgroundElapsedMs: Long = 0L

    @Volatile
    private var suppressNextBackgroundLock: Boolean = false

    fun refreshStatus() {
        _status.value = readStatus()
    }

    fun isLockEnabled(): Boolean = readStatus().isEnabled

    fun isBiometricEnabled(): Boolean {
        val current = readStatus()
        return current.isEnabled && current.isBiometricEnabled
    }

    fun markAppBackgrounded() {
        if (!suppressNextBackgroundLock) {
            lastBackgroundElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    fun shouldLockOnForeground(): Boolean {
        if (suppressNextBackgroundLock) {
            suppressNextBackgroundLock = false
            return false
        }
        val bgTime = lastBackgroundElapsedMs
        if (bgTime == 0L || !isLockEnabled()) return false
        return (SystemClock.elapsedRealtime() - bgTime) >= BACKGROUND_TIMEOUT_MS
    }

    fun clearBackgroundTimer() {
        lastBackgroundElapsedMs = 0L
    }

    fun setSuppressNextBackgroundLock(suppress: Boolean) {
        suppressNextBackgroundLock = suppress
    }

    /**
     * Sets or replaces the local app password (minimum 6 characters).
     */
    fun setPassword(password: String): Boolean {
        if (password.length < MIN_PASSWORD_LENGTH) return false
        return try {
            val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
            val algo = preferredAlgorithm()
            val hash = deriveHash(password, salt, algo, ITERATIONS)
            val record = listOf(
                algo,
                ITERATIONS.toString(),
                Base64.encodeToString(salt, Base64.NO_WRAP),
                Base64.encodeToString(hash, Base64.NO_WRAP)
            ).joinToString(DELIMITER)

            val encryptedRecord = encryptWithKeystore(record.toByteArray(Charsets.UTF_8))
            val keepBiometric = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
            prefs.edit()
                .putString(KEY_ENCRYPTED_RECORD, encryptedRecord)
                .putBoolean(KEY_LOCK_ENABLED, true)
                .putBoolean(KEY_BIOMETRIC_ENABLED, keepBiometric)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            refreshStatus()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        val current = readStatus()
        if (!current.isEnabled) return
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        refreshStatus()
    }

    fun verifyPassword(password: String): VerifyResult {
        val current = readStatus()
        val now = System.currentTimeMillis()
        val remaining = current.remainingLockoutSeconds(now)
        if (remaining > 0) {
            return VerifyResult.LockedOut(remaining)
        }

        val encrypted = prefs.getString(KEY_ENCRYPTED_RECORD, null)
            ?: return VerifyResult.WrongPassword(0, 0)

        val matched = try {
            val decrypted = String(decryptWithKeystore(encrypted), Charsets.UTF_8)
            val parts = decrypted.split(DELIMITER)
            if (parts.size != 4) {
                false
            } else {
                val algo = parts[0]
                val iterations = parts[1].toIntOrNull() ?: ITERATIONS
                val salt = Base64.decode(parts[2], Base64.NO_WRAP)
                val expectedHash = Base64.decode(parts[3], Base64.NO_WRAP)
                val candidateHash = deriveHash(password, salt, algo, iterations)
                MessageDigest.isEqual(expectedHash, candidateHash)
            }
        } catch (_: Exception) {
            false
        }

        return if (matched) {
            resetFailedAttempts()
            VerifyResult.Success
        } else {
            val attempts = current.failedAttempts + 1
            if (attempts >= MAX_FREE_ATTEMPTS) {
                val cooldownSec = cooldownSecondsFor(attempts)
                val lockoutUntil = now + cooldownSec * 1000L
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, attempts)
                    .putLong(KEY_LOCKOUT_UNTIL_MS, lockoutUntil)
                    .apply()
                refreshStatus()
                VerifyResult.WrongPassword(attemptsLeftBeforeLockout = 0, lockoutSeconds = cooldownSec)
            } else {
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, attempts)
                    .apply()
                refreshStatus()
                VerifyResult.WrongPassword(
                    attemptsLeftBeforeLockout = MAX_FREE_ATTEMPTS - attempts,
                    lockoutSeconds = 0
                )
            }
        }
    }

    fun onBiometricUnlockSuccess() {
        resetFailedAttempts()
    }

    private fun resetFailedAttempts() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
        refreshStatus()
    }

    fun clearLock() {
        prefs.edit().clear().apply()
        lastBackgroundElapsedMs = 0L
        suppressNextBackgroundLock = false
        refreshStatus()
    }

    private fun readStatus(): LockStatus {
        val enabled = prefs.getBoolean(KEY_LOCK_ENABLED, false) &&
            !prefs.getString(KEY_ENCRYPTED_RECORD, null).isNullOrBlank()
        val bioEnabled = enabled && prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        return LockStatus(
            isEnabled = enabled,
            isBiometricEnabled = bioEnabled,
            failedAttempts = attempts,
            lockoutUntilEpochMs = lockoutUntil
        )
    }

    private fun cooldownSecondsFor(attempts: Int): Int = when {
        attempts <= MAX_FREE_ATTEMPTS -> 30
        attempts == MAX_FREE_ATTEMPTS + 1 -> 60
        attempts == MAX_FREE_ATTEMPTS + 2 -> 120
        else -> 300
    }

    private fun preferredAlgorithm(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ALGO_SHA256
        } else {
            ALGO_SHA1
        }
    }

    private fun deriveHash(
        password: String,
        salt: ByteArray,
        algorithm: String,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptWithKeystore(plainBytes: ByteArray): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainBytes)
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptWithKeystore(encoded: String): ByteArray {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLength = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val ciphertext = combined.copyOfRange(1 + ivLength, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val MAX_FREE_ATTEMPTS = 5
        const val BACKGROUND_TIMEOUT_MS = 2L * 60L * 1000L

        private const val PREFS_NAME = "scoreup_app_lock"
        private const val KEY_ENCRYPTED_RECORD = "encrypted_record"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "scoreup_lock_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ALGO_SHA256 = "PBKDF2WithHmacSHA256"
        private const val ALGO_SHA1 = "PBKDF2WithHmacSHA1"
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16
        private const val DELIMITER = "|"
    }
}
