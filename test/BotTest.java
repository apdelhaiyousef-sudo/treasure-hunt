import com.yousef.treasurehunt.core.*;

import java.io.File;
import java.nio.file.Files;

/** A blind agent: it navigates by the map, but aims only from the stereo pan it hears. */
public class BotTest {
    public static void main(String[] a) {
        final File dir = new File("assets/sounds");
        String[] files = dir.list((d, n) -> n.endsWith(".wav"));
        final String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) names[i] = files[i].substring(0, files[i].length() - 4);
        SoundBank bank = new SoundBank(new SoundBank.Loader() {
            public byte[] read(String n) {
                File f = new File(dir, n);
                if (!f.isFile()) return null;
                try { return Files.readAllBytes(f.toPath()); } catch (Exception e) { return null; }
            }
        }, names, 1f);

        World w = new World(bank);
        w.start(false);
        double dt = 1.0 / 60, t = 0;
        int reloads = 0;
        while (t < 300 && !w.over && !w.won) {
            t += dt;
            Guard near = null;
            float best = Float.MAX_VALUE;
            for (Guard g : w.guards) {
                if (!g.alive) continue;
                float d = (float) Math.hypot(g.x - w.player.x, g.z - w.player.z);
                if (d < best) { best = d; near = g; }
            }
            float turn = 0, walk = 0;
            if (near != null && best < 12f) {
                float dx = near.x - w.player.x, dz = near.z - w.player.z;
                float pan = (dx * (float) Math.cos(w.player.yaw) - dz * (float) Math.sin(w.player.yaw)) / Math.max(0.01f, best);
                float front = (dx * (float) Math.sin(w.player.yaw) + dz * (float) Math.cos(w.player.yaw)) / Math.max(0.01f, best);
                if (Math.abs(pan) > 0.09f) turn = pan > 0 ? 0.9f : -0.9f;
                else if (front < 0) turn = 0.9f;
                if (Math.abs(pan) < 0.12f && front > 0.6f) {
                    if (best > 8f && w.player.weapons[3].ammo > 0) w.player.weaponIndex = 3;   // laser
                    else if (best > 4f) w.player.weaponIndex = 0;                              // pistol
                    else if (w.player.weapons[4].ammo > 0) w.player.weaponIndex = 4;            // missile up close
                    else w.player.weaponIndex = 1;                                             // sword
                    w.useWeapon();
                }
            } else {
                // walk the corridors towards Brutus
                int[] step = w.grid.nextStep(w.grid.tileX(w.player.x), w.grid.tileZ(w.player.z), w.grid.bossX, w.grid.bossZ);
                if (step != null) {
                    float tx = w.grid.centreX(step[0]), tz = w.grid.centreZ(step[1]);
                    float want = (float) Math.atan2(tx - w.player.x, tz - w.player.z);
                    float diff = want - w.player.yaw;
                    while (diff > Math.PI) diff -= 2 * Math.PI;
                    while (diff < -Math.PI) diff += 2 * Math.PI;
                    turn = Math.max(-1f, Math.min(1f, diff * 2f));
                    if (Math.abs(diff) < 0.5f) walk = 0.9f;
                }
            }
            Weapon wp = w.player.weapon();
            if (wp.usesAmmo() && wp.ammo == 0 && wp.reserve > 0 && !w.player.reloading()) { w.reload(); reloads++; }
            w.update(dt, turn, walk);
            w.events.clear();
        }
        System.out.println("survived " + String.format("%.0f", t) + " s | mission " + w.mission
                + " | kills " + w.kills + " | score " + w.score + " | health " + (int) w.player.health
                + " | reloads " + reloads + " | " + (w.won ? "WON" : w.over ? "died" : "timeout"));
    }
}
