package com.example.data.repository

import androidx.ink.strokes.Stroke
import com.example.data.local.AiChatDao
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.DecodedStroke
import com.example.data.local.InkStorageSerializer
import com.example.data.local.NoteAudioDao
import com.example.data.local.NoteAudioEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkDao
import com.example.data.local.NoteLinkEntity
import com.example.data.local.NotePageEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteTapeDao
import com.example.data.local.NoteTapeEntity
import com.example.data.local.StickyNoteDao
import com.example.data.local.StickyNoteEntity
import com.example.data.local.TagDao
import com.example.data.local.TagEntity
import com.example.data.model.CategoryDeletionImpact
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.InkTool
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.NoteItem
import com.example.data.model.NoteLinkItem
import com.example.data.model.PaperTemplate
import com.example.data.model.StickyNoteColor
import com.example.data.model.StickyNoteItem
import com.example.data.model.SyncStatus
import com.example.data.model.TagItem
import com.example.data.remote.CategoryDto
import com.example.data.remote.NoteDto
import com.example.data.remote.NoteLinkDto
import com.example.data.remote.NotePageDto
import com.example.data.remote.NoteTagCrossRefDto
import com.example.data.remote.RemoteSyncDataSource
import com.example.data.remote.SyncResult
import com.example.data.remote.TagDto
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Single source of truth for notes, vector ink pages, nested categories,
 * cross-category tags, and internal note backlinks.
 */
interface NoteRepository {
  val isCloudSyncEnabled: Boolean

  // Observe
  fun observeNotes(): Flow<List<NoteItem>>
  fun observeNoteById(noteId: String): Flow<NoteItem?>
  fun observeCategories(): Flow<List<CategoryItem>>
  fun observeTags(): Flow<List<TagItem>>
  fun observeOutgoingLinks(noteId: String): Flow<List<NoteLinkItem>>
  fun observeBacklinks(noteId: String): Flow<List<NoteLinkItem>>
  fun observeAllLinks(): Flow<List<NoteLinkItem>>

  // Notes
  suspend fun getNoteById(noteId: String): NoteItem?
  suspend fun createNote(
    title: String,
    template: PaperTemplate,
    categoryId: Long? = null,
    coverColor: String = "#1D3557",
    initialTagNames: List<String> = emptyList(),
    initialBodyText: String = "",
    initialChecklistJson: String = "[]",
    noteType: com.example.data.model.NoteType = com.example.data.model.NoteType.STANDARD,
    parentNoteId: String? = null,
    initialRichPageJson: String = "",
  ): NoteItem
  suspend fun renameNote(noteId: String, newTitle: String)
  suspend fun updateNoteTemplate(noteId: String, template: PaperTemplate)
  suspend fun updateNoteCategory(noteId: String, categoryId: Long?)
  suspend fun updateNoteCoverColor(noteId: String, coverColor: String)
  suspend fun togglePin(noteId: String, isPinned: Boolean)
  suspend fun reorderNotePin(noteId: String, newOrder: Int)
  suspend fun updateNoteOcrText(noteId: String, ocrText: String)
  suspend fun updateNoteBodyText(noteId: String, bodyText: String)
  suspend fun updateNoteChecklist(noteId: String, checklistJson: String)
  suspend fun updateNoteImagePaths(noteId: String, imagePathsJson: String)
  suspend fun updateNoteReminder(noteId: String, reminderAt: Long?)
  suspend fun updateNoteLocked(noteId: String, isLocked: Boolean)
  suspend fun updateRichPageJson(noteId: String, richPageJson: String, plainTextIndex: String)
  fun observeChildNotes(parentNoteId: String): Flow<List<NoteItem>>
  suspend fun moveNoteToTrash(noteId: String)
  suspend fun restoreNoteFromTrash(noteId: String)
  suspend fun deleteNote(noteId: String)
  fun observeTrashedNotes(): Flow<List<NoteItem>>
  suspend fun emptyAllTrash()
  suspend fun purgeExpiredTrash(retentionDays: Int = 30)

  // Vector Ink Pages
  suspend fun loadPageStrokes(noteId: String, pageIndex: Int = 0): List<DecodedStroke>
  suspend fun loadPageCanvasMeta(noteId: String, pageIndex: Int = 0): com.example.data.model.CanvasPageMeta
  suspend fun savePageStrokes(
    noteId: String,
    strokes: List<Stroke>,
    toolResolver: (Stroke) -> InkTool,
    pageIndex: Int = 0,
    layerResolver: (Stroke) -> String = { com.example.data.model.CanvasLayerMeta.DEFAULT_INK_LAYER_ID },
    canvasMetaJson: String? = null,
  ): SyncStatus
  suspend fun savePageCanvasMeta(
    noteId: String,
    pageIndex: Int,
    canvasMetaJson: String,
  )

  // Nested Categories
  suspend fun createCategory(
    name: String,
    parentId: Long?,
    colorHex: String,
    icon: String,
  ): CategoryItem
  suspend fun renameCategory(categoryId: Long, name: String)
  suspend fun updateCategoryAppearance(categoryId: Long, colorHex: String, icon: String)
  suspend fun moveCategory(categoryId: Long, newParentId: Long?)
  suspend fun toggleCategoryPin(categoryId: Long, isPinned: Boolean)
  suspend fun reorderCategoryPin(categoryId: Long, newOrder: Int)
  suspend fun updateCategoryLocked(categoryId: Long, isLocked: Boolean)
  suspend fun getCategoryDeletionImpact(categoryId: Long): CategoryDeletionImpact
  suspend fun deleteCategory(categoryId: Long)

  // Tags
  suspend fun getOrCreateTag(name: String): TagItem?
  suspend fun attachTagToNote(noteId: String, tagName: String)
  suspend fun detachTagFromNote(noteId: String, tagId: Long)
  suspend fun deleteTag(tagId: Long)

  // Internal Links & Backlinks
  suspend fun addNoteLink(sourceNoteId: String, targetNoteId: String, label: String = "")
  suspend fun removeNoteLink(sourceNoteId: String, targetNoteId: String)

  // AI Summary & Persistent Chat History (Group 3)
  suspend fun getPageAiSummary(noteId: String, pageIndex: Int = 0): String
  suspend fun updatePageAiSummary(noteId: String, summary: String, pageIndex: Int = 0)
  fun observeGlobalAiMessages(): Flow<List<AiChatMessageEntity>>
  fun observeNoteAiMessages(noteId: String): Flow<List<AiChatMessageEntity>>
  suspend fun saveAiMessage(noteId: String?, role: String, content: String, modelUsed: String)
  suspend fun clearGlobalAiMessages()
  suspend fun clearNoteAiMessages(noteId: String)

  // Group 4: PDF path, multi-page count, Active Recall Tapes & Audio Attachments
  suspend fun updateNotePdfPath(noteId: String, pdfUriPath: String?)
  suspend fun getNotePageCount(noteId: String): Int
  suspend fun appendNoteOcrText(noteId: String, addition: String)
  fun observePageTapes(noteId: String, pageIndex: Int): Flow<List<NoteTapeEntity>>
  suspend fun getTapesForPage(noteId: String, pageIndex: Int): List<NoteTapeEntity>
  suspend fun saveTape(tape: NoteTapeEntity)
  suspend fun replacePageTapes(noteId: String, pageIndex: Int, tapes: List<NoteTapeEntity>)
  suspend fun setTapeRevealed(tapeId: String, revealed: Boolean)
  suspend fun setAllTapesRevealed(noteId: String, pageIndex: Int, revealed: Boolean)
  suspend fun deleteTape(tapeId: String)
  fun observeNoteAudio(noteId: String): Flow<List<NoteAudioEntity>>
  suspend fun saveAudioAttachment(audio: NoteAudioEntity)
  suspend fun updateAudioTranscript(audioId: String, transcript: String)
  suspend fun deleteAudioAttachment(audioId: String)

  // Group 6: Sticky Notes Board & Widget
  fun observeStickyNotes(): Flow<List<StickyNoteItem>>
  fun observeTrashedStickyNotes(): Flow<List<StickyNoteItem>>
  suspend fun getStickyNoteById(id: String): StickyNoteItem?
  suspend fun createStickyNote(
    title: String,
    content: String,
    color: StickyNoteColor = StickyNoteColor.YELLOW,
    checklistJson: String = "[]",
  ): StickyNoteItem
  suspend fun updateStickyNote(item: StickyNoteItem)
  suspend fun updateStickyColor(id: String, color: StickyNoteColor)
  suspend fun toggleStickyPin(id: String, isPinned: Boolean)
  suspend fun setStickyWidgetPinned(id: String, pinned: Boolean)
  suspend fun reorderStickyNotes(orderedIds: List<String>)
  suspend fun updateStickyReminder(id: String, reminderAt: Long?)
  suspend fun updateStickyLocked(id: String, isLocked: Boolean)
  suspend fun moveStickyToTrash(id: String)
  suspend fun restoreStickyFromTrash(id: String)
  suspend fun deleteStickyForever(id: String)
  suspend fun syncWikiLinks(sourceNoteId: String, bodyText: String)
}

class OfflineFirstNoteRepository(
  private val noteDao: NoteDao,
  private val categoryDao: CategoryDao,
  private val tagDao: TagDao,
  private val noteLinkDao: NoteLinkDao,
  private val aiChatDao: AiChatDao,
  private val noteTapeDao: NoteTapeDao,
  private val noteAudioDao: NoteAudioDao,
  private val stickyNoteDao: StickyNoteDao,
  private val remoteSync: RemoteSyncDataSource,
) : NoteRepository {

  override val isCloudSyncEnabled: Boolean
    get() = remoteSync.isCloudEnabled

  override fun observeNotes(): Flow<List<NoteItem>> =
    combine(
      noteDao.observeAllNotes(),
      tagDao.observeAllTags(),
      tagDao.observeAllCrossRefs(),
    ) { noteEntities, tagEntities, crossRefs ->
      val tagsById = tagEntities.associateBy { it.id }
      val refsByNote = crossRefs.groupBy { it.noteId }
      noteEntities.map { entity ->
        val noteTags =
          refsByNote[entity.id]
            .orEmpty()
            .mapNotNull { ref -> tagsById[ref.tagId]?.toDomain() }
            .sortedBy { it.name.lowercase() }
        entity.toDomain(tags = noteTags)
      }
    }

  override fun observeNoteById(noteId: String): Flow<NoteItem?> =
    combine(
      noteDao.observeNoteById(noteId),
      tagDao.observeAllTags(),
      tagDao.observeAllCrossRefs(),
    ) { entity, tagEntities, crossRefs ->
      if (entity == null) return@combine null
      val tagsById = tagEntities.associateBy { it.id }
      val noteTags =
        crossRefs
          .filter { it.noteId == noteId }
          .mapNotNull { ref -> tagsById[ref.tagId]?.toDomain() }
          .sortedBy { it.name.lowercase() }
      entity.toDomain(tags = noteTags)
    }

  override fun observeCategories(): Flow<List<CategoryItem>> =
    categoryDao.observeAllCategories().map { list -> list.map { it.toDomain() } }

  override fun observeTags(): Flow<List<TagItem>> =
    tagDao.observeAllTags().map { list -> list.map { it.toDomain() } }

  override fun observeOutgoingLinks(noteId: String): Flow<List<NoteLinkItem>> =
    noteLinkDao.observeOutgoingLinks(noteId).map { list -> list.map { it.toDomain() } }

  override fun observeBacklinks(noteId: String): Flow<List<NoteLinkItem>> =
    noteLinkDao.observeBacklinks(noteId).map { list -> list.map { it.toDomain() } }

  override fun observeAllLinks(): Flow<List<NoteLinkItem>> =
    noteLinkDao.observeAllLinks().map { list -> list.map { it.toDomain() } }

  override suspend fun getNoteById(noteId: String): NoteItem? =
    withContext(Dispatchers.IO) { noteDao.getNoteById(noteId)?.toDomain() }

  override suspend fun createNote(
    title: String,
    template: PaperTemplate,
    categoryId: Long?,
    coverColor: String,
    initialTagNames: List<String>,
    initialBodyText: String,
    initialChecklistJson: String,
    noteType: com.example.data.model.NoteType,
    parentNoteId: String?,
    initialRichPageJson: String,
  ): NoteItem =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val noteId = UUID.randomUUID().toString()
      val trimmedTitle = title.trim().ifEmpty { if (noteType == com.example.data.model.NoteType.RICH_PAGE) "Untitled Page" else "Untitled Note" }
      val initialStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL

      val noteEntity =
        NoteEntity(
          id = noteId,
          title = trimmedTitle,
          templateType = template.name,
          categoryId = categoryId,
          coverColor = coverColor,
          isPinned = false,
          pinOrder = 0,
          ocrText = "",
          bodyText = initialBodyText,
          checklistJson = initialChecklistJson.ifBlank { "[]" },
          audioPath = null,
          noteType = noteType.name,
          parentNoteId = parentNoteId,
          richPageJson = initialRichPageJson,
          syncStatus = initialStatus.name,
          createdAt = now,
          updatedAt = now,
        )
      val initialPage =
        NotePageEntity(
          id = pageIdFor(noteId, 0),
          noteId = noteId,
          pageIndex = 0,
          inkBatchBlob = ByteArray(0),
          brushMetaJson = "[]",
          backgroundPdfPage = null,
          aiSummary = "",
          updatedAt = now,
        )

      noteDao.upsertNote(noteEntity)
      noteDao.upsertPage(initialPage)

      val attachedTags = mutableListOf<TagItem>()
      initialTagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        .forEach { tagName ->
          val tag = getOrCreateTagInternal(tagName)
          if (tag != null) {
            val crossRef = NoteTagCrossRef(noteId = noteId, tagId = tag.id)
            tagDao.insertCrossRef(crossRef)
            remoteSync.pushNoteTag(NoteTagCrossRefDto(noteId = noteId, tagId = tag.id))
            attachedTags.add(tag)
          }
        }

      val syncResult = remoteSync.pushNote(noteEntity.toDto())
      val finalStatus = resolveStatus(syncResult)
      if (finalStatus != initialStatus) {
        noteDao.touchNote(noteId, now, finalStatus.name)
      }
      noteEntity.copy(syncStatus = finalStatus.name).toDomain(tags = attachedTags)
    }

  override suspend fun renameNote(noteId: String, newTitle: String) {
    withContext(Dispatchers.IO) {
      val cleanTitle = newTitle.trim().ifEmpty { "Untitled Note" }
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteTitle(noteId, cleanTitle, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun updateNoteTemplate(noteId: String, template: PaperTemplate) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteTemplate(noteId, template.name, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun updateNoteCategory(noteId: String, categoryId: Long?) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteCategory(noteId, categoryId, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun updateNoteCoverColor(noteId: String, coverColor: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteCoverColor(noteId, coverColor, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun togglePin(noteId: String, isPinned: Boolean) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      val nextOrder = if (isPinned) noteDao.getMaxPinnedNoteOrder() + 1 else 0
      noteDao.updateNotePinned(noteId, isPinned, nextOrder, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun reorderNotePin(noteId: String, newOrder: Int) {
    withContext(Dispatchers.IO) {
      noteDao.updateNotePinOrder(noteId, newOrder)
      noteDao.getNoteById(noteId)?.let { remoteSync.pushNote(it.toDto()) }
    }
  }

  override suspend fun updateNoteOcrText(noteId: String, ocrText: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteOcrText(noteId, ocrText, now, pendingStatus.name)
      pushNoteIfExists(noteId, now)
    }
  }

  override suspend fun updateNoteBodyText(noteId: String, bodyText: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteBodyText(noteId, bodyText, now, pendingStatus.name)
    }
  }

  override suspend fun updateNoteChecklist(noteId: String, checklistJson: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteChecklist(noteId, checklistJson.ifBlank { "[]" }, now, pendingStatus.name)
    }
  }

  override suspend fun updateNoteImagePaths(noteId: String, imagePathsJson: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteImagePaths(noteId, imagePathsJson.ifBlank { "[]" }, now, pendingStatus.name)
    }
  }

  override suspend fun updateNoteReminder(noteId: String, reminderAt: Long?) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteReminder(noteId, reminderAt, now, pendingStatus.name)
    }
  }

  override suspend fun updateNoteLocked(noteId: String, isLocked: Boolean) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val pendingStatus = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteLocked(noteId, isLocked, now, pendingStatus.name)
    }
  }

  override suspend fun moveNoteToTrash(noteId: String) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      noteDao.detachChildNotes(noteId, now)
      noteDao.moveNoteToTrash(noteId, now)
    }
  }

  override suspend fun restoreNoteFromTrash(noteId: String) {
    withContext(Dispatchers.IO) {
      noteDao.restoreNoteFromTrash(noteId, System.currentTimeMillis())
    }
  }

  override fun observeTrashedNotes(): Flow<List<NoteItem>> =
    noteDao.observeTrashedNotes().map { list -> list.map { it.toDomain() } }

  override suspend fun emptyAllTrash() {
    withContext(Dispatchers.IO) {
      noteDao.emptyNoteTrash()
      stickyNoteDao.emptyTrash()
    }
  }

  override suspend fun purgeExpiredTrash(retentionDays: Int) {
    withContext(Dispatchers.IO) {
      val cutoff = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
      noteDao.purgeExpiredNoteTrash(cutoff)
      stickyNoteDao.purgeExpiredTrash(cutoff)
    }
  }

  override suspend fun deleteNote(noteId: String) {
    withContext(Dispatchers.IO) {
      noteDao.detachChildNotes(noteId, System.currentTimeMillis())
      noteDao.deleteNoteById(noteId)
      remoteSync.deleteNote(noteId)
    }
  }

  override suspend fun loadPageStrokes(noteId: String, pageIndex: Int): List<DecodedStroke> =
    withContext(Dispatchers.IO) {
      val page = noteDao.getPage(noteId, pageIndex) ?: return@withContext emptyList()
      InkStorageSerializer.decode(page.inkBatchBlob, page.brushMetaJson)
    }

  override suspend fun loadPageCanvasMeta(
    noteId: String,
    pageIndex: Int,
  ): com.example.data.model.CanvasPageMeta =
    withContext(Dispatchers.IO) {
      val page = noteDao.getPage(noteId, pageIndex)
      com.example.data.model.CanvasMetaJsonHelper.parse(page?.canvasMetaJson)
    }

  override suspend fun savePageStrokes(
    noteId: String,
    strokes: List<Stroke>,
    toolResolver: (Stroke) -> InkTool,
    pageIndex: Int,
    layerResolver: (Stroke) -> String,
    canvasMetaJson: String?,
  ): SyncStatus =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val existingPage = noteDao.getPage(noteId, pageIndex)
      val encoded = InkStorageSerializer.encode(strokes, toolResolver, layerResolver)
      val pageEntity =
        NotePageEntity(
          id = pageIdFor(noteId, pageIndex),
          noteId = noteId,
          pageIndex = pageIndex,
          inkBatchBlob = encoded.inkBatchBlob,
          brushMetaJson = encoded.brushMetaJson,
          backgroundPdfPage = existingPage?.backgroundPdfPage,
          aiSummary = existingPage?.aiSummary.orEmpty(),
          canvasMetaJson = canvasMetaJson ?: existingPage?.canvasMetaJson.orEmpty(),
          updatedAt = now,
        )
      noteDao.upsertPage(pageEntity)

      val syncResult =
        remoteSync.pushPage(
          NotePageDto(
            id = pageEntity.id,
            noteId = pageEntity.noteId,
            pageIndex = pageEntity.pageIndex,
            inkBatchBase64 = encoded.toBase64Blob(),
            brushMetaJson = encoded.brushMetaJson,
            backgroundPdfPage = pageEntity.backgroundPdfPage,
            aiSummary = pageEntity.aiSummary,
            updatedAt = now,
          )
        )
      val finalStatus = resolveStatus(syncResult)
      noteDao.touchNote(noteId, now, finalStatus.name)
      finalStatus
    }

  override suspend fun savePageCanvasMeta(
    noteId: String,
    pageIndex: Int,
    canvasMetaJson: String,
  ) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val existingPage = noteDao.getPage(noteId, pageIndex)
      val pageEntity =
        if (existingPage != null) {
          existingPage.copy(canvasMetaJson = canvasMetaJson, updatedAt = now)
        } else {
          NotePageEntity(
            id = pageIdFor(noteId, pageIndex),
            noteId = noteId,
            pageIndex = pageIndex,
            inkBatchBlob = ByteArray(0),
            brushMetaJson = "[]",
            backgroundPdfPage = null,
            aiSummary = "",
            canvasMetaJson = canvasMetaJson,
            updatedAt = now,
          )
        }
      noteDao.upsertPage(pageEntity)
      noteDao.touchNote(noteId, now, SyncStatus.LOCAL.name)
    }
  }

  // ---- Categories ----

  override suspend fun createCategory(
    name: String,
    parentId: Long?,
    colorHex: String,
    icon: String,
  ): CategoryItem =
    withContext(Dispatchers.IO) {
      val cleanName = name.trim().ifEmpty { "New Folder" }
      val now = System.currentTimeMillis()
      val entity =
        CategoryEntity(
          parentId = parentId,
          name = cleanName,
          colorHex = colorHex,
          icon = icon,
          isPinned = false,
          pinOrder = 0,
          createdAt = now,
        )
      val newId = categoryDao.insertCategory(entity)
      val persisted = entity.copy(id = newId)
      remoteSync.pushCategory(persisted.toDto())
      persisted.toDomain()
    }

  override suspend fun renameCategory(categoryId: Long, name: String) {
    withContext(Dispatchers.IO) {
      val cleanName = name.trim().ifEmpty { return@withContext }
      categoryDao.renameCategory(categoryId, cleanName)
      categoryDao.getCategoryById(categoryId)?.let { remoteSync.pushCategory(it.toDto()) }
    }
  }

  override suspend fun updateCategoryAppearance(
    categoryId: Long,
    colorHex: String,
    icon: String,
  ) {
    withContext(Dispatchers.IO) {
      categoryDao.updateCategoryAppearance(categoryId, colorHex, icon)
      categoryDao.getCategoryById(categoryId)?.let { remoteSync.pushCategory(it.toDto()) }
    }
  }

  override suspend fun moveCategory(categoryId: Long, newParentId: Long?) {
    withContext(Dispatchers.IO) {
      if (newParentId == categoryId) return@withContext
      val allCategories = categoryDao.getAllCategories().map { it.toDomain() }
      val invalidTargets =
        CategoryHierarchyHelper.collectSelfAndDescendantIds(categoryId, allCategories)
      // Prevent circular nesting
      if (newParentId != null && newParentId in invalidTargets) return@withContext
      categoryDao.moveCategory(categoryId, newParentId)
      categoryDao.getCategoryById(categoryId)?.let { remoteSync.pushCategory(it.toDto()) }
    }
  }

  override suspend fun toggleCategoryPin(categoryId: Long, isPinned: Boolean) {
    withContext(Dispatchers.IO) {
      val nextOrder = if (isPinned) categoryDao.getMaxPinnedCategoryOrder() + 1 else 0
      categoryDao.updateCategoryPinned(categoryId, isPinned, nextOrder)
      categoryDao.getCategoryById(categoryId)?.let { remoteSync.pushCategory(it.toDto()) }
    }
  }

  override suspend fun reorderCategoryPin(categoryId: Long, newOrder: Int) {
    withContext(Dispatchers.IO) {
      categoryDao.updateCategoryPinOrder(categoryId, newOrder)
      categoryDao.getCategoryById(categoryId)?.let { remoteSync.pushCategory(it.toDto()) }
    }
  }

  override suspend fun updateCategoryLocked(categoryId: Long, isLocked: Boolean) {
    withContext(Dispatchers.IO) {
      categoryDao.updateCategoryLocked(categoryId, isLocked)
    }
  }

  override suspend fun getCategoryDeletionImpact(categoryId: Long): CategoryDeletionImpact =
    withContext(Dispatchers.IO) {
      val allCategories = categoryDao.getAllCategories().map { it.toDomain() }
      val affectedIds =
        CategoryHierarchyHelper.collectSelfAndDescendantIds(categoryId, allCategories)
      val noteCount = affectedIds.sumOf { id -> noteDao.countNotesInCategory(id) }
      CategoryDeletionImpact(
        subcategoryCount = (affectedIds.size - 1).coerceAtLeast(0),
        affectedNoteCount = noteCount,
      )
    }

  override suspend fun deleteCategory(categoryId: Long) {
    withContext(Dispatchers.IO) {
      categoryDao.deleteCategoryById(categoryId)
      remoteSync.deleteCategory(categoryId)
    }
  }

  // ---- Tags ----

  override suspend fun getOrCreateTag(name: String): TagItem? =
    withContext(Dispatchers.IO) { getOrCreateTagInternal(name) }

  private suspend fun getOrCreateTagInternal(rawName: String): TagItem? {
    val clean = com.example.data.local.PreferencesRepository.normalizeTagName(rawName)
    if (clean.isEmpty()) return null
    val existing =
      tagDao.getTagByName(clean)
        ?: tagDao.getAllTags().firstOrNull { it.name.equals(clean, ignoreCase = true) }
    if (existing != null) return existing.toDomain()
    val insertedId = tagDao.insertTagIgnore(TagEntity(name = clean))
    val resolved =
      if (insertedId > 0L) {
        TagEntity(id = insertedId, name = clean)
      } else {
        tagDao.getTagByName(clean)
          ?: tagDao.getAllTags().firstOrNull { it.name.equals(clean, ignoreCase = true) }
      }
    resolved?.let { remoteSync.pushTag(TagDto(id = it.id, name = it.name)) }
    return resolved?.toDomain()
  }

  override suspend fun attachTagToNote(noteId: String, tagName: String) {
    withContext(Dispatchers.IO) {
      val tag = getOrCreateTagInternal(tagName) ?: return@withContext
      tagDao.insertCrossRef(NoteTagCrossRef(noteId = noteId, tagId = tag.id))
      remoteSync.pushNoteTag(NoteTagCrossRefDto(noteId = noteId, tagId = tag.id))
    }
  }

  override suspend fun detachTagFromNote(noteId: String, tagId: Long) {
    withContext(Dispatchers.IO) {
      tagDao.deleteCrossRef(noteId = noteId, tagId = tagId)
      remoteSync.deleteNoteTag(NoteTagCrossRefDto(noteId = noteId, tagId = tagId))
    }
  }

  override suspend fun deleteTag(tagId: Long) {
    withContext(Dispatchers.IO) {
      tagDao.deleteTagById(tagId)
      remoteSync.deleteTag(tagId)
    }
  }

  // ---- Internal Links & Backlinks ----

  override suspend fun addNoteLink(
    sourceNoteId: String,
    targetNoteId: String,
    label: String,
  ) {
    withContext(Dispatchers.IO) {
      if (sourceNoteId == targetNoteId) return@withContext
      val now = System.currentTimeMillis()
      val entity =
        NoteLinkEntity(
          sourceNoteId = sourceNoteId,
          targetNoteId = targetNoteId,
          label = label.trim(),
          createdAt = now,
        )
      val id = noteLinkDao.insertLink(entity)
      remoteSync.pushNoteLink(
        NoteLinkDto(
          id = id,
          sourceNoteId = sourceNoteId,
          targetNoteId = targetNoteId,
          label = entity.label,
          createdAt = now,
        )
      )
    }
  }

  override suspend fun removeNoteLink(sourceNoteId: String, targetNoteId: String) {
    withContext(Dispatchers.IO) {
      noteLinkDao.deleteLink(sourceNoteId, targetNoteId)
      remoteSync.deleteNoteLink(sourceNoteId, targetNoteId)
    }
  }

  // ---- AI Summary & Persistent Chat ----

  override suspend fun getPageAiSummary(noteId: String, pageIndex: Int): String =
    withContext(Dispatchers.IO) {
      noteDao.getPage(noteId, pageIndex)?.aiSummary.orEmpty()
    }

  override suspend fun updatePageAiSummary(noteId: String, summary: String, pageIndex: Int) {
    withContext(Dispatchers.IO) {
      noteDao.updatePageSummary(noteId, pageIndex, summary.trim(), System.currentTimeMillis())
    }
  }

  override fun observeGlobalAiMessages(): Flow<List<AiChatMessageEntity>> =
    aiChatDao.observeGlobalMessages()

  override fun observeNoteAiMessages(noteId: String): Flow<List<AiChatMessageEntity>> =
    aiChatDao.observeNoteMessages(noteId)

  override suspend fun saveAiMessage(
    noteId: String?,
    role: String,
    content: String,
    modelUsed: String,
  ) {
    withContext(Dispatchers.IO) {
      aiChatDao.insertMessage(
        AiChatMessageEntity(
          noteId = noteId,
          role = role,
          content = content,
          modelUsed = modelUsed,
          timestamp = System.currentTimeMillis(),
        )
      )
    }
  }

  override suspend fun clearGlobalAiMessages() {
    withContext(Dispatchers.IO) { aiChatDao.clearGlobalMessages() }
  }

  override suspend fun clearNoteAiMessages(noteId: String) {
    withContext(Dispatchers.IO) { aiChatDao.clearNoteMessages(noteId) }
  }

  // ---- Group 4: PDF, Tapes & Audio Attachments ----

  override suspend fun updateNotePdfPath(noteId: String, pdfUriPath: String?) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val status = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNotePdfPath(noteId, pdfUriPath, now, status.name)
    }
  }

  override suspend fun getNotePageCount(noteId: String): Int =
    withContext(Dispatchers.IO) {
      val maxIndex = noteDao.getPagesForNote(noteId).maxOfOrNull { it.pageIndex } ?: 0
      (maxIndex + 1).coerceAtLeast(1)
    }

  override suspend fun appendNoteOcrText(noteId: String, addition: String) {
    val cleanAdd = addition.trim()
    if (cleanAdd.isEmpty()) return
    withContext(Dispatchers.IO) {
      val existing = noteDao.getNoteById(noteId)?.ocrText.orEmpty().trim()
      val merged =
        if (existing.isEmpty()) cleanAdd
        else "$existing\n\n[Audio Transcript]\n$cleanAdd"
      val now = System.currentTimeMillis()
      val status = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateNoteOcrText(noteId, merged, now, status.name)
    }
  }

  override fun observePageTapes(noteId: String, pageIndex: Int): Flow<List<NoteTapeEntity>> =
    noteTapeDao.observeTapesForPage(noteId, pageIndex)

  override suspend fun getTapesForPage(noteId: String, pageIndex: Int): List<NoteTapeEntity> =
    withContext(Dispatchers.IO) { noteTapeDao.getTapesForPage(noteId, pageIndex) }

  override suspend fun saveTape(tape: NoteTapeEntity) {
    withContext(Dispatchers.IO) { noteTapeDao.upsertTape(tape) }
  }

  override suspend fun replacePageTapes(noteId: String, pageIndex: Int, tapes: List<NoteTapeEntity>) {
    withContext(Dispatchers.IO) {
      noteTapeDao.deleteTapesForPage(noteId, pageIndex)
      if (tapes.isNotEmpty()) {
        noteTapeDao.upsertTapes(tapes)
      }
    }
  }

  override suspend fun setTapeRevealed(tapeId: String, revealed: Boolean) {
    withContext(Dispatchers.IO) { noteTapeDao.setTapeRevealed(tapeId, revealed) }
  }

  override suspend fun setAllTapesRevealed(noteId: String, pageIndex: Int, revealed: Boolean) {
    withContext(Dispatchers.IO) { noteTapeDao.setAllRevealedForPage(noteId, pageIndex, revealed) }
  }

  override suspend fun deleteTape(tapeId: String) {
    withContext(Dispatchers.IO) { noteTapeDao.deleteTapeById(tapeId) }
  }

  override fun observeNoteAudio(noteId: String): Flow<List<NoteAudioEntity>> =
    noteAudioDao.observeAudioForNote(noteId)

  override suspend fun saveAudioAttachment(audio: NoteAudioEntity) {
    withContext(Dispatchers.IO) { noteAudioDao.upsertAudio(audio) }
  }

  override suspend fun updateAudioTranscript(audioId: String, transcript: String) {
    withContext(Dispatchers.IO) { noteAudioDao.updateTranscript(audioId, transcript.trim()) }
  }

  override suspend fun deleteAudioAttachment(audioId: String) {
    withContext(Dispatchers.IO) {
      val existing = noteAudioDao.getAudioById(audioId)
      noteAudioDao.deleteAudioById(audioId)
      existing?.filePath?.let { path ->
        try {
          java.io.File(path).delete()
        } catch (_: Exception) {
        }
      }
    }
  }

  // ---- Group 6: Sticky Notes Board & Widget ----

  override fun observeStickyNotes(): Flow<List<StickyNoteItem>> =
    stickyNoteDao.observeActiveStickyNotes().map { list -> list.map { it.toDomain() } }

  override fun observeTrashedStickyNotes(): Flow<List<StickyNoteItem>> =
    stickyNoteDao.observeTrashedStickyNotes().map { list -> list.map { it.toDomain() } }

  override suspend fun getStickyNoteById(id: String): StickyNoteItem? =
    withContext(Dispatchers.IO) { stickyNoteDao.getById(id)?.toDomain() }

  override suspend fun createStickyNote(
    title: String,
    content: String,
    color: StickyNoteColor,
    checklistJson: String,
  ): StickyNoteItem =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val nextOrder = stickyNoteDao.getMaxSortOrder() + 1
      val entity =
        StickyNoteEntity(
          id = UUID.randomUUID().toString(),
          title = title.trim(),
          content = content,
          checklistJson = checklistJson.ifBlank { "[]" },
          colorKey = color.name,
          isPinned = false,
          sortOrder = nextOrder,
          reminderAt = null,
          isTrashed = false,
          trashedAt = null,
          isWidgetPinned = false,
          createdAt = now,
          updatedAt = now,
        )
      stickyNoteDao.upsert(entity)
      entity.toDomain()
    }

  override suspend fun updateStickyNote(item: StickyNoteItem) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      stickyNoteDao.upsert(item.toEntity(updatedAt = now))
    }
  }

  override suspend fun updateStickyColor(id: String, color: StickyNoteColor) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.updateColor(id, color.name, System.currentTimeMillis())
    }
  }

  override suspend fun toggleStickyPin(id: String, isPinned: Boolean) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.updatePinned(id, isPinned, System.currentTimeMillis())
    }
  }

  override suspend fun setStickyWidgetPinned(id: String, pinned: Boolean) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.updateWidgetPinned(id, pinned, System.currentTimeMillis())
    }
  }

  override suspend fun reorderStickyNotes(orderedIds: List<String>) {
    withContext(Dispatchers.IO) {
      orderedIds.forEachIndexed { index, id ->
        stickyNoteDao.updateSortOrder(id, index)
      }
    }
  }

  override suspend fun updateStickyReminder(id: String, reminderAt: Long?) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.updateReminder(id, reminderAt, System.currentTimeMillis())
    }
  }

  override suspend fun updateStickyLocked(id: String, isLocked: Boolean) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.updateLocked(id, isLocked, System.currentTimeMillis())
    }
  }

  override suspend fun moveStickyToTrash(id: String) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.moveToTrash(id, System.currentTimeMillis())
    }
  }

  override suspend fun restoreStickyFromTrash(id: String) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.restoreFromTrash(id, System.currentTimeMillis())
    }
  }

  override suspend fun deleteStickyForever(id: String) {
    withContext(Dispatchers.IO) {
      stickyNoteDao.deleteForever(id)
    }
  }

  override suspend fun syncWikiLinks(sourceNoteId: String, bodyText: String) {
    withContext(Dispatchers.IO) {
      val titles = NoteContentJsonHelper.extractWikiLinkTitles(bodyText)
      if (titles.isEmpty()) return@withContext
      val allNotes = noteDao.getAllNotes().filter { !it.isTrashed && it.id != sourceNoteId }
      val now = System.currentTimeMillis()
      titles.forEach { targetTitle ->
        val match = allNotes.firstOrNull { it.title.equals(targetTitle, ignoreCase = true) }
        if (match != null) {
          noteLinkDao.insertLink(
            NoteLinkEntity(
              sourceNoteId = sourceNoteId,
              targetNoteId = match.id,
              label = match.title,
              createdAt = now,
            )
          )
        }
      }
    }
  }

  // ---- Helpers ----

  private suspend fun pushNoteIfExists(noteId: String, now: Long) {
    noteDao.getNoteById(noteId)?.let { entity ->
      val result = remoteSync.pushNote(entity.toDto())
      noteDao.touchNote(noteId, now, resolveStatus(result).name)
    }
  }

  private fun resolveStatus(result: SyncResult): SyncStatus =
    when (result) {
      is SyncResult.Success -> SyncStatus.SYNCED
      is SyncResult.LocalOnly -> SyncStatus.LOCAL
      is SyncResult.Error -> SyncStatus.PENDING
    }

  private fun pageIdFor(noteId: String, pageIndex: Int): String = "${noteId}_p$pageIndex"

  override suspend fun updateRichPageJson(
    noteId: String,
    richPageJson: String,
    plainTextIndex: String,
  ) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val status = if (remoteSync.isCloudEnabled) SyncStatus.PENDING else SyncStatus.LOCAL
      noteDao.updateRichPageJson(noteId, richPageJson, plainTextIndex, now, status.name)
    }
  }

  override fun observeChildNotes(parentNoteId: String): Flow<List<NoteItem>> =
    noteDao.observeChildNotes(parentNoteId).map { list -> list.map { it.toDomain() } }

  private fun NoteEntity.toDomain(tags: List<TagItem> = emptyList()): NoteItem =
    NoteItem(
      id = id,
      title = title,
      template = PaperTemplate.fromNameOrDefault(templateType),
      categoryId = categoryId,
      coverColor = coverColor,
      isPinned = isPinned,
      pinOrder = pinOrder,
      ocrText = ocrText,
      bodyText = bodyText,
      checklistJson = checklistJson,
      audioPath = audioPath,
      pdfUriPath = pdfUriPath,
      imagePathsJson = imagePathsJson,
      isTrashed = isTrashed,
      trashedAt = trashedAt,
      reminderAt = reminderAt,
      isLocked = isLocked,
      noteType =
        runCatching { com.example.data.model.NoteType.valueOf(noteType) }
          .getOrDefault(com.example.data.model.NoteType.STANDARD),
      parentNoteId = parentNoteId,
      richPageJson = richPageJson,
      syncStatus = SyncStatus.fromNameOrDefault(syncStatus),
      createdAt = createdAt,
      updatedAt = updatedAt,
      tags = tags,
    )

  private fun NoteEntity.toDto(): NoteDto =
    NoteDto(
      id = id,
      title = title,
      templateType = templateType,
      categoryId = categoryId,
      coverColor = coverColor,
      isPinned = isPinned,
      pinOrder = pinOrder,
      ocrText = ocrText,
      audioPath = audioPath,
      syncStatus = syncStatus,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )

  private fun CategoryEntity.toDomain(): CategoryItem =
    CategoryItem(
      id = id,
      parentId = parentId,
      name = name,
      colorHex = colorHex,
      icon = icon,
      isPinned = isPinned,
      pinOrder = pinOrder,
      isLocked = isLocked,
      createdAt = createdAt,
    )

  private fun StickyNoteEntity.toDomain(): StickyNoteItem =
    StickyNoteItem(
      id = id,
      title = title,
      content = content,
      checklistJson = checklistJson,
      color = StickyNoteColor.fromKeyOrDefault(colorKey),
      isPinned = isPinned,
      sortOrder = sortOrder,
      reminderAt = reminderAt,
      isTrashed = isTrashed,
      trashedAt = trashedAt,
      isWidgetPinned = isWidgetPinned,
      isLocked = isLocked,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )

  private fun StickyNoteItem.toEntity(updatedAt: Long = this.updatedAt): StickyNoteEntity =
    StickyNoteEntity(
      id = id,
      title = title,
      content = content,
      checklistJson = checklistJson,
      colorKey = color.name,
      isPinned = isPinned,
      sortOrder = sortOrder,
      reminderAt = reminderAt,
      isTrashed = isTrashed,
      trashedAt = trashedAt,
      isWidgetPinned = isWidgetPinned,
      isLocked = isLocked,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )

  private fun CategoryEntity.toDto(): CategoryDto =
    CategoryDto(
      id = id,
      parentId = parentId,
      name = name,
      colorHex = colorHex,
      icon = icon,
      isPinned = isPinned,
      pinOrder = pinOrder,
      createdAt = createdAt,
    )

  private fun TagEntity.toDomain(): TagItem = TagItem(id = id, name = name)

  private fun NoteLinkEntity.toDomain(): NoteLinkItem =
    NoteLinkItem(
      id = id,
      sourceNoteId = sourceNoteId,
      targetNoteId = targetNoteId,
      label = label,
      createdAt = createdAt,
    )
}
