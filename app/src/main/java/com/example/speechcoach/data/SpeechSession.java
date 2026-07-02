package com.example.speechcoach.data;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "speech_sessions")
public class SpeechSession {

    @PrimaryKey(autoGenerate = true)
    public int id;

    // Firestore document ID (not stored in Room, just used in memory)
    @Ignore
    public String firestoreId;

    public long timestamp;
    public float wpm;
    public int fillerWords;
    public String transcript;

    // Gestures
    public int openHands;
    public int closedHands;
    public int pointing;
    public int hiddenHands;

    // AI Report
    public String aiReport;
    public float rating;
}