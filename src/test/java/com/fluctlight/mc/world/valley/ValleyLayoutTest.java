package com.fluctlight.mc.world.valley;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValleyLayoutTest {
    private static final int HALF = ValleyGrid.HALF;
    private static final int F = ValleyLayout.HEIGHT;
    private final ValleyGrid grid = ValleyLayout.get();

    private interface Visit {
        void at(int x, int y, int z, String state);
    }

    private void each(Visit visit) {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                for (int y = ValleyGrid.LOWEST; y <= ValleyGrid.HIGHEST; y++) {
                    String state = grid.at(x, y, z);
                    if (!ValleyGrid.isAir(state)) {
                        visit.at(x, y, z, state);
                    }
                }
            }
        }
    }

    /** What the world has there: the valley, and flat ground around and below it. */
    private String world(int x, int y, int z) {
        String state = grid.at(x, y, z);
        return state != null ? state : y < 0 ? "stone" : ValleyGrid.AIR;
    }

    private static String place(int x, int y, int z, String state) {
        return state + " at " + x + " " + y + " " + z;
    }

    private static void none(List<String> wrong) {
        assertTrue(wrong.isEmpty(), wrong.size() + " wrong, such as " + wrong.subList(0, Math.min(12, wrong.size())));
    }

    @Test
    void footprintStaysWithinItsBounds() {
        assertTrue(2 * HALF + 1 <= 128);
        // What one takes with it into a flat world of four blocks: the lowest of them must stay
        assertTrue(ValleyGrid.LOWEST >= -3);
    }

    @Test
    void nothingFloats() {
        Set<Long> held = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        each((x, y, z, state) -> {
            if (y < 0 && held.add(key(x, y, z))) {
                open.add(new int[]{x, y, z});
            }
        });
        while (!open.isEmpty()) {
            int[] at = open.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean face = Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1;
                        boolean leaves = Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 2;
                        int x = at[0] + dx;
                        int y = at[1] + dy;
                        int z = at[2] + dz;
                        String state = grid.at(x, y, z);
                        if (!ValleyGrid.isAir(state) && (face || leaves && state.contains("leaves")) && held.add(key(x, y, z))) {
                            open.add(new int[]{x, y, z});
                        }
                    }
                }
            }
        }
        List<String> wrong = new ArrayList<>();
        each((x, y, z, state) -> {
            if (!held.contains(key(x, y, z))) {
                wrong.add(place(x, y, z, state));
            }
        });
        none(wrong);
    }

    @Test
    void whatHangsOrStandsHasSomethingToDoSoOn() {
        List<String> wrong = new ArrayList<>();
        each((x, y, z, state) -> {
            String below = world(x, y - 1, z);
            String above = world(x, y + 1, z);
            boolean good = true;
            if (state.contains("hanging=true")) {
                good = !ValleyGrid.isAir(above) && !ValleyGrid.isPlant(above) && !above.contains("type=top") || above.contains("type=bottom");
            } else if (ValleyGrid.block(state).endsWith("lantern")) {
                good = !ValleyGrid.isAir(below) && !below.contains("type=bottom");
            } else if (state.equals("soul_fire")) {
                good = below.equals("soul_soil") || below.equals("soul_sand");
            } else if (state.equals("dead_bush")) {
                good = below.equals("coarse_dirt") || below.equals("podzol") || below.equals("dirt");
            } else if (ValleyGrid.isPlant(state)) {
                good = below.equals("grass_block") || below.equals("podzol") || below.equals("coarse_dirt") || below.equals("dirt");
            }
            if (!good) {
                wrong.add(place(x, y, z, state) + " on " + below + " under " + above);
            }
        });
        none(wrong);
    }

    @Test
    void theRiverStaysInItsBed() {
        List<String> wrong = new ArrayList<>();
        int[] water = {0};
        each((x, y, z, state) -> {
            if (!ValleyGrid.isWater(state)) {
                return;
            }
            water[0]++;
            int[][] around = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};
            for (int[] d : around) {
                String other = grid.at(x + d[0], y + d[1], z + d[2]);
                if (!ValleyGrid.isWater(other) && !ValleyGrid.isFull(other)) {
                    wrong.add(place(x, y, z, state) + " beside " + other);
                }
            }
        });
        none(wrong);
        assertTrue(water[0] > 500, "water " + water[0]);
    }

    /** Full height of what stands there in half blocks, or -1 where nothing can stand. */
    private int floor(int x, int y, int z) {
        String state = world(x, y, z);
        if (ValleyGrid.isFull(state)) {
            return 2 * y + 2;
        }
        return state.contains("_slab") && state.contains("type=bottom") ? 2 * y + 1 : -1;
    }

    /** Whether a rider can be there: two blocks wide, four high, feet at so many half blocks. */
    private boolean fits(int x, int z, int feet) {
        boolean stands = false;
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                int from = Math.floorDiv(feet, 2);
                for (int y = from; y * 2 < feet + 8; y++) {
                    String state = world(x + dx, y, z + dz);
                    boolean low = y == from && (feet & 1) == 1 && floor(x + dx, y, z + dz) == feet;
                    if (!low && !ValleyGrid.isFree(state)) {
                        return false;
                    }
                }
                stands |= floor(x + dx, Math.floorDiv(feet - 1, 2), z + dz) == feet;
            }
        }
        return stands;
    }

    private Map<Long, Integer> ride(int x0, int z0, int feet0) {
        Map<Long, Integer> seen = new HashMap<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        assertTrue(fits(x0, z0, feet0), "cannot stand at " + x0 + " " + z0);
        open.add(new int[]{x0, z0, feet0});
        seen.put(key(x0, feet0, z0), 0);
        while (!open.isEmpty()) {
            int[] at = open.poll();
            int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : sides) {
                int x = at[0] + d[0];
                int z = at[1] + d[1];
                if (Math.abs(x) > HALF + 2 || Math.abs(z) > HALF + 2) {
                    continue;
                }
                for (int up = 2; up >= -2; up--) {
                    int feet = at[2] + up;
                    if (fits(x, z, feet)) {
                        if (seen.putIfAbsent(key(x, feet, z), 0) == null) {
                            open.add(new int[]{x, z, feet});
                        }
                        break;
                    }
                }
            }
        }
        return seen;
    }

    @Test
    void aRiderGetsFromOneEndOfTheRoadToTheOther() {
        Map<Long, Integer> been = ride(-HALF - 2, 0, 0);
        assertTrue(been.containsKey(key(-ValleyLayout.LINE, 2 * F, 0)), "white line");
        assertTrue(been.containsKey(key(0, 2 * F, 0)), "bridge");
        assertTrue(been.containsKey(key(ValleyLayout.LINE, 2 * F, 0)), "black line");
        assertTrue(been.containsKey(key(HALF + 1, 0, 0)), "far end");
        // The way itself is flat from gate to gate, over the whole width of the passage and at least nine blocks of the bridge
        for (int x = -42; x <= 43; x++) {
            int wide = Math.abs(x) <= 12 ? 5 : 3;
            for (int z = -wide; z <= wide; z++) {
                assertTrue(ValleyGrid.isFull(world(x, F - 1, z)), place(x, F - 1, z, world(x, F - 1, z)));
                for (int up = 0; up < 4; up++) {
                    assertTrue(ValleyGrid.isFree(world(x, F + up, z)), place(x, F + up, z, world(x, F + up, z)));
                }
            }
        }
    }

    @Test
    void theArmiesHaveRoomAndSeeEachOther() {
        assertTrue(2 * ValleyLayout.LINE >= 26 && 2 * ValleyLayout.LINE <= 32);
        for (int up = 1; up <= 3; up++) {
            for (int x = -ValleyLayout.LINE; x <= ValleyLayout.LINE; x++) {
                assertTrue(ValleyGrid.isFree(world(x, F + up, 0)));
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            int free = 0;
            for (int far = 13; far <= 30; far++) {
                for (int z = -12; z <= 12; z++) {
                    int x = side * far;
                    if (ValleyGrid.isFull(world(x, F - 1, z)) && ValleyGrid.isFree(world(x, F, z)) && ValleyGrid.isFree(world(x, F + 1, z))) {
                        free++;
                    }
                }
            }
            assertTrue(free >= 60 * 5, "free places on side " + side + ": " + free);
        }
    }

    @Test
    void nobodyFindsAHoleInTheCourt() {
        for (int side = -1; side <= 1; side += 2) {
            for (int far = 13; far <= 33; far++) {
                for (int z = -13; z <= 13; z++) {
                    assertFalse(ValleyGrid.isAir(world(side * far, F - 1, z)), side * far + " " + z);
                }
            }
        }
    }

    @Test
    void theLayoutIsTheSameEveryTime() {
        assertEquals(grid, ValleyLayout.get());
        int[] count = {0};
        each((x, y, z, state) -> count[0]++);
        System.out.println("Blocks in the valley: " + count[0] + ", kinds: " + (grid.palette().size() - 2));
        assertTrue(count[0] < 400_000);
    }

    private static long key(int x, int y, int z) {
        return (x + 512L) << 40 | (y + 512L) << 20 | z + 512L;
    }
}
