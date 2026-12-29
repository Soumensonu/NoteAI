package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

  @Query("SELECT * FROM notes ORDER BY is_pinned DESC, pin_order ASC, updated_at DESC")
  fun observeAllNotes(): Flow<List<NoteEntity>>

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

  @Query("SELECT COALESCE(MAX(pin_order), 0) FROM notes WHERE is_pinned = 1")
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
