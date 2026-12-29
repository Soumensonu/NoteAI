package com.example.ui.security

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

fun canUseDeviceBiometric(context: android.content.Context): Boolean {
  val bm = BiometricManager.from(context)
  val res = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
  return res == BiometricManager.BIOMETRIC_SUCCESS
}

/**
 * Full-screen Material 3 App Lock overlay supporting 4-digit or 6-digit salted SHA-256 PIN
 * verification and optional hardware BiometricPrompt unlock.
 */
@Composable
fun AppLockScreen(
  pinLength: Int,
  biometricEnabled: Boolean,
  onVerifyPin: (String) -> Boolean,
  onUnlocked: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val canBiometric = remember(context, biometricEnabled) {
    biometricEnabled && canUseDeviceBiometric(context)
  }

  var enteredPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  // Block navigating back behind the lock screen
  BackHandler(enabled = true) { /* intentionally swallow while locked */ }

  fun launchBiometric() {
    val activity = context as? FragmentActivity ?: return
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt =
      BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onUnlocked()
          }

          override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            // Fall back smoothly to PIN keypad without crashing
            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
              errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
            ) {
              errorText = errString.toString()
            }
          }
        },
      )
    val info =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock NoteAI")
        .setSubtitle("Verify your identity to access your notes")
        .setNegativeButtonText("Use PIN")
        .build()
    prompt.authenticate(info)
  }

  LaunchedEffect(canBiometric) {
    if (canBiometric) {
      launchBiometric()
    }
  }

  fun onDigit(digit: String) {
    if (enteredPin.length >= pinLength) return
    errorText = null
    val next = enteredPin + digit
    enteredPin = next
    if (next.length == pinLength) {
      if (onVerifyPin(next)) {
        enteredPin = ""
        onUnlocked()
      } else {
        errorText = "Incorrect PIN. Please try again."
        enteredPin = ""
      }
    }
  }

  Surface(
    modifier = modifier.fillMaxSize().testTag("app_lock_overlay"),
    color = MaterialTheme.colorScheme.background,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(30.dp),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text("NoteAI is Locked", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Enter your $pinLength-digit PIN to continue",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // PIN indicator dots
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          repeat(pinLength) { idx ->
            val filled = idx < enteredPin.length
            Box(
              modifier =
                Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(
                    if (filled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                  )
                  .border(
                    width = 1.dp,
                    color =
                      if (filled) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape,
                  ),
            )
          }
        }

        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        } else {
          Spacer(modifier = Modifier.height(16.dp))
        }

        // Keypad Grid
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          rows.forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
              rowDigits.forEach { d ->
                KeypadButton(label = d, onClick = { onDigit(d) })
              }
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(68.dp)
                  .clip(CircleShape)
                  .clickable(enabled = canBiometric) { launchBiometric() },
              contentAlignment = Alignment.Center,
            ) {
              if (canBiometric) {
                Icon(
                  imageVector = Icons.Outlined.Fingerprint,
                  contentDescription = "Unlock with biometrics",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(30.dp),
                )
              }
            }

            KeypadButton(label = "0", onClick = { onDigit("0") })

            Box(
              modifier =
                Modifier
                  .size(68.dp)
                  .clip(CircleShape)
                  .clickable(enabled = enteredPin.isNotEmpty()) {
                    enteredPin = enteredPin.dropLast(1)
                    errorText = null
                  },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                contentDescription = "Delete digit",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (canBiometric) {
          TextButton(onClick = { launchBiometric() }) {
            Text("Use Biometrics")
          }
        }
      }
    }
  }
}

@Composable
private fun KeypadButton(
  label: String,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .size(68.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClick = onClick)
        .testTag("lock_key_$label"),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
