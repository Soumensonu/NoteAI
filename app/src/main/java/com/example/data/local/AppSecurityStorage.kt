package com.example.data.local

import android.content.Context
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SecuritySettingsSnapshot(
  val isAppLockEnabled: Boolean = false,
  val hasPin: Boolean = false,
  val pinLength: Int = 4,
  val isBiometricEnabled: Boolean = false,
  val lastBackupTimestamp: Long = 0L,
)

/**
 * Dedicated local security preferences storing the optional App Lock PIN
 * strictly as a **salted SHA-256 hash** (never plaintext), plus biometric
 * unlock preference and last local ZIP backup timestamp.
 *
 * Excluded from ZIP backup archives so credentials stay device-bound.
 */
class AppSecurityStorage(context: Context) {

  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _settingsFlow = MutableStateFlow(loadSnapshot())
  val settingsFlow: StateFlow<SecuritySettingsSnapshot> = _settingsFlow.asStateFlow()

  fun isAppLockEnabled(): Boolean =
    prefs.getBoolean(KEY_APP_LOCK_ENABLED, false) && hasPin()

  fun hasPin(): Boolean =
    !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
      !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()

  fun getPinLength(): Int = prefs.getInt(KEY_PIN_LENGTH, 4).let { if (it == 6) 6 else 4 }

  fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)

  fun setBiometricEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    refreshFlow()
  }

  fun setPin(rawPin: String): Boolean {
    val clean = rawPin.trim()
    if (!clean.all { it.isDigit() } || (clean.length != 4 && clean.length != 6)) {
      return false
    }
    val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val hashBytes = sha256WithSalt(clean, saltBytes)
    prefs.edit()
      .putString(KEY_PIN_SALT, Base64.encodeToString(saltBytes, Base64.NO_WRAP))
      .putString(KEY_PIN_HASH, Base64.encodeToString(hashBytes, Base64.NO_WRAP))
      .putInt(KEY_PIN_LENGTH, clean.length)
      .putBoolean(KEY_APP_LOCK_ENABLED, true)
      .apply()
    refreshFlow()
    return true
  }

  fun verifyPin(rawPin: String): Boolean {
    val encodedSalt = prefs.getString(KEY_PIN_SALT, null) ?: return false
    val encodedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
    val clean = rawPin.trim()
    if (clean.isEmpty()) return false
    return try {
      val saltBytes = Base64.decode(encodedSalt, Base64.NO_WRAP)
      val expectedBytes = Base64.decode(encodedHash, Base64.NO_WRAP)
      val actualBytes = sha256WithSalt(clean, saltBytes)
      MessageDigest.isEqual(expectedBytes, actualBytes)
    } catch (_: Exception) {
      false
    }
  }

  fun setAppLockEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled && hasPin()).apply()
    refreshFlow()
  }

  fun disableAndClearPin() {
    prefs.edit()
      .remove(KEY_PIN_SALT)
      .remove(KEY_PIN_HASH)
      .putBoolean(KEY_APP_LOCK_ENABLED, false)
      .putBoolean(KEY_BIOMETRIC_ENABLED, false)
      .apply()
    refreshFlow()
  }

  fun getLastBackupTimestamp(): Long = prefs.getLong(KEY_LAST_BACKUP_TS, 0L)

  fun recordBackupTimestamp(timestamp: Long = System.currentTimeMillis()) {
    prefs.edit().putLong(KEY_LAST_BACKUP_TS, timestamp).apply()
    refreshFlow()
  }

  private fun sha256WithSalt(pin: String, salt: ByteArray): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(salt)
    digest.update(pin.toByteArray(StandardCharsets.UTF_8))
    // Lightweight extra stretching rounds for offline PIN hardening
    var result = digest.digest()
    repeat(1_000) {
      digest.reset()
      digest.update(salt)
      digest.update(result)
      result = digest.digest()
    }
    return result
  }

  private fun loadSnapshot(): SecuritySettingsSnapshot =
    SecuritySettingsSnapshot(
      isAppLockEnabled = isAppLockEnabled(),
      hasPin = hasPin(),
      pinLength = getPinLength(),
      isBiometricEnabled = isBiometricEnabled(),
      lastBackupTimestamp = getLastBackupTimestamp(),
    )

  private fun refreshFlow() {
    _settingsFlow.value = loadSnapshot()
  }

  companion object {
    const val PREFS_NAME = "noteai_security_prefs"
    const val BACKGROUND_LOCK_TIMEOUT_MS = 30_000L

    private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_LENGTH = "pin_length"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    private const val KEY_LAST_BACKUP_TS = "last_backup_ts"
  }
}
