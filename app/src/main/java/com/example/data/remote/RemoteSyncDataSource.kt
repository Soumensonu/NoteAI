package com.example.data.remote

import kotlinx.serialization.Serializable

/**
 * Cloud DTO mirroring [com.example.data.local.CategoryEntity] (schema v2).
 */
@Serializable
data class CategoryDto(
  val id: Long,
  val parentId: Long? = null,
  val name: String,
  val colorHex: String,
  val icon: String,
  val isPinned: Boolean = false,
  val pinOrder: Int = 0,
  val createdAt: Long,
)

/**
 * Cloud DTO mirroring [com.example.data.local.NoteEntity] (schema v2).
 * Ready for Firebase Firestore serialization in Group 3.
 */
@Serializable
data class NoteDto(
  val id: String,
  val title: String,
  val templateType: String,
  val categoryId: Long? = null,
  val coverColor: String = "#1D3557",
  val isPinned: Boolean = false,
  val pinOrder: Int = 0,
  val ocrText: String = "",
  val audioPath: String? = null,
  val syncStatus: String,
  val createdAt: Long,
  val updatedAt: Long,
)

/**
 * Cloud DTO mirroring [com.example.data.local.NotePageEntity] (schema v2).
 *
 * Uses Base64-encoded vector ink bytes so pages travel cleanly through JSON/Firestore
 * documents without rasterizing to bitmaps.
 */
@Serializable
data class NotePageDto(
  val id: String,
  val noteId: String,
  val pageIndex: Int,
  val inkBatchBase64: String,
  val brushMetaJson: String,
  val backgroundPdfPage: Int? = null,
  val aiSummary: String = "",
  val updatedAt: Long,
)

/**
 * Cloud DTO mirroring [com.example.data.local.TagEntity].
 */
@Serializable
data class TagDto(
  val id: Long,
  val name: String,
)

/**
 * Cloud DTO mirroring [com.example.data.local.NoteTagCrossRef].
 */
@Serializable
data class NoteTagCrossRefDto(
  val noteId: String,
  val tagId: Long,
)

/**
 * Cloud DTO mirroring [com.example.data.local.NoteLinkEntity].
 */
@Serializable
data class NoteLinkDto(
  val id: Long,
  val sourceNoteId: String,
  val targetNoteId: String,
  val label: String = "",
  val createdAt: Long,
)

sealed interface SyncResult {
  data class Success(val syncedAtEpochMs: Long) : SyncResult
  data class LocalOnly(val reason: String) : SyncResult
  data class Error(val message: String, val cause: Throwable? = null) : SyncResult
}

/**
 * Abstraction for cloud persistence (Firebase Firestore implementation plugs in cleanly here).
 */
interface RemoteSyncDataSource {
  val isCloudEnabled: Boolean

  // Notes & Pages
  suspend fun pushNote(note: NoteDto): SyncResult
  suspend fun pushPage(page: NotePageDto): SyncResult
  suspend fun deleteNote(noteId: String): SyncResult
  suspend fun pullAllNotes(): List<NoteDto>
  suspend fun pullPagesForNote(noteId: String): List<NotePageDto>

  // Categories
  suspend fun pushCategory(category: CategoryDto): SyncResult
  suspend fun deleteCategory(categoryId: Long): SyncResult
  suspend fun pullAllCategories(): List<CategoryDto>

  // Tags & Note Links
  suspend fun pushTag(tag: TagDto): SyncResult
  suspend fun deleteTag(tagId: Long): SyncResult
  suspend fun pushNoteTag(crossRef: NoteTagCrossRefDto): SyncResult
  suspend fun deleteNoteTag(crossRef: NoteTagCrossRefDto): SyncResult
  suspend fun pushNoteLink(link: NoteLinkDto): SyncResult
  suspend fun deleteNoteLink(sourceNoteId: String, targetNoteId: String): SyncResult
}

/**
 * Local-first stub keeping all data safely in Room while preserving exact
 * plug-and-play cloud sync contracts.
 */
class StubRemoteSyncDataSource : RemoteSyncDataSource {
  override val isCloudEnabled: Boolean = false

  override suspend fun pushNote(note: NoteDto): SyncResult =
    SyncResult.LocalOnly("Cloud sync will activate when Firebase Firestore is connected.")

  override suspend fun pushPage(page: NotePageDto): SyncResult =
    SyncResult.LocalOnly("Page vector payload staged locally.")

  override suspend fun deleteNote(noteId: String): SyncResult =
    SyncResult.LocalOnly("Deleted locally.")

  override suspend fun pullAllNotes(): List<NoteDto> = emptyList()

  override suspend fun pullPagesForNote(noteId: String): List<NotePageDto> = emptyList()

  override suspend fun pushCategory(category: CategoryDto): SyncResult =
    SyncResult.LocalOnly("Category stored locally.")

  override suspend fun deleteCategory(categoryId: Long): SyncResult =
    SyncResult.LocalOnly("Category deleted locally.")

  override suspend fun pullAllCategories(): List<CategoryDto> = emptyList()

  override suspend fun pushTag(tag: TagDto): SyncResult =
    SyncResult.LocalOnly("Tag stored locally.")

  override suspend fun deleteTag(tagId: Long): SyncResult =
    SyncResult.LocalOnly("Tag deleted locally.")

  override suspend fun pushNoteTag(crossRef: NoteTagCrossRefDto): SyncResult =
    SyncResult.LocalOnly("Note tag link stored locally.")

  override suspend fun deleteNoteTag(crossRef: NoteTagCrossRefDto): SyncResult =
    SyncResult.LocalOnly("Note tag link removed locally.")

  override suspend fun pushNoteLink(link: NoteLinkDto): SyncResult =
    SyncResult.LocalOnly("Note backlink stored locally.")

  override suspend fun deleteNoteLink(sourceNoteId: String, targetNoteId: String): SyncResult =
    SyncResult.LocalOnly("Note backlink removed locally.")
}
