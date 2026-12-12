package com.yousef.treasurehunt.core;

/** The audio side of the world: where the listener is and what is sounding. */
public final class AudioScene {
    public volatile float listenerX, listenerZ, listenerYaw;
    public volatile float masterGain = 1f;
    /** 1 = full volume, lower while the voice is talking so speech stays clear. */
    public volatile float duck = 1f;

    public final Emitter[] emitters;
    private final OneShot[] shots;
    private int shotWrite;

    public AudioScene(int maxEmitters, int maxShots) {
        emitters = new Emitter[maxEmitters];
        for (int i = 0; i < maxEmitters; i++) emitters[i] = new Emitter(null);
        shots = new OneShot[maxShots];
        for (int i = 0; i < maxShots; i++) shots[i] = new OneShot();
    }

    public OneShot[] shots() { return shots; }

    public void play(Sound s, float x, float z, float gain) {
        play(s, x, z, gain, 1f);
    }

    public void play(Sound s, float x, float z, float gain, float occlusion) {
        if (s == null) return;
        OneShot o = shots[shotWrite];
        shotWrite = (shotWrite + 1) % shots.length;
        synchronized (o) {
            o.sound = s;
            o.x = x;
            o.z = z;
            o.gain = gain * s.gain;
            o.occ = occlusion;
            o.cursor = 0;
            o.lp = 0;
            o.active = true;
            o.coef = 1f; // resolved by the mixer on first block
        }
    }

    /** Stop every positional sound, used on death and when leaving the game. */
    public void silence() {
        for (Emitter e : emitters) e.active = false;
        for (OneShot o : shots) synchronized (o) { o.active = false; }
    }
}
