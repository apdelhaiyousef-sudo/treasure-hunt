package com.yousef.treasurehunt.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** The lab: a tile map with walls, doorways and line-of-sight tests. */
public final class Grid {

    public static final char WALL = '#', FLOOR = '.', DOOR = '+', VAULT = 'V';
    public static final float TILE = 1.7f;

    private final char[][] tiles;
    public final int width, height;
    public final List<int[]> guardSpots = new ArrayList<int[]>();
    public final List<int[]> pickupSpots = new ArrayList<int[]>();
    public int startX, startZ, vaultX, vaultZ, bossX, bossZ;

    public Grid(String[] rows) {
        height = rows.length;
        width = rows[0].length();
        tiles = new char[height][width];
        for (int z = 0; z < height; z++) {
            String r = rows[z];
            for (int x = 0; x < width; x++) {
                char c = x < r.length() ? r.charAt(x) : WALL;
                tiles[z][x] = c;
                if (c == 'S') { startX = x; startZ = z; tiles[z][x] = FLOOR; }
                else if (c == 'G') { guardSpots.add(new int[]{x, z}); tiles[z][x] = FLOOR; }
                else if (c == 'P') { pickupSpots.add(new int[]{x, z}); tiles[z][x] = FLOOR; }
                else if (c == 'B') { bossX = x; bossZ = z; tiles[z][x] = VAULT; }
                else if (c == 'X') { vaultX = x; vaultZ = z; tiles[z][x] = VAULT; }
            }
        }
    }

    /** Brutus's lab: four rooms off corridors, and the vault behind them. */
    public static Grid lab() {
        int W = 34, H = 22;
        char[][] m = new char[H][W];
        for (int z = 0; z < H; z++) for (int x = 0; x < W; x++) m[z][x] = WALL;
        carve(m, 1, 1, 10, 8);        // room A, where you come in
        carve(m, 14, 1, 23, 8);       // room B
        carve(m, 1, 13, 10, 20);      // room C
        carve(m, 14, 13, 23, 20);     // room D
        carve(m, 26, 8, 32, 15);      // the vault
        carve(m, 10, 3, 14, 4);       // A - B
        carve(m, 4, 8, 5, 13);        // A - C
        carve(m, 18, 8, 19, 13);      // B - D
        carve(m, 10, 15, 14, 16);     // C - D
        carve(m, 23, 13, 26, 14);     // D - vault
        m[3][12] = DOOR; m[4][12] = DOOR;      // A - B
        m[9][4] = DOOR; m[9][5] = DOOR;        // A - C
        m[9][18] = DOOR; m[9][19] = DOOR;      // B - D
        m[15][12] = DOOR; m[16][12] = DOOR;    // C - D
        m[13][24] = DOOR; m[14][24] = DOOR;    // D - vault
        m[2][2] = 'S';
        m[3][20] = 'G'; m[6][3] = 'G'; m[15][20] = 'G'; m[18][4] = 'G';
        m[5][17] = 'P'; m[16][17] = 'P';
        m[11][29] = 'B';
        String[] rows = new String[H];
        for (int z = 0; z < H; z++) rows[z] = new String(m[z]);
        return new Grid(rows);
    }

    private static void carve(char[][] m, int x1, int z1, int x2, int z2) {
        for (int z = z1; z <= z2; z++)
            for (int x = x1; x <= x2; x++)
                if (z > 0 && z < m.length - 1 && x > 0 && x < m[0].length - 1) m[z][x] = FLOOR;
    }

    public char at(int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= height) return WALL;
        return tiles[z][x];
    }

    public boolean walkable(int x, int z) {
        char c = at(x, z);
        return c == FLOOR || c == DOOR || c == VAULT;
    }

    /** World metres to tile coordinates. */
    public int tileX(float x) { return (int) Math.floor(x / TILE); }
    public int tileZ(float z) { return (int) Math.floor(z / TILE); }
    public float centreX(int tx) { return (tx + 0.5f) * TILE; }
    public float centreZ(int tz) { return (tz + 0.5f) * TILE; }

    /** Can a walker of this radius stand at this world position? */
    public boolean canStand(float x, float z, float r) {
        int x0 = tileX(x - r), x1 = tileX(x + r), z0 = tileZ(z - r), z1 = tileZ(z + r);
        for (int tz = z0; tz <= z1; tz++)
            for (int tx = x0; tx <= x1; tx++)
                if (!walkable(tx, tz)) return false;
        return true;
    }

    /** Walls block both sight and sound. */
    public boolean lineOfSight(float x0, float z0, float x1, float z1) {
        float dx = x1 - x0, dz = z1 - z0;
        float dist = (float) Math.hypot(dx, dz);
        int steps = (int) (dist / (TILE * 0.35f)) + 1;
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            if (at(tileX(x0 + dx * t), tileZ(z0 + dz * t)) == WALL) return false;
        }
        return true;
    }

    /** Breadth-first path over walkable tiles; returns tile steps towards the target. */
    public int[] nextStep(int fromX, int fromZ, int toX, int toZ) {
        if (!walkable(toX, toZ)) return null;
        int w = width, h = height;
        int[] prev = new int[w * h];
        for (int i = 0; i < prev.length; i++) prev[i] = -2;
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        int start = fromZ * w + fromX;
        if (!walkable(fromX, fromZ)) return null;
        prev[start] = -1;
        q.add(start);
        int goal = toZ * w + toX;
        boolean found = false;
        while (!q.isEmpty()) {
            int cur = q.poll();
            if (cur == goal) { found = true; break; }
            int cx = cur % w, cz = cur / w;
            int[] dxs = {1, -1, 0, 0}, dzs = {0, 0, 1, -1};
            for (int d = 0; d < 4; d++) {
                int nx = cx + dxs[d], nz = cz + dzs[d];
                if (!walkable(nx, nz)) continue;
                int ni = nz * w + nx;
                if (prev[ni] != -2) continue;
                prev[ni] = cur;
                q.add(ni);
            }
        }
        if (!found) return null;
        int cur = goal;
        while (prev[cur] != -1 && prev[cur] != -2 && prev[cur] != start) cur = prev[cur];
        if (prev[cur] == -1) return new int[]{cur % w, cur / w};  // already next to the start
        return new int[]{cur % w, cur / w};
    }
}
