package com.example.data.media

import android.graphics.Bitmap
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.strokes.Stroke
import com.example.data.local.NoteTapeEntity
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasShapeItem
import com.example.data.model.CanvasTableItem
import com.example.data.model.CanvasTextBoxItem
import com.example.data.model.ChecklistItem
import com.example.data.model.PaperTemplate
import com.example.data.model.RichBlockType
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichTextAlign
import com.example.data.model.StickyNoteItem
import kotlinx.serialization.Serializable

enum class ShareExportFormat(val label: String, val extension: String, val mimeType: String) {
  TEXT("Text Only", "txt", "text/plain"),
  TXT(".txt File", "txt", "text/plain"),
  MARKDOWN(".md", "md", "text/markdown"),
  PNG("Image (PNG)", "png", "image/png"),
  PDF("PDF", "pdf", "application/pdf"),
  DOC(".doc", "doc", "application/msword"),
  BACKUP_JSON("Backup (.noteai.json)", "noteai.json", "application/json"),
}

sealed class ShareableContent {
  abstract val displayTitle: String
  abstract val isLocked: Boolean
  abstract val hasMcqs: Boolean

  data class RichPageContent(
    val noteId: String,
    override val displayTitle: String,
    val document: RichPageDocument,
    val tags: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val coverColor: String = "#1D3557",
    override val isLocked: Boolean = false,
  ) : ShareableContent() {
    override val hasMcqs: Boolean
      get() = document.blocks.any { it.type == RichBlockType.MCQ && it.mcq != null }
  }

  data class SimpleNoteContent(
    val noteId: String,
    override val displayTitle: String,
    val bodyText: String,
    val bodySpans: List<RichSpanStyle> = emptyList(),
    val bodyTextAlign: RichTextAlign = RichTextAlign.LEFT,
    val checklist: List<ChecklistItem> = emptyList(),
    val ocrText: String = "",
    val audioTranscripts: List<String> = emptyList(),
    val imagePaths: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val coverColor: String = "#1D3557",
    override val isLocked: Boolean = false,
  ) : ShareableContent() {
    override val hasMcqs: Boolean = false
  }

  data class InkCanvasContent(
    val noteId: String,
    override val displayTitle: String,
    val template: PaperTemplate = PaperTemplate.DOT_GRID,
    val pdfFilePath: String? = null,
    val pageIndex: Int = 0,
    val totalPageCount: Int = 1,
    val strokes: List<Stroke> = emptyList(),
    val tapes: List<NoteTapeEntity> = emptyList(),
    val textBoxes: List<CanvasTextBoxItem> = emptyList(),
    val images: List<CanvasImageItem> = emptyList(),
    val shapes: List<CanvasShapeItem> = emptyList(),
    val tables: List<CanvasTableItem> = emptyList(),
    val bodyText: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val tags: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    override val isLocked: Boolean = false,
    val canvasWidthPx: Float = 1080f,
    val canvasHeightPx: Float = 1920f,
    val textureStore: TextureBitmapStore? = null,
    val pdfPageBitmap: Bitmap? = null,
  ) : ShareableContent() {
    override val hasMcqs: Boolean = false
  }

  data class StickyNoteContent(
    val item: StickyNoteItem,
    val checklist: List<ChecklistItem> = emptyList(),
  ) : ShareableContent() {
    override val displayTitle: String get() = item.title.ifBlank { "Sticky Note" }
    override val isLocked: Boolean get() = item.isLocked
    override val hasMcqs: Boolean = false
  }

  data class StudyKitQuizContent(
    override val displayTitle: String,
    val subtitle: String = "",
    val mcqs: List<RichMcqData> = emptyList(),
    val markdownContent: String = "",
    override val isLocked: Boolean = false,
  ) : ShareableContent() {
    override val hasMcqs: Boolean get() = mcqs.isNotEmpty()
  }
}

@Serializable
data class NoteAiBackupEnvelope(
  val format: String = "noteai-export",
  val version: Int = 1,
  val contentType: String,
  val title: String,
  val exportedAt: Long,
  val tags: List<String> = emptyList(),
  val richPage: RichPageDocument? = null,
  val bodyText: String? = null,
  val bodySpans: List<RichSpanStyle> = emptyList(),
  val bodyTextAlign: RichTextAlign = RichTextAlign.LEFT,
  val checklist: List<ChecklistItem> = emptyList(),
  val ocrText: String? = null,
  val audioTranscripts: List<String> = emptyList(),
  val stickyColor: String? = null,
  val canvasTextBoxes: List<CanvasTextBoxItem> = emptyList(),
  val canvasShapes: List<CanvasShapeItem> = emptyList(),
  val canvasTables: List<CanvasTableItem> = emptyList(),
  val mcqs: List<RichMcqData> = emptyList(),
)
