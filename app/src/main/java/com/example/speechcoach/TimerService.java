package com.example.speechcoach;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log; // Import for Logging

public class TimerService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int seconds = 0;
    private Runnable runnable;
    private boolean isRunning = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d("TimerService", "Service Started"); // Debug Log
        if (!isRunning) {
            seconds = 0;
            isRunning = true;
            startTimer();
        }
        return START_STICKY; //tells android to restart the service if was killed before because of memory issues.
    }

    private void startTimer() {
        runnable = new Runnable() {
            @Override
            public void run() {
                // Log every second to prove it's running
                Log.d("TimerService", "Tick: " + seconds);

                Intent intent = new Intent("TIMER_UPDATE");
                intent.setPackage(getPackageName());
                intent.putExtra("seconds", seconds);
                sendBroadcast(intent);

                seconds++;
                if (isRunning) {
                    handler.postDelayed(this, 1000);
                }
            }
        };
        handler.post(runnable);
    }

    @Override
    public void onDestroy() {
        Log.d("TimerService", "Service Destroyed");
        super.onDestroy();
        isRunning = false;
        if (runnable != null) handler.removeCallbacks(runnable);
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}