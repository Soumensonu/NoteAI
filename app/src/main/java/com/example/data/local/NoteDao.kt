package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

  @Query("SELECT * FROM notes WHERE is_trashed = 0 ORDER BY is_pinned DESC, pin_order ASC, updated_at DESC")
  fun observeAllNotes(): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes WHERE is_trashed = 1 ORDER BY trashed_at DESC, updated_at DESC")
  fun observeTrashedNotes(): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
  fun observeNoteById(noteId: String): Flow<NoteEntity?>

  @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
  suspend fun getNoteById(noteId: String): NoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNote(note: NoteEntity)

  @Query("UPDATE notes SET title = :title, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteTitle(
    noteId: String,
    title: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET template_type = :templateType, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteTemplate(
    noteId: String,
    templateType: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET category_id = :categoryId, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteCategory(
    noteId: String,
    categoryId: Long?,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET cover_color = :coverColor, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteCoverColor(
    noteId: String,
    coverColor: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET is_pinned = :isPinned, pin_order = :pinOrder, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNotePinned(
    noteId: String,
    isPinned: Boolean,
    pinOrder: Int,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET pin_order = :pinOrder WHERE id = :noteId")
  suspend fun updateNotePinOrder(noteId: String, pinOrder: Int)

  @Query("UPDATE notes SET ocr_text = :ocrText, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteOcrText(
    noteId: String,
    ocrText: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET pdf_uri_path = :pdfUriPath, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNotePdfPath(
    noteId: String,
    pdfUriPath: String?,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun touchNote(
    noteId: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("UPDATE notes SET body_text = :bodyText, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteBodyText(noteId: String, bodyText: String, updatedAt: Long, syncStatus: String)

  @Query("UPDATE notes SET checklist_json = :checklistJson, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteChecklist(noteId: String, checklistJson: String, updatedAt: Long, syncStatus: String)

  @Query("UPDATE notes SET image_paths_json = :imagePathsJson, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteImagePaths(noteId: String, imagePathsJson: String, updatedAt: Long, syncStatus: String)

  @Query("UPDATE notes SET reminder_at = :reminderAt, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteReminder(noteId: String, reminderAt: Long?, updatedAt: Long, syncStatus: String)

  @Query("UPDATE notes SET is_locked = :isLocked, is_pinned = CASE WHEN :isLocked = 1 THEN 0 ELSE is_pinned END, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateNoteLocked(noteId: String, isLocked: Boolean, updatedAt: Long, syncStatus: String)

  @Query("UPDATE notes SET rich_page_json = :richPageJson, body_text = :plainTextIndex, updated_at = :updatedAt, sync_status = :syncStatus WHERE id = :noteId")
  suspend fun updateRichPageJson(
    noteId: String,
    richPageJson: String,
    plainTextIndex: String,
    updatedAt: Long,
    syncStatus: String,
  )

  @Query("SELECT * FROM notes WHERE parent_note_id = :parentNoteId AND is_trashed = 0 ORDER BY created_at ASC")
  fun observeChildNotes(parentNoteId: String): Flow<List<NoteEntity>>

  @Query("UPDATE notes SET parent_note_id = NULL, updated_at = :updatedAt WHERE parent_note_id = :parentNoteId")
  suspend fun detachChildNotes(parentNoteId: String, updatedAt: Long)

  @Query("UPDATE notes SET is_trashed = 1, trashed_at = :trashedAt, is_pinned = 0, reminder_at = NULL, updated_at = :trashedAt WHERE id = :noteId")
  suspend fun moveNoteToTrash(noteId: String, trashedAt: Long)

  @Query("UPDATE notes SET is_trashed = 0, trashed_at = NULL, updated_at = :updatedAt WHERE id = :noteId")
  suspend fun restoreNoteFromTrash(noteId: String, updatedAt: Long)

  @Query("DELETE FROM notes WHERE is_trashed = 1")
  suspend fun emptyNoteTrash()

  @Query("DELETE FROM notes WHERE is_trashed = 1 AND trashed_at IS NOT NULL AND trashed_at < :cutoffMs")
  suspend fun purgeExpiredNoteTrash(cutoffMs: Long)

  @Query("SELECT COALESCE(MAX(pin_order), 0) FROM notes WHERE is_pinned = 1 AND is_trashed = 0")
  suspend fun getMaxPinnedNoteOrder(): Int

  @Query("DELETE FROM notes WHERE id = :noteId")
  suspend fun deleteNoteById(noteId: String)

  @Query("SELECT * FROM notes ORDER BY created_at ASC")
  suspend fun getAllNotes(): List<NoteEntity>

  @Query("DELETE FROM notes")
  suspend fun deleteAllNotes()

  @Query("SELECT * FROM note_pages WHERE note_id = :noteId AND page_index = :pageIndex LIMIT 1")
  suspend fun getPage(noteId: String, pageIndex: Int = 0): NotePageEntity?

  @Query("SELECT * FROM note_pages WHERE note_id = :noteId ORDER BY page_index ASC")
  suspend fun getPagesForNote(noteId: String): List<NotePageEntity>

  @Query("SELECT * FROM note_pages ORDER BY note_id ASC, page_index ASC")
  suspend fun getAllPages(): List<NotePageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPage(page: NotePageEntity)

  @Query("UPDATE note_pages SET ai_summary = :summary, updated_at = :updatedAt WHERE note_id = :noteId AND page_index = :pageIndex")
  suspend fun updatePageSummary(
    noteId: String,
    pageIndex: Int,
    summary: String,
    updatedAt: Long,
  )

  @Query("SELECT COUNT(*) FROM notes WHERE category_id = :categoryId")
  suspend fun countNotesInCategory(categoryId: Long): Int
}
