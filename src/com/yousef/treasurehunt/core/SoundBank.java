package com.yousef.treasurehunt.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Loads Zomblind's recorded sound files. The audio itself is not ours: it comes
 * from the Zomblind project (c) 2013 Antonio Fernandez Ares, Apache License 2.0.
 */
public final class SoundBank {

    public interface Loader {
        /** Read a whole asset by name, or null when it is missing. */
        byte[] read(String name);
    }

    private final Map<String, Sound> byName = new HashMap<String, Sound>();
    private int loaded, missing;

    public SoundBank(Loader loader, String[] names, float gain) {
        for (String n : names) {
            byte[] bytes = loader.read(n + ".wav");
            Sound s = bytes == null ? null : Wav.parse(n, bytes, gain);
            if (s != null) {
                byName.put(n, s);
                loaded++;
            } else {
                missing++;
            }
        }
    }

    public Sound get(String name) { return byName.get(name); }
    public int loaded() { return loaded; }
    public int missing() { return missing; }
}
