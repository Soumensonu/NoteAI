package com.example.data.backup

import android.content.Context
import android.util.Base64
import androidx.room.withTransaction
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AppDatabase
import com.example.data.local.AppSecurityStorage
import com.example.data.local.CategoryEntity
import com.example.data.local.NoteAudioEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.NotePageEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteTapeEntity
import com.example.data.local.StickyNoteEntity
import com.example.data.local.TagEntity
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.NoteImageHelper
import com.example.data.media.PdfDocumentHelper
import com.example.data.model.NoteContentJsonHelper
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupManifest(
  val schemaVersion: Int = 1,
  val exportedAt: Long = 0L,
  val categories: List<BackupCategory> = emptyList(),
  val notes: List<BackupNote> = emptyList(),
  val pages: List<BackupNotePage> = emptyList(),
  val tags: List<BackupTag> = emptyList(),
  val noteTags: List<BackupNoteTagRef> = emptyList(),
  val links: List<BackupNoteLink> = emptyList(),
  val aiMessages: List<BackupAiMessage> = emptyList(),
  val tapes: List<BackupTape> = emptyList(),
  val audioAttachments: List<BackupAudio> = emptyList(),
  val stickyNotes: List<BackupStickyNote> = emptyList(),
)

@Serializable
data class BackupStickyNote(
  val id: String = "",
  val title: String = "",
  val content: String = "",
  val checklistJson: String = "[]",
  val colorKey: String = "YELLOW",
  val isPinned: Boolean = false,
  val sortOrder: Int = 0,
  val reminderAt: Long? = null,
  val isTrashed: Boolean = false,
  val trashedAt: Long? = null,
  val isWidgetPinned: Boolean = false,
  val isLocked: Boolean = false,
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
)

@Serializable
data class BackupCategory(
  val id: Long = 0L,
  val parentId: Long? = null,
  val name: String = "",
  val colorHex: String = "#1D3557",
  val icon: String = "folder",
  val isPinned: Boolean = false,
  val pinOrder: Int = 0,
  val isLocked: Boolean = false,
  val createdAt: Long = 0L,
)

@Serializable
data class BackupNote(
  val id: String = "",
  val title: String = "Untitled Note",
  val templateType: String = "DOT_GRID",
  val categoryId: Long? = null,
  val coverColor: String = "#1D3557",
  val isPinned: Boolean = false,
  val pinOrder: Int = 0,
  val ocrText: String = "",
  val bodyText: String = "",
  val checklistJson: String = "[]",
  val audioPath: String? = null,
  val pdfFileName: String? = null,
  val imageFileNames: List<String> = emptyList(),
  val isTrashed: Boolean = false,
  val trashedAt: Long? = null,
  val reminderAt: Long? = null,
  val isLocked: Boolean = false,
  val noteType: String = "STANDARD",
  val parentNoteId: String? = null,
  val richPageJson: String = "",
  val syncStatus: String = "LOCAL",
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
)

@Serializable
data class BackupNotePage(
  val id: String = "",
  val noteId: String = "",
  val pageIndex: Int = 0,
  val inkBatchBase64: String = "",
  val brushMetaJson: String = "[]",
  val backgroundPdfPage: Int? = null,
  val aiSummary: String = "",
  val canvasMetaJson: String = "",
  val updatedAt: Long = 0L,
)

@Serializable
data class BackupTag(
  val id: Long = 0L,
  val name: String = "",
)

@Serializable
data class BackupNoteTagRef(
  val noteId: String = "",
  val tagId: Long = 0L,
)

@Serializable
data class BackupNoteLink(
  val id: Long = 0L,
  val sourceNoteId: String = "",
  val targetNoteId: String = "",
  val label: String = "",
  val createdAt: Long = 0L,
)

@Serializable
data class BackupAiMessage(
  val id: Long = 0L,
  val noteId: String? = null,
  val role: String = "user",
  val content: String = "",
  val modelUsed: String = "",
  val timestamp: Long = 0L,
)

@Serializable
data class BackupTape(
  val id: String = "",
  val noteId: String = "",
  val pageIndex: Int = 0,
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 0f,
  val bottom: Float = 0f,
  val colorHex: String = "#3F51B5",
  val isRevealed: Boolean = false,
  val createdAt: Long = 0L,
)

@Serializable
data class BackupAudio(
  val id: String = "",
  val noteId: String = "",
  val audioFileName: String = "",
  val durationMs: Long = 0L,
  val transcript: String = "",
  val createdAt: Long = 0L,
)

data class BackupPreview(
  val schemaVersion: Int,
  val exportedAt: Long,
  val categoryCount: Int,
  val noteCount: Int,
  val pageCount: Int,
  val tapeCount: Int,
  val audioCount: Int,
  val tagCount: Int,
  val messageCount: Int,
)

sealed interface BackupOperationResult {
  data class Success(val message: String) : BackupOperationResult
  data class Failure(val message: String) : BackupOperationResult
}

/**
 * Local ZIP Backup & Restore manager using standard `java.util.zip` and `kotlinx.serialization`.
 *
 * Security guarantees:
 * - Never includes the encrypted Gemini API key or App Lock PIN hash.
 * - Guards all extracted entries with canonical base-directory boundary checks (Zip Slip safe).
 * - Enforces manifest size caps and parses gracefully with `ignoreUnknownKeys = true`.
 */
class NoteAiBackupManager(
  private val context: Context,
  private val database: AppDatabase,
  private val securityStorage: AppSecurityStorage,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun exportBackupZip(outputStream: OutputStream): BackupOperationResult =
    withContext(Dispatchers.IO) {
      try {
        val categories = database.categoryDao().getAllCategories()
        val notes = database.noteDao().getAllNotes()
        val pages = database.noteDao().getAllPages()
        val tags = database.tagDao().getAllTags()
        val noteTags = database.tagDao().getAllCrossRefs()
        val links = database.noteLinkDao().getAllLinks()
        val messages = database.aiChatDao().getAllMessages()
        val tapes = database.noteTapeDao().getAllTapes()
        val audioList = database.noteAudioDao().getAllAudio()
        val stickyNotes = database.stickyNoteDao().getAllStickyNotes()

        val pdfFilesToBundle = mutableMapOf<String, File>()
        val audioFilesToBundle = mutableMapOf<String, File>()
        val imageFilesToBundle = mutableMapOf<String, File>()

        val backupNotes = notes.map { note ->
          val pdfFileName =
            note.pdfUriPath?.let { path ->
              val file = File(path)
              if (file.exists() && file.isFile) {
                val safeName = file.name
                pdfFilesToBundle[safeName] = file
                safeName
              } else {
                null
              }
            }
          val imageNames = NoteContentJsonHelper.parseImagePaths(note.imagePathsJson).mapNotNull { path ->
            val file = File(path)
            if (file.exists() && file.isFile && file.name.isNotBlank()) {
              imageFilesToBundle[file.name] = file
              file.name
            } else null
          }
          BackupNote(
            id = note.id,
            title = note.title,
            templateType = note.templateType,
            categoryId = note.categoryId,
            coverColor = note.coverColor,
            isPinned = note.isPinned,
            pinOrder = note.pinOrder,
            ocrText = note.ocrText,
            bodyText = note.bodyText,
            checklistJson = note.checklistJson,
            audioPath = note.audioPath,
            pdfFileName = pdfFileName,
            imageFileNames = imageNames,
            isTrashed = note.isTrashed,
            trashedAt = note.trashedAt,
            reminderAt = note.reminderAt,
            isLocked = note.isLocked,
            noteType = note.noteType,
            parentNoteId = note.parentNoteId,
            richPageJson = note.richPageJson,
            syncStatus = note.syncStatus,
            createdAt = note.createdAt,
            updatedAt = note.updatedAt,
          )
        }

        val backupAudio = audioList.map { audio ->
          val file = File(audio.filePath)
          val safeName = file.name
          if (file.exists() && file.isFile && safeName.isNotBlank()) {
            audioFilesToBundle[safeName] = file
          }
          BackupAudio(
            id = audio.id,
            noteId = audio.noteId,
            audioFileName = safeName,
            durationMs = audio.durationMs,
            transcript = audio.transcript,
            createdAt = audio.createdAt,
          )
        }

        val now = System.currentTimeMillis()
        val manifest =
          BackupManifest(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = now,
            categories = categories.map {
              BackupCategory(
                id = it.id,
                parentId = it.parentId,
                name = it.name,
                colorHex = it.colorHex,
                icon = it.icon,
                isPinned = it.isPinned,
                pinOrder = it.pinOrder,
                isLocked = it.isLocked,
                createdAt = it.createdAt,
              )
            },
            notes = backupNotes,
            pages = pages.map {
              BackupNotePage(
                id = it.id,
                noteId = it.noteId,
                pageIndex = it.pageIndex,
                inkBatchBase64 = Base64.encodeToString(it.inkBatchBlob, Base64.NO_WRAP),
                brushMetaJson = it.brushMetaJson,
                backgroundPdfPage = it.backgroundPdfPage,
                aiSummary = it.aiSummary,
                canvasMetaJson = it.canvasMetaJson,
                updatedAt = it.updatedAt,
              )
            },
            tags = tags.map { BackupTag(id = it.id, name = it.name) },
            noteTags = noteTags.map { BackupNoteTagRef(noteId = it.noteId, tagId = it.tagId) },
            links = links.map {
              BackupNoteLink(
                id = it.id,
                sourceNoteId = it.sourceNoteId,
                targetNoteId = it.targetNoteId,
                label = it.label,
                createdAt = it.createdAt,
              )
            },
            aiMessages = messages.map {
              BackupAiMessage(
                id = it.id,
                noteId = it.noteId,
                role = it.role,
                content = it.content,
                modelUsed = it.modelUsed,
                timestamp = it.timestamp,
              )
            },
            tapes = tapes.map {
              BackupTape(
                id = it.id,
                noteId = it.noteId,
                pageIndex = it.pageIndex,
                left = it.left,
                top = it.top,
                right = it.right,
                bottom = it.bottom,
                colorHex = it.colorHex,
                isRevealed = it.isRevealed,
                createdAt = it.createdAt,
              )
            },
            audioAttachments = backupAudio,
            stickyNotes = stickyNotes.map {
              BackupStickyNote(
                id = it.id,
                title = it.title,
                content = it.content,
                checklistJson = it.checklistJson,
                colorKey = it.colorKey,
                isPinned = it.isPinned,
                sortOrder = it.sortOrder,
                reminderAt = it.reminderAt,
                isTrashed = it.isTrashed,
                trashedAt = it.trashedAt,
                isWidgetPinned = it.isWidgetPinned,
                isLocked = it.isLocked,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
              )
            },
          )

        val manifestBytes = json.encodeToString(manifest).toByteArray(StandardCharsets.UTF_8)

        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
          zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
          zip.write(manifestBytes)
          zip.closeEntry()

          pdfFilesToBundle.forEach { (safeName, file) ->
            zip.putNextEntry(ZipEntry("$PDF_FOLDER/$safeName"))
            FileInputStream(file).use { it.copyTo(zip) }
            zip.closeEntry()
          }

          audioFilesToBundle.forEach { (safeName, file) ->
            zip.putNextEntry(ZipEntry("$AUDIO_FOLDER/$safeName"))
            FileInputStream(file).use { it.copyTo(zip) }
            zip.closeEntry()
          }

          imageFilesToBundle.forEach { (safeName, file) ->
            zip.putNextEntry(ZipEntry("$IMAGE_FOLDER/$safeName"))
            FileInputStream(file).use { it.copyTo(zip) }
            zip.closeEntry()
          }
          zip.flush()
        }

        securityStorage.recordBackupTimestamp(now)
        BackupOperationResult.Success(
          "Backed up ${notes.size} notes, ${stickyNotes.size} sticky notes, ${pages.size} pages, and ${audioFilesToBundle.size} audio clips."
        )
      } catch (_: Exception) {
        BackupOperationResult.Failure("Could not export ZIP backup. Please try again.")
      }
    }

  suspend fun inspectBackupZip(inputStream: InputStream): Result<BackupPreview> =
    withContext(Dispatchers.IO) {
      try {
        var manifest: BackupManifest? = null
        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
          var entry = zip.nextEntry
          while (entry != null) {
            if (!entry.isDirectory && entry.name == MANIFEST_ENTRY) {
              val bytes = readBoundedBytes(zip, MAX_MANIFEST_BYTES)
                ?: return@withContext Result.failure(IllegalArgumentException("Backup manifest is too large."))
              val text = String(bytes, StandardCharsets.UTF_8)
              manifest = json.decodeFromString<BackupManifest>(text)
              break
            }
            zip.closeEntry()
            entry = zip.nextEntry
          }
        }
        val parsed = manifest
          ?: return@withContext Result.failure(IllegalArgumentException("Selected ZIP does not contain a valid NoteAI manifest.json."))
        if (parsed.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
          return@withContext Result.failure(
            IllegalArgumentException("Unsupported backup schema version (${parsed.schemaVersion}).")
          )
        }
        Result.success(
          BackupPreview(
            schemaVersion = parsed.schemaVersion,
            exportedAt = parsed.exportedAt,
            categoryCount = parsed.categories.size,
            noteCount = parsed.notes.size,
            pageCount = parsed.pages.size,
            tapeCount = parsed.tapes.size,
            audioCount = parsed.audioAttachments.size,
            tagCount = parsed.tags.size,
            messageCount = parsed.aiMessages.size,
          )
        )
      } catch (_: Exception) {
        Result.failure(IllegalArgumentException("Could not read backup ZIP. Ensure it is a valid NoteAI backup."))
      }
    }

  suspend fun restoreBackupZip(inputStream: InputStream): BackupOperationResult =
    withContext(Dispatchers.IO) {
      try {
        val pdfDir = PdfDocumentHelper.getImportedPdfDir(context)
        val audioDir = AudioRecorderHelper.getAudioNotesDir(context)
        val imageDir = NoteImageHelper.getNoteImagesDir(context)
        val pdfCanonicalBase = pdfDir.canonicalPath + File.separator
        val audioCanonicalBase = audioDir.canonicalPath + File.separator
        val imageCanonicalBase = imageDir.canonicalPath + File.separator

        var manifest: BackupManifest? = null
        val restoredPdfPaths = mutableMapOf<String, String>()
        val restoredAudioPaths = mutableMapOf<String, String>()
        val restoredImagePaths = mutableMapOf<String, String>()

        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
          var entry = zip.nextEntry
          while (entry != null) {
            val rawName = entry.name.replace('\\', '/')
            if (!entry.isDirectory && !rawName.contains("..")) {
              when {
                rawName == MANIFEST_ENTRY -> {
                  val bytes = readBoundedBytes(zip, MAX_MANIFEST_BYTES)
                    ?: return@withContext BackupOperationResult.Failure("Backup manifest exceeds size limit.")
                  manifest = json.decodeFromString<BackupManifest>(String(bytes, StandardCharsets.UTF_8))
                }
                rawName.startsWith("$PDF_FOLDER/") -> {
                  val baseName = File(rawName.removePrefix("$PDF_FOLDER/")).name
                  if (baseName.isNotBlank() && !baseName.contains('/')) {
                    val dest = File(pdfDir, baseName)
                    if (dest.canonicalPath.startsWith(pdfCanonicalBase)) {
                      if (writeBoundedFile(zip, dest, MAX_ASSET_BYTES)) {
                        restoredPdfPaths[baseName] = dest.absolutePath
                      }
                    }
                  }
                }
                rawName.startsWith("$AUDIO_FOLDER/") -> {
                  val baseName = File(rawName.removePrefix("$AUDIO_FOLDER/")).name
                  if (baseName.isNotBlank() && !baseName.contains('/')) {
                    val dest = File(audioDir, baseName)
                    if (dest.canonicalPath.startsWith(audioCanonicalBase)) {
                      if (writeBoundedFile(zip, dest, MAX_ASSET_BYTES)) {
                        restoredAudioPaths[baseName] = dest.absolutePath
                      }
                    }
                  }
                }
                rawName.startsWith("$IMAGE_FOLDER/") -> {
                  val baseName = File(rawName.removePrefix("$IMAGE_FOLDER/")).name
                  if (baseName.isNotBlank() && !baseName.contains('/')) {
                    val dest = File(imageDir, baseName)
                    if (dest.canonicalPath.startsWith(imageCanonicalBase)) {
                      if (writeBoundedFile(zip, dest, MAX_ASSET_BYTES)) {
                        restoredImagePaths[baseName] = dest.absolutePath
                      }
                    }
                  }
                }
              }
            }
            zip.closeEntry()
            entry = zip.nextEntry
          }
        }

        val parsed = manifest
          ?: return@withContext BackupOperationResult.Failure("Invalid backup archive: missing manifest.json.")

        val validNoteIds = parsed.notes.map { it.id }.toSet()
        val validCategoryIds = parsed.categories.map { it.id }.toSet()
        val validTagIds = parsed.tags.map { it.id }.toSet()

        database.withTransaction {
          // Clear child tables first, then parent tables
          database.stickyNoteDao().deleteAllStickyNotes()
          database.noteAudioDao().deleteAllAudio()
          database.noteTapeDao().deleteAllTapes()
          database.aiChatDao().clearAllMessages()
          database.noteLinkDao().deleteAllLinks()
          database.tagDao().deleteAllCrossRefs()
          database.noteDao().deleteAllNotes()
          database.tagDao().deleteAllTags()
          database.categoryDao().deleteAllCategories()

          // Insert categories parents-first to satisfy self-referencing FK safely
          val orderedCats = sortCategoriesParentsFirst(parsed.categories)
          orderedCats.forEach { cat ->
            val safeParent = cat.parentId?.takeIf { it in validCategoryIds }
            database.categoryDao().upsertCategories(
              listOf(
                CategoryEntity(
                  id = cat.id,
                  parentId = safeParent,
                  name = cat.name.ifBlank { "Section" },
                  colorHex = cat.colorHex,
                  icon = cat.icon,
                  isPinned = cat.isPinned,
                  pinOrder = cat.pinOrder,
                  isLocked = cat.isLocked,
                  createdAt = cat.createdAt,
                )
              )
            )
          }

          // Insert tags
          database.tagDao().upsertTags(
            parsed.tags.filter { it.name.isNotBlank() }.map { TagEntity(id = it.id, name = it.name) }
          )

          // Insert notes
          parsed.notes.filter { it.id.isNotBlank() }.forEach { note ->
            val safeCatId = note.categoryId?.takeIf { it in validCategoryIds }
            val safePdfPath = note.pdfFileName?.let { restoredPdfPaths[it] }
            val safeImages = note.imageFileNames.mapNotNull { restoredImagePaths[it] }
            database.noteDao().upsertNote(
              NoteEntity(
                id = note.id,
                title = note.title.ifBlank { "Untitled Note" },
                templateType = note.templateType,
                categoryId = safeCatId,
                coverColor = note.coverColor,
                isPinned = note.isPinned,
                pinOrder = note.pinOrder,
                ocrText = note.ocrText,
                bodyText = note.bodyText,
                checklistJson = note.checklistJson.ifBlank { "[]" },
                audioPath = note.audioPath,
                pdfUriPath = safePdfPath,
                imagePathsJson = NoteContentJsonHelper.encodeImagePaths(safeImages),
                isTrashed = note.isTrashed,
                trashedAt = note.trashedAt,
                reminderAt = note.reminderAt,
                isLocked = note.isLocked,
                noteType = note.noteType.ifBlank { "STANDARD" },
                parentNoteId = note.parentNoteId,
                richPageJson = note.richPageJson,
                syncStatus = note.syncStatus,
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
              )
            )
          }

          // Insert note pages (binary ink blobs decoded cleanly)
          parsed.pages.filter { it.noteId in validNoteIds }.forEach { page ->
            val blob =
              try {
                if (page.inkBatchBase64.isBlank()) ByteArray(0)
                else Base64.decode(page.inkBatchBase64, Base64.NO_WRAP)
              } catch (_: Exception) {
                ByteArray(0)
              }
            database.noteDao().upsertPage(
              NotePageEntity(
                id = page.id.ifBlank { "${page.noteId}_p${page.pageIndex}" },
                noteId = page.noteId,
                pageIndex = page.pageIndex,
                inkBatchBlob = blob,
                brushMetaJson = page.brushMetaJson.ifBlank { "[]" },
                backgroundPdfPage = page.backgroundPdfPage,
                aiSummary = page.aiSummary,
                canvasMetaJson = page.canvasMetaJson,
                updatedAt = page.updatedAt,
              )
            )
          }

          // Insert cross-refs
          database.tagDao().upsertCrossRefs(
            parsed.noteTags
              .filter { it.noteId in validNoteIds && it.tagId in validTagIds }
              .map { NoteTagCrossRef(noteId = it.noteId, tagId = it.tagId) }
          )

          // Insert note links
          database.noteLinkDao().upsertLinks(
            parsed.links
              .filter { it.sourceNoteId in validNoteIds && it.targetNoteId in validNoteIds }
              .map {
                NoteLinkEntity(
                  id = it.id,
                  sourceNoteId = it.sourceNoteId,
                  targetNoteId = it.targetNoteId,
                  label = it.label,
                  createdAt = it.createdAt,
                )
              }
          )

          // Insert AI chat messages
          database.aiChatDao().upsertMessages(
            parsed.aiMessages
              .filter { it.noteId == null || it.noteId in validNoteIds }
              .map {
                AiChatMessageEntity(
                  id = it.id,
                  noteId = it.noteId,
                  role = it.role,
                  content = it.content,
                  modelUsed = it.modelUsed,
                  timestamp = it.timestamp,
                )
              }
          )

          // Insert active recall tapes
          database.noteTapeDao().upsertTapes(
            parsed.tapes
              .filter { it.noteId in validNoteIds && it.id.isNotBlank() }
              .map {
                NoteTapeEntity(
                  id = it.id,
                  noteId = it.noteId,
                  pageIndex = it.pageIndex,
                  left = it.left,
                  top = it.top,
                  right = it.right,
                  bottom = it.bottom,
                  colorHex = it.colorHex,
                  isRevealed = it.isRevealed,
                  createdAt = it.createdAt,
                )
              }
          )

          // Insert audio attachments
          database.noteAudioDao().upsertAudioList(
            parsed.audioAttachments
              .filter { it.noteId in validNoteIds && it.id.isNotBlank() }
              .mapNotNull { audio ->
                val resolvedPath = restoredAudioPaths[audio.audioFileName] ?: return@mapNotNull null
                NoteAudioEntity(
                  id = audio.id,
                  noteId = audio.noteId,
                  filePath = resolvedPath,
                  durationMs = audio.durationMs,
                  transcript = audio.transcript,
                  createdAt = audio.createdAt,
                )
              }
          )
          // Insert sticky notes
          database.stickyNoteDao().upsertAll(
            parsed.stickyNotes
              .filter { it.id.isNotBlank() }
              .map { s ->
                StickyNoteEntity(
                  id = s.id,
                  title = s.title,
                  content = s.content,
                  checklistJson = s.checklistJson.ifBlank { "[]" },
                  colorKey = s.colorKey,
                  isPinned = s.isPinned,
                  sortOrder = s.sortOrder,
                  reminderAt = s.reminderAt,
                  isTrashed = s.isTrashed,
                  trashedAt = s.trashedAt,
                  isWidgetPinned = s.isWidgetPinned,
                  isLocked = s.isLocked,
                  createdAt = s.createdAt,
                  updatedAt = s.updatedAt,
                )
              }
          )
        }

        BackupOperationResult.Success(
          "Restored ${parsed.notes.size} notes, ${parsed.stickyNotes.size} sticky notes, ${parsed.categories.size} sections, and ${restoredAudioPaths.size} audio clips."
        )
      } catch (_: Exception) {
        BackupOperationResult.Failure("Restore failed safely; your backup file was not modified.")
      }
    }

  private fun sortCategoriesParentsFirst(cats: List<BackupCategory>): List<BackupCategory> {
    val result = mutableListOf<BackupCategory>()
    val remaining = cats.toMutableList()
    val insertedIds = mutableSetOf<Long>()
    while (remaining.isNotEmpty()) {
      val progress = remaining.filter { it.parentId == null || it.parentId in insertedIds }
      if (progress.isEmpty()) {
        result.addAll(remaining)
        break
      }
      result.addAll(progress)
      progress.forEach { insertedIds.add(it.id) }
      remaining.removeAll(progress.toSet())
    }
    return result
  }

  private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0L
    while (true) {
      val read = stream.read(buf)
      if (read <= 0) break
      total += read
      if (total > maxBytes) return null
      out.write(buf, 0, read)
    }
    return out.toByteArray()
  }

  private fun writeBoundedFile(stream: InputStream, dest: File, maxBytes: Long): Boolean {
    var total = 0L
    return try {
      FileOutputStream(dest).use { out ->
        val buf = ByteArray(8192)
        while (true) {
          val read = stream.read(buf)
          if (read <= 0) break
          total += read
          if (total > maxBytes) {
            dest.delete()
            return false
          }
          out.write(buf, 0, read)
        }
      }
      true
    } catch (_: Exception) {
      dest.delete()
      false
    }
  }

  companion object {
    const val CURRENT_SCHEMA_VERSION = 2
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val PDF_FOLDER = "pdfs"
    private const val AUDIO_FOLDER = "audio"
    private const val IMAGE_FOLDER = "images"
    private const val MAX_MANIFEST_BYTES = 25L * 1024L * 1024L
    private const val MAX_ASSET_BYTES = 80L * 1024L * 1024L
  }
}
