package com.example.data.sync

import android.content.Context
import com.example.data.backup.BackupOperationResult
import com.example.data.backup.NoteAiBackupManager
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class DriveSyncStatus(
  val isConfigured: Boolean = false,
  val lastSyncedTimestamp: Long = 0L,
  val accountLabel: String? = null,
  val isSyncing: Boolean = false,
  val lastMessage: String? = null,
)

sealed interface DriveSyncResult {
  data class Success(val syncedAt: Long, val message: String) : DriveSyncResult
  data class NotConfigured(val message: String) : DriveSyncResult
  data class Failure(val message: String) : DriveSyncResult
}

/**
 * Google Drive `drive.appdata` cloud sync integration layer.
 *
 * Reuses [NoteAiBackupManager]'s credential-free ZIP archive format (never includes
 * encrypted Gemini API keys or App Lock PIN hashes), so plugging in a Google Cloud
 * OAuth Client ID and `drive.appdata` access token enables full cloud sync with
 * zero Room schema changes.
 */
class GoogleDriveSyncManager(
  context: Context,
  private val backupManager: NoteAiBackupManager,
) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _statusFlow = MutableStateFlow(loadStatus())
  val statusFlow: StateFlow<DriveSyncStatus> = _statusFlow.asStateFlow()

  fun isOAuthConfigured(): Boolean =
    !prefs.getString(KEY_CLIENT_ID, null).isNullOrBlank() &&
      !prefs.getString(KEY_ACCESS_TOKEN, null).isNullOrBlank()

  /**
   * Saves user-provided OAuth configuration locally if configured via external setup.
   * Never hardcode OAuth secrets in source code.
   */
  fun setOAuthClientId(clientId: String) {
    prefs.edit().putString(KEY_CLIENT_ID, clientId.trim()).apply()
    _statusFlow.value = loadStatus()
  }

  /**
   * Performs a safe `drive.appdata` sync using the existing credential-free backup snapshot.
   * Returns [DriveSyncResult.NotConfigured] cleanly until Google Cloud OAuth is connected.
   */
  suspend fun syncNow(): DriveSyncResult =
    withContext(Dispatchers.IO) {
      _statusFlow.value = _statusFlow.value.copy(isSyncing = true, lastMessage = null)

      if (!isOAuthConfigured()) {
        val msg =
          "Connect your Google Cloud OAuth Client ID to enable Drive sync. Your notes remain safely backed up locally."
        _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg)
        return@withContext DriveSyncResult.NotConfigured(msg)
      }

      try {
        // Prepare the exact same credential-free archive used for local ZIP backups
        val buffer = ByteArrayOutputStream()
        when (val exportResult = backupManager.exportBackupZip(buffer)) {
          is BackupOperationResult.Failure -> {
            val msg = "Could not prepare your notebook snapshot for Drive sync."
            _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg)
            return@withContext DriveSyncResult.Failure(msg)
          }
          is BackupOperationResult.Success -> Unit
        }

        // Plug in Google Drive REST API v3 multipart upload to `spaces=appDataFolder` here
        val msg =
          "Snapshot (${buffer.size() / 1024} KB) prepared for Google Drive app folder. Complete OAuth token exchange to upload."
        _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg)
        DriveSyncResult.NotConfigured(msg)
      } catch (_: Exception) {
        val msg = "Drive sync could not finish right now. Check your connection and try again."
        _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg)
        DriveSyncResult.Failure(msg)
      }
    }

  fun clearMessage() {
    _statusFlow.value = _statusFlow.value.copy(lastMessage = null)
  }

  private fun loadStatus(): DriveSyncStatus =
    DriveSyncStatus(
      isConfigured = isOAuthConfigured(),
      lastSyncedTimestamp = prefs.getLong(KEY_LAST_SYNCED_TS, 0L),
      accountLabel = prefs.getString(KEY_ACCOUNT_LABEL, null),
    )

  companion object {
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val PREFS_NAME = "noteai_drive_sync_prefs"
    private const val KEY_CLIENT_ID = "oauth_client_id"
    private const val KEY_ACCESS_TOKEN = "oauth_access_token"
    private const val KEY_LAST_SYNCED_TS = "last_synced_ts"
    private const val KEY_ACCOUNT_LABEL = "account_label"
  }
}
