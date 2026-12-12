package com.yousef.treasurehunt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import com.yousef.treasurehunt.core.GestureController;
import com.yousef.treasurehunt.core.Player;
import com.yousef.treasurehunt.core.SoundBank;
import com.yousef.treasurehunt.core.Weapon;
import com.yousef.treasurehunt.core.World;

import java.util.ArrayList;
import java.util.List;

/**
 * The play surface: a dark screen with a status readout. Excluded from the
 * accessibility tree on purpose; the game speaks everything it needs to say.
 */
public final class GameView extends View implements GestureController.Sink {

    public interface Listener {
        void onGameOver(int mission, int kills, int score);
        void onVictory(int mission, int kills, int score);
        void onPauseRequested();
        void onTutorialFinished();
    }

    private static final long FRAME_MS = 16;

    private final World world;
    private final AudioEngine engine;
    private final Speaker speaker;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<World.Ev> evs = new ArrayList<World.Ev>();

    private GestureController gestures;
    private boolean running, paused, tutorialEnding;
    private long lastFrameNs;
    private final float density;
    private int widthPx, heightPx;

    private boolean tutorial;
    private int tutorialStep;
    private boolean waitingForKill;
    private int killAtStart;
    private long endAt;
    private boolean reportedEnd;
    private boolean victory;

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GameView(Context ctx, SoundBank bank, Speaker speaker, Listener l) {
        super(ctx);
        this.speaker = speaker;
        this.listener = l;
        this.world = new World(bank);
        this.engine = new AudioEngine(world.scene);
        this.density = getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.rgb(8, 10, 14));
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        widthPx = w;
        heightPx = h;
        gestures = new GestureController(this, w / 2f, 24 * density, 72 * density,
                Math.min(w * 0.15f, 300 * density), h * 0.22f, 350);
    }

    public void applyDifficulty(int level) {
        world.damageScale = level == 0 ? 0.6f : level == 2 ? 1.4f : 1f;
    }

    public void startGame(boolean practice) {
        startGame(practice, 1);
    }

    public void startGame(boolean practice, int mission) {
        engine.start();
        engine.resume();
        tutorialEnding = false;
        victory = false;
        world.start(practice, mission);
        tutorial = practice;
        tutorialStep = 0;
        waitingForKill = false;
        reportedEnd = false;
        paused = false;
        running = true;
        lastFrameNs = System.nanoTime();
        if (practice) speaker.say(Tutorial.LINES[0], true, duckOn, duckOff);
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, FRAME_MS);
        invalidate();
    }

    public void setPaused(boolean p) {
        paused = p;
        if (p) {
            engine.pause();
            speaker.stop();
            handler.removeCallbacks(tick);
        } else {
            engine.resume();
            lastFrameNs = System.nanoTime();
            handler.removeCallbacks(tick);
            handler.postDelayed(tick, FRAME_MS);
        }
        invalidate();
    }

    public void stopGame() {
        running = false;
        handler.removeCallbacks(tick);
        world.scene.silence();
        engine.stop();
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running || paused) return;
            long now = System.nanoTime();
            double dt = (now - lastFrameNs) / 1e9;
            lastFrameNs = now;
            if (dt > 0.08) dt = 0.08;
            if (dt < 0) dt = 0;

            if (tutorial && tutorialStep < Tutorial.LINES.length) {
                world.update(dt, 0, 0);
            } else if (gestures != null) {
                gestures.tick(android.os.SystemClock.uptimeMillis());
                world.update(dt, gestures.turn(), gestures.walk());
                if (gestures.bursting()) world.useWeapon();
            } else {
                world.update(dt, 0, 0);
            }

            drainEvents();

            if (tutorial && waitingForKill && world.kills > killAtStart) {
                waitingForKill = false;
                tutorialStep = Tutorial.LINES.length;
                speaker.say("That is how it works. Tutorial complete. Good luck in there.", true, null, null);
                endAt = android.os.SystemClock.uptimeMillis() + 3000;
                tutorialEnding = true;
            }
            if (tutorialEnding && android.os.SystemClock.uptimeMillis() >= endAt) {
                tutorialEnding = false;
                stopGame();
                listener.onTutorialFinished();
                return;
            }

            if (world.over && !reportedEnd) {
                reportedEnd = true;
                endAt = android.os.SystemClock.uptimeMillis() + 2800;
            }
            if (world.won && !reportedEnd) {
                reportedEnd = true;
                victory = true;
                endAt = android.os.SystemClock.uptimeMillis() + 3200;
            }
            if (reportedEnd && !tutorial && android.os.SystemClock.uptimeMillis() >= endAt) {
                stopGame();
                if (victory) listener.onVictory(world.mission, world.kills, world.score);
                else listener.onGameOver(world.mission, world.kills, world.score);
                return;
            }

            invalidate();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    private void drainEvents() {
        evs.clear();
        world.drainEvents(evs);
        for (int i = 0; i < evs.size(); i++) {
            World.Ev e = evs.get(i);
            if (e.type == World.Ev.SPEECH) {
                boolean urgent = e.text.startsWith("You are down") || e.text.startsWith("Mission ");
                speaker.say(e.text, urgent, duckOn, duckOff);
            } else if (e.type == World.Ev.SFX) {
                world.scene.play(e.sound, e.x, e.z, e.gain, e.occ);
            }
        }
        evs.clear();
    }

    private final Runnable duckOn = new Runnable() {
        public void run() { world.scene.duck = 0.45f; }
    };
    private final Runnable duckOff = new Runnable() {
        public void run() { world.scene.duck = 1f; }
    };

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!running || paused) return true;
        if (tutorial && tutorialStep < Tutorial.LINES.length) {
            if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                tutorialStep++;
                if (tutorialStep < Tutorial.LINES.length) {
                    speaker.say(Tutorial.LINES[tutorialStep], true, duckOn, duckOff);
                } else {
                    waitingForKill = true;
                    killAtStart = world.kills;
                }
            }
            return true;
        }
        long t = ev.getEventTime();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int idx = ev.getActionIndex();
                if (gestures != null) gestures.down(ev.getPointerId(idx), ev.getX(idx), ev.getY(idx), t);
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (gestures != null) {
                    for (int i = 0; i < ev.getPointerCount(); i++) {
                        gestures.move(ev.getPointerId(i), ev.getX(i), ev.getY(i), t);
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int idx = ev.getActionIndex();
                if (gestures != null) gestures.up(ev.getPointerId(idx), ev.getX(idx), ev.getY(idx), t);
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                if (gestures != null) gestures.cancel();
                break;
        }
        return true;
    }

    public void fire() { world.useWeapon(); }
    public void switchWeapon(int dir) { world.cycleWeapon(dir); }
    public void reload() { world.reload(); }
    public void dodge() { world.dodge(); }
    public void status() { speaker.say(world.statusText(), true, duckOn, duckOff); }
    public void pause() { listener.onPauseRequested(); }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        Player p = world.player;
        float d = density;
        Weapon w = p.weapon();

        textPaint.setTextSize(22 * d);
        textPaint.setColor(Color.rgb(150, 158, 170));
        c.drawText("TREASURE HUNT", 20 * d, 40 * d, textPaint);

        textPaint.setTextSize(44 * d);
        textPaint.setColor(Color.WHITE);
        c.drawText(String.valueOf((int) Math.ceil(p.health)), 20 * d, 96 * d, textPaint);
        textPaint.setTextSize(16 * d);
        textPaint.setColor(Color.rgb(150, 158, 170));
        c.drawText("HEALTH", 20 * d, 116 * d, textPaint);
        float barW = widthPx - 40 * d;
        dimPaint.setColor(Color.rgb(34, 34, 38));
        c.drawRect(20 * d, 126 * d, 20 * d + barW, 138 * d, dimPaint);
        barPaint.setColor(p.health > 40 ? Color.rgb(90, 190, 120) : Color.rgb(235, 87, 87));
        c.drawRect(20 * d, 126 * d, 20 * d + barW * Math.max(0f, p.health) / Player.MAX_HEALTH, 138 * d, barPaint);

        textPaint.setTextSize(24 * d);
        textPaint.setColor(Color.WHITE);
        String ammo = w.usesAmmo() ? w.ammo + " / " + w.reserve : "melee";
        c.drawText(w.spoken + "   " + ammo, 20 * d, 186 * d, textPaint);
        if (p.reloading()) {
            textPaint.setColor(Color.rgb(255, 200, 90));
            textPaint.setTextSize(16 * d);
            float frac = 1f - p.reloadLeft / Math.max(0.01f, p.reloadTotal);
            c.drawRect(20 * d, 196 * d, 20 * d + barW * frac, 204 * d, textPaint);
            c.drawText("RELOADING", 20 * d, 222 * d, textPaint);
        }

        textPaint.setColor(Color.rgb(140, 148, 160));
        textPaint.setTextSize(16 * d);
        c.drawText("MISSION " + world.mission + "   GUARDS " + world.aliveCount()
                + "   KILLS " + world.kills + "   SCORE " + world.score,
                20 * d, heightPx - 56 * d, textPaint);

        if (tutorial && tutorialStep < Tutorial.LINES.length) {
            textPaint.setColor(Color.rgb(210, 218, 232));
            textPaint.setTextSize(18 * d);
            c.drawText("TUTORIAL " + (tutorialStep + 1) + "/" + Tutorial.LINES.length,
                    20 * d, heightPx - 112 * d, textPaint);
            textPaint.setTextSize(16 * d);
            textPaint.setColor(Color.rgb(140, 148, 160));
            c.drawText("Tap anywhere to continue", 20 * d, heightPx - 86 * d, textPaint);
        }

        if (paused) {
            textPaint.setColor(Color.rgb(240, 245, 255));
            textPaint.setTextSize(28 * d);
            c.drawText("PAUSED", widthPx / 2f - 55 * d, heightPx / 2f, textPaint);
        }
    }
}
