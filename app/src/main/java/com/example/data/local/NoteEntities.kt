package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Self-referencing hierarchical category tree:
 * - `parentId == null` → Reference / Root Category
 * - `parentId != null` → Subcategory / Child Category (unlimited nesting)
 */
@Entity(
  tableName = "categories",
  foreignKeys = [
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["parent_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["parent_id"]),
  ],
)
data class CategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "parent_id") val parentId: Long? = null,
  val name: String,
  @ColumnInfo(name = "color_hex") val colorHex: String = "#1D3557",
  val icon: String = "folder",
  @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
  @ColumnInfo(name = "pin_order") val pinOrder: Int = 0,
  @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Room entity representing a notebook document header (schema v2).
 * Preserves all Group 1 fields and adds nested category FK, cover color,
 * pin ordering, OCR text index, and audio note path hook.
 */
@Entity(
  tableName = "notes",
  foreignKeys = [
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["category_id"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [
    Index(value = ["category_id"]),
  ],
)
data class NoteEntity(
  @PrimaryKey val id: String,
  val title: String,
  @ColumnInfo(name = "template_type") val templateType: String,
  @ColumnInfo(name = "category_id") val categoryId: Long? = null,
  @ColumnInfo(name = "cover_color") val coverColor: String = "#1D3557",
  @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
  @ColumnInfo(name = "pin_order") val pinOrder: Int = 0,
  @ColumnInfo(name = "ocr_text") val ocrText: String = "",
  @ColumnInfo(name = "body_text") val bodyText: String = "",
  @ColumnInfo(name = "checklist_json") val checklistJson: String = "[]",
  @ColumnInfo(name = "audio_path") val audioPath: String? = null,
  @ColumnInfo(name = "pdf_uri_path") val pdfUriPath: String? = null,
  @ColumnInfo(name = "image_paths_json") val imagePathsJson: String = "[]",
  @ColumnInfo(name = "is_trashed") val isTrashed: Boolean = false,
  @ColumnInfo(name = "trashed_at") val trashedAt: Long? = null,
  @ColumnInfo(name = "reminder_at") val reminderAt: Long? = null,
  @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
  @ColumnInfo(name = "note_type") val noteType: String = "STANDARD",
  @ColumnInfo(name = "parent_note_id") val parentNoteId: String? = null,
  @ColumnInfo(name = "rich_page_json") val richPageJson: String = "",
  @ColumnInfo(name = "sync_status") val syncStatus: String,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/**
 * Room entity storing vector ink data for a single page of a note (schema v2).
 *
 * Never stores raster bitmaps — [inkBatchBlob] contains length-prefixed
 * `StrokeInputBatch.encode` binary payloads, and [brushMetaJson] contains
 * the matching `kotlinx.serialization` JSON array of brush definitions.
 */
@Entity(
  tableName = "note_pages",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["note_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["note_id"]),
    Index(value = ["note_id", "page_index"], unique = true),
  ],
)
data class NotePageEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "note_id") val noteId: String,
  @ColumnInfo(name = "page_index") val pageIndex: Int,
  @ColumnInfo(name = "ink_batch_blob", typeAffinity = ColumnInfo.BLOB)
  val inkBatchBlob: ByteArray,
  @ColumnInfo(name = "brush_meta_json") val brushMetaJson: String,
  @ColumnInfo(name = "background_pdf_page") val backgroundPdfPage: Int? = null,
  @ColumnInfo(name = "ai_summary") val aiSummary: String = "",
  @ColumnInfo(name = "canvas_meta_json") val canvasMetaJson: String = "",
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is NotePageEntity) return false
    return id == other.id &&
      noteId == other.noteId &&
      pageIndex == other.pageIndex &&
      inkBatchBlob.contentEquals(other.inkBatchBlob) &&
      brushMetaJson == other.brushMetaJson &&
      backgroundPdfPage == other.backgroundPdfPage &&
      aiSummary == other.aiSummary &&
      canvasMetaJson == other.canvasMetaJson &&
      updatedAt == other.updatedAt
  }

  override fun hashCode(): Int {
    var result = id.hashCode()
    result = 31 * result + noteId.hashCode()
    result = 31 * result + pageIndex
    result = 31 * result + inkBatchBlob.contentHashCode()
    result = 31 * result + brushMetaJson.hashCode()
    result = 31 * result + (backgroundPdfPage ?: 0)
    result = 31 * result + aiSummary.hashCode()
    result = 31 * result + canvasMetaJson.hashCode()
    result = 31 * result + updatedAt.hashCode()
    return result
  }
}

/**
 * Cross-category tags (e.g., Important, To-Do, Idea, Exam).
 */
@Entity(
  tableName = "tags",
  indices = [
    Index(value = ["name"], unique = true),
  ],
)
data class TagEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
)

/**
 * Many-to-many join table between notes and tags.
 */
@Entity(
  tableName = "note_tag_cross_ref",
  primaryKeys = ["note_id", "tag_id"],
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["note_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TagEntity::class,
      parentColumns = ["id"],
      childColumns = ["tag_id"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["note_id"]),
    Index(value = ["tag_id"]),
  ],
)
data class NoteTagCrossRef(
  @ColumnInfo(name = "note_id") val noteId: String,
  @ColumnInfo(name = "tag_id") val tagId: Long,
)

/**
 * Directional internal hyperlink between two notes enabling outgoing links
 * and automatic backlinks.
 */
@Entity(
  tableName = "note_links",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["source_note_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["target_note_id"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["source_note_id"]),
    Index(value = ["target_note_id"]),
    Index(value = ["source_note_id", "target_note_id"], unique = true),
  ],
)
data class NoteLinkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "source_note_id") val sourceNoteId: String,
  @ColumnInfo(name = "target_note_id") val targetNoteId: String,
  val label: String = "",
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Persistent conversation turns for single-note Ask AI and global "Ask My Notebook" chat.
 *
 * Uses nullable `note_id: String?` (TEXT) to match `notes.id: TEXT` primary key type
 * strictly for Room / SQLite FK integrity. `null` denotes global workspace chat.
 */
@Entity(
  tableName = "ai_chat_messages",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["note_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["note_id"]),
  ],
)
data class AiChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "note_id") val noteId: String? = null,
  val role: String,
  val content: String,
  @ColumnInfo(name = "model_used") val modelUsed: String,
  val timestamp: Long,
)

/**
 * Active Recall Tape strips drawn over handwriting/PDF content for study self-testing.
 * Matches `notes.id: TEXT` (`String`) FK type strictly for Room integrity.
 */
@Entity(
  tableName = "note_tapes",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["note_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["note_id"]),
  ],
)
data class NoteTapeEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "note_id") val noteId: String,
  @ColumnInfo(name = "page_index") val pageIndex: Int,
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
  @ColumnInfo(name = "color_hex") val colorHex: String = "#3F51B5",
  @ColumnInfo(name = "is_revealed") val isRevealed: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Voice/audio note attachments recorded in app-internal storage (`filesDir/audio_notes/`).
 * Matches `notes.id: TEXT` (`String`) FK type strictly for Room integrity.
 */
@Entity(
  tableName = "note_audio_attachments",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["note_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["note_id"]),
  ],
)
data class NoteAudioEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "note_id") val noteId: String,
  @ColumnInfo(name = "file_path") val filePath: String,
  @ColumnInfo(name = "duration_ms") val durationMs: Long,
  val transcript: String = "",
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Colorful Sticky Notes Board entity (schema v5) with widget pinning, checklist support,
 * soft-delete Recycle Bin fields, and optional alarm reminders.
 */
@Entity(
  tableName = "sticky_notes",
)
data class StickyNoteEntity(
  @PrimaryKey val id: String,
  val title: String = "",
  val content: String = "",
  @ColumnInfo(name = "checklist_json") val checklistJson: String = "[]",
  @ColumnInfo(name = "color_key") val colorKey: String = "YELLOW",
  @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
  @ColumnInfo(name = "reminder_at") val reminderAt: Long? = null,
  @ColumnInfo(name = "is_trashed") val isTrashed: Boolean = false,
  @ColumnInfo(name = "trashed_at") val trashedAt: Long? = null,
  @ColumnInfo(name = "is_widget_pinned") val isWidgetPinned: Boolean = false,
  @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

