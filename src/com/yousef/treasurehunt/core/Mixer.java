package com.yousef.treasurehunt.core;

/**
 * Software mixer: turns emitters and one-shots into interleaved stereo floats.
 * Position becomes inter-aural level difference (equal-power pan), distance
 * becomes volume plus a one-pole low pass, so far enemies sound quiet and dull.
 */
public final class Mixer {
    private static final int BLOCK = 64;
    private static final float REF_DIST = 7f;
    private static final float MIN_DIST = 1.2f;

    private final double[] cursor;
    private final float[] lp;
    private final float[] gl;
    private final float[] gr;
    private final float[] coef;
    private final boolean[] wasActive;

    public Mixer(int emitterCount, int shotCount) {
        cursor = new double[emitterCount];
        lp = new float[emitterCount];
        gl = new float[emitterCount];
        gr = new float[emitterCount];
        coef = new float[emitterCount];
        wasActive = new boolean[emitterCount];
    }

    /** Mix `frames` frames of stereo into out (length >= frames*2). */
    public void mix(float[] out, int frames, AudioScene scene) {
        int need = frames * 2;
        for (int i = 0; i < need; i++) out[i] = 0f;

        float lx = scene.listenerX, lz = scene.listenerZ, yaw = scene.listenerYaw;
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        float master = scene.masterGain * scene.duck;
        if (master <= 0.0001f) return;

        Emitter[] em = scene.emitters;
        for (int b = 0; b < frames; b += BLOCK) {
            int n = Math.min(BLOCK, frames - b);

            for (int i = 0; i < em.length; i++) {
                Emitter e = em[i];
                boolean on = e.active && e.sound != null;
                if (!on) { wasActive[i] = false; continue; }
                if (!wasActive[i]) { cursor[i] = 0; lp[i] = 0; wasActive[i] = true; }
                float dx = e.x - lx, dz = e.z - lz;
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < MIN_DIST) d = MIN_DIST;
                float pan = (dx * cos - dz * sin) / d;
                if (pan > 1f) pan = 1f;
                if (pan < -1f) pan = -1f;
                float occ = e.occlusion;
                float vol = (float) (1.0 / (1.0 + d / REF_DIST)) * e.volume * e.sound.gain * occ;
                float ang = (float) ((pan + 1f) * Math.PI / 4f);
                gl[i] = (float) Math.cos(ang) * vol;
                gr[i] = (float) Math.sin(ang) * vol;
                float cutoff = 16000f / (1f + d / 3.5f) * (0.45f + 0.55f * occ);
                if (cutoff < 400f) cutoff = 400f;
                coef[i] = (float) Math.exp(-2 * Math.PI * cutoff / Sound.RATE);
            }

            for (int i = 0; i < em.length; i++) {
                Emitter e = em[i];
                if (!e.active || e.sound == null) continue;
                float[] pcm = e.sound.pcm;
                int len = pcm.length;
                if (len == 0) continue;
                double c = cursor[i];
                float p = lp[i], k = coef[i], l = gl[i], r = gr[i];
                for (int f = 0; f < n; f++) {
                    int idx = (int) c;
                    if (idx >= len) { idx = 0; c = 0; }
                    float s = pcm[idx];
                    c += 1.0;
                    p = (1 - k) * s + k * p;
                    int o = (b + f) * 2;
                    out[o] += p * l;
                    out[o + 1] += p * r;
                }
                cursor[i] = c;
                lp[i] = p;
            }

            OneShot[] shots = scene.shots();
            for (OneShot s : shots) {
                boolean on;
                synchronized (s) { on = s.active && s.sound != null; }
                if (!on) continue;
                if (s.coef == 1f) {  // resolve gains once, the source does not move
                    float dx = s.x - lx, dz = s.z - lz;
                    float d = (float) Math.sqrt(dx * dx + dz * dz);
                    if (d < MIN_DIST) d = MIN_DIST;
                    float pan = (dx * cos - dz * sin) / d;
                    if (pan > 1f) pan = 1f;
                    if (pan < -1f) pan = -1f;
                    float vol = (float) (1.0 / (1.0 + d / REF_DIST)) * s.gain * s.occ;
                    float ang = (float) ((pan + 1f) * Math.PI / 4f);
                    s.gl = (float) Math.cos(ang) * vol;
                    s.gr = (float) Math.sin(ang) * vol;
                    float cutoff = 16000f / (1f + d / 3.5f);
                    if (cutoff < 450f) cutoff = 450f;
                    s.coef = (float) Math.exp(-2 * Math.PI * cutoff / Sound.RATE);
                }
                float[] pcm = s.sound.pcm;
                int len = pcm.length;
                int cur = s.cursor;
                float p = s.lp, k = s.coef;
                for (int f = 0; f < n; f++) {
                    int idx = cur + f;
                    if (idx >= len) break;
                    p = (1 - k) * pcm[idx] + k * p;
                    int o = (b + f) * 2;
                    out[o] += p * s.gl;
                    out[o + 1] += p * s.gr;
                }
                s.cursor = cur + n;
                s.lp = p;
                if (s.cursor >= len) synchronized (s) { s.active = false; }
            }
        }

        for (int i = 0; i < need; i++) out[i] = softClip(out[i] * master);
    }

    private static float softClip(float x) {
        if (x > 0.85f) return 0.85f + 0.15f * (float) Math.tanh((x - 0.85f) / 0.15f);
        if (x < -0.85f) return -0.85f + 0.15f * (float) Math.tanh((x + 0.85f) / 0.15f);
        return x;
    }
}
