package com.yousef.treasurehunt.core;

/** A lab guard: patrols, hears gunfire, chases, and shoots when it can see you. */
public final class Guard {

    public static final int PATROL = 0, CHASE = 1, DEAD = 2;

    public float x, z;
    public float health;
    public boolean alive = true;
    public int state = PATROL;
    public boolean boss;
    public float fireTimer;
    public float stepTimer;
    public float gruntTimer;
    public float repathTimer;
    public int targetX, targetZ;
    public float lastKnownX, lastKnownZ;

    public Guard(float x, float z, float health, boolean boss) {
        this.x = x;
        this.z = z;
        this.health = health;
        this.boss = boss;
        this.fireTimer = 0.8f;
        this.stepTimer = 0.4f;
        this.gruntTimer = 2f + (float) Math.random() * 3f;
        this.targetX = -1;
    }
}
