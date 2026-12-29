package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPickerDialog(
  title: String,
  currentReminderAt: Long?,
  onDismiss: () -> Unit,
  onSave: (Long?) -> Unit,
) {
  val context = LocalContext.current
  val defaultMs = currentReminderAt?.takeIf { it > System.currentTimeMillis() }
    ?: (System.currentTimeMillis() + 60L * 60L * 1000L)
  var selectedMs by remember { mutableLongStateOf(defaultMs) }
  val fmt = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Outlined.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
          text = stringResource(R.string.reminder_set_title),
          style = MaterialTheme.typography.headlineSmall,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
        Text(
          text = fmt.format(Date(selectedMs)),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = false,
            onClick = { selectedMs = System.currentTimeMillis() + 30L * 60L * 1000L },
            label = { Text("+30m") },
          )
          FilterChip(
            selected = false,
            onClick = { selectedMs = System.currentTimeMillis() + 60L * 60L * 1000L },
            label = { Text("+1h") },
          )
          FilterChip(
            selected = false,
            onClick = {
              val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
              }
              selectedMs = cal.timeInMillis
            },
            label = { Text(stringResource(R.string.reminder_tomorrow_morning)) },
          )
        }
        OutlinedButton(
          onClick = {
            val cal = Calendar.getInstance().apply { timeInMillis = selectedMs }
            DatePickerDialog(
              context,
              { _, y, m, d ->
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m)
                cal.set(Calendar.DAY_OF_MONTH, d)
                TimePickerDialog(
                  context,
                  { _, hour, minute ->
                    cal.set(Calendar.HOUR_OF_DAY, hour)
                    cal.set(Calendar.MINUTE, minute)
                    cal.set(Calendar.SECOND, 0)
                    selectedMs = cal.timeInMillis
                  },
                  cal.get(Calendar.HOUR_OF_DAY),
                  cal.get(Calendar.MINUTE),
                  false,
                ).show()
              },
              cal.get(Calendar.YEAR),
              cal.get(Calendar.MONTH),
              cal.get(Calendar.DAY_OF_MONTH),
            ).show()
          },
          modifier = Modifier.fillMaxWidth().testTag("reminder_pick_custom_btn"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null)
          Text(
            text = "  " + stringResource(R.string.reminder_pick_date_time),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        if (currentReminderAt != null) {
          TextButton(
            onClick = {
              onSave(null)
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.reminder_clear),
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(selectedMs)
          onDismiss()
        },
        modifier = Modifier.testTag("reminder_save_btn"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}
