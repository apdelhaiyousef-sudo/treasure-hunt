package com.yousef.treasurehunt;

/** The spoken first-run walkthrough. One line per screen tap. */
final class Tutorial {
    static final String[] LINES = new String[]{
            "Treasure Hunt. You are inside Brutus's underground lab to stop his cloning experiment. "
                    + "Nothing here needs your eyes. Tap anywhere to continue.",
            "Moving. The left half of the screen is your legs. Drag right to turn right, left to "
                    + "turn left, up to walk forward, down to step back. Tap the left half to hear "
                    + "your health, your weapon, the mission and the nearest guard.",
            "Shooting. The right half is your weapon. Tap to fire, hold to keep firing, and swipe up "
                    + "or down to change weapon. You start with a pistol, a sword and poison needles; "
                    + "a laser gun and a remote missile are hidden in the lab.",
            "Two fingers. Tap with two fingers to reload. Swipe down with two fingers to dodge "
                    + "sideways. Three fingers pauses.",
            "The lab. Corridors and doorways carry sound, and walls muffle it, so a guard behind a "
                    + "wall sounds dull and quiet. Guards patrol until they see or hear you, then they "
                    + "shoot. Follow their footsteps, turn until they sit in the middle of your head, "
                    + "and fire. Brutus is in the vault at the far end, and he is much harder.",
            "Headphones make the difference between guessing and knowing. Let us try it. A guard is "
                    + "ahead of you. Turn towards his footsteps and take him down."
    };
    private Tutorial() {}
}
