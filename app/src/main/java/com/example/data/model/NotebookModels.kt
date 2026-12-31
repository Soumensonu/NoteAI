package com.example.data.model

import kotlinx.serialization.Serializable

/**
 * Available paper backgrounds rendered beneath the ink layers.
 */
@Serializable
enum class PaperTemplate(val displayName: String, val shortLabel: String) {
  BLANK("Blank", "Blank"),
  RULED("Ruled", "Ruled"),
  GRID("Grid", "Grid"),
  DOT_GRID("Dot-Grid", "Dots");

  companion object {
    fun fromNameOrDefault(raw: String?): PaperTemplate =
      entries.firstOrNull { it.name == raw } ?: DOT_GRID
  }
}

/**
 * Cloud synchronization state exposed on note cards and in the canvas header.
 */
@Serializable
enum class SyncStatus(val displayLabel: String) {
  LOCAL("Local"),
  PENDING("Pending"),
  SYNCED("Synced"),
  OFFLINE("Offline");

  companion object {
    fun fromNameOrDefault(raw: String?): SyncStatus =
      entries.firstOrNull { it.name == raw } ?: LOCAL
  }
}

/**
 * Built-in drawing tools supported by the NoteAI toolbar.
 *
 * All tools map onto official Jetpack Ink [androidx.ink.brush.StockBrushes] families.
 */
@Serializable
enum class InkTool(
  val displayName: String,
  val defaultSize: Float,
  val defaultEpsilon: Float,
  val minSize: Float,
  val maxSize: Float,
  val alpha: Float,
) {
  PRESSURE_PEN(
    displayName = "Ballpoint Pen",
    defaultSize = 5.5f,
    defaultEpsilon = 0.1f,
    minSize = 1.5f,
    maxSize = 20f,
    alpha = 1f,
  ),
  MARKER(
    displayName = "Brush",
    defaultSize = 10f,
    defaultEpsilon = 0.1f,
    minSize = 3f,
    maxSize = 32f,
    alpha = 1f,
  ),
  HIGHLIGHTER(
    displayName = "Highlighter",
    defaultSize = 26f,
    defaultEpsilon = 0.1f,
    minSize = 12f,
    maxSize = 56f,
    alpha = 0.32f,
  ),
  DASHED_LINE(
    displayName = "Dashed Line",
    defaultSize = 5f,
    defaultEpsilon = 0.1f,
    minSize = 2f,
    maxSize = 18f,
    alpha = 1f,
  ),
  CALLIGRAPHY(
    displayName = "Fountain / Calligraphy",
    defaultSize = 6.5f,
    defaultEpsilon = 0.08f,
    minSize = 2f,
    maxSize = 24f,
    alpha = 1f,
  ),
  PENCIL(
    displayName = "Pencil",
    defaultSize = 2.6f,
    defaultEpsilon = 0.01f,
    minSize = 0.8f,
    maxSize = 10f,
    alpha = 0.68f,
  );

  companion object {
    fun fromNameOrDefault(raw: String?): InkTool =
      entries.firstOrNull { it.name == raw } ?: PRESSURE_PEN
  }
}

/**
 * Saved quick-favorite pen preset displayed inside the collapsible floating Pen Box.
 */
@Serializable
data class FavoritePenPreset(
  val id: String = java.util.UUID.randomUUID().toString(),
  val tool: InkTool = InkTool.PRESSURE_PEN,
  val colorArgb: Int = 0xFF0EA5E9.toInt(),
  val size: Float = 5.5f,
  val stabilization: Float = 0.25f,
  val label: String = "",
) {
  companion object {
    fun defaults(): List<FavoritePenPreset> = listOf(
      FavoritePenPreset(
        id = "default_cyan_pen",
        tool = InkTool.PRESSURE_PEN,
        colorArgb = 0xFF0EA5E9.toInt(),
        size = 5.0f,
        stabilization = 0.30f,
        label = "Cyan Pen",
      ),
      FavoritePenPreset(
        id = "default_fountain_ink",
        tool = InkTool.CALLIGRAPHY,
        colorArgb = 0xFF0F172A.toInt(),
        size = 6.5f,
        stabilization = 0.45f,
        label = "Fountain",
      ),
      FavoritePenPreset(
        id = "default_violet_hl",
        tool = InkTool.HIGHLIGHTER,
        colorArgb = 0xFFA78BFA.toInt(),
        size = 24.0f,
        stabilization = 0.35f,
        label = "Highlighter",
      ),
    )
  }
}

/**
 * App-wide theme preference stored locally in DataStore.
 */
enum class AppThemeMode(val displayName: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark");

  companion object {
    fun fromNameOrDefault(raw: String?): AppThemeMode =
      entries.firstOrNull { it.name == raw } ?: SYSTEM
  }
}

/**
 * Global UI text scale multiplier persisted in DataStore.
 */
enum class AppTextScale(val displayName: String, val multiplier: Float) {
  SMALL("Small", 0.90f),
  NORMAL("Default", 1.00f),
  LARGE("Large", 1.15f),
  XLARGE("Extra Large", 1.28f);

  companion object {
    fun fromNameOrDefault(raw: String?): AppTextScale =
      entries.firstOrNull { it.name == raw } ?: NORMAL
  }
}

/**
 * Interactive checklist item stored as JSON inside a Note or Sticky Note.
 */
@Serializable
data class ChecklistItem(
  val id: String = java.util.UUID.randomUUID().toString(),
  val text: String = "",
  val isChecked: Boolean = false,
)

/**
 * Palette presets for Sticky Notes (tailored for both light pastel and dark-glass modes).
 */
enum class StickyNoteColor(
  val displayName: String,
  val lightHex: Long,
  val darkHex: Long,
  val accentHex: Long,
) {
  YELLOW("Sunbeam", 0xFFFFF3B0, 0xFF3A3114, 0xFFFACC15),
  CYAN("Sky Cyan", 0xFFCFFAFE, 0xFF0E2F3D, 0xFF22D3EE),
  LAVENDER("Lavender", 0xFFEDE9FE, 0xFF281F44, 0xFFA78BFA),
  MINT("Mint", 0xFFD1FAE5, 0xFF103227, 0xFF34D399),
  CORAL("Coral", 0xFFFFE4E6, 0xFF3B1D24, 0xFFFB7185),
  SLATE("Slate Glass", 0xFFE2E8F0, 0xFF1A2233, 0xFF94A3B8);

  companion object {
    fun fromKeyOrDefault(raw: String?): StickyNoteColor =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: YELLOW
  }
}

/**
 * Domain model for Sticky Notes Board and Home Screen Sticky Note Widget.
 */
data class StickyNoteItem(
  val id: String,
  val title: String,
  val content: String,
  val checklistJson: String = "[]",
  val color: StickyNoteColor = StickyNoteColor.YELLOW,
  val isPinned: Boolean = false,
  val sortOrder: Int = 0,
  val reminderAt: Long? = null,
  val isTrashed: Boolean = false,
  val trashedAt: Long? = null,
  val isWidgetPinned: Boolean = false,
  val isLocked: Boolean = false,
  val createdAt: Long,
  val updatedAt: Long,
)

/**
 * Starter templates for one-tap rich note creation.
 */
enum class StarterTemplate(
  val displayName: String,
  val defaultTitle: String,
  val paperTemplate: PaperTemplate,
  val defaultCoverHex: String,
  val bodyText: String,
  val checklistItems: List<String>,
  val defaultTags: List<String>,
) {
  BLANK(
    displayName = "Blank",
    defaultTitle = "",
    paperTemplate = PaperTemplate.DOT_GRID,
    defaultCoverHex = "#1D3557",
    bodyText = "",
    checklistItems = emptyList(),
    defaultTags = emptyList(),
  ),
  DAILY_JOURNAL(
    displayName = "Daily Journal",
    defaultTitle = "Daily Journal",
    paperTemplate = PaperTemplate.RULED,
    defaultCoverHex = "#7C3AED",
    bodyText = "Mood:\n\nHighlights of today:\n\nWhat I'm grateful for:\n\nTomorrow's focus:\n",
    checklistItems = listOf("Morning intention", "Deep work block", "Evening reflection"),
    defaultTags = listOf("Journal"),
  ),
  MEETING_NOTES(
    displayName = "Meeting Notes",
    defaultTitle = "Meeting Notes",
    paperTemplate = PaperTemplate.RULED,
    defaultCoverHex = "#0EA5E9",
    bodyText = "Attendees:\n\nAgenda:\n\nKey Decisions:\n\nNotes:\n",
    checklistItems = listOf("Share recap", "Follow up on action items"),
    defaultTags = listOf("Meeting"),
  ),
  SHOPPING_TODO(
    displayName = "Shopping / To-Do",
    defaultTitle = "Shopping List",
    paperTemplate = PaperTemplate.DOT_GRID,
    defaultCoverHex = "#10B981",
    bodyText = "Quick reminders:\n",
    checklistItems = listOf("Milk & eggs", "Fresh produce", "Bread", "Coffee"),
    defaultTags = listOf("To-Do"),
  ),
  STUDY_NOTES(
    displayName = "Study Notes",
    defaultTitle = "Study Notes",
    paperTemplate = PaperTemplate.GRID,
    defaultCoverHex = "#F59E0B",
    bodyText = "Topic:\n\nCore Concepts:\n\nQuestions to Review:\n\nSummary:\n",
    checklistItems = listOf("Review key formulas", "Create recall tapes", "Practice quiz"),
    defaultTags = listOf("Exam"),
  ),
  IDEA_BRAINSTORM(
    displayName = "Idea Brainstorm",
    defaultTitle = "Idea Brainstorm",
    paperTemplate = PaperTemplate.DOT_GRID,
    defaultCoverHex = "#EC4899",
    bodyText = "Big Idea:\n\nWhy it matters:\n\nRough outline:\n\nRisks & Questions:\n",
    checklistItems = listOf("Sketch concept", "Research references", "Build quick prototype"),
    defaultTags = listOf("Idea"),
  ),
}

/**
 * Serialization helpers for ChecklistItem lists and attached image file paths.
 */
object NoteContentJsonHelper {
  private val json = kotlinx.serialization.json.Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun parseChecklist(raw: String?): List<ChecklistItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { json.decodeFromString<List<ChecklistItem>>(raw) }.getOrDefault(emptyList())
  }

  fun encodeChecklist(items: List<ChecklistItem>): String =
    runCatching { json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ChecklistItem.serializer()), items) }
      .getOrDefault("[]")

  fun parseImagePaths(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), raw)
    }.getOrDefault(emptyList())
  }

  fun encodeImagePaths(paths: List<String>): String =
    runCatching {
      json.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), paths)
    }.getOrDefault("[]")

  private val wikiLinkRegex = Regex("\\[\\[([^\\[\\]]{1,120})\\]\\]")

  /** Extracts unique `[[Note Title]]` targets from body text. */
  fun extractWikiLinkTitles(text: String): List<String> =
    wikiLinkRegex.findAll(text)
      .map { it.groupValues[1].trim() }
      .filter { it.isNotEmpty() }
      .distinctBy { it.lowercase() }
      .toList()
}

/**
 * Filter chips displayed underneath the Home search bar.
 */
enum class SearchFilter(val label: String) {
  ALL("All"),
  NOTES("Notes"),
  CATEGORIES("Folders"),
  TAGS("Tags"),
  PINNED("Pinned"),
}

/**
 * Self-referencing hierarchical category model.
 */
data class CategoryItem(
  val id: Long,
  val parentId: Long?,
  val name: String,
  val colorHex: String,
  val icon: String,
  val isPinned: Boolean,
  val pinOrder: Int,
  val isLocked: Boolean = false,
  val createdAt: Long,
)

/**
 * Cross-category tag model.
 */
data class TagItem(
  val id: Long,
  val name: String,
)

/**
 * Directional internal hyperlink between notes (powers outgoing links & backlinks).
 */
data class NoteLinkItem(
  val id: Long,
  val sourceNoteId: String,
  val targetNoteId: String,
  val label: String,
  val createdAt: Long,
)

/**
 * Rich note model (schema v5) displayed across Home, Category Detail, Notebooks, and Canvas.
 */
data class NoteItem(
  val id: String,
  val title: String,
  val template: PaperTemplate,
  val categoryId: Long?,
  val coverColor: String,
  val isPinned: Boolean,
  val pinOrder: Int,
  val ocrText: String,
  val bodyText: String = "",
  val checklistJson: String = "[]",
  val audioPath: String?,
  val pdfUriPath: String? = null,
  val imagePathsJson: String = "[]",
  val isTrashed: Boolean = false,
  val trashedAt: Long? = null,
  val reminderAt: Long? = null,
  val isLocked: Boolean = false,
  val noteType: NoteType = NoteType.STANDARD,
  val parentNoteId: String? = null,
  val richPageJson: String = "",
  val syncStatus: SyncStatus,
  val createdAt: Long,
  val updatedAt: Long,
  val tags: List<TagItem> = emptyList(),
) {
  val isRichPage: Boolean get() = noteType == NoteType.RICH_PAGE
}


/**
 * Unified item displayed in the Home "Pinned" horizontal carousel.
 */
sealed interface PinnedEntry {
  val stableKey: String
  val title: String
  val accentHex: String
  val pinOrder: Int

  data class CategoryEntry(val category: CategoryItem, val noteCount: Int) : PinnedEntry {
    override val stableKey: String = "cat_${category.id}"
    override val title: String = category.name
    override val accentHex: String = category.colorHex
    override val pinOrder: Int = category.pinOrder
  }

  data class NoteEntry(val note: NoteItem) : PinnedEntry {
    override val stableKey: String = "note_${note.id}"
    override val title: String = note.title
    override val accentHex: String = note.coverColor
    override val pinOrder: Int = note.pinOrder
  }
}

/**
 * Recursive node for rendering the expandable Categories & Notebooks tree.
 */
data class CategoryTreeNode(
  val category: CategoryItem,
  val depth: Int,
  val directNotes: List<NoteItem>,
  val totalNoteCount: Int,
  val children: List<CategoryTreeNode>,
)

data class CategoryDeletionImpact(
  val subcategoryCount: Int,
  val affectedNoteCount: Int,
)

object CategoryHierarchyHelper {

  fun buildTree(
    categories: List<CategoryItem>,
    notes: List<NoteItem>,
  ): List<CategoryTreeNode> {
    val notesByCategory = notes.groupBy { it.categoryId }
    val childrenByParent = categories.groupBy { it.parentId }

    fun buildNode(category: CategoryItem, depth: Int, visited: Set<Long>): CategoryTreeNode {
      if (category.id in visited) {
        val direct = notesByCategory[category.id].orEmpty()
        return CategoryTreeNode(category, depth, direct, direct.size, emptyList())
      }
      val nextVisited = visited + category.id
      val childCategories =
        childrenByParent[category.id]
          .orEmpty()
          .sortedBy { it.name.lowercase() }
      val childNodes = childCategories.map { buildNode(it, depth + 1, nextVisited) }
      val direct = notesByCategory[category.id].orEmpty()
      val total = direct.size + childNodes.sumOf { it.totalNoteCount }
      return CategoryTreeNode(
        category = category,
        depth = depth,
        directNotes = direct,
        totalNoteCount = total,
        children = childNodes,
      )
    }

    val validIds = categories.map { it.id }.toSet()
    val roots =
      categories
        .filter { it.parentId == null || it.parentId !in validIds }
        .sortedBy { it.name.lowercase() }

    return roots.map { buildNode(it, 0, emptySet()) }
  }

  /**
   * Builds breadcrumb path from Root → ... → [categoryId].
   */
  fun breadcrumbPath(categoryId: Long, categories: List<CategoryItem>): List<CategoryItem> {
    val byId = categories.associateBy { it.id }
    val path = mutableListOf<CategoryItem>()
    val visited = mutableSetOf<Long>()
    var current: CategoryItem? = byId[categoryId]
    while (current != null && visited.add(current.id)) {
      path.add(current)
      current = current.parentId?.let { byId[it] }
    }
    return path.reversed()
  }

  /**
   * Returns [rootId] plus all descendant category IDs (safe against cycles).
   */
  fun collectSelfAndDescendantIds(
    rootId: Long,
    categories: List<CategoryItem>,
  ): Set<Long> {
    val childrenByParent = categories.groupBy { it.parentId }
    val collected = mutableSetOf<Long>()
    val queue = ArrayDeque<Long>()
    queue.add(rootId)
    while (queue.isNotEmpty()) {
      val id = queue.removeFirst()
      if (!collected.add(id)) continue
      childrenByParent[id].orEmpty().forEach { child -> queue.add(child.id) }
    }
    return collected
  }

  fun flattenWithDepth(nodes: List<CategoryTreeNode>): List<Pair<CategoryItem, Int>> {
    val out = mutableListOf<Pair<CategoryItem, Int>>()
    fun visit(node: CategoryTreeNode) {
      out.add(node.category to node.depth)
      node.children.forEach(::visit)
    }
    nodes.forEach(::visit)
    return out
  }
}

val SuggestedTagNames = listOf("Meeting", "To-Do", "Important", "Idea", "Exam", "Research")
