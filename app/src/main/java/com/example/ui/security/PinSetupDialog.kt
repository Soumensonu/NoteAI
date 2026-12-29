package com.example.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Dialog for setting or changing the App Lock PIN (4 or 6 digits, confirmed twice).
 */
@Composable
fun PinSetupDialog(
  title: String,
  onDismiss: () -> Unit,
  onPinConfirmed: (String) -> Unit,
) {
  var targetLength by remember { mutableIntStateOf(4) }
  var step by remember { mutableIntStateOf(0) } // 0 = enter, 1 = confirm
  var firstPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (step == 0) {
          Text(
            text = "Choose a $targetLength-digit PIN to protect your notes. Stored securely as a salted SHA-256 hash.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = targetLength == 4,
              onClick = {
                targetLength = 4
                firstPin = firstPin.take(4)
                errorText = null
              },
              label = { Text("4 digits") },
            )
            FilterChip(
              selected = targetLength == 6,
              onClick = {
                targetLength = 6
                errorText = null
              },
              label = { Text("6 digits") },
            )
          }
          OutlinedTextField(
            value = firstPin,
            onValueChange = { raw ->
              val digits = raw.filter { it.isDigit() }.take(targetLength)
              firstPin = digits
              errorText = null
            },
            label = { Text("Enter $targetLength-digit PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("pin_setup_first_input"),
          )
        } else {
          Text(
            text = "Re-enter your $targetLength-digit PIN to confirm.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = confirmPin,
            onValueChange = { raw ->
              confirmPin = raw.filter { it.isDigit() }.take(targetLength)
              errorText = null
            },
            label = { Text("Confirm PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("pin_setup_confirm_input"),
          )
        }

        errorText?.let { msg ->
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (step == 0) {
            if (firstPin.length != targetLength) {
              errorText = "Please enter exactly $targetLength digits."
            } else {
              confirmPin = ""
              step = 1
            }
          } else {
            if (confirmPin != firstPin) {
              errorText = "PINs do not match. Try again."
              confirmPin = ""
            } else {
              onPinConfirmed(firstPin)
            }
          }
        },
        modifier = Modifier.testTag("pin_setup_confirm_button"),
      ) {
        Text(if (step == 0) "Next" else "Save PIN")
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          if (step == 1) {
            step = 0
            confirmPin = ""
            errorText = null
          } else {
            onDismiss()
          }
        }
      ) {
        Text(if (step == 1) "Back" else "Cancel")
      }
    },
  )
}

/**
 * Dialog verifying the current PIN before disabling App Lock.
 */
@Composable
fun VerifyPinDialog(
  title: String,
  pinLength: Int,
  onVerify: (String) -> Boolean,
  onSuccess: () -> Unit,
  onDismiss: () -> Unit,
) {
  var pinInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = pinInput,
          onValueChange = { raw ->
            pinInput = raw.filter { it.isDigit() }.take(pinLength)
            errorText = null
          },
          label = { Text("Enter current $pinLength-digit PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("verify_pin_input"),
        )
        errorText?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (onVerify(pinInput)) onSuccess()
          else {
            errorText = "Incorrect PIN."
            pinInput = ""
          }
        },
        modifier = Modifier.testTag("verify_pin_confirm_button"),
      ) {
        Text("Confirm")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
