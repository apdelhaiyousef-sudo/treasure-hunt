package com.yousef.treasurehunt.core;

public final class Player {
    public static final float MAX_HEALTH = 100f;
    public static final float WALK_SPEED = 2.8f;
    public static final float TURN_SPEED = 2.2f;

    public float x, z, yaw;
    public float health = MAX_HEALTH;
    public final Weapon[] weapons;
    public boolean[] owned;
    public int weaponIndex;
    public float fireCooldown;
    public float reloadLeft;
    public float reloadTotal;
    public boolean walking;

    public Player(Weapon[] weapons) {
        this.weapons = weapons;
        this.owned = new boolean[weapons.length];
        owned[0] = true;   // pistol
        owned[1] = true;   // sword
        owned[2] = true;   // poison needles
    }

    public Weapon weapon() { return weapons[weaponIndex]; }
    public boolean reloading() { return reloadLeft > 0f; }
    public boolean dead() { return health <= 0f; }

    public void reset(float x, float z) {
        this.x = x;
        this.z = z;
        yaw = 0;
        health = MAX_HEALTH;
        weaponIndex = 0;
        fireCooldown = 0;
        reloadLeft = 0;
        reloadTotal = 0;
        walking = false;
        for (int i = 0; i < weapons.length; i++) {
            owned[i] = i < 3;
            weapons[i].ammo = weapons[i].magSize;
            weapons[i].reserve = weapons[i].maxReserve;
        }
    }

    public int ownedCount() {
        int n = 0;
        for (boolean b : owned) if (b) n++;
        return n;
    }
}
