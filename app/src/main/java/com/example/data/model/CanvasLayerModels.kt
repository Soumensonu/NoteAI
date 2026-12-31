package com.example.data.model

import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class CanvasLayerKind {
  TAPE,
  INK,
  MEDIA,
}

@Serializable
data class CanvasLayerMeta(
  val id: String,
  val name: String,
  val kind: CanvasLayerKind,
  val isVisible: Boolean = true,
  val isLocked: Boolean = false,
  val opacity: Float = 1f,
  val isCustom: Boolean = false,
) {
  companion object {
    const val DEFAULT_TAPE_LAYER_ID = "layer_tape"
    const val DEFAULT_INK_LAYER_ID = "layer_ink"
    const val DEFAULT_MEDIA_LAYER_ID = "layer_media"

    fun defaultLayers(): List<CanvasLayerMeta> =
      listOf(
        CanvasLayerMeta(
          id = DEFAULT_TAPE_LAYER_ID,
          name = "Recall Tape",
          kind = CanvasLayerKind.TAPE,
          isVisible = true,
          isLocked = false,
          opacity = 1f,
          isCustom = false,
        ),
        CanvasLayerMeta(
          id = DEFAULT_INK_LAYER_ID,
          name = "Annotations / Ink",
          kind = CanvasLayerKind.INK,
          isVisible = true,
          isLocked = false,
          opacity = 1f,
          isCustom = false,
        ),
        CanvasLayerMeta(
          id = DEFAULT_MEDIA_LAYER_ID,
          name = "Text & Images",
          kind = CanvasLayerKind.MEDIA,
          isVisible = true,
          isLocked = false,
          opacity = 1f,
          isCustom = false,
        ),
      )
  }
}

@Serializable
data class CanvasTextBoxItem(
  val id: String = UUID.randomUUID().toString(),
  val x: Float = 120f,
  val y: Float = 360f,
  val width: Float = 520f,
  val height: Float = 180f,
  val text: String = "",
  val fontSizeSp: Float = 17f,
  val colorHex: String = "#0F172A",
  val isBold: Boolean = false,
  val isHighlighted: Boolean = false,
  val highlightColorHex: String = "#FEF08A",
  val layerId: String = CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
)

@Serializable
data class CanvasImageItem(
  val id: String = UUID.randomUUID().toString(),
  val imagePath: String,
  val x: Float = 120f,
  val y: Float = 360f,
  val width: Float = 460f,
  val height: Float = 360f,
  val behindInk: Boolean = false,
  val layerId: String = CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
)

@Serializable
enum class ShapeFillStyle(val label: String) {
  SOLID("Solid"),
  GRADIENT("Gradient"),
  TRANSPARENT("None"),
}

@Serializable
enum class ShapeBorderStyle(val label: String) {
  SOLID("Solid"),
  DASHED("Dashed"),
  NONE("None"),
}

@Serializable
enum class ShapeGradientPreset(
  val label: String,
  val startHex: String,
  val endHex: String,
  val accentHex: String,
) {
  CYAN_VIOLET("Cyan–Violet", "#06B6D4", "#8B5CF6", "#22D3EE"),
  AMBER_ORANGE("Amber–Orange", "#F59E0B", "#EA580C", "#F59E0B"),
  EMERALD_TEAL("Emerald–Teal", "#10B981", "#0D9488", "#10B981"),
  ROSE_PURPLE("Rose–Purple", "#F43F5E", "#9333EA", "#FB7185"),
  DARK_SLATE("Dark Slate", "#334155", "#0F172A", "#64748B"),
}

@Serializable
enum class ConnectorArrowMode(val label: String) {
  END("End"),
  START("Start"),
  BOTH("Both"),
  NONE("None"),
}

@Serializable
enum class CanvasShapeKind(
  val displayName: String,
  val isInfographic: Boolean = false,
  val isMindMapStamp: Boolean = false,
) {
  LINE("Line"),
  ARROW("Arrow"),
  RECTANGLE("Rect"),
  OVAL("Oval"),
  TRIANGLE("Triangle"),
  DIAMOND("Diamond"),
  STAR("Star"),
  GRADIENT_BOX("Gradient Box", isInfographic = true),
  PILL_CARD("Pill Card", isInfographic = true),
  DASHED_BOX("Dashed Box", isInfographic = true),
  DASHED_CIRCLE("Dashed Circle", isInfographic = true),
  BOX_3D("3D Box", isInfographic = true),
  CYLINDER_3D("3D Cylinder", isInfographic = true),
  HEXAGON("Hexagon", isInfographic = true),
  CURVED_CONNECTOR("Curved Arrow", isInfographic = true),
  DOTTED_CONNECTOR("Dotted Line", isInfographic = true),
  MM_CENTRAL("Central Node", isInfographic = true, isMindMapStamp = true),
  MM_BRANCH("Branch Node", isInfographic = true, isMindMapStamp = true),
  MM_PROCESS("Process Box", isInfographic = true, isMindMapStamp = true),
  MM_DECISION("Decision", isInfographic = true, isMindMapStamp = true),
  MM_TERMINAL("Start / End", isInfographic = true, isMindMapStamp = true),
}

@Serializable
data class CanvasShapeItem(
  val id: String = UUID.randomUUID().toString(),
  val kind: CanvasShapeKind = CanvasShapeKind.RECTANGLE,
  val x: Float = 160f,
  val y: Float = 360f,
  val width: Float = 260f,
  val height: Float = 180f,
  val reversedX: Boolean = false,
  val reversedY: Boolean = false,
  val strokeColorHex: String = "#0EA5E9",
  val strokeWidthDp: Float = 3f,
  val isFilled: Boolean = false,
  val fillColorHex: String = "#0EA5E9",
  val layerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
  val fillStyle: ShapeFillStyle? = null,
  val borderStyle: ShapeBorderStyle = ShapeBorderStyle.SOLID,
  val gradientPreset: ShapeGradientPreset = ShapeGradientPreset.CYAN_VIOLET,
  val depth3dEnabled: Boolean = false,
  val cornerRadiusDp: Float = 14f,
  val labelText: String = "",
  val arrowMode: ConnectorArrowMode = ConnectorArrowMode.END,
  val parentNodeId: String? = null,
) {
  val isConnector: Boolean
    get() = kind == CanvasShapeKind.LINE ||
      kind == CanvasShapeKind.ARROW ||
      kind == CanvasShapeKind.CURVED_CONNECTOR ||
      kind == CanvasShapeKind.DOTTED_CONNECTOR

  val supportsLabel: Boolean
    get() = !isConnector

  fun resolvedFillStyle(): ShapeFillStyle =
    fillStyle ?: when (kind) {
      CanvasShapeKind.GRADIENT_BOX,
      CanvasShapeKind.PILL_CARD,
      CanvasShapeKind.BOX_3D,
      CanvasShapeKind.CYLINDER_3D,
      CanvasShapeKind.HEXAGON,
      CanvasShapeKind.MM_CENTRAL,
      CanvasShapeKind.MM_BRANCH,
      CanvasShapeKind.MM_PROCESS,
      CanvasShapeKind.MM_DECISION,
      CanvasShapeKind.MM_TERMINAL -> ShapeFillStyle.GRADIENT
      CanvasShapeKind.DASHED_BOX,
      CanvasShapeKind.DASHED_CIRCLE -> ShapeFillStyle.TRANSPARENT
      else -> if (isFilled) ShapeFillStyle.SOLID else ShapeFillStyle.TRANSPARENT
    }

  fun resolvedBorderStyle(): ShapeBorderStyle =
    when {
      kind == CanvasShapeKind.DASHED_BOX ||
        kind == CanvasShapeKind.DASHED_CIRCLE ||
        kind == CanvasShapeKind.DOTTED_CONNECTOR ->
        if (borderStyle == ShapeBorderStyle.NONE) ShapeBorderStyle.NONE else ShapeBorderStyle.DASHED
      else -> borderStyle
    }
}

@Serializable
data class CanvasTableItem(
  val id: String = UUID.randomUUID().toString(),
  val x: Float = 80f,
  val y: Float = 360f,
  val width: Float = 660f,
  val height: Float = 300f,
  val rows: Int = 3,
  val cols: Int = 3,
  val cells: List<List<String>> = List(3) { List(3) { "" } },
  val hasHeaderRow: Boolean = true,
  val borderColorHex: String = "#64748B",
  val headerColorHex: String = "#E0F2FE",
  val textColorHex: String = "#0F172A",
  val layerId: String = CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
) {
  fun normalizedCells(): List<List<String>> {
    val safeRows = rows.coerceIn(1, 12)
    val safeCols = cols.coerceIn(1, 10)
    return List(safeRows) { r ->
      val row = cells.getOrNull(r).orEmpty()
      List(safeCols) { c -> row.getOrNull(c).orEmpty() }
    }
  }
}

@Serializable
data class CanvasVideoItem(
  val id: String = UUID.randomUUID().toString(),
  val videoPathOrUri: String,
  val isContentUri: Boolean = false,
  val displayName: String = "Video",
  val durationMs: Long = 0L,
  val x: Float = 120f,
  val y: Float = 380f,
  val width: Float = 460f,
  val height: Float = 290f,
  val layerId: String = CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
)

@Serializable
data class CanvasPageMeta(
  val layers: List<CanvasLayerMeta> = CanvasLayerMeta.defaultLayers(),
  val activeLayerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
  val textBoxes: List<CanvasTextBoxItem> = emptyList(),
  val images: List<CanvasImageItem> = emptyList(),
  val shapes: List<CanvasShapeItem> = emptyList(),
  val tables: List<CanvasTableItem> = emptyList(),
  val videos: List<CanvasVideoItem> = emptyList(),
)

object CanvasMetaJsonHelper {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun parse(raw: String?): CanvasPageMeta {
    if (raw.isNullOrBlank()) return CanvasPageMeta()
    return try {
      val decoded = json.decodeFromString<CanvasPageMeta>(raw)
      val normalizedLayers = ensureRequiredLayers(decoded.layers)
      val activeId =
        if (normalizedLayers.any { it.id == decoded.activeLayerId }) decoded.activeLayerId
        else CanvasLayerMeta.DEFAULT_INK_LAYER_ID
      decoded.copy(
        layers = normalizedLayers,
        activeLayerId = activeId,
      )
    } catch (_: Exception) {
      CanvasPageMeta()
    }
  }

  fun encode(meta: CanvasPageMeta): String =
    try {
      json.encodeToString(meta)
    } catch (_: Exception) {
      ""
    }

  private fun ensureRequiredLayers(existing: List<CanvasLayerMeta>): List<CanvasLayerMeta> {
    if (existing.isEmpty()) return CanvasLayerMeta.defaultLayers()
    val result = existing.toMutableList()
    CanvasLayerMeta.defaultLayers().forEach { required ->
      if (result.none { it.id == required.id }) {
        result.add(required)
      }
    }
    return result
  }
}
