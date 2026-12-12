package com.yousef.treasurehunt.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Treasure Hunt: get through Brutus's lab, past his guards, and stop him.
 *
 * Game concept and every sound from Treasure Hunt (c) 2004 Munawar Bizri,
 * GNU GPL v3. This port keeps the lab, the guards, the boss and the weapon set,
 * and replaces the original's keyboard input with touch gestures.
 */
public final class World {

    public static final int MAX_GUARDS = 8;

    public static final class Ev {
        public static final int SPEECH = 0, SFX = 1;
        public final int type;
        public final String text;
        public final Sound sound;
        public final float x, z, gain, occ;
        Ev(int type, String text, Sound sound, float x, float z, float gain, float occ) {
            this.type = type; this.text = text; this.sound = sound;
            this.x = x; this.z = z; this.gain = gain; this.occ = occ;
        }
    }

    private static final class Pickup {
        float x, z;
        int weapon;
        boolean taken;
        Pickup(float x, float z, int weapon) { this.x = x; this.z = z; this.weapon = weapon; }
    }

    public final Player player;
    public final List<Guard> guards = new ArrayList<Guard>();
    public final AudioScene scene;
    public final SoundBank bank;
    public Grid grid;
    public final List<Ev> events = new ArrayList<Ev>();

    public int mission;
    public int kills;
    public int score;
    public boolean over;
    public boolean paused;
    public boolean won;
    public boolean practiceMode;
    public float damageScale = 1f;

    private final List<Pickup> pickups = new ArrayList<Pickup>();
    private final Random random = new Random(2004L);
    private float time;
    private float stepTimer;
    private float lastTargetSpeak = -99f;
    private float lastKillSpeak = -99f;
    private float lastHitSpeak = -99f;
    private float lastEmptySpeak = -99f;
    private float lastHurtSpeak = -99f;
    private int announced = -1;
    private int lastTileX = -1, lastTileZ = -1;
    private float bossTauntTimer = 6f;
    private boolean bossSeen;

    public World(SoundBank bank) {
        this.bank = bank;
        this.player = new Player(Weapon.build(bank));
        this.scene = new AudioScene(MAX_GUARDS + 2, 32);
        this.grid = Grid.lab();
    }

    public void start(boolean practice) {
        start(practice, 1);
    }

    public void start(boolean practice, int missionNumber) {
        practiceMode = practice;
        events.clear();
        guards.clear();
        pickups.clear();
        grid = Grid.lab();
        player.reset(grid.centreX(grid.startX), grid.centreZ(grid.startZ));
        player.yaw = 0;
        mission = Math.max(1, missionNumber);
        kills = 0;
        score = 0;
        over = false;
        won = false;
        paused = false;
        time = 0;
        bossSeen = false;
        bossTauntTimer = 6f;
        scene.masterGain = 1f;
        scene.duck = 1f;
        scene.listenerX = player.x;
        scene.listenerZ = player.z;
        scene.listenerYaw = player.yaw;
        for (Emitter e : scene.emitters) e.active = false;

        int wanted = Math.min(4 + (mission - 1), MAX_GUARDS - 1);
        int fromSpots = Math.min(grid.guardSpots.size(), wanted);
        for (int i = 0; i < fromSpots; i++) {
            int[] s = grid.guardSpots.get(i);
            guards.add(new Guard(grid.centreX(s[0]), grid.centreZ(s[1]), 50f, false));
        }
        for (int i = fromSpots; i < wanted; i++) {
            for (int attempt = 0; attempt < 60; attempt++) {
                int tx = 1 + random.nextInt(grid.width - 2);
                int tz = 1 + random.nextInt(grid.height - 2);
                if (!grid.walkable(tx, tz)) continue;
                float gx = grid.centreX(tx), gz = grid.centreZ(tz);
                if (Math.hypot(gx - player.x, gz - player.z) < 12f) continue;
                guards.add(new Guard(gx, gz, 50f, false));
                break;
            }
        }
        guards.add(new Guard(grid.centreX(grid.bossX), grid.centreZ(grid.bossZ), 300f + 100f * (mission - 1), true));

        if (grid.pickupSpots.size() > 0) {
            int[] p = grid.pickupSpots.get(0);
            pickups.add(new Pickup(grid.centreX(p[0]), grid.centreZ(p[1]), 3));  // laser gun
        }
        if (grid.pickupSpots.size() > 1) {
            int[] p = grid.pickupSpots.get(1);
            pickups.add(new Pickup(grid.centreX(p[0]), grid.centreZ(p[1]), 4));  // remote missile
        }
        lastTileX = grid.tileX(player.x);
        lastTileZ = grid.tileZ(player.z);
        speak(practice
                ? "Treasure Hunt. You are in Brutus's lab. Follow the corridors, listen for the guards, and stop him."
                : "Mission " + mission + ". " + guards.size() + " guards between you and Brutus.");
    }

    public int aliveCount() {
        int n = 0;
        for (Guard g : guards) if (g.alive) n++;
        return n;
    }

    public void update(double dt, float turn, float walk) {
        if (paused || over || won) return;
        time += (float) dt;
        Player p = player;

        p.yaw += turn * Player.TURN_SPEED * dt;
        while (p.yaw > Math.PI) p.yaw -= 2 * Math.PI;
        while (p.yaw < -Math.PI) p.yaw += 2 * Math.PI;

        p.walking = Math.abs(walk) > 0.10f;
        if (p.walking) {
            float sp = Player.WALK_SPEED * walk * (float) dt;
            float nx = p.x + (float) Math.sin(p.yaw) * sp;
            float nz = p.z + (float) Math.cos(p.yaw) * sp;
            if (grid.canStand(nx, p.z, 0.38f)) p.x = nx;
            if (grid.canStand(p.x, nz, 0.38f)) p.z = nz;
            stepTimer -= (float) dt;
            if (stepTimer <= 0f) {
                stepTimer = 0.46f;
                sfx(random.nextBoolean() ? bank.get("footstep") : bank.get("footstep2"), p.x, p.z, 0.5f);
            }
        }
        int tx = grid.tileX(p.x), tz = grid.tileZ(p.z);
        if (tx != lastTileX || tz != lastTileZ) {
            if (grid.at(tx, tz) == Grid.DOOR) sfx(bank.get("opendoor"), p.x, p.z, 0.6f);
            lastTileX = tx;
            lastTileZ = tz;
        }

        if (p.fireCooldown > 0f) p.fireCooldown -= (float) dt;
        if (p.reloadLeft > 0f) {
            p.reloadLeft -= (float) dt;
            if (p.reloadLeft <= 0f) {
                p.reloadLeft = 0f;
                finishReload();
            }
        }

        scene.listenerX = p.x;
        scene.listenerZ = p.z;
        scene.listenerYaw = p.yaw;

        updateGuards(dt);
        updatePickups();
        announceTarget();

        if (!practiceMode) {
            boolean bossDead = true;
            for (Guard g : guards) if (g.boss && g.alive) bossDead = false;
            if (bossDead && !guards.isEmpty()) {
                won = true;
                score += 500;
                sfx(bank.get("won"), p.x, p.z, 1f);
                speak("Brutus is down. Mission complete. Score " + score + ".");
            }
        }
    }

    private void updateGuards(double dt) {
        Player p = player;
        for (int i = 0; i < guards.size(); i++) {
            Guard g = guards.get(i);
            if (!g.alive) continue;
            float dx = p.x - g.x, dz = p.z - g.z;
            float d = (float) Math.hypot(dx, dz);
            boolean sees = d < (g.boss ? 15f : 11.5f) && grid.lineOfSight(g.x, g.z, p.x, p.z);
            if (sees) {
                if (g.state != Guard.CHASE) {
                    g.state = Guard.CHASE;
                    sfx(g.boss ? bank.get("brutus1") : bank.get("caught"), g.x, g.z, 0.9f);
                    if (g.boss && !bossSeen) {
                        bossSeen = true;
                        speak("Brutus. He has seen you.");
                    }
                }
                g.lastKnownX = p.x;
                g.lastKnownZ = p.z;
                g.fireTimer -= (float) dt;
                if (g.fireTimer <= 0f && d < (g.boss ? 17f : 13f)) {
                    g.fireTimer = g.boss ? 1.25f : 1.9f;
                    sfx(bank.get("challgun"), g.x, g.z, 1f);
                    hurtPlayer(g.boss ? 14 : 8, g);
                }
                if (d > 7f) moveGuard(g, p.x, p.z, dt, 1.7f);
            } else if (g.state == Guard.CHASE) {
                float ld = (float) Math.hypot(g.lastKnownX - g.x, g.lastKnownZ - g.z);
                if (ld > 1.2f) {
                    moveGuard(g, g.lastKnownX, g.lastKnownZ, dt, 1.9f);
                } else {
                    g.state = Guard.PATROL;
                    g.targetX = -1;
                }
            } else {
                g.repathTimer -= (float) dt;
                if (g.targetX < 0 || g.repathTimer <= 0f) {
                    g.repathTimer = 4f + random.nextFloat() * 4f;
                    int wx = grid.tileX(p.x) + random.nextInt(9) - 4;
                    int wz = grid.tileZ(p.z) + random.nextInt(9) - 4;
                    if (grid.walkable(wx, wz)) { g.targetX = wx; g.targetZ = wz; }
                }
                if (g.targetX >= 0) {
                    float tx = grid.centreX(g.targetX), tz = grid.centreZ(g.targetZ);
                    if (Math.hypot(tx - g.x, tz - g.z) < 0.8f) {
                        g.targetX = -1;
                    } else {
                        moveGuard(g, tx, tz, dt, 1.2f);
                    }
                }
            }
            if (g.boss) {
                bossTauntTimer -= (float) dt;
                if (bossTauntTimer <= 0f) {
                    bossTauntTimer = 12f + random.nextFloat() * 10f;
                    sfx(bank.get("brutus" + (2 + random.nextInt(3))), g.x, g.z, 0.9f);
                }
            }
        }
    }

    private void moveGuard(Guard g, float tx, float tz, double dt, float speed) {
        int step[] = grid.nextStep(grid.tileX(g.x), grid.tileZ(g.z), grid.tileX(tx), grid.tileZ(tz));
        float gx = tx, gz = tz;
        if (step != null) { gx = grid.centreX(step[0]); gz = grid.centreZ(step[1]); }
        float dx = gx - g.x, dz = gz - g.z;
        float d = (float) Math.hypot(dx, dz);
        if (d < 0.01f) return;
        float move = Math.min(d, speed * (float) dt);
        g.x += dx / d * move;
        g.z += dz / d * move;
        g.stepTimer -= (float) dt;
        if (g.stepTimer <= 0f) {
            g.stepTimer = g.boss ? 0.7f : 0.55f;
            sfx(bank.get("challstep"), g.x, g.z, 0.8f);
        }
        g.gruntTimer -= (float) dt;
        if (g.gruntTimer <= 0f) {
            g.gruntTimer = 3.5f + random.nextFloat() * 4f;
            sfx(random.nextBoolean() ? bank.get("challgrunt") : bank.get("challgruntl"), g.x, g.z, 0.7f);
        }
    }

    private void updatePickups() {
        Player p = player;
        for (Pickup k : pickups) {
            if (k.taken) continue;
            if (Math.hypot(k.x - p.x, k.z - p.z) < 1.1f) {
                k.taken = true;
                p.owned[k.weapon] = true;
                p.weaponIndex = k.weapon;
                sfx(bank.get("obtain"), p.x, p.z, 1f);
                speak("Found the " + p.weapons[k.weapon].spoken + ". " + weaponLine(p.weapons[k.weapon]));
            }
        }
    }

    private void hurtPlayer(int amount, Guard from) {
        Player p = player;
        if (over) return;
        p.health -= amount * damageScale;
        if (p.health <= 0f) {
            p.health = 0f;
            over = true;
            scene.silence();
            sfx(bank.get("gameover"), p.x, p.z, 1f);
            speak("You are down. Mission " + mission + ". " + kills + " guards. Score " + score + ".");
        } else if (p.health < 40f && time - lastHurtSpeak > 3.5f) {
            lastHurtSpeak = time;
            speak("Health " + (int) p.health + ". Take cover.");
        }
    }

    // ---- player actions --------------------------------------------------

    public void useWeapon() {
        if (over || won || paused) return;
        Player p = player;
        Weapon w = p.weapon();
        if (p.reloading() || p.fireCooldown > 0f) return;
        if (w.usesAmmo()) {
            if (w.ammo <= 0) {
                p.fireCooldown = 0.35f;
                sfx(w.emptySound, p.x, p.z, 0.8f);
                if (time - lastEmptySpeak > 2.5f) {
                    lastEmptySpeak = time;
                    speak(w.reserve > 0 ? "Empty. Reload." : "Empty. No " + w.ammoWord() + " left.");
                }
                return;
            }
            w.ammo--;
        }
        p.fireCooldown = w.fireInterval;
        sfx(w.shotSound, p.x, p.z, 1f);
        if (w.kind != Weapon.MELEE) {
            for (Guard g : guards) {
                if (!g.alive || g.state == Guard.CHASE) continue;
                if (Math.hypot(g.x - p.x, g.z - p.z) < 15f) {
                    g.state = Guard.CHASE;
                    g.lastKnownX = p.x;
                    g.lastKnownZ = p.z;
                }
            }
        }

        Guard target = null;
        float best = Float.MAX_VALUE;
        float fx = (float) Math.sin(p.yaw), fz = (float) Math.cos(p.yaw);
        for (Guard g : guards) {
            if (!g.alive) continue;
            float dx = g.x - p.x, dz = g.z - p.z;
            float d = (float) Math.hypot(dx, dz);
            if (d > w.range || d < 0.01f) continue;
            float cosA = (dx * fx + dz * fz) / d;
            if (cosA < Math.cos(w.cone)) continue;
            if (w.kind != Weapon.MELEE && !grid.lineOfSight(p.x, p.z, g.x, g.z)) continue;
            if (d < best) { best = d; target = g; }
        }
        if (target == null) return;
        target.health -= w.damage;
        if (target.health <= 0f) {
            target.alive = false;
            kills++;
            score += target.boss ? 300 : 40;
            sfx(bank.get("challdie"), target.x, target.z, 1f);
            if (time - lastKillSpeak > 1.2f) {
                lastKillSpeak = time;
                speak(target.boss ? "Brutus is down." : "Guard down. " + aliveCount() + " left.");
            }
        } else {
            sfx(w.hitSound, target.x, target.z, 1f);
            if (time - lastHitSpeak > 1.8f) {
                lastHitSpeak = time;
                speak("Hit.");
            }
        }
        if (w.kind == Weapon.MISSILE) {
            sfx(bank.get("bigblast"), target.x, target.z, 1f);
            for (Guard g : guards) {
                if (!g.alive || g == target) continue;
                if (Math.hypot(g.x - target.x, g.z - target.z) < 3.5f) {
                    g.health -= w.damage * 0.6f;
                    if (g.health <= 0f) { g.alive = false; kills++; score += 40; }
                }
            }
        }
    }

    public void reload() {
        if (over || won || paused) return;
        Player p = player;
        Weapon w = p.weapon();
        if (!w.usesAmmo()) { speak(w.spoken + " does not reload."); return; }
        if (p.reloading()) return;
        if (w.ammo >= w.magSize) { speak("Full."); return; }
        if (w.reserve <= 0) { speak("No " + w.ammoWord() + " left."); return; }
        p.reloadLeft = w.reloadTime;
        p.reloadTotal = w.reloadTime;
        speak("Reloading " + w.spoken + ".");
    }

    private void finishReload() {
        Player p = player;
        Weapon w = p.weapon();
        if (!w.usesAmmo()) return;
        int need = w.magSize - w.ammo;
        int take = Math.min(need, w.reserve);
        w.ammo += take;
        w.reserve -= take;
        sfx(w.reloadSound, p.x, p.z, 0.9f);
        speak("Loaded. " + w.ammo + " " + w.ammoWord() + ".");
    }

    /** Two-finger tap: a quick sidestep, the closest thing this game has to a dodge. */
    public void dodge() {
        if (over || won || paused) return;
        Player p = player;
        float side = (float) Math.cos(p.yaw) * 0.9f;
        float sideZ = (float) -Math.sin(p.yaw) * 0.9f;
        if (grid.canStand(p.x + side, p.z + sideZ, 0.38f)) {
            p.x += side;
            p.z += sideZ;
            sfx(bank.get("gmove"), p.x, p.z, 0.6f);
            speak("Sidestep.");
        } else {
            speak("No room.");
        }
    }

    public void cycleWeapon(int dir) {
        if (over || won || paused) return;
        Player p = player;
        for (int i = 0; i < p.weapons.length; i++) {
            p.weaponIndex = (p.weaponIndex + dir + p.weapons.length) % p.weapons.length;
            if (p.owned[p.weaponIndex]) break;
        }
        p.fireCooldown = Math.max(p.fireCooldown, 0.25f);
        p.reloadLeft = 0f;
        speak(weaponLine(p.weapon()));
    }

    private String weaponLine(Weapon w) {
        if (!w.usesAmmo()) return w.spoken + ". Melee.";
        return w.spoken + ". " + w.ammo + " " + w.ammoWord() + ", " + w.reserve + " in reserve.";
    }

    // ---- speech ----------------------------------------------------------

    public String statusText() {
        Player p = player;
        StringBuilder sb = new StringBuilder();
        sb.append("Health ").append((int) Math.ceil(p.health)).append(". ");
        sb.append(weaponLine(p.weapon())).append(' ');
        sb.append("Mission ").append(mission).append(", ").append(aliveCount()).append(" guards left. ");
        Guard n = nearest();
        if (n != null) {
            sb.append(n.boss ? "Brutus is " : "Nearest guard, ");
            sb.append(directionWord(n)).append(", ").append(distanceWord(n)).append('.');
        } else {
            sb.append("Nobody near.");
        }
        return sb.toString();
    }

    private Guard nearest() {
        Guard best = null;
        float bd = Float.MAX_VALUE;
        for (Guard g : guards) {
            if (!g.alive) continue;
            float d = (g.x - player.x) * (g.x - player.x) + (g.z - player.z) * (g.z - player.z);
            if (d < bd) { bd = d; best = g; }
        }
        return best;
    }

    private float panOf(Guard g) {
        float dx = g.x - player.x, dz = g.z - player.z;
        float d = (float) Math.hypot(dx, dz);
        if (d < 0.01f) return 0f;
        return Math.max(-1f, Math.min(1f,
                (dx * (float) Math.cos(player.yaw) - dz * (float) Math.sin(player.yaw)) / d));
    }

    private String directionWord(Guard g) {
        float pan = panOf(g);
        float dx = g.x - player.x, dz = g.z - player.z;
        float d = (float) Math.hypot(dx, dz);
        float front = d < 0.01f ? 1f : (dx * (float) Math.sin(player.yaw) + dz * (float) Math.cos(player.yaw)) / d;
        if (Math.abs(pan) < 0.28f) return front > 0 ? "ahead" : "behind";
        return pan < 0 ? "left" : "right";
    }

    private String distanceWord(Guard g) {
        float d = (float) Math.hypot(g.x - player.x, g.z - player.z);
        if (d < 4f) return "close";
        if (d < 9f) return "nearby";
        return "far";
    }

    private void announceTarget() {
        if (time - lastTargetSpeak < 2.8f) return;
        Guard best = null;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < guards.size(); i++) {
            Guard g = guards.get(i);
            if (!g.alive) continue;
            float dx = g.x - player.x, dz = g.z - player.z;
            float d = (float) Math.hypot(dx, dz);
            if (d > 12f) continue;
            float cosA = d < 0.01f ? 1f : (dx * (float) Math.sin(player.yaw) + dz * (float) Math.cos(player.yaw)) / d;
            if (cosA < 0.5f) continue;
            if (d < bd) { bd = d; best = g; }
        }
        if (best == null) { announced = -1; return; }
        int id = guards.indexOf(best);
        if (id == announced) return;
        announced = id;
        lastTargetSpeak = time;
        speak((best.boss ? "Brutus, " : "Guard, ") + directionWord(best) + ", " + distanceWord(best) + ".");
    }

    private void speak(String text) { events.add(new Ev(Ev.SPEECH, text, null, 0, 0, 0, 1f)); }

    private void sfx(Sound s, float x, float z, float gain) {
        if (s == null) return;
        float occ = grid.lineOfSight(player.x, player.z, x, z) ? 1f : 0.42f;
        events.add(new Ev(Ev.SFX, null, s, x, z, gain, occ));
    }

    public void drainEvents(List<Ev> out) {
        out.addAll(events);
        events.clear();
    }
}
