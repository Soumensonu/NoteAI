package com.example

import android.app.Application
import com.example.ui.widgets.NoteAiWidgetManager

class NoteAiApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NoteAiWidgetManager.startAutoRefreshObserver(this, container.database)
  }
}
