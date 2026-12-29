package com.example.data.update

import com.example.BuildConfig
import java.io.BufferedReader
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
private data class GitHubReleaseDto(
  @SerialName("tag_name") val tagName: String = "",
  val name: String = "",
  val body: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
)

sealed interface UpdateCheckResult {
  data class UpToDate(val currentVersion: String) : UpdateCheckResult
  data class UpdateAvailable(
    val currentVersion: String,
    val latestVersion: String,
    val releaseNotes: String,
    val releaseUrl: String,
  ) : UpdateCheckResult
  data class NotConfigured(val currentVersion: String, val message: String) : UpdateCheckResult
  data class Error(val message: String) : UpdateCheckResult
}

/**
 * Lightweight HTTPS-only checker against GitHub Releases (`vX.Y.Z` tag vs [BuildConfig.VERSION_NAME]).
 * Never downloads or executes code silently; users review release notes and open the release page directly.
 */
class GitHubUpdateChecker(
  private val repoOwner: String = DEFAULT_REPO_OWNER,
  private val repoName: String = DEFAULT_REPO_NAME,
) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun checkForUpdates(): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      val currentVersion = BuildConfig.VERSION_NAME.ifBlank { "1.0" }
      if (repoOwner.isBlank() || repoName.isBlank()) {
        return@withContext UpdateCheckResult.NotConfigured(
          currentVersion = currentVersion,
          message = "You're running v$currentVersion. Connect your GitHub repository owner and name in README setup to enable release checks.",
        )
      }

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
            "Update check rate limit reached. Please try again in a few minutes."
          )
        }
        if (code !in 200..299) {
          return@withContext UpdateCheckResult.Error(
            "Could not reach GitHub Releases right now. Please try again later."
          )
        }

        val body =
          BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use {
            it.readText()
          }
        val dto = json.decodeFromString<GitHubReleaseDto>(body)
        val latest = dto.tagName.trim().removePrefix("v").removePrefix("V")
        val safeUrl =
          dto.htmlUrl.takeIf { it.startsWith("https://") }
            ?: "https://github.com/$repoOwner/$repoName/releases"

        if (latest.isNotBlank() && compareVersions(latest, currentVersion) > 0) {
          UpdateCheckResult.UpdateAvailable(
            currentVersion = currentVersion,
            latestVersion = latest,
            releaseNotes = dto.body.trim().ifBlank { "Bug fixes and improvements." },
            releaseUrl = safeUrl,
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
    // Configure your GitHub repo owner & name here (or inject via BuildConfig) to enable live OTA checks
    const val DEFAULT_REPO_OWNER = ""
    const val DEFAULT_REPO_NAME = ""
  }
}
