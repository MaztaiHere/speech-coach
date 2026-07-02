package com.example.speechcoach.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import com.google.android.material.materialswitch.MaterialSwitch;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.example.speechcoach.R;
import com.example.speechcoach.data.AppDatabase;
import androidx.room.Room;
import com.example.speechcoach.data.SpeechSession;
import java.util.concurrent.Executors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    public static final String PREFS_NAME    = "SpeechCoachPrefs";
    public static final String KEY_GEMINI    = "gemini_api_key";
    public static final String KEY_DEEPGRAM  = "deepgram_api_key";
    public static final String KEY_DARK_MODE = "dark_mode";

    private SharedPreferences prefs;
    private AppDatabase localDb;
    private ProgressBar progressBar;

    private ActivityResultLauncher<String>   backupLauncher;
    private ActivityResultLauncher<String[]> restoreLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs         = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        localDb = Room.databaseBuilder(getApplicationContext(), AppDatabase.class, "speech-db")
                .fallbackToDestructiveMigration()
                .build();
        progressBar   = findViewById(R.id.settingsProgressBar);

        setupBackupLauncher();
        setupRestoreLauncher();
        setupViews();
    }

    private void setupViews() {

        // Back
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Gemini API Key
        EditText etGemini    = findViewById(R.id.etGeminiKey);
        String savedGemini   = prefs.getString(KEY_GEMINI, "");
        if (!savedGemini.isEmpty()) etGemini.setText(savedGemini);

        findViewById(R.id.btnSaveGemini).setOnClickListener(v -> {
            String key = etGemini.getText().toString().trim();
            if (key.isEmpty()) {
                Toast.makeText(this, "Please enter a Gemini API key", Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.edit().putString(KEY_GEMINI, key).apply();
            Toast.makeText(this, "Gemini API key saved", Toast.LENGTH_SHORT).show();
        });

        // Deepgram API Key
        EditText etDeepgram  = findViewById(R.id.etDeepgramKey);
        String savedDeepgram = prefs.getString(KEY_DEEPGRAM, "");
        if (!savedDeepgram.isEmpty()) etDeepgram.setText(savedDeepgram);

        findViewById(R.id.btnSaveDeepgram).setOnClickListener(v -> {
            String key = etDeepgram.getText().toString().trim();
            if (key.isEmpty()) {
                Toast.makeText(this, "Please enter a Deepgram API key", Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.edit().putString(KEY_DEEPGRAM, key).apply();
            Toast.makeText(this, "Deepgram API key saved", Toast.LENGTH_SHORT).show();
        });

        // Dark Mode
        MaterialSwitch switchDarkMode = findViewById(R.id.switchDarkMode);
        switchDarkMode.setChecked(prefs.getBoolean(KEY_DARK_MODE, false));
        switchDarkMode.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.edit().putBoolean(KEY_DARK_MODE, isChecked).apply();
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });

        // Backup
        findViewById(R.id.btnBackup).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Backup Data")
                        .setMessage("This will export all your local sessions to a JSON file. Continue?")
                        .setPositiveButton("Backup", (dialog, which) ->
                                backupLauncher.launch("speechcoach_backup.json"))
                        .setNegativeButton("Cancel", null)
                        .show());

        // Restore
        findViewById(R.id.btnRestore).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Restore Data")
                        .setMessage("This will delete your current local data and replace it with the backup. This cannot be undone. Continue?")
                        .setPositiveButton("Restore", (dialog, which) ->
                                restoreLauncher.launch(new String[]{"application/json", "*/*"}))
                        .setNegativeButton("Cancel", null)
                        .show());
    }

    // ─── BACKUP ───────────────────────────────────────────────────────────────

    private void setupBackupLauncher() {
        backupLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                uri -> { if (uri != null) performBackup(uri); });
    }

    private void performBackup(Uri uri) {
        progressBar.setVisibility(View.VISIBLE);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                List<SpeechSession> sessions = localDb.speechDao().getAllSessions();
                JSONArray jsonArray = new JSONArray();
                for (SpeechSession s : sessions) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp",   s.timestamp);
                    obj.put("wpm",         s.wpm);
                    obj.put("fillerWords", s.fillerWords);
                    obj.put("transcript",  s.transcript);
                    obj.put("openHands",   s.openHands);
                    obj.put("closedHands", s.closedHands);
                    obj.put("pointing",    s.pointing);
                    obj.put("hiddenHands", s.hiddenHands);
                    obj.put("aiReport",    s.aiReport);
                    obj.put("rating",      s.rating);
                    jsonArray.put(obj);
                }

                OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(jsonArray.toString(2).getBytes());
                os.close();

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(SettingsActivity.this,
                            "Backup saved! (" + sessions.size() + " sessions)", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(SettingsActivity.this,
                            "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // ─── RESTORE ──────────────────────────────────────────────────────────────

    private void setupRestoreLauncher() {
        restoreLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> { if (uri != null) performRestore(uri); });
    }

    private void performRestore(Uri uri) {
        progressBar.setVisibility(View.VISIBLE);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                InputStream is = getContentResolver().openInputStream(uri);
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                is.close();

                JSONArray jsonArray = new JSONArray(sb.toString());
                int total = jsonArray.length();

                if (total == 0) {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(SettingsActivity.this,
                                "Restore complete (0 sessions)", Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                localDb.speechDao().deleteAll();
                
                int saved = 0;
                for (int i = 0; i < total; i++) {
                    try {
                        JSONObject obj    = jsonArray.getJSONObject(i);
                        SpeechSession s   = new SpeechSession();
                        s.timestamp       = obj.getLong("timestamp");
                        s.wpm             = (float) obj.getDouble("wpm");
                        s.fillerWords     = obj.getInt("fillerWords");
                        s.transcript      = obj.getString("transcript");
                        s.openHands       = obj.getInt("openHands");
                        s.closedHands     = obj.getInt("closedHands");
                        s.pointing        = obj.getInt("pointing");
                        s.hiddenHands     = obj.getInt("hiddenHands");
                        s.aiReport        = obj.getString("aiReport");
                        s.rating          = (float) obj.getDouble("rating");

                        localDb.speechDao().insert(s);
                        saved++;
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                final int finalSaved = saved;
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(SettingsActivity.this,
                            "Restore complete! (" + finalSaved + " sessions)", Toast.LENGTH_SHORT).show();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(SettingsActivity.this, "Restore failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}