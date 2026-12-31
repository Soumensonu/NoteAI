package com.example.ui.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.StickyNoteEntity
import com.example.widget.StickyNoteWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WidgetFlashcard(
  val front: String,
  val back: String,
  val sourceTitle: String = "",
  val sourceNoteId: String = "",
)

/**
 * Shared deep-link contract, privacy filter, flashcard persistence, and refresh coordinator
 * for NoteAI's modular Home Screen Widget suite.
 */
object WidgetContracts {
  const val EXTRA_WIDGET_ACTION = "extra_noteai_widget_action"
  const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
  const val EXTRA_OPEN_STICKY_ID = "extra_open_sticky_id"

  const val ACTION_NEW_SIMPLE_NOTE = "com.aistudio.noteai.action.NEW_SIMPLE_NOTE"
  const val ACTION_NEW_RICH_PAGE = "com.aistudio.noteai.action.NEW_RICH_PAGE"
  const val ACTION_NEW_INK_CANVAS = "com.aistudio.noteai.action.NEW_INK_CANVAS"
  const val ACTION_VOICE_NOTE = "com.aistudio.noteai.action.VOICE_NOTE"
  const val ACTION_SCAN_NOTE = "com.aistudio.noteai.action.SCAN_NOTE"
  const val ACTION_OPEN_SEARCH = "com.aistudio.noteai.action.OPEN_SEARCH"
  const val ACTION_OPEN_ASSISTANT = "com.aistudio.noteai.action.OPEN_ASSISTANT"
  const val ACTION_OPEN_FLASHCARDS = "com.aistudio.noteai.action.OPEN_FLASHCARDS"
  const val ACTION_OPEN_NOTE = "com.aistudio.noteai.action.OPEN_NOTE"
  const val ACTION_OPEN_STICKY = "com.aistudio.noteai.action.OPEN_STICKY"

  // Internal widget broadcast actions
  const val BROADCAST_TOGGLE_CHECKLIST = "com.aistudio.noteai.widget.TOGGLE_CHECKLIST"
  const val BROADCAST_FLIP_FLASHCARD = "com.aistudio.noteai.widget.FLIP_FLASHCARD"
  const val BROADCAST_NEXT_FLASHCARD = "com.aistudio.noteai.widget.NEXT_FLASHCARD"
  const val EXTRA_CHECK_NOTE_ID = "extra_check_note_id"
  const val EXTRA_CHECK_ITEM_INDEX = "extra_check_item_index"

  fun createLaunchIntent(
    context: Context,
    action: String,
    noteId: String? = null,
    stickyId: String? = null,
  ): Intent =
    Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_WIDGET_ACTION, action)
      if (!noteId.isNullOrBlank()) {
        putExtra(EXTRA_OPEN_NOTE_ID, noteId)
      }
      if (!stickyId.isNullOrBlank()) {
        putExtra(EXTRA_OPEN_STICKY_ID, stickyId)
        putExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_BOARD, true)
        putExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_ID, stickyId)
      }
    }
}

object WidgetPrefsStore {
  private const val PREFS_NAME = "noteai_widgets_prefs"
  private const val KEY_PINNED_NOTE_PREFIX = "pinned_note_"
  private const val KEY_PINNED_STICKY_PREFIX = "pinned_sticky_"
  private const val KEY_FC_INDEX_PREFIX = "fc_index_"
  private const val KEY_FC_FLIPPED_PREFIX = "fc_flipped_"
  private const val KEY_FLASHCARDS_JSON = "study_kit_flashcards_json"

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun setPinnedNoteId(context: Context, widgetId: Int, noteId: String) {
    prefs(context).edit().putString("$KEY_PINNED_NOTE_PREFIX$widgetId", noteId).apply()
  }

  fun getPinnedNoteId(context: Context, widgetId: Int): String? =
    prefs(context).getString("$KEY_PINNED_NOTE_PREFIX$widgetId", null)?.takeIf { it.isNotBlank() }

  fun clearPinnedNoteId(context: Context, widgetId: Int) {
    prefs(context).edit().remove("$KEY_PINNED_NOTE_PREFIX$widgetId").apply()
  }

  fun setPinnedStickyId(context: Context, widgetId: Int, stickyId: String) {
    prefs(context).edit().putString("$KEY_PINNED_STICKY_PREFIX$widgetId", stickyId).apply()
  }

  fun getPinnedStickyId(context: Context, widgetId: Int): String? =
    prefs(context).getString("$KEY_PINNED_STICKY_PREFIX$widgetId", null)?.takeIf { it.isNotBlank() }

  fun clearPinnedStickyId(context: Context, widgetId: Int) {
    prefs(context).edit().remove("$KEY_PINNED_STICKY_PREFIX$widgetId").apply()
  }

  fun getFlashcardIndex(context: Context, widgetId: Int): Int =
    prefs(context).getInt("$KEY_FC_INDEX_PREFIX$widgetId", 0).coerceAtLeast(0)

  fun isFlashcardFlipped(context: Context, widgetId: Int): Boolean =
    prefs(context).getBoolean("$KEY_FC_FLIPPED_PREFIX$widgetId", false)

  fun setFlashcardState(context: Context, widgetId: Int, index: Int, flipped: Boolean) {
    prefs(context).edit()
      .putInt("$KEY_FC_INDEX_PREFIX$widgetId", index.coerceAtLeast(0))
      .putBoolean("$KEY_FC_FLIPPED_PREFIX$widgetId", flipped)
      .apply()
  }

  fun clearFlashcardState(context: Context, widgetId: Int) {
    prefs(context).edit()
      .remove("$KEY_FC_INDEX_PREFIX$widgetId")
      .remove("$KEY_FC_FLIPPED_PREFIX$widgetId")
      .apply()
  }

  /**
   * Saves Study Kit flashcards for the Daily Study / Flashcard Recall widget.
   * Callers MUST skip saving when the source note is locked in the Secret Vault.
   */
  fun saveFlashcards(context: Context, cards: List<WidgetFlashcard>, mergeWithExisting: Boolean = true) {
    val cleanNew = cards.filter { it.front.isNotBlank() && it.back.isNotBlank() }
    if (cleanNew.isEmpty()) return
    val finalDeck =
      if (mergeWithExisting) {
        val existing = getFlashcards(context)
        val seen = mutableSetOf<String>()
        val combined = mutableListOf<WidgetFlashcard>()
        cleanNew.forEach { card ->
          if (seen.add(card.front.trim().lowercase())) {
            combined.add(card)
          }
        }
        existing.forEach { card ->
          if (seen.add(card.front.trim().lowercase())) {
            combined.add(card)
          }
        }
        combined.take(60)
      } else {
        val seen = mutableSetOf<String>()
        cleanNew.filter { seen.add(it.front.trim().lowercase()) }.take(60)
      }
    runCatching {
      prefs(context).edit().putString(KEY_FLASHCARDS_JSON, json.encodeToString(finalDeck)).apply()
    }
    NoteAiWidgetManager.refreshFlashcards(context)
  }

  fun getFlashcards(context: Context): List<WidgetFlashcard> {
    val raw = prefs(context).getString(KEY_FLASHCARDS_JSON, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching { json.decodeFromString<List<WidgetFlashcard>>(raw) }.getOrDefault(emptyList())
  }
}

/**
 * Strictly enforces Secret Vault privacy across every Home Screen widget and configuration picker.
 * Any note that is trashed, directly locked, or nested inside a locked parent Section (transitively)
 * is excluded.
 */
object WidgetPrivacyFilter {
  fun lockedCategoryIds(categories: List<CategoryEntity>): Set<Long> {
    val byParent = categories.groupBy { it.parentId }
    val locked = categories.filter { it.isLocked }.map { it.id }.toMutableSet()
    val queue = ArrayDeque(locked)
    while (queue.isNotEmpty()) {
      val current = queue.removeFirst()
      byParent[current].orEmpty().forEach { child ->
        if (locked.add(child.id)) {
          queue.addLast(child.id)
        }
      }
    }
    return locked
  }

  fun filterVisibleNotes(notes: List<NoteEntity>, categories: List<CategoryEntity>): List<NoteEntity> {
    val lockedCats = lockedCategoryIds(categories)
    return notes.filter { note ->
      !note.isTrashed && !note.isLocked && (note.categoryId == null || note.categoryId !in lockedCats)
    }
  }

  fun isNoteVisible(note: NoteEntity?, categories: List<CategoryEntity>): Boolean {
    if (note == null || note.isTrashed || note.isLocked) return false
    val lockedCats = lockedCategoryIds(categories)
    return note.categoryId == null || note.categoryId !in lockedCats
  }

  fun filterVisibleStickyNotes(stickies: List<StickyNoteEntity>): List<StickyNoteEntity> =
    stickies.filter { !it.isTrashed && !it.isLocked }

  fun filterVisibleFlashcards(
    cards: List<WidgetFlashcard>,
    notes: List<NoteEntity>,
    categories: List<CategoryEntity>,
  ): List<WidgetFlashcard> {
    if (cards.isEmpty()) return emptyList()
    val notesById = notes.associateBy { it.id }
    val lockedCats = lockedCategoryIds(categories)
    return cards.filter { card ->
      if (card.sourceNoteId.isBlank()) {
        true
      } else {
        val note = notesById[card.sourceNoteId]
        note != null && !note.isTrashed && !note.isLocked &&
          (note.categoryId == null || note.categoryId !in lockedCats)
      }
    }
  }
}

/**
 * Central refresh & Room auto-observation coordinator for all NoteAI widgets.
 */
object NoteAiWidgetManager {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var observerStarted = false

  @OptIn(FlowPreview::class)
  fun startAutoRefreshObserver(context: Context, database: AppDatabase) {
    if (observerStarted) return
    synchronized(this) {
      if (observerStarted) return
      observerStarted = true
    }
    val appContext = context.applicationContext
    scope.launch {
      combine(
        database.noteDao().observeAllNotes(),
        database.categoryDao().observeAllCategories(),
        database.stickyNoteDao().observeActiveStickyNotes(),
      ) { _, _, _ -> Unit }
        .debounce(350L)
        .collect {
          runCatching { refreshAll(appContext) }
        }
    }
  }

  fun refreshAll(context: Context) {
    val appContext = context.applicationContext
    refreshQuickCapture(appContext)
    refreshPinnedNote(appContext)
    refreshModernSticky(appContext)
    refreshRecentNotes(appContext)
    refreshFlashcards(appContext)
    StickyNoteWidgetProvider.refreshAll(appContext)
  }

  fun refreshQuickCapture(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, QuickCaptureWidgetProvider::class.java))
    if (ids.isEmpty()) return
    QuickCaptureWidgetProvider.updateWidgets(context, mgr, ids)
  }

  fun refreshPinnedNote(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, PinnedNoteWidgetProvider::class.java))
    if (ids.isEmpty()) return
    scope.launch { PinnedNoteWidgetProvider.updateWidgetsInternal(context, mgr, ids) }
  }

  fun refreshModernSticky(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, ModernStickyNoteWidgetProvider::class.java))
    if (ids.isEmpty()) return
    scope.launch { ModernStickyNoteWidgetProvider.updateWidgetsInternal(context, mgr, ids) }
  }

  fun refreshRecentNotes(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, RecentNotesWidgetProvider::class.java))
    if (ids.isEmpty()) return
    scope.launch { RecentNotesWidgetProvider.updateWidgetsInternal(context, mgr, ids) }
  }

  fun refreshFlashcards(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, DailyFlashcardWidgetProvider::class.java))
    if (ids.isEmpty()) return
    scope.launch { DailyFlashcardWidgetProvider.updateWidgetsInternal(context, mgr, ids) }
  }
}
