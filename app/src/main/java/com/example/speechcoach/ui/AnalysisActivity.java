package com.example.speechcoach.ui;

import android.content.ContentValues;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.example.speechcoach.GeminiHelper;
import com.example.speechcoach.R;
import com.example.speechcoach.data.SessionProvider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.concurrent.Executors;

public class AnalysisActivity extends AppCompatActivity {

    private float wpm;
    private int fillers;
    private String transcript;
    private int openHands, closedHands, pointing, hidden;

    private AiReportFragment aiReportFragment;
    private StatsFragment statsFragment;
    private float sessionRating = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analysis);

        // Read passed data
        wpm         = getIntent().getFloatExtra("WPM", 0);
        fillers     = getIntent().getIntExtra("FILLERS", 0);
        transcript  = getIntent().getStringExtra("TRANSCRIPT");
        openHands   = getIntent().getIntExtra("OPEN_HANDS", 0);
        closedHands = getIntent().getIntExtra("CLOSED_HANDS", 0);
        pointing    = getIntent().getIntExtra("POINTING", 0);
        hidden      = getIntent().getIntExtra("HIDDEN_HANDS", 0);

        String existingReport = getIntent().getStringExtra("AI_REPORT");
        float  savedRating    = getIntent().getFloatExtra("RATING", 0f);

        // --- Fragments & ViewPager2 ---
        statsFragment = StatsFragment.newInstance(
                wpm, fillers,
                existingReport != null ? savedRating : 0f,
                openHands, closedHands, pointing, hidden);

        TranscriptFragment transcriptFragment =
                TranscriptFragment.newInstance(transcript != null ? transcript : "");

        // Rating will be updated after Gemini responds
        aiReportFragment = AiReportFragment.newInstance(
                existingReport != null ? existingReport : "Generating AI report...");

        ViewPager2 viewPager = findViewById(R.id.viewPager);
        viewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                switch (position) {
                    case 0: return statsFragment;
                    case 1: return transcriptFragment;
                    default: return aiReportFragment;
                }
            }
            @Override public int getItemCount() { return 3; }
        });

        TabLayout tabLayout = findViewById(R.id.tabLayout);
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch (position) {
                case 0: tab.setText("Overview"); break;
                case 1: tab.setText("Transcript"); break;
                case 2: tab.setText("AI Report"); break;
            }
        }).attach();

        // --- Generate AI Report or show saved one ---
        if (existingReport != null && !existingReport.isEmpty()) {
            // Review mode — all data already set
            sessionRating = savedRating;
            // Update stats fragment with the correct rating
            statsFragment.getArguments();  // rating already passed in newInstance
        } else {
            // New session: generate report via Gemini
            String gestureSummary = String.format(
                    "Gestures: Open(%d), Fist(%d), Point(%d), Hidden(%d).",
                    openHands, closedHands, pointing, hidden);

            GeminiHelper.generateReport(this, transcript, wpm, fillers, gestureSummary,
                    ContextCompat.getMainExecutor(this), new GeminiHelper.GeminiCallback() {
                        @Override
                        public void onSuccess(String report) {
                            float rating = parseRatingFromReport(report);
                            String cleanReport = report.replace("RATING: " + rating, "").trim();
                            sessionRating = rating;

                            // Update both fragments with the results
                            aiReportFragment.setReport(cleanReport);
                            statsFragment.setRating(rating);  // ← fix: update the star rating

                            saveSession(wpm, fillers, transcript, report, rating,
                                    openHands, closedHands, pointing, hidden);
                        }

                        @Override
                        public void onFailure(String error) {
                            aiReportFragment.setReport("Error generating report: " + error);
                        }
                    });
        }

        // Back / New Session button
        boolean isReviewMode = existingReport != null && !existingReport.isEmpty();
        com.google.android.material.button.MaterialButton btnNewSession = findViewById(R.id.btnNewSession);
        btnNewSession.setText(isReviewMode ? "Back to Dashboard" : "New Session");
        btnNewSession.setOnClickListener(v -> {
            startActivity(new Intent(this, DashboardActivity.class));
            finish();
        });
    }

    private void saveSession(float wpm, int fillers, String transcript, String report,
                             float rating, int open, int closed, int point, int hidden) {
        ContentValues values = new ContentValues();
        values.put("timestamp",  System.currentTimeMillis());
        values.put("wpm",        wpm);
        values.put("fillerWords",fillers);
        values.put("transcript", transcript);
        values.put("aiReport",   report);
        values.put("rating",     rating);
        values.put("openHands",  open);
        values.put("closedHands",closed);
        values.put("pointing",   point);
        values.put("hiddenHands",hidden);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                getContentResolver().insert(SessionProvider.CONTENT_URI, values);
                runOnUiThread(() ->
                        Toast.makeText(this, "Session Saved", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Failed to save session", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private float parseRatingFromReport(String report) {
        try {
            if (report.contains("RATING:")) {
                for (String line : report.split("\n")) {
                    if (line.trim().startsWith("RATING:")) {
                        return Float.parseFloat(line.replace("RATING:", "").trim());
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return 0.0f;
    }
}