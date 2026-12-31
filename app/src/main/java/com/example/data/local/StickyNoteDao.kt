package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StickyNoteDao {

  @Query("SELECT * FROM sticky_notes WHERE is_trashed = 0 ORDER BY is_pinned DESC, sort_order ASC, updated_at DESC")
  fun observeActiveStickyNotes(): Flow<List<StickyNoteEntity>>

  @Query("SELECT * FROM sticky_notes WHERE is_trashed = 1 ORDER BY trashed_at DESC, updated_at DESC")
  fun observeTrashedStickyNotes(): Flow<List<StickyNoteEntity>>

  @Query("SELECT * FROM sticky_notes WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): StickyNoteEntity?

  @Query("SELECT * FROM sticky_notes WHERE is_trashed = 0 AND is_locked = 0 ORDER BY is_widget_pinned DESC, is_pinned DESC, sort_order ASC, updated_at DESC LIMIT 3")
  suspend fun getTopForWidget(): List<StickyNoteEntity>

  @Query("SELECT * FROM sticky_notes ORDER BY created_at ASC")
  suspend fun getAllStickyNotes(): List<StickyNoteEntity>

  @Query("SELECT COALESCE(MAX(sort_order), 0) FROM sticky_notes WHERE is_trashed = 0")
  suspend fun getMaxSortOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: StickyNoteEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<StickyNoteEntity>)

  @Query("UPDATE sticky_notes SET color_key = :colorKey, updated_at = :updatedAt WHERE id = :id")
  suspend fun updateColor(id: String, colorKey: String, updatedAt: Long)

  @Query("UPDATE sticky_notes SET is_pinned = :isPinned, updated_at = :updatedAt WHERE id = :id")
  suspend fun updatePinned(id: String, isPinned: Boolean, updatedAt: Long)

  @Query("UPDATE sticky_notes SET sort_order = :sortOrder WHERE id = :id")
  suspend fun updateSortOrder(id: String, sortOrder: Int)

  @Query("UPDATE sticky_notes SET is_widget_pinned = :pinned, updated_at = :updatedAt WHERE id = :id")
  suspend fun updateWidgetPinned(id: String, pinned: Boolean, updatedAt: Long)

  @Query("UPDATE sticky_notes SET is_widget_pinned = 0")
  suspend fun clearAllWidgetPinned()

  @Query("UPDATE sticky_notes SET reminder_at = :reminderAt, updated_at = :updatedAt WHERE id = :id")
  suspend fun updateReminder(id: String, reminderAt: Long?, updatedAt: Long)

  @Query("UPDATE sticky_notes SET is_locked = :isLocked, is_widget_pinned = CASE WHEN :isLocked = 1 THEN 0 ELSE is_widget_pinned END, is_pinned = CASE WHEN :isLocked = 1 THEN 0 ELSE is_pinned END, updated_at = :updatedAt WHERE id = :id")
  suspend fun updateLocked(id: String, isLocked: Boolean, updatedAt: Long)

  @Query("UPDATE sticky_notes SET is_trashed = 1, trashed_at = :trashedAt, is_pinned = 0, is_widget_pinned = 0, reminder_at = NULL, updated_at = :trashedAt WHERE id = :id")
  suspend fun moveToTrash(id: String, trashedAt: Long)

  @Query("UPDATE sticky_notes SET is_trashed = 0, trashed_at = NULL, updated_at = :updatedAt WHERE id = :id")
  suspend fun restoreFromTrash(id: String, updatedAt: Long)

  @Query("DELETE FROM sticky_notes WHERE id = :id")
  suspend fun deleteForever(id: String)

  @Query("DELETE FROM sticky_notes WHERE is_trashed = 1")
  suspend fun emptyTrash()

  @Query("DELETE FROM sticky_notes WHERE is_trashed = 1 AND trashed_at IS NOT NULL AND trashed_at < :cutoffMs")
  suspend fun purgeExpiredTrash(cutoffMs: Long)

  @Query("DELETE FROM sticky_notes")
  suspend fun deleteAllStickyNotes()
}
