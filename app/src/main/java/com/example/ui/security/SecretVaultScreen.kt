package com.example.ui.security

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.SecuritySettingsSnapshot
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.NoteItem
import com.example.data.model.StickyNoteItem
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.theme.LocalNoteAiVisuals

private enum class VaultFilter {
  ALL,
  SECTIONS,
  NOTES,
  STICKIES,
}

@Composable
fun SecretVaultScreen(
  securitySettings: SecuritySettingsSnapshot,
  allCategories: List<CategoryItem>,
  vaultCategories: List<CategoryItem>,
  vaultNotes: List<NoteItem>,
  vaultStickyNotes: List<StickyNoteItem>,
  onVerifyPin: (String) -> Boolean,
  onSetPin: (String) -> Boolean,
  onOpenNote: (String) -> Unit,
  onUnhideCategory: (CategoryItem) -> Unit,
  onUnhideNote: (NoteItem) -> Unit,
  onUnhideSticky: (StickyNoteItem) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val visuals = LocalNoteAiVisuals.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var isUnlocked by remember { mutableStateOf(false) }
  var showPinSetup by remember { mutableStateOf(false) }
  var selectedFilter by remember { mutableStateOf(VaultFilter.ALL) }

  // Auto-lock the Secret Vault immediately whenever the app moves to the background
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) {
        isUnlocked = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  BackHandler { onBack() }

  val totalCount = vaultCategories.size + vaultNotes.size + vaultStickyNotes.size

  NoteAiAmbientBackground(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {},
  ) {
    Box(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
        // Header bar
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("vault_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = stringResource(R.string.settings_vault_title),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (isUnlocked && securitySettings.hasPin) {
            IconButton(
              onClick = { isUnlocked = false },
              modifier = Modifier.testTag("vault_lock_now_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = stringResource(R.string.vault_lock_now),
                tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        when {
          !securitySettings.hasPin -> {
            // Prompt to create a 4-6 digit PIN before opening Secret Vault
            Box(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              GlassSurfaceCard(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                          Brush.linearGradient(
                            listOf(Color(0xFF06B6D4).copy(alpha = 0.25f), Color(0xFF7C3AED).copy(alpha = 0.25f))
                          )
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Lock,
                      contentDescription = null,
                      tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(30.dp),
                    )
                  }
                  Text(
                    text = stringResource(R.string.vault_setup_pin_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    text = stringResource(R.string.vault_setup_pin_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                  Button(
                    onClick = { showPinSetup = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (visuals.isDark) Color(0xFF0284C7) else MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("vault_create_pin_button"),
                  ) {
                    Text(stringResource(R.string.vault_create_pin_cta), color = Color.White)
                  }
                }
              }
            }
          }

          !isUnlocked -> {
            VaultPinGate(
              pinLength = securitySettings.pinLength,
              biometricEnabled = securitySettings.isBiometricEnabled,
              hiddenCount = totalCount,
              onVerifyPin = onVerifyPin,
              onUnlocked = { isUnlocked = true },
            )
          }

          else -> {
            // Unlocked Vault Contents
            val showSections = selectedFilter == VaultFilter.ALL || selectedFilter == VaultFilter.SECTIONS
            val showNotes = selectedFilter == VaultFilter.ALL || selectedFilter == VaultFilter.NOTES
            val showStickies = selectedFilter == VaultFilter.ALL || selectedFilter == VaultFilter.STICKIES

            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(horizontal = 16.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = selectedFilter == VaultFilter.ALL,
                onClick = { selectedFilter = VaultFilter.ALL },
                label = { Text("${stringResource(R.string.filter_all)} ($totalCount)") },
              )
              FilterChip(
                selected = selectedFilter == VaultFilter.SECTIONS,
                onClick = { selectedFilter = VaultFilter.SECTIONS },
                label = { Text("${stringResource(R.string.filter_categories)} (${vaultCategories.size})") },
              )
              FilterChip(
                selected = selectedFilter == VaultFilter.NOTES,
                onClick = { selectedFilter = VaultFilter.NOTES },
                label = { Text("${stringResource(R.string.filter_notes)} (${vaultNotes.size})") },
              )
              FilterChip(
                selected = selectedFilter == VaultFilter.STICKIES,
                onClick = { selectedFilter = VaultFilter.STICKIES },
                label = { Text("${stringResource(R.string.sticky_board_title)} (${vaultStickyNotes.size})") },
              )
            }

            if (totalCount == 0) {
              Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                GlassSurfaceCard(
                  shape = RoundedCornerShape(24.dp),
                  elevated = true,
                  modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Shield,
                      contentDescription = null,
                      tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(38.dp),
                    )
                    Text(
                      text = stringResource(R.string.vault_empty_title),
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                      textAlign = TextAlign.Center,
                    )
                    Text(
                      text = stringResource(R.string.vault_empty_body),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            } else {
              val lockedCatIds = remember(allCategories) {
                val ids = mutableSetOf<Long>()
                allCategories.filter { it.isLocked }.forEach { locked ->
                  ids.addAll(CategoryHierarchyHelper.collectSelfAndDescendantIds(locked.id, allCategories))
                }
                ids
              }

              LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("vault_items_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                item(key = "vault_auto_lock_note") {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (visuals.isDark) Color(0xFF0F1F38) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.30f)),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = stringResource(R.string.vault_auto_lock_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }

                if (showSections && vaultCategories.isNotEmpty()) {
                  item(key = "header_sections") {
                    VaultSectionHeader(stringResource(R.string.filter_categories), vaultCategories.size)
                  }
                  items(vaultCategories, key = { "vcat_${it.id}" }) { cat ->
                    val path = CategoryHierarchyHelper.breadcrumbPath(cat.id, allCategories)
                      .joinToString(" › ") { it.name }
                    val noteCount = vaultNotes.count { it.categoryId == cat.id }
                    VaultItemCard(
                      title = cat.name,
                      subtitle = if (path != cat.name) "$path • $noteCount notes" else "$noteCount notes",
                      icon = Icons.Outlined.Folder,
                      accentColor = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }.getOrDefault(Color(0xFF22D3EE)),
                      canUnhideDirectly = cat.isLocked,
                      secondaryBadge = if (!cat.isLocked) stringResource(R.string.vault_inside_locked_section) else null,
                      onClick = {},
                      onUnhide = { onUnhideCategory(cat) },
                      testTag = "vault_section_${cat.id}",
                    )
                  }
                }

                if (showNotes && vaultNotes.isNotEmpty()) {
                  item(key = "header_notes") {
                    VaultSectionHeader(stringResource(R.string.filter_notes), vaultNotes.size)
                  }
                  items(vaultNotes, key = { "vnote_${it.id}" }) { note ->
                    val insideLockedSection = note.categoryId != null && note.categoryId in lockedCatIds
                    val sectionName = note.categoryId?.let { cid ->
                      allCategories.firstOrNull { it.id == cid }?.name
                    }
                    val subtitle = buildString {
                      append(if (note.isRichPage) "Page" else note.template.shortLabel)
                      if (!sectionName.isNullOrBlank()) append(" • $sectionName")
                    }
                    VaultItemCard(
                      title = note.title,
                      subtitle = subtitle,
                      icon = Icons.Outlined.Description,
                      accentColor = runCatching { Color(android.graphics.Color.parseColor(note.coverColor)) }.getOrDefault(Color(0xFF8B5CF6)),
                      canUnhideDirectly = note.isLocked,
                      secondaryBadge = if (!note.isLocked && insideLockedSection) stringResource(R.string.vault_inside_locked_section) else null,
                      onClick = { onOpenNote(note.id) },
                      onUnhide = {
                        if (note.isLocked) {
                          onUnhideNote(note)
                        } else if (insideLockedSection) {
                          // Unhide the nearest locked ancestor section so this note becomes visible again
                          val path = note.categoryId?.let { CategoryHierarchyHelper.breadcrumbPath(it, allCategories) }.orEmpty()
                          path.firstOrNull { it.isLocked }?.let(onUnhideCategory)
                        }
                      },
                      testTag = "vault_note_${note.id}",
                    )
                  }
                }

                if (showStickies && vaultStickyNotes.isNotEmpty()) {
                  item(key = "header_stickies") {
                    VaultSectionHeader(stringResource(R.string.sticky_board_title), vaultStickyNotes.size)
                  }
                  items(vaultStickyNotes, key = { "vsticky_${it.id}" }) { sticky ->
                    VaultItemCard(
                      title = sticky.title.ifBlank { stringResource(R.string.sticky_untitled) },
                      subtitle = sticky.content.trim().ifBlank { stringResource(R.string.sticky_blank_placeholder) },
                      icon = Icons.Outlined.StickyNote2,
                      accentColor = Color(sticky.color.accentHex),
                      canUnhideDirectly = true,
                      secondaryBadge = null,
                      onClick = {},
                      onUnhide = { onUnhideSticky(sticky) },
                      testTag = "vault_sticky_${sticky.id}",
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showPinSetup) {
    PinSetupDialog(
      title = stringResource(R.string.vault_setup_pin_title),
      onDismiss = { showPinSetup = false },
      onPinConfirmed = { pin ->
        val ok = onSetPin(pin)
        showPinSetup = false
        if (ok) isUnlocked = true
      },
    )
  }
}

@Composable
private fun VaultPinGate(
  pinLength: Int,
  biometricEnabled: Boolean,
  hiddenCount: Int,
  onVerifyPin: (String) -> Boolean,
  onUnlocked: () -> Unit,
) {
  val context = LocalContext.current
  val visuals = LocalNoteAiVisuals.current
  val canBiometric = remember(context, biometricEnabled) {
    biometricEnabled && canUseDeviceBiometric(context)
  }

  var enteredPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun launchBiometric() {
    val activity = context as? FragmentActivity ?: return
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
      activity,
      executor,
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          onUnlocked()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
          ) {
            errorText = errString.toString()
          }
        }
      },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
      .setTitle("Unlock Secret Vault")
      .setSubtitle("Verify your identity to view hidden items")
      .setNegativeButtonText("Use PIN")
      .build()
    prompt.authenticate(info)
  }

  LaunchedEffect(canBiometric) {
    if (canBiometric) launchBiometric()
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
            .background(
              Brush.linearGradient(
                listOf(Color(0xFF06B6D4).copy(alpha = 0.25f), Color(0xFF7C3AED).copy(alpha = 0.25f))
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = null,
          tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(30.dp),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.vault_locked_title),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = stringResource(R.string.vault_locked_subtitle, pinLength, hiddenCount),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(pinLength) { idx ->
          val filled = idx < enteredPin.length
          Box(
            modifier =
              Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                .border(
                  width = 1.dp,
                  color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                ),
          )
        }
      }

      if (!errorText.isNullOrBlank()) {
        Text(errorText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
      } else {
        Spacer(modifier = Modifier.height(16.dp))
      }

      val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { rowDigits ->
          Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            rowDigits.forEach { d ->
              VaultKeypadKey(label = d, onClick = { onDigit(d) })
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
          VaultKeypadKey(label = "0", onClick = { onDigit("0") })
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

@Composable
private fun VaultKeypadKey(label: String, onClick: () -> Unit) {
  Box(
    modifier =
      Modifier
        .size(68.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClick = onClick)
        .testTag("vault_key_$label"),
    contentAlignment = Alignment.Center,
  ) {
    Text(text = label, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
  }
}

@Composable
private fun VaultSectionHeader(title: String, count: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = "$count",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun VaultItemCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accentColor: Color,
  canUnhideDirectly: Boolean,
  secondaryBadge: String?,
  onClick: () -> Unit,
  onUnhide: () -> Unit,
  testTag: String,
) {
  var showMenu by remember { mutableStateOf(false) }

  GlassSurfaceCard(
    modifier = Modifier.fillMaxWidth().testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!secondaryBadge.isNullOrBlank()) {
          Text(
            text = secondaryBadge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Box {
        IconButton(onClick = { showMenu = true }) {
          Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = stringResource(R.string.action_more_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
          DropdownMenuItem(
            text = {
              Text(
                if (canUnhideDirectly) stringResource(R.string.vault_unhide_restore)
                else stringResource(R.string.vault_unhide_parent_section)
              )
            },
            leadingIcon = { Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
              showMenu = false
              onUnhide()
            },
          )
        }
      }
    }
  }
}
