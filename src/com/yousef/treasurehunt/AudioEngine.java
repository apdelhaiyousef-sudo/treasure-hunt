package com.yousef.treasurehunt;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.Log;

import com.yousef.treasurehunt.core.AudioScene;
import com.yousef.treasurehunt.core.Mixer;
import com.yousef.treasurehunt.core.Sound;

/** Owns the AudioTrack and the mixing thread. All sounds are generated, none loaded. */
public final class AudioEngine {
    private static final String TAG = "EchoStrikeAudio";
    private static final int BLOCK = 512;

    private final AudioScene scene;
    private final Mixer mixer;
    private final float[] mixBuf = new float[BLOCK * 2];
    private final short[] pcm = new short[BLOCK * 2];
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    private boolean failed;

    public AudioEngine(AudioScene scene) {
        this.scene = scene;
        this.mixer = new Mixer(scene.emitters.length, scene.shots().length);
    }

    public boolean isRunning() { return running && !failed; }

    public synchronized void start() {
        if (running) return;
        try {
            int minBytes = AudioTrack.getMinBufferSize(Sound.RATE,
                    AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            if (minBytes <= 0) minBytes = BLOCK * 4;
            int bufBytes = Math.max(minBytes, BLOCK * 2 * 2 * 3);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, Sound.RATE,
                    AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes, AudioTrack.MODE_STREAM);
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                failed = true;
                Log.e(TAG, "AudioTrack failed to initialise");
                track.release();
                track = null;
                return;
            }
            track.setStereoVolume(1f, 1f);
            track.play();
        } catch (Throwable t) {
            failed = true;
            Log.e(TAG, "AudioTrack unavailable: " + t);
            return;
        }
        running = true;
        thread = new Thread(new Runnable() {
            public void run() { loop(); }
        }, "echo-audio");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    private void loop() {
        while (running) {
            try {
                mixer.mix(mixBuf, BLOCK, scene);
                for (int i = 0; i < mixBuf.length; i++) {
                    float v = mixBuf[i];
                    if (v > 1f) v = 1f;
                    if (v < -1f) v = -1f;
                    pcm[i] = (short) (v * 32000f);
                }
                AudioTrack t = track;
                if (t != null) {
                    int written = 0;
                    while (written < pcm.length && running) {
                        int n = t.write(pcm, written, pcm.length - written);
                        if (n <= 0) break;
                        written += n;
                    }
                }
            } catch (Throwable e) {
                Log.e(TAG, "mix loop error: " + e);
                failed = true;
                running = false;
            }
        }
    }

    public synchronized void pause() {
        scene.masterGain = 0f;
        AudioTrack t = track;
        if (t != null) {
            try { t.pause(); } catch (Throwable ignored) { }
        }
    }

    public synchronized void resume() {
        scene.masterGain = 1f;
        AudioTrack t = track;
        if (t != null) {
            try { t.play(); } catch (Throwable ignored) { }
        }
    }

    public synchronized void stop() {
        running = false;
        Thread th = thread;
        thread = null;
        if (th != null) {
            try { th.join(400); } catch (InterruptedException ignored) { }
        }
        AudioTrack t = track;
        track = null;
        if (t != null) {
            try { t.pause(); t.flush(); t.stop(); } catch (Throwable ignored) { }
            try { t.release(); } catch (Throwable ignored) { }
        }
        scene.silence();
    }
}
