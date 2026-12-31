package com.fluctlight.mc.world.valley;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A box of blocks that exists only on paper: every block is the name of its state, as in a command. It knows nothing of
 * the game, so that it can be looked at and tested without one. 0/0/0 is where someone stands on the ground in the
 * middle of the valley.
 */
public final class ValleyGrid {
    public static final int HALF = 63;
    public static final int LOWEST = -3;
    public static final int HIGHEST = 46;
    /** Not part of the valley: the world stays as it is. */
    public static final int UNTOUCHED = 0;
    static final int AIR_ID = 1;
    static final int FOOTING_ID = 2;
    public static final String AIR = "air";

    private static final int WIDE = 2 * HALF + 1;
    private static final int TALL = HIGHEST - LOWEST + 1;

    private final short[] cells = new short[WIDE * WIDE * TALL];
    private final List<String> palette = new ArrayList<>(List.of("", AIR, "stone"));
    private final Map<String, Integer> ids = new HashMap<>(Map.of(AIR, AIR_ID, "stone", FOOTING_ID));

    static boolean isInside(int x, int y, int z) {
        return x >= -HALF && x <= HALF && z >= -HALF && z <= HALF && y >= LOWEST && y <= HIGHEST;
    }

    private static int index(int x, int y, int z) {
        return ((x + HALF) * WIDE + z + HALF) * TALL + y - LOWEST;
    }

    public int idAt(int x, int y, int z) {
        return isInside(x, y, z) ? cells[index(x, y, z)] : UNTOUCHED;
    }

    /** Name of the state there, or null where the world stays as it is. */
    public String at(int x, int y, int z) {
        int id = idAt(x, y, z);
        return id == UNTOUCHED ? null : palette.get(id);
    }

    /** All names, by id. The first one stands for nothing. */
    public List<String> palette() {
        return palette;
    }

    void set(int x, int y, int z, String state) {
        if (!isInside(x, y, z)) {
            throw new IllegalArgumentException(state + " outside of the valley: " + x + " " + y + " " + z);
        }
        cells[index(x, y, z)] = (short) (int) ids.computeIfAbsent(state, s -> {
            palette.add(s);
            return palette.size() - 1;
        });
    }

    // ---- What a block is, by its name -----------------------------------------------------------------

    /** Name of the block without its state. */
    public static String block(String state) {
        int i = state.indexOf('[');
        return i < 0 ? state : state.substring(0, i);
    }

    public static boolean isAir(String state) {
        return state == null || state.equals(AIR);
    }

    public static boolean isWater(String state) {
        return state != null && block(state).equals("water");
    }

    /** Something small that a body walks through and that needs the block below it. */
    public static boolean isPlant(String state) {
        return state != null && switch (block(state)) {
            case "short_grass", "fern", "oxeye_daisy", "azure_bluet", "lily_of_the_valley", "white_tulip", "dead_bush", "poppy",
                 "soul_fire" -> true;
            default -> false;
        };
    }

    /** A whole cube on which and against which others can stand. */
    public static boolean isFull(String state) {
        if (isAir(state) || isWater(state) || isPlant(state)) {
            return false;
        }
        String b = block(state);
        return !(b.endsWith("_slab") || b.endsWith("_stairs") || b.endsWith("_wall") || b.endsWith("_fence") || b.endsWith("_gate")
                || b.endsWith("_bars") || b.endsWith("_pane") || b.endsWith("lantern") && !b.equals("sea_lantern") || b.endsWith("_rod")
                || b.equals("chain") || b.endsWith("_carpet") || b.endsWith("_leaves") || b.endsWith("cauldron") || b.endsWith("_trapdoor"));
    }

    /** Whether a body can be there. */
    public static boolean isFree(String state) {
        return isAir(state) || isPlant(state) || block(state).endsWith("_carpet");
    }
}
