package com.yousef.treasurehunt.core;

/**
 * Turns raw pointer events into game commands. Pure Java so it can be tested
 * without a phone. Zones are deliberately huge: the whole left half moves you,
 * the whole right half shoots.
 *
 *  left half   drag left/right to turn, drag up/down to walk, tap for status
 *  right half  tap to fire, hold to keep firing, swipe up/down to change weapon
 *  two fingers tap to reload, swipe down to dodge sideways
 *  three fingers tap to pause
 */
public final class GestureController {

    public interface Sink {
        void fire();
        void switchWeapon(int dir);
        void reload();
        void dodge();
        void status();
        void pause();
    }

    private static final int NONE = 0, LEFT = 1, RIGHT = 2;

    private final Sink sink;
    private final float halfWidth;
    private final float slop;
    private final float swipe;
    private final float turnRange;
    private final float walkRange;
    private final long longPressMs;

    private final int[] ids = new int[4];
    private final float[] xs = new float[4];
    private final float[] ys = new float[4];
    private int count;

    private int zone = NONE;
    private int primaryId = -1;
    private float ax, ay, startX, startY;
    private long downTime;
    private boolean moved;
    private boolean bursting;
    private boolean twoFinger;
    private float twoStartY;
    private long twoStart;
    private float turn, walk;

    public GestureController(Sink sink, float halfWidth, float slop, float swipe,
                             float turnRange, float walkRange, long longPressMs) {
        this.sink = sink;
        this.halfWidth = halfWidth;
        this.slop = slop;
        this.swipe = swipe;
        this.turnRange = turnRange;
        this.walkRange = walkRange;
        this.longPressMs = longPressMs;
    }

    public float turn() { return turn; }
    public float walk() { return walk; }
    public boolean bursting() { return bursting; }
    public boolean isTwoFinger() { return twoFinger; }

    private int indexOf(int id) {
        for (int i = 0; i < count; i++) if (ids[i] == id) return i;
        return -1;
    }

    public void down(int id, float x, float y, long t) {
        if (count >= 4) return;
        ids[count] = id; xs[count] = x; ys[count] = y; count++;
        if (count == 1) {
            primaryId = id;
            zone = x < halfWidth ? LEFT : RIGHT;
            ax = x; ay = y; startX = x; startY = y;
            downTime = t;
            moved = false;
            bursting = false;
            twoFinger = false;
            turn = 0; walk = 0;
        } else if (count == 2) {
            twoFinger = true;
            bursting = false;
            twoStartY = (ys[0] + ys[1]) / 2f;
            twoStart = t;
        } else if (count >= 3) {
            sink.pause();
            reset();
        }
    }

    public void move(int id, float x, float y, long t) {
        int i = indexOf(id);
        if (i < 0) return;
        xs[i] = x; ys[i] = y;
        if (count == 1 && zone == LEFT) {
            float dx = x - ax, dy = y - ay;
            if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
            turn = clamp(dx / turnRange);
            walk = clamp(-dy / walkRange);
        } else if (count >= 1) {
            float dx = x - startX, dy = y - startY;
            if (Math.hypot(dx, dy) > slop) moved = true;
        }
    }

    public void up(int id, float x, float y, long t) {
        int i = indexOf(id);
        if (i >= 0) {
            xs[i] = x; ys[i] = y;
            ids[i] = ids[count - 1]; xs[i] = xs[count - 1]; ys[i] = ys[count - 1];
            count--;
        }
        if (count > 0) return;

        long dur = t - (twoFinger ? twoStart : downTime);
        if (twoFinger) {
            float dy = y - twoStartY;
            if (dy > swipe && dur < 900) sink.dodge();
            else if (dur < 450) sink.reload();
            reset();
            return;
        }
        if (zone == RIGHT) {
            float dx = x - startX, dy = y - startY;
            float dist = (float) Math.hypot(dx, dy);
            if (dist > swipe && dur < 600 && Math.abs(dy) > Math.abs(dx)) {
                sink.switchWeapon(dy < 0 ? 1 : -1);
            } else if (dist <= slop && dur < 300 && !bursting) {
                sink.fire();
            }
            bursting = false;
            reset();
            return;
        }
        if (zone == LEFT) {
            float dist = (float) Math.hypot(x - startX, y - startY);
            if (dist <= slop && dur < 300) sink.status();
        }
        reset();
    }

    public void cancel() { reset(); }

    /** Called every frame: turns a held right-half finger into continuous fire. */
    public void tick(long now) {
        if (zone == RIGHT && count == 1 && !twoFinger && !bursting && !moved
                && now - downTime >= longPressMs) {
            bursting = true;
        }
        if (zone != LEFT) { turn = 0; walk = 0; }
    }

    private void reset() {
        count = 0;
        zone = NONE;
        primaryId = -1;
        moved = false;
        bursting = false;
        twoFinger = false;
        turn = 0;
        walk = 0;
    }

    private static float clamp(float v) {
        if (v > 1f) return 1f;
        if (v < -1f) return -1f;
        return Math.abs(v) < 0.12f ? 0f : v;
    }
}
