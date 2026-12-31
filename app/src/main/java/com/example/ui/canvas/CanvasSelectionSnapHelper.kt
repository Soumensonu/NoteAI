package com.example.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.PaperTemplate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure geometry helpers for optional Snap to Grid (on Grid / Dot templates)
 * and Angle Snap (0° / 45° / 90° magnetic rays within ±5°).
 */
object CanvasSelectionSnapHelper {

  data class GridSpec(
    val spacingPx: Float,
    val originX: Float,
    val originY: Float,
  )

  data class SnapGuide(
    val verticalX: Float? = null,
    val horizontalY: Float? = null,
    val angleDegLabel: Int? = null,
  ) {
    val hasAny: Boolean get() = verticalX != null || horizontalY != null || angleDegLabel != null
  }

  /**
   * Matches the exact visual spacings drawn in [PaperBackground].
   * Returns null for BLANK / RULED templates so grid snapping only triggers on Grid or Dots sheets.
   */
  fun gridSpecFor(template: PaperTemplate, density: Density): GridSpec? =
    with(density) {
      when (template) {
        PaperTemplate.GRID -> GridSpec(spacingPx = 24.dp.toPx(), originX = 0f, originY = 0f)
        PaperTemplate.DOT_GRID -> {
          val spacing = 26.dp.toPx()
          GridSpec(spacingPx = spacing, originX = spacing * 0.75f, originY = spacing * 0.75f)
        }
        PaperTemplate.BLANK, PaperTemplate.RULED -> null
      }
    }

  private fun nearestGridCoord(value: Float, origin: Float, spacing: Float): Float {
    val k = ((value - origin) / spacing).roundToInt()
    return origin + k * spacing
  }

  /**
   * Softly snaps a point to the nearest grid/dot line or intersection if within [thresholdPx].
   */
  fun snapPointToGrid(
    point: Offset,
    spec: GridSpec?,
    thresholdPx: Float = spec?.spacingPx?.times(0.38f) ?: 0f,
  ): Pair<Offset, SnapGuide?> {
    if (spec == null || spec.spacingPx <= 1f) return point to null
    val gx = nearestGridCoord(point.x, spec.originX, spec.spacingPx)
    val gy = nearestGridCoord(point.y, spec.originY, spec.spacingPx)
    val snapX = abs(point.x - gx) <= thresholdPx
    val snapY = abs(point.y - gy) <= thresholdPx
    val outX = if (snapX) gx else point.x
    val outY = if (snapY) gy else point.y
    val guide = if (snapX || snapY) {
      SnapGuide(
        verticalX = if (snapX) gx else null,
        horizontalY = if (snapY) gy else null,
      )
    } else null
    return Offset(outX, outY) to guide
  }

  /**
   * Softly snaps a bounding rect's top-left corner to the nearest grid/dot intersection.
   */
  fun snapRectDeltaToGrid(
    rect: Rect,
    spec: GridSpec?,
    thresholdPx: Float = spec?.spacingPx?.times(0.35f) ?: 0f,
  ): Pair<Offset, SnapGuide?> {
    if (spec == null || spec.spacingPx <= 1f) return Offset.Zero to null
    val (snappedTopLeft, guide) = snapPointToGrid(Offset(rect.left, rect.top), spec, thresholdPx)
    if (guide == null) return Offset.Zero to null
    return Offset(snappedTopLeft.x - rect.left, snappedTopLeft.y - rect.top) to guide
  }

  /**
   * Magnetizes a segment angle from [anchor] to [target] onto the nearest 45° multiple
   * (0°, 45°, 90°, 135°, 180°, 225°, 270°, 315°) when within ±[toleranceDeg] degrees.
   */
  fun snapEdgeAngle(
    anchor: Offset,
    target: Offset,
    toleranceDeg: Float = 5f,
  ): Pair<Offset, Int?> {
    val dx = target.x - anchor.x
    val dy = target.y - anchor.y
    val dist = hypot(dx, dy)
    if (dist < 12f) return target to null
    val rawDeg = ((atan2(dy, dx) * 180.0 / PI).toFloat() + 360f) % 360f
    val nearestMultiple = (rawDeg / 45f).roundToInt() * 45
    val normalizedTarget = nearestMultiple % 360
    val diff = abs(rawDeg - nearestMultiple)
    if (diff <= toleranceDeg || abs(diff - 360f) <= toleranceDeg) {
      val rad = normalizedTarget * PI / 180.0
      val snapped = Offset(
        anchor.x + (dist * cos(rad)).toFloat(),
        anchor.y + (dist * sin(rad)).toFloat(),
      )
      return snapped to normalizedTarget
    }
    return target to null
  }

  /**
   * Normalizes and magnetizes a rotation angle (degrees) to multiples of 45° within ±[toleranceDeg].
   */
  fun snapRotationAngle(
    angleDeg: Float,
    toleranceDeg: Float = 5f,
  ): Pair<Float, Int?> {
    val norm = ((angleDeg % 360f) + 360f) % 360f
    val nearest = (norm / 45f).roundToInt() * 45
    val diff = abs(norm - nearest)
    return if (diff <= toleranceDeg || abs(diff - 360f) <= toleranceDeg) {
      val display = nearest % 360
      display.toFloat() to display
    } else {
      angleDeg to null
    }
  }
}
