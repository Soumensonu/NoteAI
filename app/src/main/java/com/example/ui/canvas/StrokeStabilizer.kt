package com.example.ui.canvas

import androidx.ink.brush.InputToolType
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Progressive, endpoint-anchored stroke stabilizer combining:
 * 1. Lazy-brush (string-pulling) jitter absorption
 * 2. Multi-pass weighted Gaussian moving-average smoothing
 * 3. Midpoint-joined quadratic Bézier curve interpolation
 *
 * At 0% (level <= 0.005f), returns the raw stroke untouched with zero lag or filtering.
 */
object StrokeStabilizer {

  private const val RAW_THRESHOLD = 0.005f
  private const val MAX_OUTPUT_POINTS = 420
  private const val MIN_POINT_SPACING_PX = 0.25f

  data class StabilizedPoints(
    val xs: FloatArray,
    val ys: FloatArray,
    val ts: LongArray,
    val toolTypes: Array<InputToolType>,
  )

  fun stabilize(stroke: Stroke, rawLevel: Float): Stroke {
    val level = rawLevel.coerceIn(0f, 1f)
    if (level <= RAW_THRESHOLD) return stroke

    return runCatching {
      val count = stroke.inputs.size
      if (count < 4) return stroke

      val scratch = StrokeInput()
      val xs = FloatArray(count)
      val ys = FloatArray(count)
      val ts = LongArray(count)
      val toolTypes = Array(count) { InputToolType.TOUCH }
      for (i in 0 until count) {
        stroke.inputs.populate(i, scratch)
        xs[i] = scratch.x
        ys[i] = scratch.y
        ts[i] = scratch.elapsedTimeMillis
        toolTypes[i] = scratch.toolType
      }

      val smoothed = smoothPoints(xs, ys, ts, toolTypes, level)
      val batch = MutableStrokeInputBatch()
      var lastT = 0L
      var lastX = Float.NaN
      var lastY = Float.NaN
      val outCount = smoothed.xs.size
      for (i in 0 until outCount) {
        val x = smoothed.xs[i]
        val y = smoothed.ys[i]
        val isLast = i == outCount - 1
        if (!x.isFinite() || !y.isFinite()) continue
        if (!isLast && !lastX.isNaN() && hypot(x - lastX, y - lastY) < MIN_POINT_SPACING_PX) {
          continue
        }
        val t = if (i == 0) smoothed.ts[i].coerceAtLeast(0L) else max(lastT, smoothed.ts[i])
        batch.add(smoothed.toolTypes[i], x, y, t)
        lastX = x
        lastY = y
        lastT = t
      }
      if (batch.size < 2) stroke else Stroke(brush = stroke.brush, inputs = batch)
    }.getOrDefault(stroke)
  }

  internal fun smoothPoints(
    rawXs: FloatArray,
    rawYs: FloatArray,
    rawTs: LongArray,
    rawToolTypes: Array<InputToolType>,
    level: Float,
  ): StabilizedPoints {
    val count = rawXs.size
    if (level <= RAW_THRESHOLD || count < 4) {
      return StabilizedPoints(rawXs, rawYs, rawTs, rawToolTypes)
    }

    val startX = rawXs[0]
    val startY = rawYs[0]
    val endX = rawXs[count - 1]
    val endY = rawYs[count - 1]

    // Stage 1: Lazy-Brush / String-Pulling Filter (absorbs tremor inside string radius)
    val stringRadius = 18f * level * level
    val lazyBlend = (level * 1.25f).coerceIn(0f, 1f)
    val lazyX = FloatArray(count)
    val lazyY = FloatArray(count)
    var brushX = startX
    var brushY = startY
    lazyX[0] = startX
    lazyY[0] = startY

    for (i in 1 until count) {
      val dx = rawXs[i] - brushX
      val dy = rawYs[i] - brushY
      val dist = hypot(dx, dy)
      if (dist > stringRadius && dist > 1e-4f) {
        val pull = (dist - stringRadius) / dist
        brushX += dx * pull
        brushY += dy * pull
      }
      // Subtle easing so pulled corners flow smoothly
      val ease = (1f - level * 0.45f).coerceIn(0.45f, 0.95f)
      val targetX = rawXs[i] * (1f - lazyBlend) + brushX * lazyBlend
      val targetY = rawYs[i] * (1f - lazyBlend) + brushY * lazyBlend
      lazyX[i] = lazyX[i - 1] + (targetX - lazyX[i - 1]) * ease
      lazyY[i] = lazyY[i - 1] + (targetY - lazyY[i - 1]) * ease
    }

    // Smoothly pull the tail back onto the exact pen-lift coordinate
    val tailCount = (count * 0.22f).roundToInt().coerceIn(2, 12)
    val tailStart = (count - tailCount).coerceAtLeast(1)
    for (i in tailStart until count) {
      val u = (i - tailStart).toFloat() / max(1, count - 1 - tailStart).toFloat()
      val blend = u * u
      lazyX[i] = lazyX[i] * (1f - blend) + endX * blend
      lazyY[i] = lazyY[i] * (1f - blend) + endY * blend
    }
    lazyX[0] = startX
    lazyY[0] = startY
    lazyX[count - 1] = endX
    lazyY[count - 1] = endY

    // Stage 2: Multi-pass endpoint-anchored weighted Gaussian moving average
    val passes = (1f + level * level * 14f).roundToInt().coerceIn(1, 16)
    val weight = (0.35f + level * 0.60f).coerceIn(0.35f, 0.95f)
    val xs = lazyX.copyOf()
    val ys = lazyY.copyOf()
    val nextX = FloatArray(count)
    val nextY = FloatArray(count)

    repeat(passes) {
      nextX[0] = startX
      nextY[0] = startY
      nextX[count - 1] = endX
      nextY[count - 1] = endY
      for (i in 1 until count - 1) {
        val avgX: Float
        val avgY: Float
        if (i in 2 until count - 2) {
          // Gaussian [1, 4, 6, 4, 1] / 16 kernel
          avgX = (xs[i - 2] + 4f * xs[i - 1] + 6f * xs[i] + 4f * xs[i + 1] + xs[i + 2]) / 16f
          avgY = (ys[i - 2] + 4f * ys[i - 1] + 6f * ys[i] + 4f * ys[i + 1] + ys[i + 2]) / 16f
        } else {
          // [1, 2, 1] / 4 kernel near endpoints
          avgX = (xs[i - 1] + 2f * xs[i] + xs[i + 1]) / 4f
          avgY = (ys[i - 1] + 2f * ys[i] + ys[i + 1]) / 4f
        }
        nextX[i] = xs[i] * (1f - weight) + avgX * weight
        nextY[i] = ys[i] * (1f - weight) + avgY * weight
      }
      System.arraycopy(nextX, 0, xs, 0, count)
      System.arraycopy(nextY, 0, ys, 0, count)
    }

    // Stage 3: Midpoint-joined Quadratic Bézier Curve Interpolation (for >= 30%)
    if (level < 0.30f || count < 5) {
      return StabilizedPoints(xs, ys, rawTs, rawToolTypes)
    }

    // Stride control points slightly at high stabilization so slow hand micro-zigzags melt into arcs
    val stride = when {
      level >= 0.80f && count >= 14 -> 3
      level >= 0.55f && count >= 10 -> 2
      else -> 1
    }
    val ctrlIndices = ArrayList<Int>(count / stride + 2)
    var idx = 0
    while (idx < count - 1) {
      ctrlIndices.add(idx)
      idx += stride
    }
    ctrlIndices.add(count - 1)
    val m = ctrlIndices.size
    if (m < 4) {
      return StabilizedPoints(xs, ys, rawTs, rawToolTypes)
    }

    val segments = m - 2
    val desiredSteps = if (level >= 0.65f) 4 else 3
    val stepsPerSeg = (MAX_OUTPUT_POINTS / max(1, segments)).coerceIn(1, desiredSteps)

    val outX = ArrayList<Float>(segments * stepsPerSeg + 4)
    val outY = ArrayList<Float>(segments * stepsPerSeg + 4)
    val outT = ArrayList<Long>(segments * stepsPerSeg + 4)
    val outTypes = ArrayList<InputToolType>(segments * stepsPerSeg + 4)

    fun push(x: Float, y: Float, t: Long, type: InputToolType) {
      outX.add(x)
      outY.add(y)
      outT.add(t)
      outTypes.add(type)
    }

    val i0 = ctrlIndices[0]
    push(xs[i0], ys[i0], rawTs[i0], rawToolTypes[i0])

    for (k in 1 until m - 1) {
      val prevIdx = ctrlIndices[k - 1]
      val currIdx = ctrlIndices[k]
      val nextIdx = ctrlIndices[k + 1]

      val p0x = if (k == 1) xs[prevIdx] else (xs[prevIdx] + xs[currIdx]) * 0.5f
      val p0y = if (k == 1) ys[prevIdx] else (ys[prevIdx] + ys[currIdx]) * 0.5f
      val p0t = if (k == 1) rawTs[prevIdx].toDouble() else (rawTs[prevIdx] + rawTs[currIdx]) * 0.5

      val p1x = xs[currIdx]
      val p1y = ys[currIdx]
      val p1t = rawTs[currIdx].toDouble()

      val p2x = if (k == m - 2) xs[nextIdx] else (xs[currIdx] + xs[nextIdx]) * 0.5f
      val p2y = if (k == m - 2) ys[nextIdx] else (ys[currIdx] + ys[nextIdx]) * 0.5f
      val p2t = if (k == m - 2) rawTs[nextIdx].toDouble() else (rawTs[currIdx] + rawTs[nextIdx]) * 0.5

      val type = rawToolTypes[currIdx]
      for (s in 1..stepsPerSeg) {
        val u = s.toFloat() / stepsPerSeg.toFloat()
        val inv = 1f - u
        val bx = inv * inv * p0x + 2f * inv * u * p1x + u * u * p2x
        val by = inv * inv * p0y + 2f * inv * u * p1y + u * u * p2y
        val bt = (inv * inv * p0t + 2.0 * inv * u * p1t + u * u * p2t).roundToLong()
        push(bx, by, bt, type)
      }
    }

    // Guarantee exact endpoint
    val lastIdx = ctrlIndices[m - 1]
    if (outX.last() != xs[lastIdx] || outY.last() != ys[lastIdx]) {
      push(xs[lastIdx], ys[lastIdx], rawTs[lastIdx], rawToolTypes[lastIdx])
    }

    return StabilizedPoints(
      xs = outX.toFloatArray(),
      ys = outY.toFloatArray(),
      ts = outT.toLongArray(),
      toolTypes = outTypes.toTypedArray(),
    )
  }

  /** Human-readable intensity label for the brush popover readout. */
  fun labelForLevel(level: Float): String {
    val pct = (level.coerceIn(0f, 1f) * 100f).roundToInt()
    return when {
      pct <= 0 -> "Raw"
      pct < 35 -> "Light"
      pct < 65 -> "Balanced"
      pct < 90 -> "Smooth"
      else -> "Ultra-smooth"
    }
  }
}
