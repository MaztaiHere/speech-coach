package com.example.speechcoach.data;

import android.database.Cursor;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface SpeechDao {
    @Insert
    long insert(SpeechSession session);

    @Update
    int update(SpeechSession session);

    @Query("SELECT * FROM speech_sessions ORDER BY timestamp DESC")
    List<SpeechSession> getAllSessions();

    @Query("SELECT * FROM speech_sessions ORDER BY timestamp DESC")
    Cursor getSessionsCursor();

    @Query("SELECT * FROM speech_sessions WHERE id = :id")
    Cursor getSessionByIdCursor(long id);

    @Query("DELETE FROM speech_sessions WHERE id = :id")
    int deleteSessionById(long id);

    @Query("DELETE FROM speech_sessions")
    int deleteAll();
}