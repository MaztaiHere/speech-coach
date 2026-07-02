package com.example.speechcoach.data;

import androidx.room.Database;
import androidx.room.RoomDatabase;

@Database(entities = {SpeechSession.class}, version = 3, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract SpeechDao speechDao();
}