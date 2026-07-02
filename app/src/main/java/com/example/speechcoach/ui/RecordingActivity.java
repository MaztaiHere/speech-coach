package com.example.speechcoach.ui;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.speechcoach.DeepgramWebSocketClient;
import com.example.speechcoach.GestureHelper;
import com.example.speechcoach.R;
import com.example.speechcoach.TimerService;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.snackbar.Snackbar;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker.HandLandmarkerOptions;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RecordingActivity extends AppCompatActivity {

    // ── UI Views ──────────────────────────────────────────────────────────────
    private PreviewView previewView;
    private Button btnStartAnalysis, btnStopAnalysis;
    private TextView tvTimer, tvLiveText, tvGestureFeedback, tvDateTime, tvLocation;

    // ── Session data ──────────────────────────────────────────────────────────
    private DeepgramWebSocketClient deepgramClient;
    private StringBuilder fullTranscript = new StringBuilder();
    private int fillerCount = 0;
    private long startTime;

    // ── Gesture counters ──────────────────────────────────────────────────────
    private int countOpenHands = 0, countClosedHands = 0, countPointing = 0, countHandsHidden = 0;

    // ── MediaPipe ─────────────────────────────────────────────────────────────
    private HandLandmarker handLandmarker;
    private ExecutorService backgroundExecutor;
    private int framesSinceLastHand = 0;

    // ── Timer BroadcastReceiver (from TimerService) ───────────────────────────
    private final BroadcastReceiver timerReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int s = intent.getIntExtra("seconds", 0);
            tvTimer.setText(String.format("%02d:%02d", s / 60, s % 60));
        }
    };

    // ── Network BroadcastReceiver ─────────────────────────────────────────────
    private NetworkChangeReceiver networkChangeReceiver;
    private boolean isNetworkConnected = true;

    // ── Date/Time/Location ────────────────────────────────────────────────────
    private FusedLocationProviderClient fusedLocationClient;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private Runnable clockRunnable;
    private static final int PERMISSION_CAMERA_AUDIO = 101;
    private static final int PERMISSION_LOCATION     = 102;

    // ═════════════════════════════════════════════════════════════════════════
    //  Lifecycle
    // ═════════════════════════════════════════════════════════════════════════

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recording);

        initViews();
        backgroundExecutor = Executors.newSingleThreadExecutor();

        if (allPermissionsGranted()) {
            setupMediaPipe();
            setupCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO},
                    PERMISSION_CAMERA_AUDIO);
        }

        btnStartAnalysis.setOnClickListener(v -> prepareSession());
        btnStopAnalysis.setOnClickListener(v -> stopSession());
    }

    @Override
    protected void onResume() {
        super.onResume();

        // — Network BroadcastReceiver —
        networkChangeReceiver = new NetworkChangeReceiver(new NetworkChangeReceiver.NetworkListener() {
            @Override public void onNetworkConnected() {
                isNetworkConnected = true;
                Snackbar.make(findViewById(android.R.id.content),
                        "✅ Connection restored", Snackbar.LENGTH_SHORT).show();
            }
            @Override public void onNetworkDisconnected() {
                isNetworkConnected = false;
                Snackbar.make(findViewById(android.R.id.content),
                        "⚠️ No internet — Deepgram & AI features unavailable",
                        Snackbar.LENGTH_LONG).show();
            }
        });
        registerReceiver(networkChangeReceiver,
                new IntentFilter("android.net.conn.CONNECTIVITY_CHANGE"));

        // — Start live clock —
        startDateTimeUpdater();

        // — Fetch location once —
        fetchLocation();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(networkChangeReceiver); } catch (Exception ignored) {}
        clockHandler.removeCallbacks(clockRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        backgroundExecutor.shutdown();
        if (handLandmarker != null) handLandmarker.close();
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Init
    // ═════════════════════════════════════════════════════════════════════════

    private void initViews() {
        previewView       = findViewById(R.id.previewView);
        btnStartAnalysis  = findViewById(R.id.btnStartAnalysis);
        btnStopAnalysis   = findViewById(R.id.btnStopAnalysis);
        tvTimer           = findViewById(R.id.tvTimer);
        tvLiveText        = findViewById(R.id.tvLiveText);
        tvGestureFeedback = findViewById(R.id.tvGestureFeedback);
        tvDateTime        = findViewById(R.id.tvDateTime);
        tvLocation        = findViewById(R.id.tvLocation);
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Date/Time & Location
    // ═════════════════════════════════════════════════════════════════════════

    private void startDateTimeUpdater() {
        clockRunnable = new Runnable() {
            @Override public void run() {
                java.text.SimpleDateFormat sdf =
                        new java.text.SimpleDateFormat("dd MMM  HH:mm:ss", Locale.getDefault());
                tvDateTime.setText(sdf.format(new java.util.Date()));
                clockHandler.postDelayed(this, 1000);
            }
        };
        clockHandler.post(clockRunnable);
    }

    private void fetchLocation() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_LOCATION);
            return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location == null) { tvLocation.setText("📍 Unknown"); return; }
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> addresses =
                        geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                if (addresses != null && !addresses.isEmpty()) {
                    String city    = addresses.get(0).getLocality();
                    String country = addresses.get(0).getCountryCode();
                    tvLocation.setText("📍 " + (city != null ? city + ", " : "") + country);
                } else {
                    tvLocation.setText("📍 Unknown");
                }
            } catch (Exception e) {
                tvLocation.setText("📍 Unknown");
            }
        });
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  MediaPipe
    // ═════════════════════════════════════════════════════════════════════════

    private void setupMediaPipe() {
        BaseOptions.Builder baseOptionsBuilder = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task");

        HandLandmarkerOptions options = HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(2)
                .setResultListener(this::onHandResult)
                .setErrorListener(e -> Log.e("MediaPipe", "Error: " + e.getMessage()))
                .build();

        try {
            handLandmarker = HandLandmarker.createFromOptions(this, options);
        } catch (Exception e) {
            Log.e("MediaPipe", "Initialization failed", e);
        }
    }

    private void onHandResult(HandLandmarkerResult result, MPImage image) {
        runOnUiThread(() -> {
            if (result.landmarks().isEmpty()) {
                framesSinceLastHand++;
                if (framesSinceLastHand > 50) {
                    tvGestureFeedback.setText("⚠️ Hands Hidden");
                    tvGestureFeedback.setTextColor(Color.RED);
                    if (framesSinceLastHand % 50 == 0) countHandsHidden++;
                }
            } else {
                framesSinceLastHand = 0;
                GestureHelper.SpeakerGesture gesture =
                        GestureHelper.classifyGesture(result.landmarks().get(0));
                switch (gesture) {
                    case OPEN_HANDS:
                        tvGestureFeedback.setText("✅ Open Gesture");
                        tvGestureFeedback.setTextColor(Color.GREEN);
                        countOpenHands++;
                        break;
                    case CLOSED_FIST:
                        tvGestureFeedback.setText("⚠️ Relax Hands (Fist)");
                        tvGestureFeedback.setTextColor(Color.YELLOW);
                        countClosedHands++;
                        break;
                    case POINTING:
                        tvGestureFeedback.setText("⚠️ Don't Point");
                        tvGestureFeedback.setTextColor(Color.YELLOW);
                        countPointing++;
                        break;
                    default:
                        tvGestureFeedback.setText("Hands Detected");
                        tvGestureFeedback.setTextColor(Color.WHITE);
                }
            }
        });
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Session control
    // ═════════════════════════════════════════════════════════════════════════

    private void prepareSession() {
        btnStartAnalysis.setEnabled(false);
        btnStartAnalysis.setText("Connecting...");

        fullTranscript.setLength(0);
        fillerCount = 0;
        countOpenHands = 0; countClosedHands = 0; countPointing = 0; countHandsHidden = 0;

        startDeepgram();
    }

    private void startActualRecording() {
        runOnUiThread(() -> {
            btnStartAnalysis.setVisibility(View.GONE);
            btnStopAnalysis.setVisibility(View.VISIBLE);
            tvLiveText.setText("Listening...");
            startTime = System.currentTimeMillis();

            startService(new Intent(this, TimerService.class));
            ContextCompat.registerReceiver(this, timerReceiver,
                    new IntentFilter("TIMER_UPDATE"), ContextCompat.RECEIVER_NOT_EXPORTED);
        });
    }

    private void startDeepgram() {
        deepgramClient = new DeepgramWebSocketClient(this, new DeepgramWebSocketClient.DeepgramCallback() {
            @Override public void onConnected() { startActualRecording(); }

            @Override public void onTranscriptReceived(String transcript, boolean isFinal) {
                runOnUiThread(() -> {
                    tvLiveText.setText(highlightFillers(transcript));
                    if (isFinal) fullTranscript.append(transcript).append(" ");
                });
            }

            @Override public void onFillerWordDetected(String fillerWord) {
                runOnUiThread(() -> fillerCount++);
            }

            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    Toast.makeText(RecordingActivity.this,
                            "Connection Error: " + error, Toast.LENGTH_LONG).show();
                    btnStartAnalysis.setEnabled(true);
                    btnStartAnalysis.setText("Start Analysis");
                });
            }
        });
        deepgramClient.startStreaming();
    }

    private void stopSession() {
        if (deepgramClient != null) deepgramClient.stopStreaming();
        stopService(new Intent(this, TimerService.class));
        try { unregisterReceiver(timerReceiver); } catch (Exception ignored) {}

        long durationSec = Math.max(1, (System.currentTimeMillis() - startTime) / 1000);
        String finalTranscriptStr = fullTranscript.toString();
        int wordCount = finalTranscriptStr.trim().isEmpty()
                ? 0 : finalTranscriptStr.trim().split("\\s+").length;
        float wpm = (float) wordCount / durationSec * 60;

        Intent i = new Intent(this, AnalysisActivity.class);
        i.putExtra("WPM",          wpm);
        i.putExtra("FILLERS",      fillerCount);
        i.putExtra("TRANSCRIPT",   finalTranscriptStr);
        i.putExtra("OPEN_HANDS",   countOpenHands);
        i.putExtra("CLOSED_HANDS", countClosedHands);
        i.putExtra("POINTING",     countPointing);
        i.putExtra("HIDDEN_HANDS", countHandsHidden);
        startActivity(i);
        finish();
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Camera
    // ═════════════════════════════════════════════════════════════════════════

    private void setupCamera() {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();
                imageAnalysis.setAnalyzer(backgroundExecutor, img -> {
                    detectHands(img);
                    img.close();
                });

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this,
                        CameraSelector.DEFAULT_FRONT_CAMERA, preview, imageAnalysis);
            } catch (Exception e) {
                Log.e("CameraX", "Binding failed", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void detectHands(ImageProxy imageProxy) {
        if (handLandmarker != null) {
            handLandmarker.detectAsync(
                    new BitmapImageBuilder(imageProxy.toBitmap()).build(),
                    System.currentTimeMillis());
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Permissions
    // ═════════════════════════════════════════════════════════════════════════

    private boolean allPermissionsGranted() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == PERMISSION_CAMERA_AUDIO && allPermissionsGranted()) {
            setupMediaPipe();
            setupCamera();
        } else if (code == PERMISSION_LOCATION) {
            fetchLocation();          // retry after user grants location
        } else if (code == PERMISSION_CAMERA_AUDIO) {
            Toast.makeText(this, "Camera & Audio permissions required", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    //  Helpers
    // ═════════════════════════════════════════════════════════════════════════

    private SpannableString highlightFillers(String text) {
        SpannableString s = new SpannableString(text);
        Pattern p = Pattern.compile("(?i)\\b(um|uh|like|basically|literally|actually|so|i mean)\\b");
        Matcher m = p.matcher(text);
        while (m.find()) {
            s.setSpan(new ForegroundColorSpan(Color.RED), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }
}