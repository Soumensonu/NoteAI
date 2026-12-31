package com.example.data.model

import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
enum class MindMapLayoutMode(val label: String) {
  MIND_MAP_RADIAL("Radial"),
  MIND_MAP_LR("Left → Right"),
  FLOWCHART_TB("Flowchart"),
}

@Serializable
enum class MindMapNodeType(val label: String, val isFlowchartShape: Boolean = false) {
  CENTRAL("Central"),
  BRANCH("Branch"),
  PROCESS("Process", isFlowchartShape = true),
  DECISION("Decision", isFlowchartShape = true),
  TERMINAL("Start / End", isFlowchartShape = true),
}

@Serializable
enum class MindMapEdgeStyle(val label: String) {
  CURVED_BEZIER("Curved"),
  STRAIGHT_ARROW("Arrow"),
  DASHED("Dashed"),
}

@Serializable
data class MindMapNode(
  val id: String = UUID.randomUUID().toString(),
  val parentId: String? = null,
  val label: String = "",
  val note: String = "",
  val nodeType: MindMapNodeType = MindMapNodeType.BRANCH,
  val colorPreset: VisualGradientPreset = VisualGradientPreset.CYAN_VIOLET,
  val x: Float = 0f,
  val y: Float = 0f,
  val isCollapsed: Boolean = false,
)

@Serializable
data class MindMapEdge(
  val fromId: String,
  val toId: String,
  val label: String = "",
  val style: MindMapEdgeStyle = MindMapEdgeStyle.CURVED_BEZIER,
)

@Serializable
data class MindMapData(
  val title: String = "Mind Map",
  val layoutMode: MindMapLayoutMode = MindMapLayoutMode.MIND_MAP_RADIAL,
  val nodes: List<MindMapNode> = emptyList(),
  val edges: List<MindMapEdge> = emptyList(),
  val snapToGrid: Boolean = false,
) {
  fun rootNode(): MindMapNode? =
    nodes.firstOrNull { it.nodeType == MindMapNodeType.CENTRAL }
      ?: nodes.firstOrNull { it.parentId == null }
      ?: nodes.firstOrNull()
}

object MindMapEngine {

  private val branchPalette = listOf(
    VisualGradientPreset.CYAN_VIOLET,
    VisualGradientPreset.EMERALD_TEAL,
    VisualGradientPreset.AMBER_ORANGE,
    VisualGradientPreset.ROSE_PURPLE,
    VisualGradientPreset.DARK_SLATE,
  )

  private val relaxedJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun defaultMindMap(
    title: String = "Central Idea",
    layoutMode: MindMapLayoutMode = MindMapLayoutMode.MIND_MAP_RADIAL,
  ): MindMapData {
    if (layoutMode == MindMapLayoutMode.FLOWCHART_TB) return defaultFlowchart(title)
    val rootId = UUID.randomUUID().toString()
    val b1 = UUID.randomUUID().toString()
    val b2 = UUID.randomUUID().toString()
    val b3 = UUID.randomUUID().toString()
    val c1 = UUID.randomUUID().toString()
    val c2 = UUID.randomUUID().toString()
    val nodes = listOf(
      MindMapNode(id = rootId, label = title.ifBlank { "Central Topic" }, nodeType = MindMapNodeType.CENTRAL, colorPreset = VisualGradientPreset.CYAN_VIOLET),
      MindMapNode(id = b1, parentId = rootId, label = "Key Concepts", nodeType = MindMapNodeType.BRANCH, colorPreset = VisualGradientPreset.EMERALD_TEAL),
      MindMapNode(id = c1, parentId = b1, label = "Core Rule", nodeType = MindMapNodeType.BRANCH, colorPreset = VisualGradientPreset.EMERALD_TEAL),
      MindMapNode(id = b2, parentId = rootId, label = "Action Steps", nodeType = MindMapNodeType.BRANCH, colorPreset = VisualGradientPreset.AMBER_ORANGE),
      MindMapNode(id = c2, parentId = b2, label = "Practice Daily", nodeType = MindMapNodeType.BRANCH, colorPreset = VisualGradientPreset.AMBER_ORANGE),
      MindMapNode(id = b3, parentId = rootId, label = "Examples", nodeType = MindMapNodeType.BRANCH, colorPreset = VisualGradientPreset.ROSE_PURPLE),
    )
    val edges = listOf(
      MindMapEdge(rootId, b1, style = MindMapEdgeStyle.CURVED_BEZIER),
      MindMapEdge(b1, c1, style = MindMapEdgeStyle.CURVED_BEZIER),
      MindMapEdge(rootId, b2, style = MindMapEdgeStyle.CURVED_BEZIER),
      MindMapEdge(b2, c2, style = MindMapEdgeStyle.CURVED_BEZIER),
      MindMapEdge(rootId, b3, style = MindMapEdgeStyle.CURVED_BEZIER),
    )
    return autoLayout(MindMapData(title = title.ifBlank { "Mind Map" }, layoutMode = layoutMode, nodes = nodes, edges = edges))
  }

  fun defaultFlowchart(title: String = "Study Process"): MindMapData {
    val startId = UUID.randomUUID().toString()
    val proc1 = UUID.randomUUID().toString()
    val decId = UUID.randomUUID().toString()
    val yesId = UUID.randomUUID().toString()
    val noId = UUID.randomUUID().toString()
    val endId = UUID.randomUUID().toString()
    val nodes = listOf(
      MindMapNode(id = startId, label = "Start", nodeType = MindMapNodeType.TERMINAL, colorPreset = VisualGradientPreset.EMERALD_TEAL),
      MindMapNode(id = proc1, parentId = startId, label = "Read Concept", nodeType = MindMapNodeType.PROCESS, colorPreset = VisualGradientPreset.CYAN_VIOLET),
      MindMapNode(id = decId, parentId = proc1, label = "Understood?", nodeType = MindMapNodeType.DECISION, colorPreset = VisualGradientPreset.AMBER_ORANGE),
      MindMapNode(id = yesId, parentId = decId, label = "Solve Quiz", nodeType = MindMapNodeType.PROCESS, colorPreset = VisualGradientPreset.EMERALD_TEAL),
      MindMapNode(id = noId, parentId = decId, label = "Review Notes", nodeType = MindMapNodeType.PROCESS, colorPreset = VisualGradientPreset.ROSE_PURPLE),
      MindMapNode(id = endId, parentId = yesId, label = "Mastered!", nodeType = MindMapNodeType.TERMINAL, colorPreset = VisualGradientPreset.CYAN_VIOLET),
    )
    val edges = listOf(
      MindMapEdge(startId, proc1, style = MindMapEdgeStyle.STRAIGHT_ARROW),
      MindMapEdge(proc1, decId, style = MindMapEdgeStyle.STRAIGHT_ARROW),
      MindMapEdge(decId, yesId, label = "Yes", style = MindMapEdgeStyle.STRAIGHT_ARROW),
      MindMapEdge(decId, noId, label = "No", style = MindMapEdgeStyle.DASHED),
      MindMapEdge(yesId, endId, style = MindMapEdgeStyle.STRAIGHT_ARROW),
    )
    return autoLayout(MindMapData(title = title.ifBlank { "Flowchart" }, layoutMode = MindMapLayoutMode.FLOWCHART_TB, nodes = nodes, edges = edges))
  }

  fun hiddenDescendantCount(data: MindMapData, nodeId: String): Int {
    val childrenMap = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    var count = 0
    val stack = ArrayDeque<String>()
    childrenMap[nodeId].orEmpty().forEach { stack.add(it.id) }
    while (stack.isNotEmpty()) {
      val cur = stack.removeFirst()
      count++
      childrenMap[cur].orEmpty().forEach { stack.add(it.id) }
    }
    return count
  }

  fun hasChildren(data: MindMapData, nodeId: String): Boolean =
    data.nodes.any { it.parentId == nodeId }

  fun visibleGraph(data: MindMapData): Pair<List<MindMapNode>, List<MindMapEdge>> {
    val byId = data.nodes.associateBy { it.id }
    val hidden = mutableSetOf<String>()
    val childrenMap = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    fun hideSubtree(id: String) {
      childrenMap[id].orEmpty().forEach { child ->
        if (hidden.add(child.id)) hideSubtree(child.id)
      }
    }
    data.nodes.filter { it.isCollapsed }.forEach { hideSubtree(it.id) }
    val visibleNodes = data.nodes.filter { it.id !in hidden }
    val visibleIds = visibleNodes.map { it.id }.toSet()
    val visibleEdges = data.edges.filter { it.fromId in visibleIds && it.toId in visibleIds && byId.containsKey(it.fromId) && byId.containsKey(it.toId) }
    return visibleNodes to visibleEdges
  }

  fun autoLayout(data: MindMapData): MindMapData {
    if (data.nodes.isEmpty()) return data
    val root = data.rootNode() ?: return data
    val childrenMap = data.nodes
      .filter { it.parentId != null && it.parentId != it.id }
      .groupBy { it.parentId!! }

    val coords = mutableMapOf<String, Pair<Float, Float>>()

    fun subtreeWeight(id: String, visited: MutableSet<String> = mutableSetOf()): Int {
      if (!visited.add(id)) return 1
      val kids = childrenMap[id].orEmpty()
      if (kids.isEmpty()) return 1
      return kids.sumOf { subtreeWeight(it.id, visited) }.coerceAtLeast(1)
    }

    when (data.layoutMode) {
      MindMapLayoutMode.MIND_MAP_RADIAL -> {
        coords[root.id] = 0f to 0f
        val topKids = childrenMap[root.id].orEmpty()
        val rightKids = topKids.filterIndexed { i, _ -> i % 2 == 0 }
        val leftKids = topKids.filterIndexed { i, _ -> i % 2 == 1 }

        fun placeSide(sideKids: List<MindMapNode>, dir: Float) {
          val yStep = 104f
          val xStep = 210f
          val totalW = sideKids.sumOf { subtreeWeight(it.id) }.coerceAtLeast(1)
          var cursorY = -((totalW - 1) * yStep) / 2f

          fun layoutRec(node: MindMapNode, depth: Int, startY: Float, spanUnits: Int) {
            val midY = startY + ((spanUnits - 1) * yStep) / 2f
            coords[node.id] = (dir * depth * xStep) to midY
            val kids = childrenMap[node.id].orEmpty()
            var childY = startY
            kids.forEach { k ->
              val kw = subtreeWeight(k.id)
              layoutRec(k, depth + 1, childY, kw)
              childY += kw * yStep
            }
          }

          sideKids.forEach { k ->
            val kw = subtreeWeight(k.id)
            layoutRec(k, 1, cursorY, kw)
            cursorY += kw * yStep
          }
        }
        placeSide(rightKids, 1f)
        placeSide(leftKids, -1f)
      }

      MindMapLayoutMode.MIND_MAP_LR -> {
        val yStep = 104f
        val xStep = 216f
        val totalW = subtreeWeight(root.id).coerceAtLeast(1)
        fun layoutRec(node: MindMapNode, depth: Int, startY: Float, spanUnits: Int) {
          val midY = startY + ((spanUnits - 1) * yStep) / 2f
          coords[node.id] = (depth * xStep) to midY
          val kids = childrenMap[node.id].orEmpty()
          var childY = startY
          kids.forEach { k ->
            val kw = subtreeWeight(k.id)
            layoutRec(k, depth + 1, childY, kw)
            childY += kw * yStep
          }
        }
        layoutRec(root, 0, -((totalW - 1) * yStep) / 2f, totalW)
      }

      MindMapLayoutMode.FLOWCHART_TB -> {
        val xStep = 210f
        val yStep = 132f
        val totalW = subtreeWeight(root.id).coerceAtLeast(1)
        fun layoutRec(node: MindMapNode, depth: Int, startX: Float, spanUnits: Int) {
          val midX = startX + ((spanUnits - 1) * xStep) / 2f
          coords[node.id] = midX to (depth * yStep)
          val kids = childrenMap[node.id].orEmpty()
          var childX = startX
          kids.forEach { k ->
            val kw = subtreeWeight(k.id)
            layoutRec(k, depth + 1, childX, kw)
            childX += kw * xStep
          }
        }
        layoutRec(root, 0, -((totalW - 1) * xStep) / 2f, totalW)
      }
    }

    // Place any disconnected nodes neatly below
    var orphanIdx = 0
    val maxY = (coords.values.maxOfOrNull { it.second } ?: 0f) + 140f
    val placedNodes = data.nodes.map { node ->
      val p = coords[node.id]
      if (p != null) node.copy(x = p.first, y = p.second)
      else {
        val ox = (orphanIdx % 3 - 1) * 200f
        val oy = maxY + (orphanIdx / 3) * 110f
        orphanIdx++
        node.copy(x = ox, y = oy)
      }
    }
    return data.copy(nodes = placedNodes)
  }

  fun addChild(data: MindMapData, parentId: String): Pair<MindMapData, String> {
    val parent = data.nodes.firstOrNull { it.id == parentId } ?: return data to parentId
    val siblingCount = data.nodes.count { it.parentId == parentId }
    val preset = if (parent.nodeType == MindMapNodeType.CENTRAL) {
      branchPalette[siblingCount % branchPalette.size]
    } else parent.colorPreset
    val newType = if (data.layoutMode == MindMapLayoutMode.FLOWCHART_TB) MindMapNodeType.PROCESS else MindMapNodeType.BRANCH
    val edgeStyle = if (data.layoutMode == MindMapLayoutMode.FLOWCHART_TB) MindMapEdgeStyle.STRAIGHT_ARROW else MindMapEdgeStyle.CURVED_BEZIER
    val newId = UUID.randomUUID().toString()
    val child = MindMapNode(
      id = newId,
      parentId = parentId,
      label = "New Node",
      nodeType = newType,
      colorPreset = preset,
      x = parent.x + 190f,
      y = parent.y + siblingCount * 84f,
    )
    val edgeLabel = if (parent.nodeType == MindMapNodeType.DECISION) {
      if (siblingCount == 0) "Yes" else if (siblingCount == 1) "No" else ""
    } else ""
    val next = data.copy(
      nodes = data.nodes.map { if (it.id == parentId) it.copy(isCollapsed = false) else it } + child,
      edges = data.edges + MindMapEdge(fromId = parentId, toId = newId, label = edgeLabel, style = edgeStyle),
    )
    return autoLayout(next) to newId
  }

  fun addSibling(data: MindMapData, nodeId: String): Pair<MindMapData, String> {
    val node = data.nodes.firstOrNull { it.id == nodeId } ?: return data to nodeId
    val parentId = node.parentId ?: return addChild(data, nodeId)
    return addChild(data, parentId)
  }

  fun toggleCollapse(data: MindMapData, nodeId: String): MindMapData =
    data.copy(nodes = data.nodes.map { if (it.id == nodeId) it.copy(isCollapsed = !it.isCollapsed) else it })

  fun deleteNodeCascade(data: MindMapData, nodeId: String): MindMapData {
    val root = data.rootNode()
    if (root?.id == nodeId) return data
    val childrenMap = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    val toRemove = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.add(nodeId)
    while (stack.isNotEmpty()) {
      val cur = stack.removeFirst()
      if (toRemove.add(cur)) {
        childrenMap[cur].orEmpty().forEach { stack.add(it.id) }
      }
    }
    val next = data.copy(
      nodes = data.nodes.filterNot { it.id in toRemove },
      edges = data.edges.filterNot { it.fromId in toRemove || it.toId in toRemove },
    )
    return autoLayout(next)
  }

  fun snapCoord(value: Float, enabled: Boolean, gridPx: Float = 24f): Float =
    if (!enabled) value else (value / gridPx).roundToInt() * gridPx

  /**
   * Auto-generates an interactive Mind Map directly from a Rich Page's headings (H1–H3)
   * and bullet/numbered/todo lists while leaving the original page content untouched.
   */
  fun fromRichPageHeadingsAndBullets(title: String, doc: RichPageDocument): MindMapData {
    val rootId = UUID.randomUUID().toString()
    val nodes = mutableListOf(
      MindMapNode(
        id = rootId,
        label = title.ifBlank { "Page Outline" }.take(44),
        nodeType = MindMapNodeType.CENTRAL,
        colorPreset = VisualGradientPreset.CYAN_VIOLET,
      )
    )
    val edges = mutableListOf<MindMapEdge>()
    var h1Id: String? = null
    var h2Id: String? = null
    var h3Id: String? = null
    var colorIdx = 0

    fun addNode(parentId: String, label: String, levelColor: VisualGradientPreset? = null): String {
      val id = UUID.randomUUID().toString()
      val preset = levelColor ?: branchPalette[colorIdx++ % branchPalette.size]
      nodes.add(
        MindMapNode(
          id = id,
          parentId = parentId,
          label = label.trim().take(48),
          nodeType = MindMapNodeType.BRANCH,
          colorPreset = preset,
        )
      )
      edges.add(MindMapEdge(fromId = parentId, toId = id, style = MindMapEdgeStyle.CURVED_BEZIER))
      return id
    }

    doc.blocks.forEach { block ->
      val text = block.text.trim()
      if (text.isBlank()) return@forEach
      when (block.type) {
        RichBlockType.H1, RichBlockType.TOGGLE_H1 -> {
          h1Id = addNode(rootId, text)
          h2Id = null
          h3Id = null
        }
        RichBlockType.H2, RichBlockType.TOGGLE_H2 -> {
          val parent = h1Id ?: rootId
          val parentColor = nodes.firstOrNull { it.id == parent }?.colorPreset
          h2Id = addNode(parent, text, if (parent == rootId) null else parentColor)
          h3Id = null
        }
        RichBlockType.H3, RichBlockType.TOGGLE_H3 -> {
          val parent = h2Id ?: h1Id ?: rootId
          val parentColor = nodes.firstOrNull { it.id == parent }?.colorPreset
          h3Id = addNode(parent, text, if (parent == rootId) null else parentColor)
        }
        RichBlockType.BULLET, RichBlockType.NUMBERED, RichBlockType.TODO -> {
          val parent = h3Id ?: h2Id ?: h1Id ?: rootId
          val parentColor = nodes.firstOrNull { it.id == parent }?.colorPreset
          if (nodes.size < 40) {
            addNode(parent, text, if (parent == rootId) null else parentColor)
          }
        }
        else -> Unit
      }
    }

    // Fallback when a page only has plain paragraphs
    if (nodes.size == 1) {
      doc.blocks
        .filter { it.type in setOf(RichBlockType.TEXT, RichBlockType.CALLOUT, RichBlockType.QUOTE) && it.text.isNotBlank() }
        .take(6)
        .forEach { blk ->
          addNode(rootId, blk.text.lineSequence().firstOrNull().orEmpty().take(42))
        }
    }

    if (nodes.size == 1) {
      return defaultMindMap(title = title.ifBlank { "Mind Map" })
    }

    return autoLayout(
      MindMapData(
        title = title.ifBlank { "Page Mind Map" },
        layoutMode = MindMapLayoutMode.MIND_MAP_RADIAL,
        nodes = nodes,
        edges = edges,
      )
    )
  }

  /**
   * Parses AI-generated Mind Map output cleanly whether Gemini returns strict JSON
   * (with or without ```json fences) or falls back to an indented Markdown bullet outline.
   */
  fun parseAiOutput(
    fallbackTitle: String,
    raw: String,
    preferredMode: MindMapLayoutMode = MindMapLayoutMode.MIND_MAP_RADIAL,
  ): MindMapData {
    val cleaned = raw.trim()
      .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
      .removeSuffix("```").trim()

    // 1. Try JSON payload
    val jsonStart = cleaned.indexOf('{')
    val jsonEnd = cleaned.lastIndexOf('}')
    if (jsonStart >= 0 && jsonEnd > jsonStart) {
      val candidate = cleaned.substring(jsonStart, jsonEnd + 1)
      runCatching {
        val obj = relaxedJson.parseToJsonElement(candidate).jsonObject
        val title = obj["title"]?.jsonPrimitive?.content ?: fallbackTitle
        val rawNodes = obj["nodes"]?.jsonArray ?: return@runCatching null
        val nodes = rawNodes.mapIndexedNotNull { idx, elem ->
          val o = elem.jsonObject
          val id = o["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "n$idx"
          val label = o["label"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
          val parentId = o["parentId"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
          val nt = runCatching { MindMapNodeType.valueOf(o["nodeType"]?.jsonPrimitive?.content ?: "") }
            .getOrDefault(if (parentId == null && idx == 0) MindMapNodeType.CENTRAL else MindMapNodeType.BRANCH)
          val cp = branchPalette[idx % branchPalette.size]
          MindMapNode(id = id, parentId = parentId, label = label.take(52), nodeType = nt, colorPreset = cp)
        }
        if (nodes.size >= 2) {
          val validIds = nodes.map { it.id }.toSet()
          val rawEdges = obj["edges"]?.jsonArray
          val edges = if (rawEdges != null && rawEdges.isNotEmpty()) {
            rawEdges.mapNotNull { e ->
              val eo = e.jsonObject
              val from = eo["fromId"]?.jsonPrimitive?.content ?: return@mapNotNull null
              val to = eo["toId"]?.jsonPrimitive?.content ?: return@mapNotNull null
              if (from !in validIds || to !in validIds) return@mapNotNull null
              val lbl = eo["label"]?.jsonPrimitive?.content.orEmpty()
              val st = if (preferredMode == MindMapLayoutMode.FLOWCHART_TB) MindMapEdgeStyle.STRAIGHT_ARROW else MindMapEdgeStyle.CURVED_BEZIER
              MindMapEdge(fromId = from, toId = to, label = lbl, style = st)
            }
          } else {
            nodes.mapNotNull { n ->
              n.parentId?.takeIf { it in validIds }?.let { pid ->
                MindMapEdge(pid, n.id, style = if (preferredMode == MindMapLayoutMode.FLOWCHART_TB) MindMapEdgeStyle.STRAIGHT_ARROW else MindMapEdgeStyle.CURVED_BEZIER)
              }
            }
          }
          return autoLayout(MindMapData(title = title, layoutMode = preferredMode, nodes = nodes, edges = edges))
        }
        null
      }.getOrNull()?.let { return it }
    }

    // 2. Resilient Markdown bullet outline fallback
    val rootId = UUID.randomUUID().toString()
    val nodes = mutableListOf(MindMapNode(id = rootId, label = fallbackTitle.ifBlank { "AI Mind Map" }.take(44), nodeType = MindMapNodeType.CENTRAL))
    val edges = mutableListOf<MindMapEdge>()
    val stack = mutableListOf(-1 to rootId)
    var colorIdx = 0
    raw.lineSequence().forEach { line ->
      if (nodes.size >= 30) return@forEach
      val m = Regex("^(\\s*)(?:[-*•]|\\d+\\.)\\s+(.+)$").find(line) ?: return@forEach
      val indent = m.groupValues[1].length
      val text = m.groupValues[2].replace("**", "").trim().take(48)
      if (text.isBlank()) return@forEach
      while (stack.size > 1 && stack.last().first >= indent) stack.removeAt(stack.lastIndex)
      val parentId = stack.last().second
      val id = UUID.randomUUID().toString()
      val preset = if (parentId == rootId) branchPalette[colorIdx++ % branchPalette.size]
      else nodes.firstOrNull { it.id == parentId }?.colorPreset ?: VisualGradientPreset.CYAN_VIOLET
      nodes.add(MindMapNode(id = id, parentId = parentId, label = text, nodeType = MindMapNodeType.BRANCH, colorPreset = preset))
      edges.add(MindMapEdge(parentId, id, style = if (preferredMode == MindMapLayoutMode.FLOWCHART_TB) MindMapEdgeStyle.STRAIGHT_ARROW else MindMapEdgeStyle.CURVED_BEZIER))
      stack.add(indent to id)
    }
    return if (nodes.size >= 2) autoLayout(MindMapData(title = fallbackTitle, layoutMode = preferredMode, nodes = nodes, edges = edges))
    else defaultMindMap(fallbackTitle, preferredMode)
  }

  fun toPlainText(data: MindMapData): String = buildString {
    appendLine("${data.title} (${data.layoutMode.label})")
    val root = data.rootNode() ?: return@buildString
    val kids = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    val visited = mutableSetOf<String>()
    fun walk(node: MindMapNode, depth: Int) {
      if (!visited.add(node.id)) return
      val indent = "  ".repeat(depth)
      val edgeLbl = data.edges.firstOrNull { it.toId == node.id && it.label.isNotBlank() }?.label
      val prefix = if (depth == 0) "• " else if (edgeLbl != null) "↳ [$edgeLbl] " else "↳ "
      appendLine("$indent$prefix${node.label}")
      if (node.note.isNotBlank()) appendLine("$indent    ${node.note}")
      kids[node.id].orEmpty().forEach { walk(it, depth + 1) }
    }
    walk(root, 0)
  }.trim()

  fun toMarkdown(data: MindMapData): String = buildString {
    appendLine("### ${data.title} _(${data.layoutMode.label})_")
    val root = data.rootNode() ?: return@buildString
    val kids = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    val visited = mutableSetOf<String>()
    fun walk(node: MindMapNode, depth: Int) {
      if (!visited.add(node.id)) return
      val indent = "  ".repeat(depth)
      val edgeLbl = data.edges.firstOrNull { it.toId == node.id && it.label.isNotBlank() }?.label
      val tag = if (edgeLbl != null) "_($edgeLbl)_ " else ""
      appendLine("$indent- $tag**${node.label}**${if (node.note.isNotBlank()) " — ${node.note}" else ""}")
      kids[node.id].orEmpty().forEach { walk(it, depth + 1) }
    }
    walk(root, 0)
  }.trim()

  fun toHtml(data: MindMapData, escape: (String) -> String): String = buildString {
    appendLine("<div class=\"callout\" style=\"border-left:4px solid #06B6D4;margin:10pt 0;padding:10pt 12pt;\">")
    appendLine("<strong>${escape(data.title)}</strong> <em style=\"font-size:9pt;color:#64748B;\">(${escape(data.layoutMode.label)})</em>")
    val root = data.rootNode()
    val kids = data.nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
    val visited = mutableSetOf<String>()
    fun walk(node: MindMapNode) {
      if (!visited.add(node.id)) return
      val edgeLbl = data.edges.firstOrNull { it.toId == node.id && it.label.isNotBlank() }?.label
      append("<li>")
      if (edgeLbl != null) append("<em>[${escape(edgeLbl)}]</em> ")
      append("<strong>${escape(node.label)}</strong>")
      if (node.note.isNotBlank()) append(" — ${escape(node.note)}")
      val children = kids[node.id].orEmpty()
      if (children.isNotEmpty()) {
        append("<ul>")
        children.forEach { walk(it) }
        append("</ul>")
      }
      appendLine("</li>")
    }
    if (root != null) {
      appendLine("<ul>")
      walk(root)
      appendLine("</ul>")
    }
    appendLine("</div>")
  }
}
