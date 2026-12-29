package com.example

import android.content.Context
import com.example.data.backup.NoteAiBackupManager
import com.example.data.local.AiConfigStorage
import com.example.data.local.AppDatabase
import com.example.data.local.AppSecurityStorage
import com.example.data.local.PreferencesRepository
import com.example.data.remote.GeminiAiService
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.LiveGeminiAiService
import com.example.data.remote.RemoteSyncDataSource
import com.example.data.remote.StubRemoteSyncDataSource
import com.example.data.repository.NoteRepository
import com.example.data.repository.OfflineFirstNoteRepository
import com.example.data.sync.GoogleDriveSyncManager
import com.example.data.update.GitHubUpdateChecker
import com.example.ui.canvas.AppTextureBitmapStore

/**
 * Manual dependency injection container for NoteAI.
 * Swap [StubRemoteSyncDataSource] or [LiveGeminiAiService] without changing ViewModels or UI.
 */
class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }

  val aiConfigStorage: AiConfigStorage by lazy { AiConfigStorage(appContext) }

  val appSecurityStorage: AppSecurityStorage by lazy { AppSecurityStorage(appContext) }

  val backupManager: NoteAiBackupManager by lazy {
    NoteAiBackupManager(
      context = appContext,
      database = database,
      securityStorage = appSecurityStorage,
    )
  }

  val driveSyncManager: GoogleDriveSyncManager by lazy {
    GoogleDriveSyncManager(
      context = appContext,
      backupManager = backupManager,
    )
  }

  val updateChecker: GitHubUpdateChecker by lazy { GitHubUpdateChecker() }

  val geminiApiClient: GeminiApiClient by lazy { GeminiApiClient(aiConfigStorage) }

  val remoteSyncDataSource: RemoteSyncDataSource by lazy { StubRemoteSyncDataSource() }

  val noteRepository: NoteRepository by lazy {
    OfflineFirstNoteRepository(
      noteDao = database.noteDao(),
      categoryDao = database.categoryDao(),
      tagDao = database.tagDao(),
      noteLinkDao = database.noteLinkDao(),
      aiChatDao = database.aiChatDao(),
      noteTapeDao = database.noteTapeDao(),
      noteAudioDao = database.noteAudioDao(),
      stickyNoteDao = database.stickyNoteDao(),
      remoteSync = remoteSyncDataSource,
    )
  }

  val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }

  val geminiAiService: GeminiAiService by lazy {
    LiveGeminiAiService(
      apiClient = geminiApiClient,
      configStorage = aiConfigStorage,
    )
  }

  val textureBitmapStore: AppTextureBitmapStore by lazy { AppTextureBitmapStore() }
}
