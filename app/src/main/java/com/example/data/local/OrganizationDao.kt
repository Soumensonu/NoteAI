package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

  @Query("SELECT * FROM categories ORDER BY is_pinned DESC, pin_order ASC, name COLLATE NOCASE ASC")
  fun observeAllCategories(): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories")
  suspend fun getAllCategories(): List<CategoryEntity>

  @Query("SELECT * FROM categories WHERE id = :categoryId LIMIT 1")
  suspend fun getCategoryById(categoryId: Long): CategoryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCategory(category: CategoryEntity): Long

  @Query("UPDATE categories SET name = :name WHERE id = :categoryId")
  suspend fun renameCategory(categoryId: Long, name: String)

  @Query("UPDATE categories SET color_hex = :colorHex, icon = :icon WHERE id = :categoryId")
  suspend fun updateCategoryAppearance(categoryId: Long, colorHex: String, icon: String)

  @Query("UPDATE categories SET parent_id = :parentId WHERE id = :categoryId")
  suspend fun moveCategory(categoryId: Long, parentId: Long?)

  @Query("UPDATE categories SET is_pinned = :isPinned, pin_order = :pinOrder WHERE id = :categoryId")
  suspend fun updateCategoryPinned(categoryId: Long, isPinned: Boolean, pinOrder: Int)

  @Query("UPDATE categories SET pin_order = :pinOrder WHERE id = :categoryId")
  suspend fun updateCategoryPinOrder(categoryId: Long, pinOrder: Int)

  @Query("UPDATE categories SET is_locked = :isLocked, is_pinned = CASE WHEN :isLocked = 1 THEN 0 ELSE is_pinned END WHERE id = :categoryId")
  suspend fun updateCategoryLocked(categoryId: Long, isLocked: Boolean)

  @Query("SELECT COALESCE(MAX(pin_order), 0) FROM categories WHERE is_pinned = 1")
  suspend fun getMaxPinnedCategoryOrder(): Int

  @Query("DELETE FROM categories WHERE id = :categoryId")
  suspend fun deleteCategoryById(categoryId: Long)

  @Query("DELETE FROM categories")
  suspend fun deleteAllCategories()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCategories(categories: List<CategoryEntity>)
}

@Dao
interface TagDao {

  @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
  fun observeAllTags(): Flow<List<TagEntity>>

  @Query("SELECT * FROM note_tag_cross_ref")
  fun observeAllCrossRefs(): Flow<List<NoteTagCrossRef>>

  @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
  suspend fun getTagByName(name: String): TagEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTagIgnore(tag: TagEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertCrossRef(ref: NoteTagCrossRef)

  @Query("DELETE FROM note_tag_cross_ref WHERE note_id = :noteId AND tag_id = :tagId")
  suspend fun deleteCrossRef(noteId: String, tagId: Long)

  @Query("DELETE FROM tags WHERE id = :tagId")
  suspend fun deleteTagById(tagId: Long)

  @Query("SELECT * FROM tags ORDER BY id ASC")
  suspend fun getAllTags(): List<TagEntity>

  @Query("SELECT * FROM note_tag_cross_ref")
  suspend fun getAllCrossRefs(): List<NoteTagCrossRef>

  @Query("DELETE FROM tags")
  suspend fun deleteAllTags()

  @Query("DELETE FROM note_tag_cross_ref")
  suspend fun deleteAllCrossRefs()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTags(tags: List<TagEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCrossRefs(refs: List<NoteTagCrossRef>)
}

@Dao
interface NoteLinkDao {

  @Query("SELECT * FROM note_links ORDER BY created_at DESC")
  fun observeAllLinks(): Flow<List<NoteLinkEntity>>

  @Query("SELECT * FROM note_links WHERE source_note_id = :noteId ORDER BY created_at DESC")
  fun observeOutgoingLinks(noteId: String): Flow<List<NoteLinkEntity>>

  @Query("SELECT * FROM note_links WHERE target_note_id = :noteId ORDER BY created_at DESC")
  fun observeBacklinks(noteId: String): Flow<List<NoteLinkEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLink(link: NoteLinkEntity): Long

  @Query("DELETE FROM note_links WHERE source_note_id = :sourceNoteId AND target_note_id = :targetNoteId")
  suspend fun deleteLink(sourceNoteId: String, targetNoteId: String)

  @Query("DELETE FROM note_links WHERE id = :linkId")
  suspend fun deleteLinkById(linkId: Long)

  @Query("SELECT * FROM note_links ORDER BY created_at ASC")
  suspend fun getAllLinks(): List<NoteLinkEntity>

  @Query("DELETE FROM note_links")
  suspend fun deleteAllLinks()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLinks(links: List<NoteLinkEntity>)
}
