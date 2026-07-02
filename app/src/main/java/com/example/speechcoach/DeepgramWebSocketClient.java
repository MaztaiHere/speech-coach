package com.example.speechcoach;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

import com.example.speechcoach.ui.SettingsActivity;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

import org.json.JSONArray;
import org.json.JSONObject;

public class DeepgramWebSocketClient {

    private static final int SAMPLE_RATE = 16000;

    private static final List<String> FILLERS = Arrays.asList(
            "um", "umm", "uh", "like", "basically", "literally",
            "actually", "so", "i mean", "you know", "mm-hm"
    );

    private final Context context;
    private WebSocket webSocket;
    private AudioRecord audioRecord;
    private boolean isRecording = false;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final DeepgramCallback callback;

    public interface DeepgramCallback {
        void onConnected();
        void onTranscriptReceived(String transcript, boolean isFinal);
        void onFillerWordDetected(String fillerWord);
        void onError(String error);
    }

    public DeepgramWebSocketClient(Context context, DeepgramCallback callback) {
        this.context = context;
        this.callback = callback;
    }

    public void startStreaming() {
        SharedPreferences prefs = context.getSharedPreferences(SettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
        String apiKey = prefs.getString(SettingsActivity.KEY_DEEPGRAM, "");

        if (apiKey.isEmpty()) {
            callback.onError("Deepgram API key not set. Please add it in Settings.");
            return;
        }

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();

        String url = "wss://api.deepgram.com/v1/listen?encoding=linear16&sample_rate=" + SAMPLE_RATE + "&model=nova-2&filler_words=true";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "Token " + apiKey)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                callback.onConnected();
                startRecordingAndStreaming();
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                parseDeepgramResponse(text);
            }

            @Override
            public void onClosing(WebSocket webSocket, int code, String reason) {
                webSocket.close(1000, null);
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                callback.onError(t.getMessage());
            }
        });
    }

    @SuppressLint("MissingPermission")
    private void startRecordingAndStreaming() {
        int bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize);

        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            callback.onError("Audio Record Init Failed");
            return;
        }

        audioRecord.startRecording();
        isRecording = true;

        executorService.execute(() -> {
            byte[] buffer = new byte[2048];
            while (isRecording) {
                int read = audioRecord.read(buffer, 0, buffer.length);
                if (read > 0) webSocket.send(ByteString.of(buffer, 0, read));
            }
        });
    }

    public void stopStreaming() {
        isRecording = false;
        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
        }
        if (webSocket != null) webSocket.close(1000, "Normal Closure");
    }

    private void parseDeepgramResponse(String jsonResponse) {
        try {
            JSONObject json = new JSONObject(jsonResponse);
            if (!json.has("channel")) return;

            JSONObject alternatives = json.getJSONObject("channel")
                    .getJSONArray("alternatives").getJSONObject(0);
            String transcript = alternatives.getString("transcript");
            boolean isFinal = json.getBoolean("is_final");

            if (!transcript.isEmpty()) {
                callback.onTranscriptReceived(transcript, isFinal);

                if (isFinal && alternatives.has("words")) {
                    JSONArray words = alternatives.getJSONArray("words");
                    for (int i = 0; i < words.length(); i++) {
                        String word = words.getJSONObject(i).getString("word")
                                .toLowerCase().replaceAll("[^a-z\\s]", "").trim();
                        if (FILLERS.contains(word)) callback.onFillerWordDetected(word);
                    }
                }
            }
        } catch (Exception e) {
            Log.e("Deepgram", "JSON Parse Error: " + e.getMessage());
        }
    }
}