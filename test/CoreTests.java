import com.yousef.treasurehunt.core.*;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class CoreTests {
    static int pass = 0, fail = 0;

    static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("PASS  " + what); }
        else { fail++; System.out.println("FAIL  " + what); }
    }

    static SoundBank bank() {
        final File dir = new File("assets/sounds");
        String[] files = dir.list((d, n) -> n.endsWith(".wav"));
        final String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) names[i] = files[i].substring(0, files[i].length() - 4);
        return new SoundBank(new SoundBank.Loader() {
            public byte[] read(String n) {
                File f = new File(dir, n);
                if (!f.isFile()) return null;
                try { return Files.readAllBytes(f.toPath()); } catch (Exception e) { return null; }
            }
        }, names, 1f);
    }

    public static void main(String[] a) {
        SoundBank bank = bank();
        check("recorded sounds load", bank.loaded() >= 50 && bank.missing() == 0);
        Sound gun = bank.get("gun");
        check("the gun recording has audio in it", gun != null && gun.pcm.length > 1000);

        World w = new World(bank);
        w.start(false);
        check("the lab has guards and a boss", w.guards.size() >= 3);
        boolean boss = false;
        for (Guard g : w.guards) if (g.boss) boss = true;
        check("Brutus is in the vault", boss);
        check("you start with three weapons", w.player.ownedCount() == 3
                && w.player.weapons[0].spoken.equals("Pistol")
                && w.player.weapons[1].spoken.equals("Sword")
                && w.player.weapons[2].spoken.equals("Poison needles"));
        check("the laser and missile must be found", !w.player.owned[3] && !w.player.owned[4]);

        // the map is connected: every guard and the boss are reachable
        Grid g = w.grid;
        boolean allReachable = g.nextStep(g.startX, g.startZ, g.bossX, g.bossZ) != null;
        for (int[] s : g.guardSpots) if (g.nextStep(g.startX, g.startZ, s[0], s[1]) == null) allReachable = false;
        check("the whole lab is reachable from the start", allReachable);

        // shooting a guard straight ahead
        for (Guard gd : w.guards) { gd.x = 200; gd.z = 200; }
        Guard target = w.guards.get(0);
        target.x = w.player.x; target.z = w.player.z + 3f; target.health = 60f;
        w.player.yaw = 0;
        w.player.weaponIndex = 0;
        w.useWeapon();
        check("a pistol shot hits a guard in front", target.health < 60f);
        check("firing spends a round", w.player.weapon().ammo == 11);

        // walls stop bullets
        for (Guard gd : w.guards) { gd.x = 200; gd.z = 200; }
        Guard hidden = w.guards.get(0);
        hidden.x = w.grid.centreX(20); hidden.z = w.grid.centreZ(7); hidden.health = 60f;  // room B
        w.player.x = w.grid.centreX(2); w.player.z = w.grid.centreZ(7);                    // room A
        w.player.yaw = (float) (Math.PI / 2);   // facing +x, straight at the wall between the rooms
        w.player.fireCooldown = 0;
        boolean blocked = !w.grid.lineOfSight(w.player.x, w.player.z, hidden.x, hidden.z);
        int ammoBefore = w.player.weapon().ammo;
        w.useWeapon();
        check("walls stop bullets: no damage through a wall", blocked && hidden.health == 60f);
        check("the shot is still spent", w.player.weapon().ammo == ammoBefore - 1);

        // kill and score
        for (Guard gd : w.guards) { gd.x = 200; gd.z = 200; }
        Guard victim = w.guards.get(0);
        victim.x = w.player.x; victim.z = w.player.z + 2f; victim.health = 10f;
        w.player.yaw = 0;
        w.player.fireCooldown = 0;
        w.useWeapon();
        check("a guard can be killed", !victim.alive && w.kills == 1 && w.score > 0);

        // reload from reserve
        w.player.weaponIndex = 0;
        Weapon pistol = w.player.weapon();
        while (pistol.ammo > 0) { w.player.fireCooldown = 0; w.useWeapon(); }
        w.reload();
        check("reload starts", w.player.reloading());
        w.update(1.5, 0, 0);
        check("reload fills the magazine from reserve", pistol.ammo == 12 && pistol.reserve == 48);

        // weapon cycling skips what you do not own
        w.player.weaponIndex = 0;
        w.cycleWeapon(1);
        check("switching goes to the sword", w.player.weapon().spoken.equals("Sword"));
        w.cycleWeapon(1);
        check("then to the needles", w.player.weapon().spoken.equals("Poison needles"));
        w.cycleWeapon(1);
        check("and back to the pistol, not the locked laser", w.player.weapon().spoken.equals("Pistol"));

        // pickups
        World p2 = new World(bank);
        p2.start(false);
        p2.player.x = 0; p2.player.z = 0;
        boolean picked = false;
        // walk the player onto the first pickup by teleporting and updating
        Grid g2 = p2.grid;
        int[] spot = g2.pickupSpots.get(0);
        p2.player.x = g2.centreX(spot[0]);
        p2.player.z = g2.centreZ(spot[1]);
        p2.update(0.02, 0, 0);
        check("walking over a pickup takes it", p2.player.owned[3]);

        // guard sees and shoots
        World s = new World(bank);
        s.start(false);
        for (Guard gd : s.guards) { gd.x = 200; gd.z = 200; }
        Guard shooter = s.guards.get(0);
        shooter.x = s.player.x; shooter.z = s.player.z + 3f;
        shooter.state = Guard.CHASE;
        shooter.fireTimer = 0f;
        float before = s.player.health;
        s.update(0.05, 0, 0);
        check("a guard in sight shoots you", s.player.health < before);

        // occlusion: a shot heard through a wall is muffled
        World o = new World(bank);
        o.start(false);
        List<World.Ev> evs = new ArrayList<World.Ev>();
        o.drainEvents(evs);
        evs.clear();
        for (Guard gd : o.guards) { gd.x = 200; gd.z = 200; }
        Guard far = o.guards.get(0);
        far.x = o.grid.centreX(29); far.z = o.grid.centreZ(11);   // in the vault, walls between
        far.state = Guard.PATROL;
        far.targetX = o.grid.tileX(o.player.x);
        far.targetZ = o.grid.tileZ(o.player.z);
        far.stepTimer = 0f;
        boolean wallsBetween = !o.grid.lineOfSight(o.player.x, o.player.z, far.x, far.z);
        o.update(0.05, 0, 0);
        o.drainEvents(evs);
        boolean muffled = false;
        for (World.Ev e : evs) if (e.type == World.Ev.SFX && e.occ < 0.9f) muffled = true;
        check("walls block line of sight in the lab", wallsBetween);
        check("sound through a wall is muffled", muffled);

        // death
        World d = new World(bank);
        d.start(false);
        d.player.health = 5f;
        for (Guard gd : d.guards) { gd.x = 200; gd.z = 200; }
        Guard killer = d.guards.get(0);
        killer.x = d.player.x; killer.z = d.player.z + 2f;
        killer.state = Guard.CHASE; killer.fireTimer = 0f;
        d.update(0.05, 0, 0);
        check("you die when your health runs out", d.over);
        evs.clear();
        d.drainEvents(evs);
        boolean deathLine = false;
        for (World.Ev e : evs) if (e.type == World.Ev.SPEECH && e.text.startsWith("You are down")) deathLine = true;
        check("death is announced", deathLine);

        // victory
        World v = new World(bank);
        v.start(false);
        for (Guard gd : v.guards) { gd.x = 200; gd.z = 200; gd.alive = false; }
        Guard br = v.guards.get(v.guards.size() - 1);
        br.alive = true;
        br.x = v.player.x; br.z = v.player.z + 1.5f;
        br.health = 1f;
        v.player.weaponIndex = 0;
        v.player.fireCooldown = 0;
        v.useWeapon();
        v.update(0.05, 0, 0);
        check("killing Brutus wins the mission", v.won && v.score >= 500);

        // status line
        String st = v.statusText();
        check("status reports health, weapon and mission",
                st.contains("Health") && st.contains("Mission") && st.contains("Pistol"));

        // gestures
        final StringBuilder log = new StringBuilder();
        GestureController.Sink sink = new GestureController.Sink() {
            public void fire() { log.append("fire;"); }
            public void switchWeapon(int dir) { log.append("weapon").append(dir).append(';'); }
            public void reload() { log.append("reload;"); }
            public void dodge() { log.append("dodge;"); }
            public void status() { log.append("status;"); }
            public void pause() { log.append("pause;"); }
        };
        GestureController gc = new GestureController(sink, 540f, 24f, 90f, 180f, 200f, 380);
        gc.down(1, 200, 800, 1000); gc.move(1, 320, 700, 1100);
        check("left drag turns and walks", gc.turn() > 0.3f && gc.walk() > 0.3f);
        gc.up(1, 320, 700, 1300);
        gc.down(2, 200, 500, 2000); gc.up(2, 202, 501, 2150);
        check("left tap asks for status", log.toString().equals("status;"));
        log.setLength(0);
        gc.down(3, 800, 900, 3000); gc.up(3, 802, 902, 3150);
        check("right tap fires", log.toString().equals("fire;"));
        log.setLength(0);
        gc.down(4, 800, 900, 4000); gc.tick(4400);
        check("holding fires continuously", gc.bursting());
        gc.up(4, 800, 900, 4500);
        log.setLength(0);
        gc.down(5, 800, 900, 5000); gc.move(5, 800, 700, 5150); gc.up(5, 800, 700, 5200);
        check("swipe up changes weapon", log.toString().equals("weapon1;"));
        log.setLength(0);
        gc.down(6, 800, 900, 6000); gc.down(7, 700, 800, 6080);
        gc.up(6, 800, 900, 6200); gc.up(7, 700, 800, 6250);
        check("two finger tap reloads", log.toString().equals("reload;"));
        log.setLength(0);
        gc.down(8, 800, 600, 7000); gc.down(9, 700, 610, 7080);
        gc.move(8, 800, 800, 7200); gc.move(9, 700, 810, 7200);
        gc.up(8, 800, 800, 7300); gc.up(9, 700, 810, 7350);
        check("two finger swipe down dodges", log.toString().equals("dodge;"));
        log.setLength(0);
        gc.down(10, 800, 900, 8000); gc.down(11, 700, 900, 8050); gc.down(12, 600, 900, 8100);
        check("three fingers pauses", log.toString().equals("pause;"));

        // mixer
        AudioScene sc = new AudioScene(4, 8);
        Mixer mx = new Mixer(4, 8);
        float[] out = new float[512 * 2];
        sc.play(bank.get("challgun"), -6, 0, 1f, 1f);
        double[] e1 = totalEnergy(mx, out, sc, 8);
        totalEnergy(mx, out, sc, 20);      // let the left-hand shot finish
        sc.play(bank.get("challgun"), 6, 0, 1f, 1f);
        double[] e2 = totalEnergy(mx, out, sc, 8);
        check("a shot on the left is louder on the left", e1[0] > e1[1] * 2.0);
        check("a shot on the right is louder on the right", e2[1] > e2[0] * 2.0);
        totalEnergy(mx, out, sc, 20);
        sc.play(bank.get("challgun"), 0, 0, 1f, 0.4f);
        double[] muffledE = totalEnergy(mx, out, sc, 8);
        totalEnergy(mx, out, sc, 20);
        sc.play(bank.get("challgun"), 0, 0, 1f, 1f);
        double[] clearE = totalEnergy(mx, out, sc, 8);
        check("occlusion makes a shot quieter", (muffledE[0] + muffledE[1]) < (clearE[0] + clearE[1]) * 0.7);
        check("mixer output is clean", bounded(out));

        System.out.println("\n" + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static double[] totalEnergy(Mixer mx, float[] out, AudioScene sc, int blocks) {
        double l = 0, r = 0;
        for (int i = 0; i < blocks; i++) {
            mx.mix(out, 512, sc);
            for (int k = 0; k < out.length; k += 2) { l += out[k] * out[k]; r += out[k + 1] * out[k + 1]; }
        }
        return new double[]{Math.sqrt(l), Math.sqrt(r)};
    }

    static boolean bounded(float[] out) {
        for (float v : out) {
            if (Float.isNaN(v) || Float.isInfinite(v)) return false;
            if (Math.abs(v) > 1.001f) return false;
        }
        return true;
    }
}
