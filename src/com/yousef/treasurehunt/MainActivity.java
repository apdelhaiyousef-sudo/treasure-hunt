package com.yousef.treasurehunt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.yousef.treasurehunt.core.SoundBank;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * One activity, a handful of screens built from real widgets so TalkBack can
 * drive the menus. The sound bank is loaded off the main thread at startup.
 */
public class MainActivity extends Activity implements GameView.Listener {

    private FrameLayout root;
    private GameView game;
    private volatile SoundBank bank;
    private Speaker speaker;
    private Prefs prefs;

    private ScrollView menuScreen, helpScreen, settingsScreen, aboutScreen, licenceScreen;
    private LinearLayout pauseOverlay, overOverlay;
    private TextView footer, overTitle, overBody, rateLabel, loadLabel;
    private Button playButton, tutorialButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        speaker = new Speaker();
        speaker.setRate(prefs.rate());
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(7, 9, 11));
        setContentView(root);

        buildMenu();
        buildHelp();
        buildSettings();
        buildAbout();
        buildLicence();
        buildPause();
        buildGameOver();
        showOnly(menuScreen);
        loadSounds();

        speaker.init(this, new Speaker.Ready() {
            public void onReady(boolean ok) {
                if (!ok) {
                    announce("Treasure Hunt. The phone has no speech engine, so the voice is off. "
                            + "The game still plays by sound.");
                }
            }
        });
    }

    // ---- sound loading ---------------------------------------------------

    private void loadSounds() {
        final SoundBank.Loader loader = new SoundBank.Loader() {
            public byte[] read(String name) {
                InputStream in = null;
                try {
                    in = getAssets().open("sounds/" + name);
                    ByteArrayOutputStream bos = new ByteArrayOutputStream(65536);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    return bos.toByteArray();
                } catch (Throwable t) {
                    return null;
                } finally {
                    if (in != null) try { in.close(); } catch (Throwable ignored) { }
                }
            }
        };
        new Thread(new Runnable() {
            public void run() {
                String[] names = new String[0];
                try {
                    String[] files = getAssets().list("sounds");
                    if (files != null) {
                        int c = 0;
                        for (String f : files) if (f.endsWith(".wav")) c++;
                        names = new String[c];
                        int i = 0;
                        for (String f : files) {
                            if (f.endsWith(".wav")) names[i++] = f.substring(0, f.length() - 4);
                        }
                    }
                } catch (Throwable ignored) { }
                final SoundBank b = new SoundBank(loader, names, 1f);
                runOnUiThread(new Runnable() {
                    public void run() {
                        bank = b;
                        playButton.setEnabled(true);
                        tutorialButton.setEnabled(true);
                        loadLabel.setText("");
                        announce(b.missing() == 0
                                ? "Treasure Hunt ready. Play, tutorial, how to play, settings, about and credits."
                                : "Treasure Hunt ready, but " + b.missing() + " sound files did not load.");
                    }
                });
            }
        }, "zomblind-load").start();
    }

    // ---- ui helpers ------------------------------------------------------

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Button bigButton(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setAllCaps(false);
        b.setMinHeight(dp(72));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        lp.bottomMargin = dp(12);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private TextView heading(String text, float sp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(Color.WHITE);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private TextView paragraph(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setTextColor(Color.rgb(215, 222, 232));
        t.setPadding(0, dp(4), 0, dp(12));
        return t;
    }

    private ScrollView screen(String title, LinearLayout body) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(28), dp(20), dp(28));
        outer.addView(heading(title, 30));
        outer.addView(body);
        sv.addView(outer);
        sv.setVisibility(View.GONE);
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return sv;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    private void buildMenu() {
        LinearLayout body = column();
        TextView sub = paragraph("Brutus's lab, played by ear. Offline, no account, no ads.");
        sub.setTextColor(Color.rgb(150, 158, 168));
        body.addView(sub);
        loadLabel = paragraph("Loading sounds...");
        loadLabel.setTextColor(Color.rgb(139, 212, 80));
        body.addView(loadLabel);
        playButton = bigButton("Play", new View.OnClickListener() {
            public void onClick(View v) { startPlay(false); }
        });
        playButton.setEnabled(false);
        body.addView(playButton);
        tutorialButton = bigButton("Tutorial", new View.OnClickListener() {
            public void onClick(View v) { startPlay(true); }
        });
        tutorialButton.setEnabled(false);
        body.addView(tutorialButton);
        body.addView(bigButton("How to play", new View.OnClickListener() {
            public void onClick(View v) { showOnly(helpScreen); announce("How to play."); }
        }));
        body.addView(bigButton("Settings", new View.OnClickListener() {
            public void onClick(View v) { showOnly(settingsScreen); announce("Settings."); }
        }));
        body.addView(bigButton("About and credits", new View.OnClickListener() {
            public void onClick(View v) { showOnly(aboutScreen); announce("About and credits."); }
        }));
        footer = paragraph("");
        footer.setTextColor(Color.rgb(150, 158, 168));
        body.addView(footer);
        menuScreen = screen("Treasure Hunt", body);
    }

    private void buildHelp() {
        LinearLayout body = column();
        body.addView(paragraph("The screen is split in two.\n\n"
                + "LEFT HALF\n"
                + "Drag right or left to turn. Drag up to walk forward, down to step back. "
                + "Tap it to hear your health, your weapon, the mission and the nearest guard.\n\n"
                + "RIGHT HALF\n"
                + "Tap to fire. Hold to keep firing. Swipe up or down to change weapon.\n\n"
                + "TWO FINGERS\n"
                + "Tap to reload. Swipe down to dodge sideways.\n\n"
                + "THREE FINGERS\n"
                + "Tap to pause.\n\n"
                + "THE LAB\n"
                + "Brutus's lab is four rooms joined by corridors and doorways. Walls muffle sound, "
                + "so a guard behind a wall sounds dull and quiet; a guard in the same room is "
                + "bright and close. Guards patrol until they see or hear you, then they shoot.\n\n"
                + "THE ARSENAL\n"
                + "You start with the pistol, the sword and poison-tip needles. A laser gun and a "
                + "remote-controlled missile are hidden in the lab: walk over them to pick them up. "
                + "The missile does splash damage, the sword is silent but needs you within reach, "
                + "and every gun needs reloading.\n\n"
                + "THE JOB\n"
                + "Get through the guards to the vault at the far end and kill Brutus. He has far "
                + "more health than a guard and shoots faster."));
        body.addView(bigButton("Back", new View.OnClickListener() {
            public void onClick(View v) { showOnly(menuScreen); announce("Main menu."); }
        }));
        helpScreen = screen("How to play", body);
    }

    private void buildSettings() {
        LinearLayout body = column();
        rateLabel = heading("Voice speed: " + String.format("%.2f", prefs.rate()), 18);
        body.addView(rateLabel);
        SeekBar bar = new SeekBar(this);
        bar.setMax(90);
        bar.setProgress((int) ((prefs.rate() - 0.7f) * 100));
        bar.setContentDescription("Voice speed");
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                rateLabel.setText("Voice speed: " + String.format("%.2f", 0.7f + p / 100f));
            }
            public void onStartTrackingTouch(SeekBar sb) { }
            public void onStopTrackingTouch(SeekBar sb) {
                float rate = 0.7f + sb.getProgress() / 100f;
                prefs.setRate(rate);
                speaker.setRate(rate);
                speaker.say("Voice speed set. Health one hundred. Pistol, twelve rounds.", true, null, null);
            }
        });
        body.addView(bar);

        body.addView(heading("Difficulty", 18));
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.VERTICAL);
        String[] names = {"Relaxed", "Normal", "Hard"};
        for (int i = 0; i < names.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(names[i]);
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            rb.setMinHeight(dp(64));
            rb.setChecked(prefs.difficulty() == i);
            rg.addView(rb);
        }
        rg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            public void onCheckedChanged(RadioGroup g, int id) {
                int level = id - 1000;
                prefs.setDifficulty(level);
                if (game != null) game.applyDifficulty(level);
                speaker.say((level == 0 ? "Relaxed" : level == 2 ? "Hard" : "Normal") + " difficulty.", true, null, null);
            }
        });
        body.addView(rg);

        body.addView(bigButton("Turn TalkBack off for play", new View.OnClickListener() {
            public void onClick(View v) {
                speaker.say("Turn TalkBack off while you play. The game speaks everything itself, "
                        + "and TalkBack would take the gestures.", true, null, null);
                try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Throwable ignored) { }
            }
        }));
        body.addView(bigButton("Play the tutorial again", new View.OnClickListener() {
            public void onClick(View v) {
                prefs.resetTutorial();
                speaker.say("The tutorial will play next time you start.", true, null, null);
            }
        }));
        body.addView(bigButton("Back", new View.OnClickListener() {
            public void onClick(View v) { showOnly(menuScreen); announce("Main menu."); }
        }));
        settingsScreen = screen("Settings", body);
    }

    private void buildAbout() {
        LinearLayout body = column();
        body.addView(paragraph("Treasure Hunt 1.0 for Android\n\n"
                + "An infiltration shooter played entirely by ear: a lab full of armed guards, a "
                + "vault at the end, and Brutus waiting in it.\n\n"
                + "WHERE THIS COMES FROM\n"
                + "Treasure Hunt was written in 2004 by Munawar Bizri as an audio game for blind and "
                + "visually impaired players, and released as open source under the GNU General "
                + "Public License version 3. Every sound in this app, and the game itself, the lab, "
                + "the guards, the boss and the weapon set, come from that project: "
                + "github.com/munawarb/Treasure-Hunt\n\n"
                + "WHAT CHANGED IN THIS BUILD\n"
                + "This is a modified version, as the licence requires us to say. The original is a "
                + "Windows game driven by the keyboard with a mission script. This build replaces "
                + "the input with touch gestures, rewrites the engine for Android with a new "
                + "positional audio mixer, adds wall occlusion so corridors muffle sound, adds an "
                + "English spoken interface and a spoken tutorial, and rebuilds the mission as a "
                + "single lab with a boss at the end. The Android code here is new; the sounds and "
                + "the game design are Treasure Hunt's.\n\n"
                + "The full licence text is in the Licence and credits screen and in the source "
                + "repository.\n\n"
                + "PRIVACY\n"
                + "No connection, no account, no advertising, no purchase, and the app asks Android "
                + "for no permissions at all. The voice is the text-to-speech engine already on "
                + "your phone."));
        body.addView(bigButton("Licence and credits", new View.OnClickListener() {
            public void onClick(View v) { showOnly(licenceScreen); announce("Licence and credits."); }
        }));
        body.addView(bigButton("Back", new View.OnClickListener() {
            public void onClick(View v) { showOnly(menuScreen); announce("Main menu."); }
        }));
        aboutScreen = screen("About", body);
    }

    private void buildLicence() {
        LinearLayout body = column();
        body.addView(paragraph("Treasure Hunt original work\n"
                + "Copyright 2004 Munawar Bizri\n"
                + "GNU General Public License, version 3\n"
                + "https://github.com/munawarb/Treasure-Hunt\n\n"
                + "Included in this app from that project: every sound recording (the guns, the "
                + "sword, the needles, the laser, the missile, the guards' footsteps, grunts and "
                + "deaths, Brutus's voice, the doors, the alarm, the pickups and the end-of-mission "
                + "sounds), plus the game concept, the lab, the guards, the boss and the weapons.\n\n"
                + "This Android build\n"
                + "Copyright 2026 Yousef Apdelhai. Modified from Treasure Hunt: touch gesture input "
                + "replacing the keyboard, a new Android engine and positional audio mixer with wall "
                + "occlusion, an English spoken interface and tutorial, and a rebuilt single-lab "
                + "mission with a boss.\n\n"
                + "GPL version 3: you may copy, modify and redistribute this work, provided you "
                + "keep this attribution, keep the whole work under the same licence, and offer its "
                + "complete source. The full licence text ships in the app assets as COPYING and in "
                + "the source repository, which is the source for this build."));
        body.addView(bigButton("Back", new View.OnClickListener() {
            public void onClick(View v) { showOnly(aboutScreen); announce("About."); }
        }));
        licenceScreen = screen("Licence and credits", body);
    }

    private void buildPause() {
        pauseOverlay = new LinearLayout(this);
        pauseOverlay.setOrientation(LinearLayout.VERTICAL);
        pauseOverlay.setBackgroundColor(Color.rgb(7, 9, 11));
        pauseOverlay.setPadding(dp(20), dp(40), dp(20), dp(20));
        pauseOverlay.addView(heading("Paused", 30));
        pauseOverlay.addView(bigButton("Resume", new View.OnClickListener() {
            public void onClick(View v) { resumeGame(); }
        }));
        pauseOverlay.addView(bigButton("Restart", new View.OnClickListener() {
            public void onClick(View v) { startPlay(false); }
        }));
        pauseOverlay.addView(bigButton("Main menu", new View.OnClickListener() {
            public void onClick(View v) { toMenu(); }
        }));
        pauseOverlay.setVisibility(View.GONE);
        root.addView(pauseOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildGameOver() {
        overOverlay = new LinearLayout(this);
        overOverlay.setOrientation(LinearLayout.VERTICAL);
        overOverlay.setBackgroundColor(Color.rgb(7, 9, 11));
        overOverlay.setPadding(dp(20), dp(40), dp(20), dp(20));
        overTitle = heading("You are down", 30);
        overBody = heading("", 20);
        overBody.setTextColor(Color.rgb(190, 198, 210));
        overOverlay.addView(overTitle);
        overOverlay.addView(overBody);
        overOverlay.addView(bigButton("Next mission", new View.OnClickListener() {
            public void onClick(View v) { startMission(nextMission); }
        }));
        overOverlay.addView(bigButton("Play again", new View.OnClickListener() {
            public void onClick(View v) { startPlay(false); }
        }));
        overOverlay.addView(bigButton("Main menu", new View.OnClickListener() {
            public void onClick(View v) { toMenu(); }
        }));
        overOverlay.setVisibility(View.GONE);
        root.addView(overOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ---- flow ------------------------------------------------------------

    private void showOnly(View screen) {
        View[] all = {menuScreen, helpScreen, settingsScreen, aboutScreen, licenceScreen};
        for (View v : all) if (v != null) v.setVisibility(v == screen ? View.VISIBLE : View.GONE);
        if (screen == menuScreen) refreshFooter();
    }

    private void hideScreens() {
        View[] all = {menuScreen, helpScreen, settingsScreen, aboutScreen, licenceScreen,
                pauseOverlay, overOverlay};
        for (View v : all) if (v != null) v.setVisibility(View.GONE);
    }

    private void refreshFooter() {
        if (footer == null) return;
        int bw = prefs.bestWave(), bs = prefs.bestScore();
        footer.setText(bw > 0 ? "Best: mission " + bw + ", score " + bs + "."
                : "No runs yet. The tutorial is a good place to start.");
    }

    private int nextMission = 1;

    private void startMission(int mission) {
        if (bank == null) return;
        hideScreens();
        if (game == null) {
            game = new GameView(this, bank, speaker, this);
            root.addView(game, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        game.setVisibility(View.VISIBLE);
        game.applyDifficulty(prefs.difficulty());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        speaker.stop();
        game.startGame(false, mission);
    }

    private void startPlay(boolean tutorial) {
        if (bank == null) {
            announce("Still loading the sounds.");
            return;
        }
        if (!tutorial && !prefs.tutorialDone()) tutorial = true;
        hideScreens();
        if (game == null) {
            game = new GameView(this, bank, speaker, this);
            root.addView(game, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        game.setVisibility(View.VISIBLE);
        game.applyDifficulty(prefs.difficulty());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        speaker.stop();
        if (talkbackOn()) {
            speaker.say("TalkBack is on. Turn it off while you play: the game speaks everything "
                    + "itself and TalkBack would take your gestures. You can do it from Settings.",
                    true, null, null);
        }
        game.startGame(tutorial);
    }

    private void resumeGame() {
        pauseOverlay.setVisibility(View.GONE);
        if (game != null) {
            game.setPaused(false);
            announce("Resumed.");
        }
    }

    private void toMenu() {
        if (game != null) {
            game.stopGame();
            game.setVisibility(View.GONE);
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        showOnly(menuScreen);
        announce("Main menu.");
    }

    // ---- GameView.Listener ----------------------------------------------

    public void onGameOver(int mission, int kills, int score) {
        prefs.recordResult(mission, score);
        overTitle.setText("You are down");
        nextMission = 1;
        overBody.setText("Mission " + mission + ". Guards killed " + kills + ". Score " + score
                + ".\nBest: mission " + prefs.bestWave() + ", score " + prefs.bestScore() + ".");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        overOverlay.setVisibility(View.VISIBLE);
        if (game != null) game.setVisibility(View.GONE);
        announce("Mission " + mission + ". Guards killed " + kills + ". Score " + score
                + ". Play again, or main menu.");
    }

    public void onVictory(int mission, int kills, int score) {
        prefs.recordResult(mission, score);
        overTitle.setText("Mission complete");
        overBody.setText("Brutus is down. Guards killed " + kills + ". Score " + score + ".");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        overOverlay.setVisibility(View.VISIBLE);
        if (game != null) game.setVisibility(View.GONE);
        nextMission = mission + 1;
        announce("Mission complete. Guards killed " + kills + ". Score " + score
                + ". Next mission, play again, or main menu.");
    }

    public void onPauseRequested() {
        if (game != null) game.setPaused(true);
        pauseOverlay.setVisibility(View.VISIBLE);
        announce("Paused. Resume, restart, or main menu.");
    }

    public void onTutorialFinished() {
        prefs.setTutorialDone();
        if (game != null) game.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        showOnly(menuScreen);
        announce("Main menu.");
    }

    // ---- misc ------------------------------------------------------------

    private boolean talkbackOn() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        return am != null && am.isTouchExplorationEnabled();
    }

    private void announce(String text) {
        if (speaker == null || talkbackOn()) return;
        speaker.say(text, true, null, null);
    }

    @Override
    public void onBackPressed() {
        if (pauseOverlay != null && pauseOverlay.getVisibility() == View.VISIBLE) {
            resumeGame();
            return;
        }
        if (game != null && game.getVisibility() == View.VISIBLE) {
            onPauseRequested();
            return;
        }
        if (menuScreen == null || menuScreen.getVisibility() != View.VISIBLE) {
            showOnly(menuScreen);
            announce("Main menu.");
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (game != null && game.getVisibility() == View.VISIBLE) onPauseRequested();
        if (speaker != null) speaker.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (game != null) game.stopGame();
        if (speaker != null) speaker.shutdown();
    }
}
