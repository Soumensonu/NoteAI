package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GitHubReleaseAssetDto(
  val name: String = "",
  @SerialName("browser_download_url") val browserDownloadUrl: String = "",
  @SerialName("content_type") val contentType: String = "",
  val size: Long = 0L,
)

@Serializable
private data class GitHubReleaseDto(
  @SerialName("tag_name") val tagName: String = "",
  val name: String = "",
  val body: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
  val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

sealed interface UpdateCheckResult {
  data class UpToDate(val currentVersion: String) : UpdateCheckResult
  data class UpdateAvailable(
    val currentVersion: String,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L,
  ) : UpdateCheckResult
  data class Error(val message: String) : UpdateCheckResult
}

/**
 * HTTPS-only GitHub Releases checker and safe APK downloader targeting `Soumensonu/NoteAI`.
 *
 * Security guarantees:
 * - Strictly enforces HTTPS and a GitHub host allowlist on every request and redirect hop.
 * - Saves downloaded APKs inside `cacheDir/apk_updates/` with canonical path confinement,
 *   size limits, and ZIP header sanity checks.
 * - Never executes code silently; always hands off to Android's system Package Installer
 *   after the user explicitly taps Download & Install.
 */
class GitHubUpdateChecker(
  private val repoOwner: String = DEFAULT_REPO_OWNER,
  private val repoName: String = DEFAULT_REPO_NAME,
) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun checkForUpdates(): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      val currentVersion = BuildConfig.VERSION_NAME.ifBlank { "1.0" }
      val endpoint = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
      var connection: HttpURLConnection? = null
      try {
        connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 15_000
          readTimeout = 15_000
          setRequestProperty("Accept", "application/vnd.github+json")
          setRequestProperty("User-Agent", "NoteAI-Android/$currentVersion")
        }

        val code = connection.responseCode
        if (code == HttpURLConnection.HTTP_NOT_FOUND) {
          return@withContext UpdateCheckResult.UpToDate(currentVersion)
        }
        if (code == 403 || code == 429) {
          return@withContext UpdateCheckResult.Error(
            "Update check limit reached on GitHub. Please try again in a few minutes."
          )
        }
        if (code !in 200..299) {
          return@withContext UpdateCheckResult.Error(
            "Could not reach GitHub Releases right now (status $code)."
          )
        }

        val body =
          BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use {
            it.readText()
          }
        val dto = json.decodeFromString<GitHubReleaseDto>(body)
        val latest = dto.tagName.trim().removePrefix("v").removePrefix("V")
        val fallbackReleaseUrl = "https://github.com/$repoOwner/$repoName/releases"
        val safeReleaseUrl =
          dto.htmlUrl.takeIf { isAllowedGitHubHttpsUrl(it) } ?: fallbackReleaseUrl

        val apkAsset =
          dto.assets.firstOrNull { asset ->
            val isApk =
              asset.contentType.equals(APK_MIME_TYPE, ignoreCase = true) ||
                asset.name.endsWith(".apk", ignoreCase = true)
            isApk && isAllowedGitHubHttpsUrl(asset.browserDownloadUrl)
          }

        if (latest.isNotBlank() && compareVersions(latest, currentVersion) > 0) {
          UpdateCheckResult.UpdateAvailable(
            currentVersion = currentVersion,
            latestVersion = latest,
            releaseTitle = dto.name.trim().ifBlank { "NoteAI v$latest" },
            releaseNotes = dto.body.trim().ifBlank { "Bug fixes and improvements." },
            releaseUrl = safeReleaseUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkFileName = apkAsset?.name?.takeIf { it.isNotBlank() },
            apkSizeBytes = apkAsset?.size ?: 0L,
          )
        } else {
          UpdateCheckResult.UpToDate(currentVersion)
        }
      } catch (_: Exception) {
        UpdateCheckResult.Error(
          "No internet connection or unable to check for updates right now."
        )
      } finally {
        connection?.disconnect()
      }
    }

  /**
   * Downloads the verified GitHub Release `.apk` asset into `cacheDir/apk_updates/`.
   * Follows up to 5 HTTPS redirects, re-validating the host allowlist at every hop.
   */
  suspend fun downloadApk(
    context: Context,
    downloadUrl: String,
    suggestedFileName: String?,
    onProgress: (Float) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      if (!isAllowedGitHubHttpsUrl(downloadUrl)) {
        return@withContext Result.failure(IllegalArgumentException("Untrusted update download URL."))
      }

      val updatesDir = File(context.applicationContext.cacheDir, APK_CACHE_DIR).apply { mkdirs() }
      val canonicalBase = updatesDir.canonicalPath + File.separator
      val cleanBaseName =
        (suggestedFileName ?: "noteai-update.apk")
          .replace(Regex("[^A-Za-z0-9._-]"), "_")
          .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
      val partFile = File(updatesDir, "$cleanBaseName.part")
      val finalFile = File(updatesDir, cleanBaseName)

      if (!partFile.canonicalPath.startsWith(canonicalBase) ||
        !finalFile.canonicalPath.startsWith(canonicalBase)
      ) {
        return@withContext Result.failure(IllegalArgumentException("Invalid download destination."))
      }

      // Clean any older cached installers
      updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

      var currentUrl = downloadUrl
      var redirects = 0
      var conn: HttpURLConnection? = null
      try {
        while (true) {
          if (!isAllowedGitHubHttpsUrl(currentUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Redirect blocked for safety."))
          }
          conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "NoteAI-Android/${BuildConfig.VERSION_NAME}")
          }
          val code = conn.responseCode
          if (code in 300..399) {
            val location = conn.getHeaderField("Location").orEmpty()
            conn.disconnect()
            conn = null
            if (location.isBlank() || ++redirects > MAX_REDIRECTS) {
              return@withContext Result.failure(IllegalStateException("Too many redirects while downloading update."))
            }
            currentUrl = location
            continue
          }
          if (code !in 200..299) {
            return@withContext Result.failure(IllegalStateException("Download failed (status $code)."))
          }
          break
        }

        val totalBytes = conn.contentLengthLong
        var downloaded = 0L
        FileOutputStream(partFile).use { out ->
          conn.inputStream.use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              downloaded += read
              if (downloaded > MAX_APK_BYTES) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Update file exceeds size limit."))
              }
              out.write(buf, 0, read)
              if (totalBytes > 0L) {
                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
              }
            }
          }
        }

        // Verify ZIP/APK header magic bytes ('PK\x03\x04')
        val magic = ByteArray(4)
        val headerRead = FileInputStream(partFile).use { it.read(magic) }
        val isZipHeader =
          headerRead == 4 &&
            magic[0] == 0x50.toByte() &&
            magic[1] == 0x4B.toByte() &&
            magic[2] == 0x03.toByte() &&
            magic[3] == 0x04.toByte()
        if (!isZipHeader) {
          partFile.delete()
          return@withContext Result.failure(IllegalStateException("Downloaded file is not a valid APK package."))
        }

        if (finalFile.exists()) finalFile.delete()
        if (!partFile.renameTo(finalFile)) {
          partFile.copyTo(finalFile, overwrite = true)
          partFile.delete()
        }
        onProgress(1f)
        Result.success(finalFile)
      } catch (e: Exception) {
        runCatching { partFile.delete() }
        Result.failure(IllegalStateException(e.message ?: "Could not download update. Please check your connection."))
      } finally {
        conn?.disconnect()
      }
    }

  private fun isAllowedGitHubHttpsUrl(raw: String): Boolean {
    return try {
      val parsed = URL(raw)
      if (!parsed.protocol.equals("https", ignoreCase = true)) return false
      val host = parsed.host.lowercase()
      ALLOWED_GITHUB_HOSTS.any { host == it || host.endsWith(".$it") }
    } catch (_: Exception) {
      false
    }
  }

  private fun compareVersions(a: String, b: String): Int {
    val partsA = a.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val partsB = b.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val maxLen = maxOf(partsA.size, partsB.size)
    for (i in 0 until maxLen) {
      val va = partsA.getOrElse(i) { 0 }
      val vb = partsB.getOrElse(i) { 0 }
      if (va != vb) return va.compareTo(vb)
    }
    return 0
  }

  companion object {
    const val DEFAULT_REPO_OWNER = "Soumensonu"
    const val DEFAULT_REPO_NAME = "NoteAI"
    private const val APK_CACHE_DIR = "apk_updates"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val MAX_REDIRECTS = 5
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L

    private val ALLOWED_GITHUB_HOSTS =
      setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
      )

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
      val contentUri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          apkFile,
        )
      return Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, APK_MIME_TYPE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent =
      Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }

    fun formatBytesMb(bytes: Long): String {
      if (bytes <= 0L) return ""
      val mb = bytes / (1024.0 * 1024.0)
      return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
  }
}
