# Treasure Hunt for Android

An infiltration shooter you play entirely by ear. You are in James Brutus's underground lab to
stop his cloning experiment. Guards patrol the corridors, hear your gunfire and shoot back;
Brutus waits in the vault at the far end. Walls muffle sound, so a guard behind a wall is quiet
and dull and a guard in your room is loud and close. Turn until he sits in the middle of your
head, then fire.

This is an Android port of **Treasure Hunt**, the 2004 audio game for blind and visually impaired
players by Munawar Bizri, released under the GNU General Public License version 3. Every sound
in this app, and the game itself (the lab, the guards, the boss, the weapon set), comes from that
project: <https://github.com/munawarb/Treasure-Hunt>. See `NOTICE` and `LICENSE`.

## What this port changed

The original is a Windows game driven by the keyboard with a scripted mission. This build
replaces the input with touch gestures, rewrites the engine for Android with a new positional
audio mixer, adds wall occlusion so corridors and doors muffle sound, adds an English spoken
interface and a spoken tutorial, and rebuilds the mission as one lab with a boss in the vault.
The Android code is new; the sounds and the game design are Treasure Hunt's. Because the
original is GPL v3, this port is GPL v3 too, and this repository is its source.

## Controls

| Where | Gesture | What it does |
| --- | --- | --- |
| Left half | Drag left / right | Turn |
| Left half | Drag up / down | Walk forward / step back |
| Left half | Tap | Speak health, weapon, mission and nearest guard |
| Right half | Tap | Fire |
| Right half | Hold | Keep firing |
| Right half | Swipe up / down | Next / previous weapon |
| Anywhere | Two-finger tap | Reload |
| Anywhere | Two-finger swipe down | Dodge sideways |
| Anywhere | Three-finger tap | Pause |

## The game

- **The lab**: four rooms joined by corridors and doorways, with the vault at the end. Walls and
  doors both block and muffle sound.
- **The guards**: they patrol, they hear your gunshots and come looking, and once they see you
  they shoot. Their footsteps, grunts, gunshots and deaths all come from the original's
  recordings, placed in the stereo field by where they are.
- **The arsenal**: pistol, sword and poison-tip needles from the start; a laser gun and a
  remote-controlled missile hidden in the lab. The missile does splash damage, the sword is
  silent but needs you within reach, every gun needs reloading, and running dry means switching.
- **Brutus**: far more health than a guard, faster shooting, and his voice to tell you where he
  is. Killing him completes the mission; then the next mission adds guards and health.

Difficulty (Relaxed, Normal, Hard) and voice speed are in Settings. The spoken tutorial runs on
the first Play. No connection, no account, no advertising, no purchases, and the app requests no
Android permissions at all.

## Building

```
./build.sh        # aapt2, javac, d8, zipalign -> out/aligned.apk
apksigner sign --ks <keystore> --ks-key-alias <alias> --out TreasureHunt-1.0.apk out/aligned.apk
```

`build.sh` expects `$HOME/android/sdk/android-34/android.jar` and build tools 34 in
`$HOME/android/dl/android-14`. See BUILD-NOTES.txt.

## Testing without a phone

```
javac -d out/test $(find src/com/yousef/treasurehunt/core -name '*.java') test/*.java
java -cp out/test CoreTests    # 37 assertions: map, combat, walls, occlusion, gestures, mixer
java -cp out/test BotTest      # a blind bot that aims from the pan cue alone
java -cp out/test AudioDemo    # renders the mixer to a WAV
```

## Licence

GNU General Public License, version 3. Treasure Hunt copyright 2004 Munawar Bizri. This Android
port copyright 2026 Yousef Apdelhai. The full licence text is in `LICENSE` and ships inside the
app as `assets/COPYING`.
