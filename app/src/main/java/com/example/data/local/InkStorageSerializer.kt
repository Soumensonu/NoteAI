package com.example.data.local

import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.composeColor
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.storage.decode
import androidx.ink.storage.encode
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInputBatch
import com.example.data.model.CanvasLayerMeta
import com.example.data.model.InkTool
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Serializable brush metadata stored alongside encoded [StrokeInputBatch] bytes.
 */
@Serializable
data class SerializedBrushMeta(
  val toolType: String,
  val colorArgb: Int,
  val size: Float,
  val epsilon: Float,
  val layerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
)

/**
 * Encoded page payload ready for Room BLOB storage or Base64 cloud upload.
 */
data class EncodedInkPage(
  val inkBatchBlob: ByteArray,
  val brushMetaJson: String,
) {
  fun toBase64Blob(): String = Base64.encodeToString(inkBatchBlob, Base64.NO_WRAP)

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is EncodedInkPage) return false
    return inkBatchBlob.contentEquals(other.inkBatchBlob) &&
      brushMetaJson == other.brushMetaJson
  }

  override fun hashCode(): Int =
    31 * inkBatchBlob.contentHashCode() + brushMetaJson.hashCode()
}

/**
 * Decoded vector stroke paired with its originating [InkTool] identity
 * (preserving distinctions such as Pencil vs Pressure Pen).
 */
data class DecodedStroke(
  val stroke: Stroke,
  val tool: InkTool,
  val layerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
)

/**
 * Vector-only serializer for Jetpack Ink strokes.
 *
 * Uses [StrokeInputBatch.encode] / [StrokeInputBatch.decode] for compact,
 * lossless binary input storage and `kotlinx.serialization` JSON for brush metadata.
 */
object InkStorageSerializer {
  private const val BLOB_FORMAT_VERSION = 1

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun brushFamilyFor(tool: InkTool): BrushFamily =
    when (tool) {
      InkTool.PRESSURE_PEN -> StockBrushes.pressurePen()
      InkTool.MARKER -> StockBrushes.marker()
      InkTool.HIGHLIGHTER -> StockBrushes.highlighter()
      InkTool.DASHED_LINE -> StockBrushes.dashedLine()
      InkTool.CALLIGRAPHY -> StockBrushes.pressurePen()
      InkTool.PENCIL -> StockBrushes.pressurePen()
    }

  /**
   * Keeps `0f < epsilon <= size` as strictly enforced by `androidx.ink.brush.Brush`.
   */
  fun safeEpsilonFor(size: Float, preferredEpsilon: Float): Float {
    val maxValid = size.coerceAtLeast(0.01f)
    return preferredEpsilon.coerceIn(0.01f, maxValid)
  }

  fun buildBrush(
    tool: InkTool,
    baseColor: Color,
    size: Float,
    preferredEpsilon: Float = tool.defaultEpsilon,
  ): Brush {
    val safeSize = size.coerceIn(tool.minSize, tool.maxSize)
    val safeEpsilon = safeEpsilonFor(safeSize, preferredEpsilon)
    val adjustedColor =
      if (tool == InkTool.HIGHLIGHTER || tool == InkTool.PENCIL) {
        baseColor.copy(alpha = tool.alpha)
      } else {
        baseColor.copy(alpha = 1f)
      }
    return Brush.createWithComposeColor(
      family = brushFamilyFor(tool),
      color = adjustedColor,
      size = safeSize,
      epsilon = safeEpsilon,
    )
  }

  fun inferTool(stroke: Stroke): InkTool =
    when (stroke.brush.family) {
      StockBrushes.marker() -> InkTool.MARKER
      StockBrushes.highlighter() -> InkTool.HIGHLIGHTER
      StockBrushes.dashedLine() -> InkTool.DASHED_LINE
      StockBrushes.pressurePen() ->
        if (stroke.brush.composeColor.alpha < 0.85f) InkTool.PENCIL else InkTool.PRESSURE_PEN
      else -> InkTool.PRESSURE_PEN
    }

  /**
   * Encodes a list of strokes into a versioned binary blob (`inkBatchBlob`)
   * plus a JSON array (`brushMetaJson`).
   */
  fun encode(
    strokes: List<Stroke>,
    toolResolver: (Stroke) -> InkTool = ::inferTool,
    layerResolver: (Stroke) -> String = { CanvasLayerMeta.DEFAULT_INK_LAYER_ID },
  ): EncodedInkPage {
    if (strokes.isEmpty()) {
      return EncodedInkPage(
        inkBatchBlob = ByteArray(0),
        brushMetaJson = "[]",
      )
    }

    val brushMetaList = ArrayList<SerializedBrushMeta>(strokes.size)
    val outBytes = ByteArrayOutputStream()
    DataOutputStream(outBytes).use { dataOut ->
      dataOut.writeInt(BLOB_FORMAT_VERSION)
      dataOut.writeInt(strokes.size)

      for (stroke in strokes) {
        val batchBytes =
          ByteArrayOutputStream().use { batchStream ->
            stroke.inputs.encode(batchStream)
            batchStream.toByteArray()
          }
        dataOut.writeInt(batchBytes.size)
        dataOut.write(batchBytes)

        val tool = toolResolver(stroke)
        val layerId = layerResolver(stroke).ifBlank { CanvasLayerMeta.DEFAULT_INK_LAYER_ID }
        brushMetaList.add(
          SerializedBrushMeta(
            toolType = tool.name,
            colorArgb = stroke.brush.composeColor.toArgb(),
            size = stroke.brush.size,
            epsilon = stroke.brush.epsilon,
            layerId = layerId,
          )
        )
      }
    }

    return EncodedInkPage(
      inkBatchBlob = outBytes.toByteArray(),
      brushMetaJson = json.encodeToString(brushMetaList),
    )
  }

  /**
   * Decodes vector strokes back into live immutable [Stroke] instances.
   * Gracefully skips corrupted entries without crashing the UI.
   */
  fun decode(inkBatchBlob: ByteArray, brushMetaJson: String): List<DecodedStroke> {
    if (inkBatchBlob.isEmpty() || brushMetaJson.isBlank()) return emptyList()

    val metaList =
      try {
        json.decodeFromString<List<SerializedBrushMeta>>(brushMetaJson)
      } catch (_: Exception) {
        return emptyList()
      }

    if (metaList.isEmpty()) return emptyList()

    val decoded = ArrayList<DecodedStroke>(metaList.size)
    try {
      DataInputStream(ByteArrayInputStream(inkBatchBlob)).use { dataIn ->
        val version = dataIn.readInt()
        if (version != BLOB_FORMAT_VERSION) return emptyList()
        val count = dataIn.readInt().coerceAtLeast(0)
        val safeCount = minOf(count, metaList.size)

        for (index in 0 until safeCount) {
          val length = dataIn.readInt()
          if (length <= 0 || length > 8 * 1024 * 1024) continue
          val batchBytes = ByteArray(length)
          dataIn.readFully(batchBytes)

          val meta = metaList[index]
          val tool = InkTool.fromNameOrDefault(meta.toolType)
          val color = Color(meta.colorArgb)
          val safeSize = meta.size.coerceAtLeast(0.5f)
          val safeEpsilon = safeEpsilonFor(safeSize, meta.epsilon)
          val brush =
            Brush.createWithComposeColor(
              family = brushFamilyFor(tool),
              color = color,
              size = safeSize,
              epsilon = safeEpsilon,
            )

          val inputs =
            ByteArrayInputStream(batchBytes).use { inputStream ->
              StrokeInputBatch.decode(inputStream)
            }
          decoded.add(
            DecodedStroke(
              stroke = Stroke(brush = brush, inputs = inputs),
              tool = tool,
              layerId = meta.layerId.ifBlank { CanvasLayerMeta.DEFAULT_INK_LAYER_ID },
            )
          )
        }
      }
    } catch (_: Exception) {
      return decoded
    }
    return decoded
  }

  /**
   * Helper for future cloud JSON sync (Firestore / REST).
   */
  fun decodeFromBase64(base64Blob: String, brushMetaJson: String): List<DecodedStroke> {
    if (base64Blob.isBlank()) return emptyList()
    val bytes = Base64.decode(base64Blob, Base64.NO_WRAP)
    return decode(bytes, brushMetaJson)
  }
}
