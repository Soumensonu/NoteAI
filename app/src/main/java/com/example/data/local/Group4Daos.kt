package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteTapeDao {

  @Query("SELECT * FROM note_tapes WHERE note_id = :noteId AND page_index = :pageIndex ORDER BY created_at ASC")
  fun observeTapesForPage(noteId: String, pageIndex: Int): Flow<List<NoteTapeEntity>>

  @Query("SELECT * FROM note_tapes WHERE note_id = :noteId AND page_index = :pageIndex ORDER BY created_at ASC")
  suspend fun getTapesForPage(noteId: String, pageIndex: Int): List<NoteTapeEntity>

  @Query("SELECT * FROM note_tapes WHERE note_id = :noteId ORDER BY page_index ASC, created_at ASC")
  suspend fun getTapesForNote(noteId: String): List<NoteTapeEntity>

  @Query("SELECT * FROM note_tapes ORDER BY created_at ASC")
  suspend fun getAllTapes(): List<NoteTapeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTape(tape: NoteTapeEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTapes(tapes: List<NoteTapeEntity>)

  @Query("UPDATE note_tapes SET is_revealed = :isRevealed WHERE id = :tapeId")
  suspend fun setTapeRevealed(tapeId: String, isRevealed: Boolean)

  @Query("UPDATE note_tapes SET is_revealed = :isRevealed WHERE note_id = :noteId AND page_index = :pageIndex")
  suspend fun setAllRevealedForPage(noteId: String, pageIndex: Int, isRevealed: Boolean)

  @Query("DELETE FROM note_tapes WHERE id = :tapeId")
  suspend fun deleteTapeById(tapeId: String)

  @Query("DELETE FROM note_tapes WHERE note_id = :noteId AND page_index = :pageIndex")
  suspend fun deleteTapesForPage(noteId: String, pageIndex: Int)

  @Query("DELETE FROM note_tapes")
  suspend fun deleteAllTapes()
}

@Dao
interface NoteAudioDao {

  @Query("SELECT * FROM note_audio_attachments WHERE note_id = :noteId ORDER BY created_at DESC")
  fun observeAudioForNote(noteId: String): Flow<List<NoteAudioEntity>>

  @Query("SELECT * FROM note_audio_attachments WHERE note_id = :noteId ORDER BY created_at DESC")
  suspend fun getAudioForNote(noteId: String): List<NoteAudioEntity>

  @Query("SELECT * FROM note_audio_attachments WHERE id = :audioId LIMIT 1")
  suspend fun getAudioById(audioId: String): NoteAudioEntity?

  @Query("SELECT * FROM note_audio_attachments ORDER BY created_at ASC")
  suspend fun getAllAudio(): List<NoteAudioEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAudio(audio: NoteAudioEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAudioList(list: List<NoteAudioEntity>)

  @Query("UPDATE note_audio_attachments SET transcript = :transcript WHERE id = :audioId")
  suspend fun updateTranscript(audioId: String, transcript: String)

  @Query("DELETE FROM note_audio_attachments WHERE id = :audioId")
  suspend fun deleteAudioById(audioId: String)

  @Query("DELETE FROM note_audio_attachments")
  suspend fun deleteAllAudio()
}
