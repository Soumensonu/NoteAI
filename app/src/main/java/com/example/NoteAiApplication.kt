package com.example

import android.app.Application
import com.example.data.media.UnifiedExportFormatters
import com.example.ui.widgets.NoteAiWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NoteAiApplication : Application() {
  lateinit var container: AppContainer
    private set

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NoteAiWidgetManager.startAutoRefreshObserver(this, container.database)
    appScope.launch {
      UnifiedExportFormatters.cleanupOldExports(this@NoteAiApplication)
    }
  }
}
