package com.yousef.treasurehunt;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("treasure_hunt", Context.MODE_PRIVATE);
    }

    boolean tutorialDone() { return sp.getBoolean("tutorial_done", false); }
    void setTutorialDone() { sp.edit().putBoolean("tutorial_done", true).apply(); }
    void resetTutorial() { sp.edit().putBoolean("tutorial_done", false).apply(); }

    int bestWave() { return sp.getInt("best_wave", 0); }
    int bestScore() { return sp.getInt("best_score", 0); }

    void recordResult(int wave, int score) {
        boolean better = wave > bestWave() || (wave == bestWave() && score > bestScore());
        if (better) sp.edit().putInt("best_wave", wave).putInt("best_score", score).apply();
    }

    float rate() { return sp.getFloat("rate", 1.05f); }
    void setRate(float r) { sp.edit().putFloat("rate", r).apply(); }

    int difficulty() { return sp.getInt("difficulty", 1); } // 0 relaxed, 1 normal, 2 hard
    void setDifficulty(int d) { sp.edit().putInt("difficulty", d).apply(); }
}
