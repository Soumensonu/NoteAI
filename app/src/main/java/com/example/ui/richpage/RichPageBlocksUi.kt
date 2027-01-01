package com.example.ui.richpage

import android.graphics.Bitmap
import android.media.MediaPlayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.NoteImageHelper
import com.example.data.media.NoteVideoHelper
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.RichCardGridData
import com.example.data.model.RichMatrixData
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichSpanEngine
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichStepFlowData
import com.example.data.model.RichStyledBoxData
import com.example.data.model.RichTableData
import com.example.data.model.toComposeTextAlign
import com.example.data.model.toFontFamily
import java.io.File

data class RichPagePalette(
  val bg: Color,
  val cardBg: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val border: Color,
  val linkColor: Color,
  val isDark: Boolean,
)

@Composable
fun RichBlockRow(
  block: RichBlock,
  document: RichPageDocument,
  numberedIndex: Int,
  isEditing: Boolean,
  isFocused: Boolean,
  palette: RichPagePalette,
  onFocus: () -> Unit,
  onSelectionChange: (start: Int, end: Int) -> Unit,
  onTextChange: (text: String, selStart: Int, selEnd: Int) -> Unit,
  onToggleChecked: () -> Unit,
  onToggleExpanded: () -> Unit,
  onUpdateTable: (RichTableData) -> Unit,
  onUpdateMcq: (RichMcqData, Boolean) -> Unit,
  onUpdateCardGrid: (RichCardGridData) -> Unit = {},
  onUpdateStyledBox: (RichStyledBoxData) -> Unit = {},
  onUpdateMatrix: (RichMatrixData) -> Unit = {},
  onUpdateStepFlow: (RichStepFlowData) -> Unit = {},
  onUpdateMindMap: (com.example.data.model.MindMapData) -> Unit = {},
  onOpenBlockMenu: () -> Unit,
  onClickNoteLink: (String) -> Unit,
  onClickUrlLink: (String) -> Unit,
  onEditLink: (RichSpanStyle) -> Unit,
  onRemoveLink: (RichSpanStyle) -> Unit,
  onJumpToBlockId: (String) -> Unit,
  onPlayVideo: (RichBlock) -> Unit,
  onExpandImage: (RichBlock) -> Unit = {},
  onExpandMindMap: (RichBlock) -> Unit = {},
  onOpenPdf: (RichBlock) -> Unit,
  pendingCursorJump: Int? = null,
  onConsumeCursorJump: () -> Unit = {},
) {
  val accentColor = remember(block.accentColorHex, palette.isDark) {
    RichPageJsonHelper.parseHexColorSafe(block.accentColorHex).takeIf { it != Color.Unspecified }
      ?: if (palette.isDark) Color(0xFF22D3EE) else Color(0xFF0284C7)
  }
  val blockBg = remember(block.blockBgHex) {
    RichPageJsonHelper.parseHexColorSafe(block.blockBgHex).takeIf { it != Color.Unspecified }
      ?: Color.Transparent
  }

  var activeLinkStripSpan by remember(block.id, isEditing) { mutableStateOf<RichSpanStyle?>(null) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(if (blockBg != Color.Transparent) blockBg.copy(alpha = 0.22f) else Color.Transparent)
      .border(
        width = if (isEditing && isFocused) 1.dp else 0.dp,
        color = if (isEditing && isFocused) accentColor.copy(alpha = 0.45f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
      )
      .padding(horizontal = 4.dp, vertical = 3.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.Top,
    ) {
      // Main block content
      Box(modifier = Modifier.weight(1f)) {
        when (block.type) {
          RichBlockType.DIVIDER -> {
            HorizontalDivider(
              color = palette.border,
              thickness = 1.2.dp,
              modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            )
          }

          RichBlockType.TOC -> {
            RichTocBlock(
              document = document,
              palette = palette,
              accentColor = accentColor,
              onJumpToBlock = onJumpToBlockId,
            )
          }

          RichBlockType.TABLE -> {
            RichTableBlock(
              table = block.table ?: RichTableData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateTable,
            )
          }

          RichBlockType.MCQ -> {
            RichMcqBlock(
              mcq = block.mcq ?: RichMcqData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateMcq,
            )
          }

          RichBlockType.IMAGE -> {
            RichImageBlock(
              block = block,
              isEditing = isEditing,
              palette = palette,
              onExpand = { onExpandImage(block) },
            )
          }

          RichBlockType.VIDEO -> {
            RichVideoBlock(block = block, palette = palette, onPlay = { onPlayVideo(block) })
          }

          RichBlockType.AUDIO -> {
            RichAudioBlock(block = block, palette = palette)
          }

          RichBlockType.PDF -> {
            RichPdfBlock(block = block, palette = palette, onOpen = { onOpenPdf(block) })
          }

          RichBlockType.CARD_GRID -> {
            RichCardGridBlock(
              data = block.cardGrid ?: RichCardGridData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateCardGrid,
            )
          }

          RichBlockType.STYLED_BOX -> {
            RichStyledBoxBlock(
              data = block.styledBox ?: RichStyledBoxData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateStyledBox,
            )
          }

          RichBlockType.MATRIX_2X2 -> {
            RichMatrix2x2Block(
              data = block.matrix ?: RichMatrixData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateMatrix,
            )
          }

          RichBlockType.STEP_FLOW -> {
            RichStepFlowBlock(
              data = block.stepFlow ?: RichStepFlowData(),
              isEditing = isEditing,
              palette = palette,
              onUpdate = onUpdateStepFlow,
            )
          }

          RichBlockType.MIND_MAP -> {
            com.example.ui.mindmap.InteractiveMindMapViewport(
              data = block.mindMap ?: com.example.data.model.MindMapEngine.defaultMindMap(),
              isEditing = isEditing,
              viewportHeight = 320.dp,
              onExpand = { onExpandMindMap(block) },
              onUpdate = onUpdateMindMap,
            )
          }

          else -> {
            RichTextualBlock(
              block = block,
              defaultFontFamily = document.defaultFontStyle.toFontFamily(),
              numberedIndex = numberedIndex,
              isEditing = isEditing,
              palette = palette,
              accentColor = accentColor,
              onFocus = onFocus,
              onSelectionChange = { s, e ->
                onSelectionChange(s, e)
                if (isEditing && s == e) {
                  activeLinkStripSpan = RichSpanEngine.findLinkSpanAt(block.spans, block.text.length, s)
                } else if (isEditing) {
                  activeLinkStripSpan = null
                }
              },
              onTextChange = onTextChange,
              onToggleChecked = onToggleChecked,
              onToggleExpanded = onToggleExpanded,
              onClickNoteLink = { noteId, span ->
                if (isEditing) activeLinkStripSpan = span else onClickNoteLink(noteId)
              },
              onClickUrlLink = { url, span ->
                if (isEditing) activeLinkStripSpan = span else onClickUrlLink(url)
              },
              pendingCursorJump = pendingCursorJump,
              onConsumeCursorJump = onConsumeCursorJump,
            )
          }
        }
      }

      // Per-block overflow action trigger (visible in Edit Mode)
      if (isEditing) {
        IconButton(
          onClick = onOpenBlockMenu,
          modifier = Modifier.padding(start = 2.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = "Block actions",
            tint = palette.textSecondary.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // Edit Mode floating strip for tapping a Wikipedia-style hyperlink
    val activeSpan = activeLinkStripSpan
    if (isEditing && isFocused && activeSpan != null && activeSpan.hasLink) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (palette.isDark) Color(0xFF0F182D) else Color(0xFFE0F2FE),
        border = BorderStroke(1.dp, palette.linkColor.copy(alpha = 0.55f)),
        modifier = Modifier.padding(top = 4.dp, start = 8.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          TextButton(
            onClick = {
              activeLinkStripSpan = null
              runCatching {
                if (!activeSpan.linkNoteId.isNullOrBlank()) onClickNoteLink(activeSpan.linkNoteId)
                else if (!activeSpan.linkUrl.isNullOrBlank()) onClickUrlLink(activeSpan.linkUrl)
              }
            },
          ) {
            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Open")
          }
          TextButton(
            onClick = {
              activeLinkStripSpan = null
              onEditLink(activeSpan)
            },
          ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Edit Link")
          }
          TextButton(
            onClick = {
              activeLinkStripSpan = null
              onRemoveLink(activeSpan)
            },
          ) {
            Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Remove")
          }
        }
      }
    }
  }
}

@Composable
private fun RichTextualBlock(
  block: RichBlock,
  defaultFontFamily: FontFamily,
  numberedIndex: Int,
  isEditing: Boolean,
  palette: RichPagePalette,
  accentColor: Color,
  onFocus: () -> Unit,
  onSelectionChange: (Int, Int) -> Unit,
  onTextChange: (String, Int, Int) -> Unit,
  onToggleChecked: () -> Unit,
  onToggleExpanded: () -> Unit,
  onClickNoteLink: (String, RichSpanStyle) -> Unit,
  onClickUrlLink: (String, RichSpanStyle) -> Unit,
  pendingCursorJump: Int? = null,
  onConsumeCursorJump: () -> Unit = {},
) {
  val composeAlign = block.textAlign.toComposeTextAlign()
  val textStyle = when (block.type) {
    RichBlockType.H1, RichBlockType.TOGGLE_H1 ->
      TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, fontFamily = defaultFontFamily, lineHeight = 32.sp, textAlign = composeAlign)
    RichBlockType.H2, RichBlockType.TOGGLE_H2 ->
      TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, fontFamily = defaultFontFamily, lineHeight = 28.sp, textAlign = composeAlign)
    RichBlockType.H3, RichBlockType.TOGGLE_H3 ->
      TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, fontFamily = defaultFontFamily, lineHeight = 25.sp, textAlign = composeAlign)
    RichBlockType.H4 ->
      TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, fontFamily = defaultFontFamily, lineHeight = 22.sp, textAlign = composeAlign)
    RichBlockType.CODE ->
      TextStyle(fontSize = 13.5.sp, fontFamily = FontFamily.Monospace, color = if (palette.isDark) Color(0xFFA5F3FC) else Color(0xFF0F172A), lineHeight = 20.sp, textAlign = composeAlign)
    RichBlockType.QUOTE ->
      TextStyle(fontSize = 15.5.sp, fontStyle = FontStyle.Italic, color = palette.textSecondary, fontFamily = defaultFontFamily, lineHeight = 22.sp, textAlign = composeAlign)
    RichBlockType.TODO ->
      TextStyle(
        fontSize = 15.5.sp,
        fontFamily = defaultFontFamily,
        color = if (block.isChecked) palette.textSecondary else palette.textPrimary,
        textDecoration = if (block.isChecked) TextDecoration.LineThrough else TextDecoration.None,
        lineHeight = 22.sp,
        textAlign = composeAlign,
      )
    else ->
      TextStyle(fontSize = 15.5.sp, color = palette.textPrimary, fontFamily = defaultFontFamily, lineHeight = 23.sp, textAlign = composeAlign)
  }

  val placeholder = when (block.type) {
    RichBlockType.H1, RichBlockType.TOGGLE_H1 -> "Heading 1"
    RichBlockType.H2, RichBlockType.TOGGLE_H2 -> "Heading 2"
    RichBlockType.H3, RichBlockType.TOGGLE_H3 -> "Heading 3"
    RichBlockType.H4 -> "Heading 4"
    RichBlockType.TODO -> "To-do item..."
    RichBlockType.TOGGLE -> "Toggle title..."
    RichBlockType.CALLOUT -> "Write a key takeaway or callout..."
    RichBlockType.QUOTE -> "Write a quote..."
    RichBlockType.CODE -> "Paste or write code..."
    else -> "Type something..."
  }

  val containerModifier = when (block.type) {
    RichBlockType.CALLOUT ->
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(accentColor.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp)
    RichBlockType.CODE ->
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (palette.isDark) Color(0xFF0A1120) else Color(0xFFF1F5F9))
        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
        .padding(12.dp)
    RichBlockType.QUOTE ->
      Modifier
        .fillMaxWidth()
        .padding(vertical = 3.dp)
    else -> Modifier.fillMaxWidth().padding(vertical = 2.dp)
  }

  Row(modifier = containerModifier, verticalAlignment = Alignment.Top) {
    // Leading decorator
    when (block.type) {
      RichBlockType.BULLET -> {
        Box(
          modifier = Modifier.padding(top = 10.dp, end = 10.dp, start = 6.dp).size(6.dp).clip(CircleShape).background(accentColor),
        )
      }
      RichBlockType.NUMBERED -> {
        Text(
          text = "$numberedIndex.",
          style = textStyle.copy(fontWeight = FontWeight.SemiBold, color = accentColor),
          modifier = Modifier.padding(end = 8.dp, start = 2.dp),
        )
      }
      RichBlockType.TODO -> {
        Checkbox(
          checked = block.isChecked,
          onCheckedChange = { onToggleChecked() },
          modifier = Modifier.padding(end = 4.dp).size(32.dp),
        )
      }
      RichBlockType.TOGGLE, RichBlockType.TOGGLE_H1, RichBlockType.TOGGLE_H2, RichBlockType.TOGGLE_H3 -> {
        IconButton(
          onClick = onToggleExpanded,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = if (block.isExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
            contentDescription = if (block.isExpanded) "Collapse section" else "Expand section",
            tint = accentColor,
          )
        }
      }
      RichBlockType.QUOTE -> {
        Box(
          modifier = Modifier
            .width(4.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(accentColor)
            .padding(end = 8.dp),
        )
        Spacer(Modifier.width(10.dp))
      }
      RichBlockType.CALLOUT -> {
        Text("💡", modifier = Modifier.padding(end = 8.dp, top = 1.dp), fontSize = 18.sp)
      }
      else -> Unit
    }

    if (isEditing) {
      var tfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length))) }
      LaunchedEffect(block.text, pendingCursorJump) {
        val jump = pendingCursorJump
        if (tfv.text != block.text) {
          val targetCursor = jump?.coerceIn(0, block.text.length)
          val selection =
            if (targetCursor != null) {
              TextRange(targetCursor, targetCursor)
            } else {
              val (s, e) = RichSpanEngine.safeRange(tfv.selection.start, tfv.selection.end, block.text.length)
              TextRange(s, e)
            }
          tfv = tfv.copy(text = block.text, selection = selection)
          if (jump != null) onConsumeCursorJump()
        } else if (jump != null) {
          val safe = jump.coerceIn(0, tfv.text.length)
          tfv = tfv.copy(selection = TextRange(safe, safe))
          onConsumeCursorJump()
        }
      }
      val styledAnnotation = remember(block.text, block.spans, palette.linkColor) {
        RichPageJsonHelper.buildAnnotatedText(block.text, block.spans, palette.linkColor)
      }
      val visualTransform = remember(styledAnnotation) {
        VisualTransformation { original ->
          if (styledAnnotation.text == original.text) {
            TransformedText(styledAnnotation, OffsetMapping.Identity)
          } else {
            TransformedText(original, OffsetMapping.Identity)
          }
        }
      }

      BasicTextField(
        value = tfv,
        onValueChange = { next ->
          val textChanged = next.text != tfv.text
          val (s, e) = RichSpanEngine.safeRange(next.selection.start, next.selection.end, next.text.length)
          tfv = next
          if (textChanged) {
            onTextChange(next.text, s, e)
          } else {
            onSelectionChange(s, e)
          }
        },
        textStyle = textStyle,
        cursorBrush = SolidColor(accentColor),
        visualTransformation = visualTransform,
        modifier = Modifier
          .weight(1f)
          .onFocusChanged { if (it.isFocused) onFocus() }
          .padding(vertical = 4.dp),
        decorationBox = { inner ->
          Box(modifier = Modifier.fillMaxWidth()) {
            if (tfv.text.isEmpty()) {
              Text(
                text = placeholder,
                style = textStyle.copy(color = palette.textSecondary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
              )
            }
            inner()
          }
        },
      )
    } else {
      val annotated = remember(block.text, block.spans, palette.linkColor) {
        RichPageJsonHelper.buildAnnotatedText(block.text, block.spans, palette.linkColor)
      }
      @Suppress("DEPRECATION")
      ClickableText(
        text = annotated,
        style = textStyle,
        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        onClick = { rawOffset ->
          runCatching {
            val safeOffset = rawOffset.coerceIn(0, annotated.length)
            val sp = RichSpanEngine.findLinkSpanAt(block.spans, block.text.length, safeOffset)
            if (sp != null) {
              if (!sp.linkNoteId.isNullOrBlank()) {
                onClickNoteLink(sp.linkNoteId, sp)
                return@ClickableText
              } else if (!sp.linkUrl.isNullOrBlank()) {
                onClickUrlLink(sp.linkUrl, sp)
                return@ClickableText
              }
            }
            val noteAnn = annotated.getStringAnnotations(RichPageJsonHelper.LINK_TAG_NOTE, safeOffset, safeOffset).firstOrNull()
            if (noteAnn != null) {
              val fallback = RichSpanStyle(start = noteAnn.start, end = noteAnn.end, linkNoteId = noteAnn.item)
              onClickNoteLink(noteAnn.item, fallback)
              return@ClickableText
            }
            val urlAnn = annotated.getStringAnnotations(RichPageJsonHelper.LINK_TAG_URL, safeOffset, safeOffset).firstOrNull()
            if (urlAnn != null) {
              val fallback = RichSpanStyle(start = urlAnn.start, end = urlAnn.end, linkUrl = urlAnn.item)
              onClickUrlLink(urlAnn.item, fallback)
            }
          }
        },
      )
    }
  }
}

@Composable
private fun RichTocBlock(
  document: RichPageDocument,
  palette: RichPagePalette,
  accentColor: Color,
  onJumpToBlock: (String) -> Unit,
) {
  val headings = remember(document.blocks) { RichPageJsonHelper.headingsForToc(document) }
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = palette.cardBg,
    border = BorderStroke(1.dp, palette.border),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "Table of Contents",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = accentColor,
      )
      if (headings.isEmpty()) {
        Text(
          text = "Add H1–H4 headings to auto-generate an outline.",
          style = MaterialTheme.typography.bodySmall,
          color = palette.textSecondary,
        )
      } else {
        headings.forEach { h ->
          val depth = RichPageJsonHelper.headingDepth(h.type)
          Text(
            text = h.text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.linkColor,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .clickable { onJumpToBlock(h.id) }
              .padding(start = (depth * 14).dp, top = 4.dp, bottom = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun RichTableBlock(
  table: RichTableData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichTableData) -> Unit,
) {
  val cells = remember(table) { table.normalizedCells() }
  val headerBg = RichPageJsonHelper.parseHexColorSafe(table.headerColorHex)
    .takeIf { it != Color.Unspecified }?.copy(alpha = if (palette.isDark) 0.30f else 0.16f)
    ?: Color(0xFF0EA5E9).copy(alpha = 0.2f)

  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
      Column(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
      ) {
        cells.forEachIndexed { r, row ->
          Row {
            row.forEachIndexed { c, value ->
              val isHeader = table.hasHeaderRow && r == 0
              Box(
                modifier = Modifier
                  .width(120.dp)
                  .background(if (isHeader) headerBg else palette.cardBg)
                  .border(0.5.dp, palette.border)
                  .padding(8.dp),
              ) {
                if (isEditing) {
                  BasicTextField(
                    value = value,
                    onValueChange = { updated ->
                      val nextCells = cells.mapIndexed { ri, rList ->
                        if (ri != r) rList else rList.mapIndexed { ci, old -> if (ci == c) updated else old }
                      }
                      onUpdate(table.copy(cells = nextCells))
                    },
                    textStyle = TextStyle(
                      fontSize = 13.5.sp,
                      fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                      color = palette.textPrimary,
                    ),
                    cursorBrush = SolidColor(palette.linkColor),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                      Box {
                        if (value.isEmpty()) Text(if (isHeader) "Header" else "—", fontSize = 13.sp, color = palette.textSecondary.copy(alpha = 0.45f))
                        inner()
                      }
                    },
                  )
                } else {
                  Text(
                    text = value.ifBlank { " " },
                    fontSize = 13.5.sp,
                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                    color = palette.textPrimary,
                  )
                }
              }
            }
          }
        }
      }
    }

    if (isEditing) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedButton(onClick = {
          val nr = (table.rows + 1).coerceAtMost(12)
          if (nr != table.rows) onUpdate(table.copy(rows = nr, cells = cells + listOf(List(table.cols) { "" })))
        }) { Text("+ Row") }
        OutlinedButton(onClick = {
          val nr = (table.rows - 1).coerceAtLeast(1)
          if (nr != table.rows) onUpdate(table.copy(rows = nr, cells = cells.dropLast(1)))
        }) { Text("- Row") }
        OutlinedButton(onClick = {
          val nc = (table.cols + 1).coerceAtMost(8)
          if (nc != table.cols) onUpdate(table.copy(cols = nc, cells = cells.map { it + "" }))
        }) { Text("+ Col") }
        OutlinedButton(onClick = {
          val nc = (table.cols - 1).coerceAtLeast(1)
          if (nc != table.cols) onUpdate(table.copy(cols = nc, cells = cells.map { it.dropLast(1) }))
        }) { Text("- Col") }
      }
    }
  }
}

@Composable
private fun RichMcqBlock(
  mcq: RichMcqData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichMcqData, Boolean) -> Unit,
) {
  val opts = remember(mcq.options) { mcq.normalizedOptions() }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = palette.cardBg,
    border = BorderStroke(1.dp, Color(0xFFA78BFA).copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "MCQ PRACTICE",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (palette.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
      )

      if (isEditing) {
        OutlinedTextField(
          value = mcq.question,
          onValueChange = { onUpdate(mcq.copy(question = it), false) },
          label = { Text("Question") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
        )
        opts.forEachIndexed { i, optText ->
          val isCorrect = i == mcq.correctIndex
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { onUpdate(mcq.copy(correctIndex = i), true) }) {
              Icon(
                imageVector = if (isCorrect) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = "Mark ${'A' + i} correct",
                tint = if (isCorrect) Color(0xFF10B981) else palette.textSecondary,
              )
            }
            OutlinedTextField(
              value = optText,
              onValueChange = { next ->
                val list = opts.toMutableList().apply { this[i] = next }
                onUpdate(mcq.copy(options = list), false)
              },
              label = { Text("Option ${'A' + i}") },
              singleLine = true,
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
            )
          }
        }
        OutlinedTextField(
          value = mcq.explanation,
          onValueChange = { onUpdate(mcq.copy(explanation = it), false) },
          label = { Text("Explanation (optional)") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
        )
      } else {
        Text(
          text = mcq.question.ifBlank { "Untitled MCQ Question" },
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = palette.textPrimary,
        )
        val picked = mcq.selectedPracticeIndex
        opts.forEachIndexed { i, optText ->
          val isPicked = picked == i
          val isCorrect = i == mcq.correctIndex
          val borderColor = when {
            picked != null && isCorrect -> Color(0xFF10B981)
            picked != null && isPicked && !isCorrect -> Color(0xFFFB7185)
            else -> palette.border
          }
          val bgColor = when {
            picked != null && isCorrect -> Color(0xFF10B981).copy(alpha = 0.16f)
            picked != null && isPicked && !isCorrect -> Color(0xFFFB7185).copy(alpha = 0.16f)
            else -> Color.Transparent
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { onUpdate(mcq.copy(selectedPracticeIndex = i), false) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "${'A' + i}.",
                fontWeight = FontWeight.Bold,
                color = if (picked != null && isCorrect) Color(0xFF10B981) else palette.linkColor,
              )
              Text(
                text = optText.ifBlank { "Option ${'A' + i}" },
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
              )
              if (picked != null && isCorrect) {
                Icon(Icons.Rounded.Check, contentDescription = "Correct", tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
              }
            }
          }
        }
        if (picked != null && mcq.explanation.isNotBlank()) {
          Text(
            text = "Explanation: ${mcq.explanation}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun RichImageBlock(
  block: RichBlock,
  isEditing: Boolean,
  palette: RichPagePalette,
  onExpand: () -> Unit,
) {
  var bitmap by remember(block.mediaPath) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(block.mediaPath) {
    val path = block.mediaPath ?: return@LaunchedEffect
    bitmap = NoteImageHelper.loadThumbnail(path, maxDim = 1280)
  }
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val bmp = bitmap
    if (bmp != null) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(220.dp)
          .clip(RoundedCornerShape(14.dp))
          .border(1.dp, palette.border, RoundedCornerShape(14.dp))
          .pointerInput(block.id, isEditing) {
            detectTapGestures(
              onTap = { if (!isEditing) onExpand() },
              onDoubleTap = { if (isEditing) onExpand() },
            )
          },
      ) {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = block.mediaTitle.ifBlank { "Embedded image" },
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize(),
        )
        GlassmorphicExpandButton(
          onClick = onExpand,
          contentDescription = "Expand image full screen",
          testTag = "rich_image_expand_${block.id}",
          modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        )
      }
    } else {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth().height(120.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("Image unavailable", color = palette.textSecondary)
        }
      }
    }
    if (block.mediaTitle.isNotBlank()) {
      Text(block.mediaTitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
    }
  }
}

@Composable
private fun RichVideoBlock(
  block: RichBlock,
  palette: RichPagePalette,
  onPlay: () -> Unit,
) {
  val context = LocalContext.current
  var thumb by remember(block.mediaPath) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(block.mediaPath, block.isContentUri) {
    val path = block.mediaPath ?: return@LaunchedEffect
    thumb = NoteVideoHelper.loadVideoThumbnail(context, path, block.isContentUri)
  }
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp)
      .aspectRatio(16f / 9f)
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0xFF0A1120))
      .border(1.dp, palette.border, RoundedCornerShape(14.dp))
      .clickable(onClick = onPlay),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = thumb
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = block.mediaTitle,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
    }
    Box(
      modifier = Modifier
        .size(56.dp)
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.62f))
        .border(1.5.dp, Color.White, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Outlined.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(30.dp))
    }
    GlassmorphicExpandButton(
      onClick = onPlay,
      contentDescription = "Open video full screen",
      testTag = "rich_video_expand_${block.id}",
      modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
    )
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = Color.Black.copy(alpha = 0.65f),
      modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Outlined.SmartDisplay, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(14.dp))
        Text(
          text = "${block.mediaTitle.ifBlank { "Video" }} • ${NoteVideoHelper.formatDuration(block.mediaDurationMs)}",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun RichAudioBlock(block: RichBlock, palette: RichPagePalette) {
  var isPlaying by remember { mutableStateOf(false) }
  var player by remember { mutableStateOf<MediaPlayer?>(null) }

  DisposableEffect(block.mediaPath) {
    onDispose {
      runCatching { player?.release() }
      player = null
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = palette.cardBg,
    border = BorderStroke(1.dp, palette.border),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IconButton(
        onClick = {
          val path = block.mediaPath ?: return@IconButton
          if (!File(path).exists()) return@IconButton
          if (isPlaying) {
            runCatching { player?.pause() }
            isPlaying = false
          } else {
            runCatching {
              val mp = player ?: MediaPlayer().apply {
                setDataSource(path)
                prepare()
                setOnCompletionListener { isPlaying = false }
              }
              player = mp
              mp.start()
              isPlaying = true
            }
          }
        },
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
          contentDescription = if (isPlaying) "Pause audio" else "Play audio",
          tint = palette.linkColor,
        )
      }
      Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = block.mediaTitle.ifBlank { "Voice Note" },
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = palette.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = AudioRecorderHelper.formatDuration(block.mediaDurationMs),
          style = MaterialTheme.typography.labelSmall,
          color = palette.textSecondary,
        )
      }
    }
  }
}

@Composable
private fun RichPdfBlock(block: RichBlock, palette: RichPagePalette, onOpen: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = palette.cardBg,
    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onOpen),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(24.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = block.mediaTitle.ifBlank { "Attached PDF" },
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = palette.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text("Tap to open PDF", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
      }
      Icon(Icons.Outlined.OpenInNew, contentDescription = "Open PDF", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
    }
  }
}
