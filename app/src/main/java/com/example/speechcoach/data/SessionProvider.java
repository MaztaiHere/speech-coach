package com.example.speechcoach.data;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Room;

public class SessionProvider extends ContentProvider {

    public static final String AUTHORITY = "com.example.speechcoach.provider.sessions";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/sessions");

    private static final int SESSIONS = 1;
    private static final int SESSION_ID = 2;
    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        uriMatcher.addURI(AUTHORITY, "sessions", SESSIONS);
        uriMatcher.addURI(AUTHORITY, "sessions/#", SESSION_ID);
    }

    private AppDatabase db;

    @Override
    public boolean onCreate() {
        db = Room.databaseBuilder(getContext(), AppDatabase.class, "speech-db")
                 .fallbackToDestructiveMigration()
                 .build();
        return true;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                        @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        Cursor cursor;
        switch (uriMatcher.match(uri)) {
            case SESSIONS:
                cursor = db.speechDao().getSessionsCursor();
                break;
            case SESSION_ID:
                long id = ContentUris.parseId(uri);
                cursor = db.speechDao().getSessionByIdCursor(id);
                break;
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
        cursor.setNotificationUri(getContext().getContentResolver(), uri);
        return cursor;
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        if (uriMatcher.match(uri) == SESSIONS && values != null) {
            SpeechSession session = new SpeechSession();
            if (values.containsKey("timestamp")) session.timestamp = values.getAsLong("timestamp");
            if (values.containsKey("wpm")) session.wpm = values.getAsFloat("wpm");
            if (values.containsKey("fillerWords")) session.fillerWords = values.getAsInteger("fillerWords");
            if (values.containsKey("transcript")) session.transcript = values.getAsString("transcript");
            if (values.containsKey("openHands")) session.openHands = values.getAsInteger("openHands");
            if (values.containsKey("closedHands")) session.closedHands = values.getAsInteger("closedHands");
            if (values.containsKey("pointing")) session.pointing = values.getAsInteger("pointing");
            if (values.containsKey("hiddenHands")) session.hiddenHands = values.getAsInteger("hiddenHands");
            if (values.containsKey("aiReport")) session.aiReport = values.getAsString("aiReport");
            if (values.containsKey("rating")) session.rating = values.getAsFloat("rating");

            long id = db.speechDao().insert(session);
            if (id > 0) {
                getContext().getContentResolver().notifyChange(uri, null);
                return ContentUris.withAppendedId(CONTENT_URI, id);
            }
        }
        throw new IllegalArgumentException("Unknown or invalid URI for insert: " + uri);
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        int count;
        switch (uriMatcher.match(uri)) {
            case SESSIONS:
                count = db.speechDao().deleteAll();
                break;
            case SESSION_ID:
                long id = ContentUris.parseId(uri);
                count = db.speechDao().deleteSessionById(id);
                break;
            default:
                throw new IllegalArgumentException("Unknown URI for delete: " + uri);
        }
        getContext().getContentResolver().notifyChange(uri, null);
        return count;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection, @Nullable String[] selectionArgs) {
        if (uriMatcher.match(uri) == SESSION_ID && values != null) {
            SpeechSession session = new SpeechSession();
            session.id = (int) ContentUris.parseId(uri);
            if (values.containsKey("timestamp")) session.timestamp = values.getAsLong("timestamp");
            if (values.containsKey("wpm")) session.wpm = values.getAsFloat("wpm");
            if (values.containsKey("fillerWords")) session.fillerWords = values.getAsInteger("fillerWords");
            if (values.containsKey("transcript")) session.transcript = values.getAsString("transcript");
            if (values.containsKey("openHands")) session.openHands = values.getAsInteger("openHands");
            if (values.containsKey("closedHands")) session.closedHands = values.getAsInteger("closedHands");
            if (values.containsKey("pointing")) session.pointing = values.getAsInteger("pointing");
            if (values.containsKey("hiddenHands")) session.hiddenHands = values.getAsInteger("hiddenHands");
            if (values.containsKey("aiReport")) session.aiReport = values.getAsString("aiReport");
            if (values.containsKey("rating")) session.rating = values.getAsFloat("rating");

            int count = db.speechDao().update(session);
            getContext().getContentResolver().notifyChange(uri, null);
            return count;
        }
        throw new IllegalArgumentException("Unknown URI for update: " + uri);
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        switch (uriMatcher.match(uri)) {
            case SESSIONS:
                return "vnd.android.cursor.dir/" + AUTHORITY + ".sessions";
            case SESSION_ID:
                return "vnd.android.cursor.item/" + AUTHORITY + ".sessions";
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }
}
