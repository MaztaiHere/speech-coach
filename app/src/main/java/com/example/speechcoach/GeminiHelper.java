package com.example.speechcoach;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.speechcoach.ui.SettingsActivity;
import com.google.ai.client.generativeai.GenerativeModel;
import com.google.ai.client.generativeai.java.GenerativeModelFutures;
import com.google.ai.client.generativeai.type.Content;
import com.google.ai.client.generativeai.type.GenerateContentResponse;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.Executor;

public class GeminiHelper {

    public interface GeminiCallback {
        void onSuccess(String report);
        void onFailure(String error);
    }

    public static void generateReport(
            Context context,
            String transcript,
            float wpm,
            int fillers,
            String gestureSummary,
            Executor executor,
            GeminiCallback callback
    ) {
        SharedPreferences prefs = context.getSharedPreferences(SettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
        String apiKey = prefs.getString(SettingsActivity.KEY_GEMINI, "");

        if (apiKey.isEmpty()) {
            callback.onFailure("Gemini API key not set. Please add it in Settings.");
            return;
        }

        GenerativeModel gm = new GenerativeModel("gemini-2.5-flash", apiKey);
        GenerativeModelFutures model = GenerativeModelFutures.from(gm);

        String prompt = "Act as a professional Speech Coach. Analyze this public speaking session:\n\n" +
                "SPEECH METRICS:\n" +
                "- Words Per Minute: " + wpm + " (Ideal is 130-160)\n" +
                "- Filler Words Used: " + fillers + "\n\n" +
                "BODY LANGUAGE METRICS:\n" +
                "- " + gestureSummary + "\n\n" +
                "TRANSCRIPT:\n" +
                "\"" + transcript + "\"\n\n" +
                "TASK:\n" +
                "1. Provide a concise 3-bullet point feedback report covering: Pace & Fluency, Body Language, and Clarity.\n" +
                "2. Assign a strict rating out of 5 stars based on these metrics.\n" +
                "3. IMPORTANT: The very last line of your response MUST be exactly in this format: 'RATING: X.X' (e.g., RATING: 4.5)";

        Content content = new Content.Builder().addText(prompt).build();
        ListenableFuture<GenerateContentResponse> response = model.generateContent(content);

        Futures.addCallback(response, new FutureCallback<GenerateContentResponse>() {
            @Override
            public void onSuccess(GenerateContentResponse result) {
                callback.onSuccess(result.getText());
            }

            @Override
            public void onFailure(Throwable t) {
                callback.onFailure(t.getMessage());
            }
        }, executor);
    }
}