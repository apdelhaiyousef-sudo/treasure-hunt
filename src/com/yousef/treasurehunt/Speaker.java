package com.yousef.treasurehunt;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;

/** The game's voice. Everything the player needs to know is said out loud. */
public final class Speaker {
    private static final String TAG = "EchoStrikeVoice";

    private TextToSpeech tts;
    private volatile boolean ready;
    private int pending;
    private int counter;
    private float rate = 1.05f;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastSayAt;
    private Runnable duckOff;
    private boolean ducked;

    public interface Ready { void onReady(boolean ok); }

    public void init(Context ctx, final Ready cb) {
        tts = new TextToSpeech(ctx.getApplicationContext(), new TextToSpeech.OnInitListener() {
            public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    int r = tts.setLanguage(Locale.US);
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "US English voice missing, using default");
                    }
                    tts.setSpeechRate(rate);
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        public void onStart(String id) { }
                        public void onDone(String id) { finish(); }
                        public void onError(String id) { finish(); }
                        @Override public void onError(String id, int code) { finish(); }
                    });
                    ready = true;
                    if (cb != null) cb.onReady(true);
                } else {
                    ready = false;
                    Log.e(TAG, "TextToSpeech failed: " + status);
                    if (cb != null) cb.onReady(false);
                }
            }
        });
    }

    private void finish() {
        synchronized (this) { if (pending > 0) pending--; }
    }

    /** Restores the music/effects level even if a speech callback never arrives. */
    private final Runnable restoreDuck = new Runnable() {
        public void run() {
            synchronized (Speaker.this) {
                if (ducked && duckOff != null) duckOff.run();
                duckOff = null;
                ducked = false;
            }
        }
    };

    public boolean isReady() { return ready; }

    public void setRate(float r) {
        rate = r;
        if (tts != null && ready) tts.setSpeechRate(r);
    }

    /**
     * Speak a line. Low-value chatter is dropped when the voice is already busy,
     * so the player never falls behind the action.
     */
    public void say(String text, boolean urgent, final Runnable onDuckOn, final Runnable onDuckOff) {
        if (text == null || text.length() == 0) return;
        if (tts == null || !ready) return;
        long now = System.currentTimeMillis();
        int nowPending;
        synchronized (this) {
            if (now - lastSayAt > 6000) pending = 0;   // a lost callback must not mute us for good
            nowPending = pending;
        }
        if (!urgent && nowPending >= 3) return;
        synchronized (this) {
            lastSayAt = now;
            pending = urgent && nowPending >= 3 ? 1 : pending + 1;
            counter++;
            duckOff = onDuckOff;
            if (!ducked && onDuckOn != null) {
                ducked = true;
                onDuckOn.run();
            }
            long est = Math.max(1400, (long) (text.length() * 72 / Math.max(0.5f, rate)));
            handler.removeCallbacks(restoreDuck);
            handler.postDelayed(restoreDuck, est);
        }
        Bundle params = new Bundle();
        tts.speak(text, urgent ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                params, "echo" + counter);
    }

    public void say(String text) { say(text, false, null, null); }

    public void stop() {
        if (tts != null) tts.stop();
        synchronized (this) { pending = 0; }
        handler.removeCallbacks(restoreDuck);
        restoreDuck.run();
    }

    public void shutdown() {
        handler.removeCallbacks(restoreDuck);
        if (tts != null) {
            try { tts.stop(); tts.shutdown(); } catch (Throwable ignored) { }
            tts = null;
            ready = false;
        }
    }
}
