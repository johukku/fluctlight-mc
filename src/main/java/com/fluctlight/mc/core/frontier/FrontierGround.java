package com.fluctlight.mc.core.frontier;

import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;

import java.util.List;

/**
 * The land between the two walls before anybody has built on it: a high plain, and a gorge through it from north to
 * south that has no end. Where buildings stand it lies exactly as they need it. All of that is the same in every world;
 * the hills farther out are not, and come in from outside.
 */
public final class FrontierGround implements Site {
    /** Feet on the high plain: the same height as the deck of the bridge. */
    public static final int PLAIN = CanopyBridgePrototype.DECK;
    public static final int RIVER = CanopyBridgePrototype.RIVER;
    public static final int BANK = CanopyBridgePrototype.VALLEY;
    /** From the middle of the gorge to where the plain begins. */
    public static final int RIM = 172;
    /** The land may not reach higher than the noise of the game does. */
    static final int HIGHEST = 300;

    private static final int STRAIGHT = 350;
    private static final int CALM = 48;
    /** Nobody builds farther out than this, and the seed of the world has a say. */
    private static final int SETTLED_X = 720;
    private static final int SETTLED_Z = 1152;

    /** Where the land is level because somebody needs it to be: x0 z0 x1 z1. */
    private static final int[][] LEVEL = {
            {-FrontierPlan.GATE_FRONT - 110, -200, FrontierPlan.GATE_FRONT + 170, 200},
            {FrontierPlan.WHITE_X - 40, -880, FrontierPlan.WHITE_X + 40, 880},
            {FrontierPlan.BLACK_X - 44, -880, FrontierPlan.BLACK_X + 44, 880},
            {FrontierPlan.VILLAGE.x0() - 8, FrontierPlan.VILLAGE.z0() - 8, FrontierPlan.VILLAGE.x1() + 8, FrontierPlan.VILLAGE.z1() + 40},
            {FrontierPlan.VILLAGE_X, GorgePath.RAMP_Z0 - 14, -RIM, -190}};

    private final Site village;

    /** @param village the ground of the village, on the heights of the world, and only asked inside of it */
    FrontierGround(Site village) {
        this.village = village;
    }

    @Override
    public int surface(int x, int z) {
        return surface(x, z, 0.0);
    }

    /** @param hills between about -1 and 1, whatever this world has there */
    public int surface(int x, int z, double hills) {
        int path = GorgePath.ground(x, z);
        if (path != GorgePath.ELSEWHERE) {
            return path;
        }
        double away = fromRiver(x, z);
        int a = (int) Math.floor(away);
        if (a < RIM) {
            return Math.min(CanopyBridgePrototype.GORGE.surface(a, 0), PLAIN);
        }
        if (FrontierPlan.VILLAGE.contains(x, PLAIN, z)) {
            return village.surface(x, z);
        }
        int plain = plain(x, z, hills);
        // Where the plain is higher than the rim of the gorge, a last slope leads up to it
        return Math.min(plain, PLAIN + (a - RIM) * 2);
    }

    @Override
    public int water(int x, int z) {
        return GorgePath.ground(x, z) == GorgePath.ELSEWHERE ? CanopyBridgePrototype.GORGE.water((int) Math.floor(fromRiver(x, z)), 0) : Integer.MIN_VALUE;
    }

    public boolean isGorge(int x, int z) {
        return fromRiver(x, z) < RIM;
    }

    /** Blocks to either side of the middle of the river, 0 for the first one. Straight and even where the bridge is. */
    private static double fromRiver(int x, int z) {
        double at = x - course(z);
        double a = at < 0.0 ? -1.0 - at : at;
        double rough = smooth((Math.abs(z) - 156) / 40.0) * (1.0 - GorgePath.nearness(x, z));
        return rough == 0.0 ? a : Math.max(0.0, a + rough * (13.0 * noise(x / 43.0, z / 43.0, 5) + 5.0 * noise(x / 11.0, z / 11.0, 6)));
    }

    /** How far to the east the middle of the gorge is here. */
    public static double course(int z) {
        return smooth((Math.abs(z) - STRAIGHT) / 260.0) * (34.0 * Math.sin(z / 211.0) + 13.0 * Math.sin(z / 83.0 + 1.0));
    }

    private static int plain(int x, int z, double hills) {
        double level = 1.0;
        for (int[] b : LEVEL) {
            double out = Math.hypot(Math.max(0, Math.max(b[0] - x, x - b[2])), Math.max(0, Math.max(b[1] - z, z - b[3])));
            level = Math.min(level, smooth(out / CALM));
            if (level == 0.0) {
                break;
            }
        }
        double h = level == 0.0 ? 0.0 : level * (3.5 * noise(x / 71.0, z / 71.0, 1) + 1.5 * noise(x / 23.0, z / 23.0, 2));
        // Both walls run up into hills, and nobody has seen their ends
        double ends = smooth((Math.abs(z) - 900) / 230.0);
        double back = smooth((Math.abs(x) - 640) / 260.0) * level;
        h += ends * (58.0 + 22.0 * noise(x / 127.0, z / 127.0, 3)) + back * (1.0 - ends) * (9.0 + 12.0 * noise(x / 97.0, z / 97.0, 4));
        double wild = Math.max(smooth((Math.abs(x) - SETTLED_X) / 220.0), smooth((Math.abs(z) - SETTLED_Z) / 220.0));
        if (wild > 0.0) {
            h += wild * hills * (hills > 0.0 ? 90.0 : 40.0);
        }
        return (int) Math.max(RIVER + 4, Math.min(HIGHEST, Math.round(PLAIN + h)));
    }

    /** Whether the seed has no say here. */
    public static boolean isSettled(int x, int z) {
        return Math.abs(x) <= SETTLED_X && Math.abs(z) <= SETTLED_Z;
    }

    static double smooth(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    /** Between -1 and 1, the same everywhere and always. */
    static double noise(double x, double z, int salt) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double u = smooth(x - xi);
        double v = smooth(z - zi);
        double a = hash(xi, zi, salt) + u * (hash(xi + 1, zi, salt) - hash(xi, zi, salt));
        double b = hash(xi, zi + 1, salt) + u * (hash(xi + 1, zi + 1, salt) - hash(xi, zi + 1, salt));
        return a + v * (b - a);
    }

    public static double hash(int x, int z, int salt) {
        int h = x * 374761393 + z * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 32767.5 - 1.0;
    }

    /** Land on which no tree may grow into a building, and no army stumble over a pond. */
    static List<Box> level() {
        return java.util.Arrays.stream(LEVEL).map(b -> new Box(b[0], 0, b[1], b[2], HIGHEST, b[3])).toList();
    }
}
