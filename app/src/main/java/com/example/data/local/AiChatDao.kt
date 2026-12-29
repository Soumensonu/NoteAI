package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiChatDao {

  @Query("SELECT * FROM ai_chat_messages WHERE note_id IS NULL ORDER BY timestamp ASC, id ASC")
  fun observeGlobalMessages(): Flow<List<AiChatMessageEntity>>

  @Query("SELECT * FROM ai_chat_messages WHERE note_id = :noteId ORDER BY timestamp ASC, id ASC")
  fun observeNoteMessages(noteId: String): Flow<List<AiChatMessageEntity>>

  @Query("SELECT * FROM ai_chat_messages WHERE note_id IS NULL ORDER BY timestamp ASC, id ASC")
  suspend fun getGlobalMessages(): List<AiChatMessageEntity>

  @Query("SELECT * FROM ai_chat_messages WHERE note_id = :noteId ORDER BY timestamp ASC, id ASC")
  suspend fun getNoteMessages(noteId: String): List<AiChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: AiChatMessageEntity): Long

  @Query("DELETE FROM ai_chat_messages WHERE note_id IS NULL")
  suspend fun clearGlobalMessages()

  @Query("DELETE FROM ai_chat_messages WHERE note_id = :noteId")
  suspend fun clearNoteMessages(noteId: String)

  @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC, id ASC")
  suspend fun getAllMessages(): List<AiChatMessageEntity>

  @Query("DELETE FROM ai_chat_messages")
  suspend fun clearAllMessages()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMessages(messages: List<AiChatMessageEntity>)
}
