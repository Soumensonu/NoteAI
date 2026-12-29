package com.example.data.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.example.data.backup.BackupOperationResult
import com.example.data.backup.BackupPreview
import com.example.data.backup.NoteAiBackupManager
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class DriveSyncStatus(
  val isConnected: Boolean = false,
  val connectedEmail: String? = null,
  val lastSyncedTimestamp: Long = 0L,
  val isSyncing: Boolean = false,
  val isRestoring: Boolean = false,
  val lastMessage: String? = null,
  val isError: Boolean = false,
  val oauthClientId: String = GoogleDriveSyncManager.ANDROID_OAUTH_CLIENT_ID,
)

sealed interface DriveSyncResult {
  data class Success(val syncedAt: Long, val message: String) : DriveSyncResult
  data class NeedsConsent(val recoveryIntent: Intent) : DriveSyncResult
  data class NotConnected(val message: String) : DriveSyncResult
  data class Failure(val message: String) : DriveSyncResult
}

sealed interface DriveRestorePrepareResult {
  data class Ready(val preview: BackupPreview, val modifiedTimeIso: String?) : DriveRestorePrepareResult
  data class NeedsConsent(val recoveryIntent: Intent) : DriveRestorePrepareResult
  data class Failure(val message: String) : DriveRestorePrepareResult
}

@Serializable
private data class DriveFileListResponse(
  val files: List<DriveFileItem> = emptyList(),
)

@Serializable
private data class DriveFileItem(
  val id: String = "",
  val name: String = "",
  val modifiedTime: String? = null,
  val size: String? = null,
)

/**
 * Real Google Sign-In + Google Drive REST v3 (`appDataFolder`) backup/sync manager.
 *
 * Security guarantees:
 * - Uses the Android OAuth Client ID bound to package `com.aistudio.noteai.kqvrmx` + SHA-1.
 *   (Never calls `requestIdToken` with an Android client ID to avoid `DEVELOPER_ERROR`.)
 * - Access tokens are obtained strictly in-memory via [GoogleAuthUtil.getToken] and never
 *   written to disk or logged.
 * - Reuses [NoteAiBackupManager]'s credential-free ZIP archive so Gemini API keys and
 *   App Lock PIN hashes are never uploaded to Drive.
 * - Enforces HTTPS-only endpoints, validated file IDs, and bounded temp-file downloads.
 */
class GoogleDriveSyncManager(
  context: Context,
  private val backupManager: NoteAiBackupManager,
) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true }

  private val signInClient: GoogleSignInClient by lazy {
    val gso =
      GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestScopes(Scope(DRIVE_APPDATA_SCOPE))
        .build()
    GoogleSignIn.getClient(appContext, gso)
  }

  private val syncWorkDir: File
    get() = File(appContext.cacheDir, SYNC_CACHE_DIR).apply { mkdirs() }

  private val restoreTempFile: File
    get() = File(syncWorkDir, RESTORE_TEMP_FILE)

  private val _statusFlow = MutableStateFlow(loadStatus())
  val statusFlow: StateFlow<DriveSyncStatus> = _statusFlow.asStateFlow()

  fun getSignInIntent(): Intent = signInClient.signInIntent

  fun getCurrentAccount(): GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(appContext)

  fun hasDriveScope(account: GoogleSignInAccount?): Boolean =
    account != null && GoogleSignIn.hasPermissions(account, Scope(DRIVE_APPDATA_SCOPE))

  /**
   * Handles the ActivityResult returned by [getSignInIntent].
   */
  fun handleSignInResult(data: Intent?): Result<String> {
    return try {
      val task = GoogleSignIn.getSignedInAccountFromIntent(data)
      val account = task.getResult(ApiException::class.java)
      val email = account.email?.takeIf { it.isNotBlank() } ?: "Google Account"
      prefs.edit().putString(KEY_CONNECTED_EMAIL, email).apply()
      _statusFlow.value =
        loadStatus().copy(
          isConnected = true,
          connectedEmail = email,
          lastMessage = "Connected to $email.",
          isError = false,
        )
      Result.success(email)
    } catch (e: ApiException) {
      val message =
        when (e.statusCode) {
          CommonStatusCodes.CANCELED, 12501 -> "Google sign-in was canceled."
          CommonStatusCodes.DEVELOPER_ERROR, 10 ->
            "Google sign-in configuration mismatch. Confirm your APK's SHA-1 fingerprint is registered for this Android OAuth Client ID in Google Cloud Console."
          CommonStatusCodes.NETWORK_ERROR -> "Network error while signing in to Google Drive."
          else -> "Could not sign in to Google Drive (code ${e.statusCode})."
        }
      _statusFlow.value = loadStatus().copy(lastMessage = message, isError = e.statusCode != 12501)
      Result.failure(IllegalStateException(message))
    } catch (_: Exception) {
      val message = "Could not complete Google sign-in. Please try again."
      _statusFlow.value = loadStatus().copy(lastMessage = message, isError = true)
      Result.failure(IllegalStateException(message))
    }
  }

  /**
   * Disconnects the current Gmail account and clears cached OAuth credentials so the user
   * can switch cleanly to another Gmail account at any time.
   */
  suspend fun disconnect() {
    withContext(Dispatchers.IO) {
      val existing = getCurrentAccount()
      existing?.account?.let { androidAccount ->
        runCatching {
          val staleToken = GoogleAuthUtil.getToken(appContext, androidAccount, OAUTH_SCOPE_STRING)
          GoogleAuthUtil.clearToken(appContext, staleToken)
        }
      }
      runCatching {
        suspendCancellableCoroutine<Unit> { cont ->
          signInClient.signOut().addOnCompleteListener {
            if (cont.isActive) cont.resume(Unit)
          }
        }
      }
      runCatching { restoreTempFile.delete() }
      prefs.edit()
        .remove(KEY_CONNECTED_EMAIL)
        .remove(KEY_LAST_SYNCED_TS)
        .remove(KEY_DRIVE_FILE_ID)
        .apply()
      _statusFlow.value =
        DriveSyncStatus(
          isConnected = false,
          connectedEmail = null,
          lastSyncedTimestamp = 0L,
          isSyncing = false,
          isRestoring = false,
          lastMessage = "Disconnected from Google Drive. You can connect another Gmail account anytime.",
          isError = false,
        )
    }
  }

  /**
   * Uploads the complete Room database + ink/PDF/audio ZIP archive to Google Drive `appDataFolder`.
   * Reuses an existing `noteai_backup.zip` file ID in-place when available.
   */
  suspend fun syncNow(): DriveSyncResult =
    withContext(Dispatchers.IO) {
      val account = getCurrentAccount()
      if (account?.account == null) {
        val msg = "Connect your Google Drive account first to sync your notebook."
        _statusFlow.value = loadStatus().copy(lastMessage = msg, isError = false)
        return@withContext DriveSyncResult.NotConnected(msg)
      }

      _statusFlow.value = loadStatus().copy(isSyncing = true, lastMessage = "Preparing backup snapshot…", isError = false)

      val tempZip = File(syncWorkDir, UPLOAD_TEMP_FILE)
      try {
        // 1. Acquire fresh OAuth2 access token in-memory
        val tokenOutcome = fetchAccessToken(account.account!!)
        val initialToken =
          when (tokenOutcome) {
            is TokenOutcome.Success -> tokenOutcome.token
            is TokenOutcome.NeedsConsent -> {
              _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = "Please grant Drive access to finish syncing.", isError = false)
              return@withContext DriveSyncResult.NeedsConsent(tokenOutcome.intent)
            }
            is TokenOutcome.Error -> {
              _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = tokenOutcome.message, isError = true)
              return@withContext DriveSyncResult.Failure(tokenOutcome.message)
            }
          }

        // 2. Build credential-free ZIP snapshot via NoteAiBackupManager
        val exportResult =
          FileOutputStream(tempZip).use { out ->
            backupManager.exportBackupZip(out)
          }
        if (exportResult is BackupOperationResult.Failure) {
          val msg = "Could not create your backup snapshot for Drive sync."
          _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg, isError = true)
          return@withContext DriveSyncResult.Failure(msg)
        }

        _statusFlow.value = loadStatus().copy(isSyncing = true, lastMessage = "Uploading to Google Drive…", isError = false)

        // 3. Upload (with single token refresh retry on HTTP 401)
        var accessToken = initialToken
        var uploadResult = performDriveUpload(accessToken, tempZip)
        if (uploadResult is UploadOutcome.Unauthorized) {
          runCatching { GoogleAuthUtil.clearToken(appContext, accessToken) }
          val retryToken = fetchAccessToken(account.account!!)
          if (retryToken is TokenOutcome.Success) {
            accessToken = retryToken.token
            uploadResult = performDriveUpload(accessToken, tempZip)
          } else if (retryToken is TokenOutcome.NeedsConsent) {
            _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = "Please re-approve Drive access to continue.", isError = false)
            return@withContext DriveSyncResult.NeedsConsent(retryToken.intent)
          }
        }

        when (uploadResult) {
          is UploadOutcome.Success -> {
            val now = System.currentTimeMillis()
            prefs.edit()
              .putLong(KEY_LAST_SYNCED_TS, now)
              .putString(KEY_DRIVE_FILE_ID, uploadResult.fileId)
              .putString(KEY_CONNECTED_EMAIL, account.email ?: prefs.getString(KEY_CONNECTED_EMAIL, null))
              .apply()
            val sizeKb = (tempZip.length() / 1024L).coerceAtLeast(1L)
            val msg = "Synced safely to Google Drive ($sizeKb KB)."
            _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg, isError = false)
            DriveSyncResult.Success(now, msg)
          }
          is UploadOutcome.Unauthorized -> {
            val msg = "Google Drive session expired. Please disconnect and sign in again."
            _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg, isError = true)
            DriveSyncResult.Failure(msg)
          }
          is UploadOutcome.Failure -> {
            _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = uploadResult.message, isError = true)
            DriveSyncResult.Failure(uploadResult.message)
          }
        }
      } catch (_: Exception) {
        val msg = "Sync could not finish. Check your internet connection and try again."
        _statusFlow.value = loadStatus().copy(isSyncing = false, lastMessage = msg, isError = true)
        DriveSyncResult.Failure(msg)
      } finally {
        runCatching { tempZip.delete() }
      }
    }

  /**
   * Downloads the latest `noteai_backup.zip` from Drive `appDataFolder` to a temporary file
   * and inspects its manifest so the user can review and confirm before restoring.
   */
  suspend fun prepareRestoreFromDrive(): DriveRestorePrepareResult =
    withContext(Dispatchers.IO) {
      val account = getCurrentAccount()
      if (account?.account == null) {
        val msg = "Connect your Google Drive account first to restore a backup."
        _statusFlow.value = loadStatus().copy(lastMessage = msg, isError = false)
        return@withContext DriveRestorePrepareResult.Failure(msg)
      }

      _statusFlow.value = loadStatus().copy(isRestoring = true, lastMessage = "Checking Google Drive for backups…", isError = false)

      try {
        val tokenOutcome = fetchAccessToken(account.account!!)
        val initialToken =
          when (tokenOutcome) {
            is TokenOutcome.Success -> tokenOutcome.token
            is TokenOutcome.NeedsConsent -> {
              _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = "Please grant Drive access to restore.", isError = false)
              return@withContext DriveRestorePrepareResult.NeedsConsent(tokenOutcome.intent)
            }
            is TokenOutcome.Error -> {
              _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = tokenOutcome.message, isError = true)
              return@withContext DriveRestorePrepareResult.Failure(tokenOutcome.message)
            }
          }

        val remoteFile =
          when (val lookup = findLatestBackupFile(initialToken)) {
            is LookupOutcome.Found -> lookup.file
            LookupOutcome.NotFound -> {
              val msg = "No NoteAI backup was found in this Google Drive account yet."
              _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = false)
              return@withContext DriveRestorePrepareResult.Failure(msg)
            }
            LookupOutcome.Unauthorized -> {
              runCatching { GoogleAuthUtil.clearToken(appContext, initialToken) }
              val msg = "Drive session expired. Please reconnect and try again."
              _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
              return@withContext DriveRestorePrepareResult.Failure(msg)
            }
            is LookupOutcome.Failure -> {
              _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = lookup.message, isError = true)
              return@withContext DriveRestorePrepareResult.Failure(lookup.message)
            }
          }

        if (!isSafeDriveFileId(remoteFile.id)) {
          val msg = "Received an invalid backup file reference from Google Drive."
          _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
          return@withContext DriveRestorePrepareResult.Failure(msg)
        }

        _statusFlow.value = loadStatus().copy(isRestoring = true, lastMessage = "Downloading backup from Drive…", isError = false)

        val downloaded = downloadDriveFile(initialToken, remoteFile.id, restoreTempFile)
        if (!downloaded) {
          runCatching { restoreTempFile.delete() }
          val msg = "Could not download the backup from Google Drive."
          _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
          return@withContext DriveRestorePrepareResult.Failure(msg)
        }

        val inspectResult = FileInputStream(restoreTempFile).use { backupManager.inspectBackupZip(it) }
        inspectResult.fold(
          onSuccess = { preview ->
            _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = null, isError = false)
            DriveRestorePrepareResult.Ready(preview = preview, modifiedTimeIso = remoteFile.modifiedTime)
          },
          onFailure = { err ->
            runCatching { restoreTempFile.delete() }
            val msg = err.message ?: "Downloaded Drive backup is invalid."
            _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
            DriveRestorePrepareResult.Failure(msg)
          },
        )
      } catch (_: Exception) {
        runCatching { restoreTempFile.delete() }
        val msg = "Could not restore from Google Drive. Check your connection and try again."
        _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
        DriveRestorePrepareResult.Failure(msg)
      }
    }

  suspend fun confirmRestoreFromDrive(): BackupOperationResult =
    withContext(Dispatchers.IO) {
      val tempFile = restoreTempFile
      if (!tempFile.exists() || tempFile.length() == 0L) {
        val msg = "Downloaded Drive backup expired. Please tap Restore from Drive again."
        _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = msg, isError = true)
        return@withContext BackupOperationResult.Failure(msg)
      }

      _statusFlow.value = loadStatus().copy(isRestoring = true, lastMessage = "Restoring notebooks…", isError = false)
      return@withContext try {
        val result = FileInputStream(tempFile).use { backupManager.restoreBackupZip(it) }
        when (result) {
          is BackupOperationResult.Success -> {
            _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = result.message, isError = false)
          }
          is BackupOperationResult.Failure -> {
            _statusFlow.value = loadStatus().copy(isRestoring = false, lastMessage = result.message, isError = true)
          }
        }
        result
      } finally {
        runCatching { tempFile.delete() }
      }
    }

  fun cancelRestorePreview() {
    runCatching { restoreTempFile.delete() }
    _statusFlow.value = loadStatus().copy(isRestoring = false)
  }

  fun clearMessage() {
    _statusFlow.value = loadStatus().copy(lastMessage = null, isError = false)
  }

  private fun fetchAccessToken(account: Account): TokenOutcome {
    return try {
      val token = GoogleAuthUtil.getToken(appContext, account, OAUTH_SCOPE_STRING)
      if (token.isNullOrBlank()) TokenOutcome.Error("Could not obtain a Drive access token.")
      else TokenOutcome.Success(token)
    } catch (e: UserRecoverableAuthException) {
      val intent = e.intent
      if (intent != null) TokenOutcome.NeedsConsent(intent)
      else TokenOutcome.Error("Google Drive permission is required. Please reconnect your account.")
    } catch (_: GoogleAuthException) {
      TokenOutcome.Error("Could not authorize Google Drive access. Please disconnect and reconnect.")
    } catch (_: Exception) {
      TokenOutcome.Error("Unable to reach Google sign-in right now. Check your connection.")
    }
  }

  private fun performDriveUpload(accessToken: String, zipFile: File): UploadOutcome {
    val existingId =
      when (val lookup = findLatestBackupFile(accessToken)) {
        is LookupOutcome.Found -> lookup.file.id.takeIf(::isSafeDriveFileId)
        LookupOutcome.NotFound -> null
        LookupOutcome.Unauthorized -> return UploadOutcome.Unauthorized
        is LookupOutcome.Failure -> return UploadOutcome.Failure(lookup.message)
      }

    return if (existingId != null) {
      updateExistingDriveFile(accessToken, existingId, zipFile)
    } else {
      createNewDriveFileMultipart(accessToken, zipFile)
    }
  }

  private fun findLatestBackupFile(accessToken: String): LookupOutcome {
    val query = URLEncoder.encode("name='$BACKUP_FILE_NAME' and trashed=false", "UTF-8")
    val endpoint =
      "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$query" +
        "&fields=files(id,name,modifiedTime,size)&orderBy=modifiedTime%20desc&pageSize=1"

    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Accept", "application/json")
      }
      val code = conn.responseCode
      if (code == HttpURLConnection.HTTP_UNAUTHORIZED) return LookupOutcome.Unauthorized
      if (code !in 200..299) {
        return LookupOutcome.Failure("Google Drive returned status $code while checking backups.")
      }
      val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
      val parsed = json.decodeFromString<DriveFileListResponse>(body)
      val latest = parsed.files.firstOrNull()
      if (latest == null) LookupOutcome.NotFound else LookupOutcome.Found(latest)
    } catch (_: Exception) {
      LookupOutcome.Failure("Could not reach Google Drive. Check your internet connection.")
    } finally {
      conn?.disconnect()
    }
  }

  private fun updateExistingDriveFile(accessToken: String, fileId: String, zipFile: File): UploadOutcome {
    val endpoint = "https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media&fields=id"
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "PATCH"
        doOutput = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = UPLOAD_TIMEOUT_MS
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", "application/zip")
        setFixedLengthStreamingMode(zipFile.length())
      }
      FileInputStream(zipFile).use { input ->
        conn.outputStream.use { output -> input.copyTo(output) }
      }
      val code = conn.responseCode
      if (code == HttpURLConnection.HTTP_UNAUTHORIZED) return UploadOutcome.Unauthorized
      if (code !in 200..299) {
        return UploadOutcome.Failure("Upload failed with status $code. Please try again.")
      }
      val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
      val item = runCatching { json.decodeFromString<DriveFileItem>(body) }.getOrNull()
      UploadOutcome.Success(item?.id?.ifBlank { fileId } ?: fileId)
    } catch (_: Exception) {
      UploadOutcome.Failure("Upload was interrupted. Check your connection and retry.")
    } finally {
      conn?.disconnect()
    }
  }

  private fun createNewDriveFileMultipart(accessToken: String, zipFile: File): UploadOutcome {
    val boundary = "NoteAIBoundary${UUID.randomUUID().toString().replace("-", "")}"
    val endpoint = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id"
    val metadataJson = """{"name":"$BACKUP_FILE_NAME","parents":["appDataFolder"]}"""
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = UPLOAD_TIMEOUT_MS
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
      }
      conn.outputStream.use { rawOut ->
        val writer = OutputStreamWriter(rawOut, StandardCharsets.UTF_8)
        writer.append("--$boundary\r\n")
        writer.append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
        writer.append(metadataJson)
        writer.append("\r\n--$boundary\r\n")
        writer.append("Content-Type: application/zip\r\n\r\n")
        writer.flush()

        FileInputStream(zipFile).use { input -> input.copyTo(rawOut) }
        rawOut.flush()

        writer.append("\r\n--$boundary--\r\n")
        writer.flush()
      }
      val code = conn.responseCode
      if (code == HttpURLConnection.HTTP_UNAUTHORIZED) return UploadOutcome.Unauthorized
      if (code !in 200..299) {
        return UploadOutcome.Failure("Drive upload failed with status $code.")
      }
      val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
      val item = runCatching { json.decodeFromString<DriveFileItem>(body) }.getOrNull()
      UploadOutcome.Success(item?.id.orEmpty())
    } catch (_: Exception) {
      UploadOutcome.Failure("Could not upload backup to Google Drive.")
    } finally {
      conn?.disconnect()
    }
  }

  private fun downloadDriveFile(accessToken: String, fileId: String, destFile: File): Boolean {
    val endpoint = "https://www.googleapis.com/drive/v3/files/$fileId?alt=media"
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = UPLOAD_TIMEOUT_MS
        setRequestProperty("Authorization", "Bearer $accessToken")
      }
      if (conn.responseCode !in 200..299) return false
      var total = 0L
      FileOutputStream(destFile).use { out ->
        conn.inputStream.use { input ->
          val buf = ByteArray(8192)
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_DOWNLOAD_BYTES) {
              destFile.delete()
              return false
            }
            out.write(buf, 0, read)
          }
        }
      }
      total > 0L
    } catch (_: Exception) {
      destFile.delete()
      false
    } finally {
      conn?.disconnect()
    }
  }

  private fun isSafeDriveFileId(id: String): Boolean =
    id.isNotBlank() && id.length <= 200 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

  private fun loadStatus(): DriveSyncStatus {
    val signedIn = getCurrentAccount()
    val email = signedIn?.email?.takeIf { it.isNotBlank() } ?: prefs.getString(KEY_CONNECTED_EMAIL, null)
    val connected = signedIn != null && !email.isNullOrBlank()
    return DriveSyncStatus(
      isConnected = connected,
      connectedEmail = if (connected) email else null,
      lastSyncedTimestamp = prefs.getLong(KEY_LAST_SYNCED_TS, 0L),
      isSyncing = _statusFlowOrNull()?.isSyncing ?: false,
      isRestoring = _statusFlowOrNull()?.isRestoring ?: false,
    )
  }

  private fun _statusFlowOrNull(): DriveSyncStatus? =
    try {
      _statusFlow.value
    } catch (_: Exception) {
      null
    }

  private sealed interface TokenOutcome {
    data class Success(val token: String) : TokenOutcome
    data class NeedsConsent(val intent: Intent) : TokenOutcome
    data class Error(val message: String) : TokenOutcome
  }

  private sealed interface LookupOutcome {
    data class Found(val file: DriveFileItem) : LookupOutcome
    data object NotFound : LookupOutcome
    data object Unauthorized : LookupOutcome
    data class Failure(val message: String) : LookupOutcome
  }

  private sealed interface UploadOutcome {
    data class Success(val fileId: String) : UploadOutcome
    data object Unauthorized : UploadOutcome
    data class Failure(val message: String) : UploadOutcome
  }

  companion object {
    const val ANDROID_OAUTH_CLIENT_ID =
      "757838693583-3ugjc77au051rv77aih1pdjob1kad6an.apps.googleusercontent.com"
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val OAUTH_SCOPE_STRING = "oauth2:$DRIVE_APPDATA_SCOPE"
    private const val BACKUP_FILE_NAME = "noteai_backup.zip"
    private const val SYNC_CACHE_DIR = "drive_sync"
    private const val UPLOAD_TEMP_FILE = "noteai_upload_snapshot.zip"
    private const val RESTORE_TEMP_FILE = "noteai_restore_preview.zip"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val UPLOAD_TIMEOUT_MS = 90_000
    private const val MAX_DOWNLOAD_BYTES = 150L * 1024L * 1024L

    private const val PREFS_NAME = "noteai_drive_sync_prefs"
    private const val KEY_CONNECTED_EMAIL = "connected_email"
    private const val KEY_LAST_SYNCED_TS = "last_synced_ts"
    private const val KEY_DRIVE_FILE_ID = "drive_file_id"
  }
}
