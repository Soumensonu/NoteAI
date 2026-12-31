package com.example.ui.infographic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.media.InfographicPngRenderer
import com.example.data.media.UnifiedExportFormatters
import com.example.data.model.InfographicCardItem
import com.example.data.model.InfographicColorTheme
import com.example.data.model.InfographicData
import com.example.data.model.InfographicEngine
import com.example.data.model.InfographicTemplate
import com.example.data.model.NoteType
import com.example.data.model.PaperTemplate
import com.example.data.model.RichPageJsonHelper
import com.example.data.remote.AiActionType
import com.example.data.remote.AiRequest
import com.example.data.remote.GeminiAiService
import com.example.data.repository.NoteRepository
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
fun InfographicStudioDialog(
  noteId: String,
  noteTitle: String,
  noteText: String,
  isLockedNote: Boolean,
  preferredLanguageName: String = "English",
  geminiAiService: GeminiAiService?,
  noteRepository: NoteRepository?,
  onOpenRichPage: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val appDark = LocalNoteAiVisuals.current.isDark

  var data by remember(noteId) {
    mutableStateOf(
      InfographicEngine.buildFallbackFromNoteText(
        title = noteTitle,
        noteText = noteText,
        template = InfographicTemplate.BENTO_CHEAT_SHEET,
        colorTheme = if (appDark) InfographicColorTheme.DARK_CYAN_VIOLET else InfographicColorTheme.LIGHT_MINIMAL,
      )
    )
  }
  var isGenerating by remember { mutableStateOf(false) }
  var isExporting by remember { mutableStateOf(false) }
  var isSavingPage by remember { mutableStateOf(false) }
  var statusHint by remember { mutableStateOf<String?>(null) }
  var lockedConsentGranted by remember { mutableStateOf(!isLockedNote) }
  var editingCardIndex by remember { mutableStateOf<Int?>(null) }

  fun runAiGenerate(targetTemplate: InfographicTemplate = data.template) {
    if (isLockedNote && !lockedConsentGranted) {
      statusHint = "Privacy guard active: allow AI processing for this locked note first."
      return
    }
    if (geminiAiService == null || !geminiAiService.isConnected) {
      statusHint = "Add your Gemini API key in Settings → Gemini AI for AI copywriting. Showing structured preview."
      return
    }
    if (noteText.isBlank()) {
      statusHint = "Add a few lines of text to your note first for richer AI cards."
      return
    }
    isGenerating = true
    statusHint = null
    scope.launch {
      val prompt = InfographicEngine.buildGeminiPrompt(
        title = noteTitle,
        noteText = noteText,
        template = targetTemplate,
        preferredLanguageName = preferredLanguageName,
      )
      val res = geminiAiService.runAction(
        AiRequest(
          noteId = noteId,
          noteTitle = noteTitle,
          action = AiActionType.ASK_AI,
          prompt = prompt,
          strokeCount = 0,
          templateName = "Infographic Studio",
          existingOcrText = noteText.take(5000),
          preferredLanguageName = preferredLanguageName,
        )
      )
      isGenerating = false
      if (res.isError) {
        statusHint = res.body
      } else {
        data = InfographicEngine.parseGeminiResponse(
          fallbackTitle = noteTitle,
          fallbackText = noteText,
          raw = res.body,
          template = targetTemplate,
          colorTheme = data.colorTheme,
        ).copy(
          showWatermark = data.showWatermark,
          watermarkText = data.watermarkText,
        )
      }
    }
  }

  // Auto-generate once for unlocked notes when Gemini is configured
  LaunchedEffect(noteId) {
    if (!isLockedNote && geminiAiService?.isConnected == true && noteText.isNotBlank()) {
      runAiGenerate(data.template)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 18.dp)
        .testTag("infographic_studio_dialog"),
      shape = RoundedCornerShape(24.dp),
      color = if (appDark) Color(0xFF0B1426) else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f)),
      shadowElevation = 12.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFF22D3EE))
            Column {
              Text(
                text = "Turn Note into Infographic",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Tap any card to edit text before exporting",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Infographic Studio")
          }
        }

        // Privacy Guard for Secret Vault / locked notes
        if (isLockedNote && !lockedConsentGranted) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color(0xFFFBBF24))
              Text(
                text = "Locked note protected. Sending to Gemini requires your explicit tap.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = {
                lockedConsentGranted = true
                runAiGenerate(data.template)
              }) { Text("Allow AI") }
            }
          }
        }

        // Template Selector Row (4 curated templates)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          InfographicTemplate.entries.forEach { tpl ->
            FilterChip(
              selected = data.template == tpl,
              onClick = { data = data.copy(template = tpl) },
              label = { Text(tpl.label) },
              modifier = Modifier.testTag("infographic_tpl_${tpl.name.lowercase()}"),
            )
          }
        }

        // Color Theme Row + Watermark Switch
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          InfographicColorTheme.entries.forEach { ct ->
            val selected = data.colorTheme == ct
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(if (selected) Color(0xFF0EA5E9).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .border(if (selected) 1.5.dp else 0.8.dp, if (selected) Color(0xFF22D3EE) else Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(50))
                .clickable { data = data.copy(colorTheme = ct) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(parseHexColor(ct.primaryHex), parseHexColor(ct.secondaryHex)))),
              )
              Text(ct.label, fontSize = 11.sp, maxLines = 1)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Footer watermark (${data.watermarkText})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Switch(
            checked = data.showWatermark,
            onCheckedChange = { data = data.copy(showWatermark = it) },
          )
        }

        if (isGenerating) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF22D3EE))
            Text("Designing with NoteAI Assistant…", style = MaterialTheme.typography.bodySmall)
          }
        }
        statusHint?.let { hint ->
          Text(hint, style = MaterialTheme.typography.bodySmall, color = Color(0xFFF59E0B))
        }

        // Live Native Compose Infographic Preview
        InfographicPreviewCanvas(
          data = data,
          onTapCard = { idx -> editingCardIndex = idx },
        )

        // Bottom Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { runAiGenerate(data.template) },
            enabled = !isGenerating,
            modifier = Modifier.testTag("infographic_regen_ai_btn"),
          ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("AI Refresh")
          }

          if (noteRepository != null) {
            OutlinedButton(
              onClick = {
                isSavingPage = true
                scope.launch {
                  runCatching {
                    val doc = InfographicEngine.toRichPageDocument(data)
                    val encoded = RichPageJsonHelper.encode(doc)
                    val created = noteRepository.createNote(
                      title = "${data.title} (Infographic)",
                      template = PaperTemplate.BLANK,
                      noteType = NoteType.RICH_PAGE,
                      initialRichPageJson = encoded,
                    )
                    if (isLockedNote) noteRepository.updateNoteLocked(created.id, true)
                    isSavingPage = false
                    onShowMessage("Saved as editable Rich Page!")
                    onDismiss()
                    onOpenRichPage(created.id)
                  }.onFailure {
                    isSavingPage = false
                    onShowMessage("Could not save Rich Page.")
                  }
                }
              },
              enabled = !isSavingPage,
              modifier = Modifier.testTag("infographic_save_page_btn"),
            ) {
              Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(5.dp))
              Text(if (isSavingPage) "Saving…" else "Save as Rich Page")
            }
          }

          Button(
            onClick = {
              isExporting = true
              scope.launch {
                val res = InfographicPngRenderer.renderAndSharePng(context, data)
                isExporting = false
                res.onSuccess { file ->
                  UnifiedExportFormatters.shareFileViaProvider(
                    context = context,
                    file = file,
                    title = data.title,
                    mimeType = "image/png",
                    chooserTitle = "Share Infographic PNG",
                  )
                }.onFailure {
                  onShowMessage("Failed to render PNG.")
                }
              }
            },
            enabled = !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
            modifier = Modifier.testTag("infographic_export_png_btn"),
          ) {
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
            Spacer(Modifier.width(5.dp))
            Text(if (isExporting) "Rendering…" else "Export PNG", color = Color.White)
          }
        }
      }
    }
  }

  // Quick Card Edit Dialog
  val cardIdx = editingCardIndex
  val cardToEdit = cardIdx?.let { data.normalizedCards().getOrNull(it) }
  if (cardIdx != null && cardToEdit != null) {
    var badge by remember(cardToEdit.id) { mutableStateOf(cardToEdit.badge) }
    var emoji by remember(cardToEdit.id) { mutableStateOf(cardToEdit.emoji) }
    var title by remember(cardToEdit.id) { mutableStateOf(cardToEdit.title) }
    var bulletsText by remember(cardToEdit.id) { mutableStateOf(cardToEdit.bullets.joinToString("\n")) }
    var verb by remember(cardToEdit.id) { mutableStateOf(cardToEdit.verbTag) }
    AlertDialog(
      onDismissRequest = { editingCardIndex = null },
      title = { Text("Edit Infographic Card") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = emoji,
              onValueChange = { emoji = it.take(4) },
              label = { Text("Icon") },
              singleLine = true,
              modifier = Modifier.width(74.dp),
            )
            OutlinedTextField(
              value = badge,
              onValueChange = { badge = it.take(18) },
              label = { Text("Badge") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(50) },
            label = { Text("Card title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = bulletsText,
            onValueChange = { bulletsText = it.take(260) },
            label = { Text("Bullets (one per line)") },
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = verb,
            onValueChange = { verb = it.take(16) },
            label = { Text("Key verb tag (for 3D Stack)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          val updated = data.normalizedCards().toMutableList().apply {
            set(
              cardIdx,
              cardToEdit.copy(
                emoji = emoji.ifBlank { "💡" },
                badge = badge.ifBlank { "POINT ${cardIdx + 1}" },
                title = title.trim().ifBlank { cardToEdit.title },
                bullets = bulletsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList(),
                verbTag = verb.trim().uppercase(),
              )
            )
          }
          data = data.copy(cards = updated)
          editingCardIndex = null
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { editingCardIndex = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun InfographicPreviewCanvas(
  data: InfographicData,
  onTapCard: (Int) -> Unit,
) {
  val theme = data.colorTheme
  val bg = parseHexColor(theme.bgHex)
  val surface = parseHexColor(theme.surfaceHex)
  val p1 = parseHexColor(theme.primaryHex)
  val p2 = parseHexColor(theme.secondaryHex)
  val p3 = parseHexColor(theme.accent3Hex)
  val p4 = parseHexColor(theme.accent4Hex)
  val textMain = parseHexColor(theme.textHex)
  val textSub = parseHexColor(theme.subTextHex)
  val accents = listOf(p1, p2, p3, p4)
  val cards = data.normalizedCards()

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = bg,
    border = BorderStroke(1.dp, p1.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top gradient accent bar
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(5.dp)
          .clip(RoundedCornerShape(50))
          .background(Brush.horizontalGradient(listOf(p1, p2))),
      )
      Text(
        text = data.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = textMain,
        textAlign = TextAlign.Center,
      )
      Text(
        text = data.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = textSub,
        textAlign = TextAlign.Center,
      )

      when (data.template) {
        InfographicTemplate.DARK_NEON_CARDS -> {
          // Central hexagon badge + dotted connector + gradient pill cards
          Box(
            modifier = Modifier.size(width = 112.dp, height = 74.dp),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(modifier = Modifier.matchParentSize()) {
              val path = Path()
              val cx = size.width / 2f
              val cy = size.height / 2f
              val rx = size.width / 2f
              val ry = size.height / 2f
              for (i in 0 until 6) {
                val rad = (60 * i - 30) * PI / 180.0
                val px = cx + (rx * cos(rad)).toFloat()
                val py = cy + (ry * sin(rad)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
              }
              path.close()
              drawPath(path, Brush.linearGradient(listOf(p1, p2)))
            }
            Text("${cards.size} IDEAS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
          }
          Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
            drawLine(
              color = p1.copy(alpha = 0.65f),
              start = Offset(size.width * 0.25f, size.height),
              end = Offset(size.width * 0.5f, 0f),
              strokeWidth = 2.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
            )
            drawLine(
              color = p2.copy(alpha = 0.65f),
              start = Offset(size.width * 0.75f, size.height),
              end = Offset(size.width * 0.5f, 0f),
              strokeWidth = 2.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
            )
          }
          cards.chunked(2).forEachIndexed { rIdx, pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              pair.forEachIndexed { cIdx, card ->
                val idx = rIdx * 2 + cIdx
                val accent = accents[idx % accents.size]
                InfographicCardTile(
                  card = card,
                  accent = accent,
                  surface = surface,
                  textMain = textMain,
                  textSub = textSub,
                  isNeon = true,
                  onClick = { onTapCard(idx) },
                  modifier = Modifier.weight(1f),
                )
              }
              if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
          }
        }

        InfographicTemplate.BENTO_CHEAT_SHEET -> {
          cards.chunked(2).forEachIndexed { rIdx, pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              pair.forEachIndexed { cIdx, card ->
                val idx = rIdx * 2 + cIdx
                val accent = accents[idx % accents.size]
                InfographicCardTile(
                  card = card,
                  accent = accent,
                  surface = surface,
                  textMain = textMain,
                  textSub = textSub,
                  isNeon = false,
                  onClick = { onTapCard(idx) },
                  modifier = Modifier.weight(1f),
                )
              }
              if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
          }
        }

        InfographicTemplate.HIERARCHY_3D -> {
          val reversed = cards.reversed()
          reversed.forEachIndexed { idx, card ->
            val origIdx = cards.size - 1 - idx
            val accent = accents[origIdx % accents.size]
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onTapCard(origIdx) }
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier
                  .width((126 - idx * 8).coerceAtLeast(88).dp)
                  .height(48.dp)
                  .shadow(5.dp, RoundedCornerShape(24.dp))
                  .clip(RoundedCornerShape(24.dp))
                  .background(Brush.horizontalGradient(listOf(accent, p2)))
                  .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${card.emoji} ${card.verbTag.ifBlank { card.badge }}",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  maxLines = 1,
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(card.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                card.bullets.take(2).forEach { b ->
                  Text("• $b", fontSize = 10.sp, color = textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
            if (idx < reversed.lastIndex) {
              Text("↑", color = textSub, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }

        InfographicTemplate.MATRIX_2X2 -> {
          val labels = data.normalizedMatrixLabels()
          for (r in 0 until 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              for (col in 0 until 2) {
                val i = r * 2 + col
                val accent = accents[i % accents.size]
                val card = cards.getOrNull(i)
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = surface,
                  border = BorderStroke(1.5.dp, accent),
                  modifier = Modifier
                    .weight(1f)
                    .clickable { if (card != null) onTapCard(i) },
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Surface(shape = RoundedCornerShape(50), color = accent) {
                      Text(labels[i], fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    if (card != null) {
                      Text("${card.emoji} ${card.title}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = textMain, maxLines = 2)
                      card.bullets.take(2).forEach { b ->
                        Text("• $b", fontSize = 9.5.sp, color = textSub, maxLines = 2)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (data.showWatermark && data.watermarkText.isNotBlank()) {
        Text(
          text = data.watermarkText,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = textSub.copy(alpha = 0.8f),
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun InfographicCardTile(
  card: InfographicCardItem,
  accent: Color,
  surface: Color,
  textMain: Color,
  textSub: Color,
  isNeon: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(if (isNeon) 18.dp else 14.dp),
    color = if (isNeon) surface.copy(alpha = 0.9f) else surface,
    border = BorderStroke(if (isNeon) 1.5.dp else 1.dp, accent.copy(alpha = if (isNeon) 0.9f else 0.55f)),
    shadowElevation = if (isNeon) 6.dp else 2.dp,
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier
        .background(
          if (isNeon) Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent))
          else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        )
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(shape = RoundedCornerShape(50), color = accent) {
          Text(
            text = card.badge,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
        Icon(Icons.Outlined.Edit, contentDescription = "Edit card", tint = textSub.copy(alpha = 0.65f), modifier = Modifier.size(12.dp))
      }
      Text(
        text = "${card.emoji} ${card.title}",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = textMain,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      card.bullets.take(3).forEach { b ->
        Text("• $b", fontSize = 9.5.sp, color = textSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}
