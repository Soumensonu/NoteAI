package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.PaperTemplate
import com.example.ui.theme.PaperDotColor
import com.example.ui.theme.PaperGridMajor
import com.example.ui.theme.PaperGridMinor
import com.example.ui.theme.PaperMarginLine
import com.example.ui.theme.PaperRuledLine
import com.example.ui.theme.PaperSheetColor
import com.example.ui.theme.WarmOutline

/**
 * Full-bleed paper background rendered underneath both dry and wet Jetpack Ink layers.
 * Keeps a bright archival sheet aesthetic so dark & highlighter ink colors always stay legible.
 */
@Composable
fun PaperBackground(
  template: PaperTemplate,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier = modifier
      .fillMaxSize()
      .background(PaperSheetColor),
  ) {
    when (template) {
      PaperTemplate.BLANK -> Unit

      PaperTemplate.RULED -> {
        val spacing = 34.dp.toPx()
        val topOffset = 96.dp.toPx()
        val marginX = 48.dp.toPx()
        val lineStroke = 1.dp.toPx()

        var y = topOffset
        while (y < size.height) {
          drawLine(
            color = PaperRuledLine,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = lineStroke,
          )
          y += spacing
        }
        // Subtle vertical notebook margin line
        drawLine(
          color = PaperMarginLine,
          start = Offset(marginX, 0f),
          end = Offset(marginX, size.height),
          strokeWidth = 1.1.dp.toPx(),
        )
      }

      PaperTemplate.GRID -> {
        val spacing = 24.dp.toPx()
        val majorEvery = 4
        val minorWidth = 0.75.dp.toPx()
        val majorWidth = 1.1.dp.toPx()

        var x = 0f
        var col = 0
        while (x <= size.width) {
          val isMajor = col % majorEvery == 0
          drawLine(
            color = if (isMajor) PaperGridMajor else PaperGridMinor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = if (isMajor) majorWidth else minorWidth,
          )
          x += spacing
          col++
        }

        var y = 0f
        var row = 0
        while (y <= size.height) {
          val isMajor = row % majorEvery == 0
          drawLine(
            color = if (isMajor) PaperGridMajor else PaperGridMinor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = if (isMajor) majorWidth else minorWidth,
          )
          y += spacing
          row++
        }
      }

      PaperTemplate.DOT_GRID -> {
        val spacing = 26.dp.toPx()
        val radius = 1.4.dp.toPx()
        var y = spacing * 0.75f
        while (y < size.height) {
          var x = spacing * 0.75f
          while (x < size.width) {
            drawCircle(
              color = PaperDotColor,
              radius = radius,
              center = Offset(x, y),
            )
            x += spacing
          }
          y += spacing
        }
      }
    }
  }
}

/**
 * Compact miniature preview of a [PaperTemplate] used on note cards and in the Create Note dialog.
 */
@Composable
fun PaperTemplatePreview(
  template: PaperTemplate,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 10.dp,
  borderColor: Color = WarmOutline,
  isSelected: Boolean = false,
) {
  val shape = RoundedCornerShape(cornerRadius)
  Canvas(
    modifier = modifier
      .clip(shape)
      .background(PaperSheetColor)
      .border(
        width = if (isSelected) 2.dp else 1.dp,
        color = borderColor,
        shape = shape,
      ),
  ) {
    when (template) {
      PaperTemplate.BLANK -> {
        // Subtle blank page accent stroke
        drawCircle(
          color = PaperDotColor.copy(alpha = 0.25f),
          radius = size.minDimension * 0.14f,
          center = Offset(size.width * 0.5f, size.height * 0.5f),
        )
      }

      PaperTemplate.RULED -> {
        val spacing = (size.height / 6f).coerceAtLeast(6.dp.toPx())
        var y = spacing
        while (y < size.height - 2.dp.toPx()) {
          drawLine(
            color = PaperRuledLine,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 0.9.dp.toPx(),
          )
          y += spacing
        }
        drawLine(
          color = PaperMarginLine,
          start = Offset(size.width * 0.22f, 0f),
          end = Offset(size.width * 0.22f, size.height),
          strokeWidth = 0.9.dp.toPx(),
        )
      }

      PaperTemplate.GRID -> {
        val spacing = (size.minDimension / 5f).coerceAtLeast(6.dp.toPx())
        var x = spacing
        while (x < size.width) {
          drawLine(
            color = PaperGridMajor.copy(alpha = 0.75f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 0.7.dp.toPx(),
          )
          x += spacing
        }
        var y = spacing
        while (y < size.height) {
          drawLine(
            color = PaperGridMajor.copy(alpha = 0.75f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 0.7.dp.toPx(),
          )
          y += spacing
        }
      }

      PaperTemplate.DOT_GRID -> {
        val spacing = (size.minDimension / 4.5f).coerceAtLeast(6.dp.toPx())
        val radius = 1.15.dp.toPx()
        var y = spacing * 0.7f
        while (y < size.height - 2.dp.toPx()) {
          var x = spacing * 0.7f
          while (x < size.width - 2.dp.toPx()) {
            drawCircle(
              color = PaperDotColor,
              radius = radius,
              center = Offset(x, y),
            )
            x += spacing
          }
          y += spacing
        }
      }
    }
  }
}
