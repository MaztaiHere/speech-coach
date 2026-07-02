package com.example.speechcoach.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.room.Room;

import com.example.speechcoach.R;
import com.example.speechcoach.data.AppDatabase;
import com.example.speechcoach.data.SessionProvider;
import com.example.speechcoach.data.SpeechSession;
import com.google.firebase.auth.FirebaseAuth;

import androidx.core.view.GravityCompat;
import java.util.ArrayList;
import java.util.List;
import android.database.Cursor;
import java.util.concurrent.Executors;

public class DashboardActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AppDatabase localDb;
    private DrawerLayout drawerLayout;
    private Spinner spinnerSort;
    private String currentSortOrder = "timestamp DESC"; // default

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        localDb = Room.databaseBuilder(getApplicationContext(), AppDatabase.class, "speech-db")
                .fallbackToDestructiveMigration()
                .build();

        drawerLayout = findViewById(R.id.drawerLayout);

        // ── Sort Spinner ──────────────────────────────────────────────────────
        spinnerSort = findViewById(R.id.spinnerSort);
        String[] sortOptions = {"Newest First", "Oldest First", "Highest Rated", "Lowest Rated"};
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, sortOptions);
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSort.setAdapter(sortAdapter);
        spinnerSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, android.view.View view, int pos, long id) {
                switch (pos) {
                    case 0: currentSortOrder = "timestamp DESC"; break;
                    case 1: currentSortOrder = "timestamp ASC";  break;
                    case 2: currentSortOrder = "rating DESC";    break;
                    case 3: currentSortOrder = "rating ASC";     break;
                }
                loadSessionsFromProvider();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Hamburger
        findViewById(R.id.btnHamburger).setOnClickListener(v -> {
            if (drawerLayout.isDrawerOpen(GravityCompat.END)) {
                drawerLayout.closeDrawer(GravityCompat.END);
            } else {
                drawerLayout.openDrawer(GravityCompat.END);
            }
        });

        // Home
        findViewById(R.id.navHome).setOnClickListener(v ->
                drawerLayout.closeDrawer(GravityCompat.END));

        // Settings
        findViewById(R.id.navSettings).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            startActivity(new Intent(DashboardActivity.this, SettingsActivity.class));
        });

        // Sign Out
        findViewById(R.id.navSignOut).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showSignOutDialog();
        });

        // New Session FAB
        findViewById(R.id.btnNewSession).setOnClickListener(v -> checkKeysAndStart());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadSessionsFromProvider();
    }

    private void loadSessionsFromProvider() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<SpeechSession> sessions = new ArrayList<>();
            Cursor cursor = getContentResolver().query(
                    SessionProvider.CONTENT_URI,
                    null, null, null, currentSortOrder
            );

            if (cursor != null) {
                while (cursor.moveToNext()) {
                    SpeechSession s = new SpeechSession();
                    s.id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
                    s.timestamp = cursor.getLong(cursor.getColumnIndexOrThrow("timestamp"));
                    s.wpm = cursor.getFloat(cursor.getColumnIndexOrThrow("wpm"));
                    s.fillerWords = cursor.getInt(cursor.getColumnIndexOrThrow("fillerWords"));
                    s.transcript = cursor.getString(cursor.getColumnIndexOrThrow("transcript"));
                    s.openHands = cursor.getInt(cursor.getColumnIndexOrThrow("openHands"));
                    s.closedHands = cursor.getInt(cursor.getColumnIndexOrThrow("closedHands"));
                    s.pointing = cursor.getInt(cursor.getColumnIndexOrThrow("pointing"));
                    s.hiddenHands = cursor.getInt(cursor.getColumnIndexOrThrow("hiddenHands"));
                    s.aiReport = cursor.getString(cursor.getColumnIndexOrThrow("aiReport"));
                    s.rating = cursor.getFloat(cursor.getColumnIndexOrThrow("rating"));
                    sessions.add(s);
                }
                cursor.close();
            }

            runOnUiThread(() -> recyclerView.setAdapter(new SpeechAdapter(sessions)));
        });
    }

    private void checkKeysAndStart() {
        SharedPreferences prefs = getSharedPreferences(SettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
        String gemini   = prefs.getString(SettingsActivity.KEY_GEMINI, "");
        String deepgram = prefs.getString(SettingsActivity.KEY_DEEPGRAM, "");

        boolean geminiMissing   = gemini.isEmpty();
        boolean deepgramMissing = deepgram.isEmpty();

        if (!geminiMissing && !deepgramMissing) {
            // Both keys present — proceed normally
            startActivity(new Intent(this, RecordingActivity.class));
            return;
        }

        // Build a friendly message listing which key(s) are missing
        StringBuilder msg = new StringBuilder("The following API key(s) are not set:\n");
        if (geminiMissing)   msg.append("\n• Gemini API Key  (needed for AI coaching reports)");
        if (deepgramMissing) msg.append("\n• Deepgram API Key  (needed for speech transcription)");
        msg.append("\n\nWould you like to go to Settings to add them?");

        new MaterialAlertDialogBuilder(this)
                .setTitle("API Keys Missing")
                .setMessage(msg.toString())
                .setPositiveButton("Go to Settings", (dialog, which) ->
                        startActivity(new Intent(this, SettingsActivity.class)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSignOutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to sign out?")
                .setPositiveButton("Sign Out", (dialog, which) -> {
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}