package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateCheckResult
import java.io.File

/**
 * Clean, user-controlled GitHub Releases update dialog with scrollable release notes,
 * APK size display, download progress bar, and safe Package Installer hand-off.
 */
@Composable
fun UpdateAvailableDialog(
  update: UpdateCheckResult.UpdateAvailable,
  isDownloading: Boolean,
  downloadProgress: Float,
  downloadError: String?,
  downloadedApkFile: File?,
  onDownloadClick: () -> Unit,
  onInstallClick: (File) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val hasApk = !update.apkDownloadUrl.isNullOrBlank()
  val sizeLabel = GitHubUpdateChecker.formatBytesMb(update.apkSizeBytes)

  AlertDialog(
    onDismissRequest = { if (!isDownloading) onDismiss() },
    shape = RoundedCornerShape(24.dp),
    icon = {
      IconWithCircleBadge()
    },
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Update Available",
          style = MaterialTheme.typography.titleLarge,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        ) {
          Text(
            text =
              buildString {
                append("v${update.currentVersion} → v${update.latestVersion}")
                if (sizeLabel.isNotBlank()) append(" • $sizeLabel")
              },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (update.releaseTitle.isNotBlank()) {
          Text(
            text = update.releaseTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
          ) {
            Text(
              text = update.releaseNotes,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (isDownloading) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Downloading update…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "${(downloadProgress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            LinearProgressIndicator(
              progress = { downloadProgress.coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            )
          }
        }

        if (!downloadError.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = downloadError,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (downloadedApkFile != null && !isDownloading) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Update downloaded and ready. Tap Install Now to open Android's installer.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      when {
        downloadedApkFile != null && !isDownloading -> {
          Button(
            onClick = { onInstallClick(downloadedApkFile) },
            modifier = Modifier.testTag("update_install_now_button"),
          ) {
            androidx.compose.material3.Icon(
              imageVector = Icons.Outlined.SystemUpdate,
              contentDescription = null,
              modifier = Modifier.padding(end = 6.dp).size(18.dp),
            )
            Text("Install Now")
          }
        }
        hasApk -> {
          Button(
            onClick = onDownloadClick,
            enabled = !isDownloading,
            modifier = Modifier.testTag("update_download_apk_button"),
          ) {
            androidx.compose.material3.Icon(
              imageVector = Icons.Outlined.Download,
              contentDescription = null,
              modifier = Modifier.padding(end = 6.dp).size(18.dp),
            )
            Text(if (isDownloading) "Downloading…" else "Download & Install")
          }
        }
        else -> {
          Button(
            onClick = {
              val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl))
              runCatching { context.startActivity(intent) }
              onDismiss()
            },
            modifier = Modifier.testTag("update_view_release_button"),
          ) {
            androidx.compose.material3.Icon(
              imageVector = Icons.Outlined.OpenInBrowser,
              contentDescription = null,
              modifier = Modifier.padding(end = 6.dp).size(18.dp),
            )
            Text("View Release")
          }
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isDownloading,
        modifier = Modifier.testTag("update_later_button"),
      ) {
        Text(if (downloadedApkFile != null) stringResource(R.string.action_close) else "Later")
      }
    },
  )
}

@Composable
private fun IconWithCircleBadge() {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    modifier = Modifier.size(48.dp),
  ) {
    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
      androidx.compose.material3.Icon(
        imageVector = Icons.Outlined.SystemUpdate,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(26.dp),
      )
    }
  }
}
