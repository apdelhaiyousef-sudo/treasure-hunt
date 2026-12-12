package com.yousef.treasurehunt.core;

/** A mono PCM sound decoded from one of Zomblind's recorded audio files. */
public final class Sound {
    /** Playback rate of the mixer. All shipped files are converted to this rate. */
    public static final int RATE = 22050;

    public final float[] pcm;
    public final float gain;
    public final String name;

    public Sound(String name, float[] pcm, float gain) {
        this.name = name;
        this.pcm = pcm;
        this.gain = gain;
    }

    public float seconds() { return pcm.length / (float) RATE; }
}
