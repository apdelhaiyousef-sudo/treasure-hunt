package com.yousef.treasurehunt.core;

/**
 * Treasure-Hunt's weapons: a gun, a sword, poison-tip needles, a laser gun and a
 * remote-controlled missile, with the recordings that came with the game.
 *
 * Treasure Hunt (c) 2004 Munawar Bizri, GNU GPL v3. Damage and timing values
 * are this port's: the original's numbers were lost with its source, so the
 * port sets them from its readme's description and playtesting.
 */
public final class Weapon {

    public static final int GUN = 0, MELEE = 1, MISSILE = 2;

    public final String spoken;
    public final int kind;
    public final int damage;
    public final float range;
    public final int magSize;
    public final int maxReserve;
    public final float fireInterval;
    public final float reloadTime;
    public final float cone;

    public final Sound shotSound;
    public final Sound hitSound;
    public final Sound reloadSound;
    public final Sound emptySound;

    public int ammo;
    public int reserve;

    public Weapon(String spoken, int kind, int damage, float range, int magSize, int maxReserve,
                  float fireInterval, float reloadTime, float cone,
                  Sound shot, Sound hit, Sound reload, Sound empty) {
        this.spoken = spoken;
        this.kind = kind;
        this.damage = damage;
        this.range = range;
        this.magSize = magSize;
        this.maxReserve = maxReserve;
        this.fireInterval = fireInterval;
        this.reloadTime = reloadTime;
        this.cone = cone;
        this.shotSound = shot;
        this.hitSound = hit;
        this.reloadSound = reload;
        this.emptySound = empty;
        this.ammo = magSize;
        this.reserve = maxReserve;
    }

    public boolean usesAmmo() { return kind != MELEE; }
    public String ammoWord() { return kind == MISSILE ? "missiles" : "rounds"; }

    public static Weapon[] build(SoundBank b) {
        return new Weapon[]{
                new Weapon("Pistol", GUN, 25, 14f, 12, 60, 0.35f, 1.4f, 0.30f,
                        b.get("gun"), b.get("target"), b.get("loadgun"), b.get("empty")),
                new Weapon("Sword", MELEE, 60, 2.2f, 0, 0, 0.55f, 0f, 0.90f,
                        b.get("swingsword"), b.get("sword"), null, null),
                new Weapon("Poison needles", GUN, 30, 9f, 10, 30, 0.70f, 1.2f, 0.35f,
                        b.get("needlelaunch"), b.get("needlehit"), b.get("loadgun"), b.get("empty")),
                new Weapon("Laser gun", GUN, 45, 18f, 30, 90, 0.45f, 1.6f, 0.22f,
                        b.get("energy"), b.get("target"), b.get("loadgun"), b.get("empty")),
                new Weapon("Remote missile", MISSILE, 120, 22f, 3, 6, 1.40f, 2.2f, 0.45f,
                        b.get("launch"), b.get("explodemissile"), b.get("loadgun"), b.get("empty"))
        };
    }
}
