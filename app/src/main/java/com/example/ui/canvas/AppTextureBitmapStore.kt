package com.example.ui.canvas

import android.graphics.Bitmap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.ink.brush.TextureBitmapStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Singleton-safe [TextureBitmapStore] with a reactive generation counter so
 * `CanvasStrokeRenderer` and `InProgressStrokes` invalidate cached shaders
 * whenever custom brush textures are loaded dynamically.
 */
class AppTextureBitmapStore : TextureBitmapStore {
  private val loadedBitmaps = mutableMapOf<String, Bitmap>()
  private val _generation = MutableStateFlow(0)
  val generation: StateFlow<Int> = _generation.asStateFlow()

  override operator fun get(clientTextureId: String): Bitmap? = loadedBitmaps[clientTextureId]

  fun registerTexture(textureId: String, bitmap: Bitmap) {
    loadedBitmaps[textureId] = bitmap
    _generation.update { it + 1 }
  }
}

val LocalTextureStore = staticCompositionLocalOf<AppTextureBitmapStore> {
  error("No AppTextureBitmapStore provided")
}
