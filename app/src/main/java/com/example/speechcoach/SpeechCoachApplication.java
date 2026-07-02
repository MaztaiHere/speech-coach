package com.example.speechcoach;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class SpeechCoachApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        // Read the saved Dark Mode status and apply it immediately when the app launches!
        SharedPreferences prefs = getSharedPreferences("SpeechCoachPrefs", Context.MODE_PRIVATE);
        boolean isDarkMode = prefs.getBoolean("dark_mode", false);

        AppCompatDelegate.setDefaultNightMode(
                isDarkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}
