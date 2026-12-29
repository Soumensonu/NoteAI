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
    displayName = "Pen",
    defaultSize = 5.5f,
    defaultEpsilon = 0.1f,
    minSize = 1.5f,
    maxSize = 20f,
    alpha = 1f,
  ),
  MARKER(
    displayName = "Marker",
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
    displayName = "Dashed",
    defaultSize = 5f,
    defaultEpsilon = 0.1f,
    minSize = 2f,
    maxSize = 18f,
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
 * Filter chips displayed underneath the Home search bar.
 */
enum class SearchFilter(val label: String) {
  ALL("All"),
  NOTES("Notes"),
  CATEGORIES("Categories"),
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
 * Rich note model (schema v2) displayed across Home, Category Detail, Notebooks, and Canvas.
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
  val audioPath: String?,
  val pdfUriPath: String? = null,
  val syncStatus: SyncStatus,
  val createdAt: Long,
  val updatedAt: Long,
  val tags: List<TagItem> = emptyList(),
)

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

val SuggestedTagNames = listOf("Important", "To-Do", "Idea", "Exam", "Meeting", "Research")
