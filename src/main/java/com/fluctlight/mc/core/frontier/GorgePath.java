package com.fluctlight.mc.core.frontier;

import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;

/**
 * How one gets about on the frontier: the road from gate to gate, trodden paths to the village, and two ways down to the
 * river. Riders take the ramp, which turns eight times and falls by one in eight; everybody else takes the stairs.
 */
public final class GorgePath {
    static final int ELSEWHERE = Integer.MIN_VALUE;
    private static final int TOP = FrontierGround.PLAIN;

    // ---- The ramp: eight legs side by side, each between two level landings
    static final int RAMP_Z0 = -334;
    private static final int LANDING = 8;
    private static final int RUN = 80;
    static final int RAMP_Z1 = RAMP_Z0 + RUN + 2 * LANDING;
    static final int RAMP_X0 = -FrontierGround.RIM;
    private static final int LEGS = 8;
    private static final int LEG = 9;
    private static final int RAMP_X1 = RAMP_X0 + LEGS * LEG;
    private static final int FALL = 10;

    // ---- The stairs: five flights, straight down
    private static final int STAIR_X0 = -192;
    private static final int FLIGHT = 16;
    private static final int REST = 3;
    private static final int STAIR_X1 = STAIR_X0 + 5 * FLIGHT + 4 * REST;
    private static final int STAIR_Z0 = -231;
    private static final int STAIR_Z1 = -224;

    // ---- The dock
    private static final Box DOCK = new Box(-44, 50, -294, -22, 64, -278);

    private static final int ROAD_HALF = 8;
    /** x and z of the corners. */
    private static final int[][] VILLAGE_TO_RIM = {{FrontierPlan.VILLAGE_X + 82, FrontierPlan.VILLAGE_Z - 3}, {-292, -310}, {-240, -326}, {-180, RAMP_Z0 + 4}};
    private static final int[][] TO_STAIRS = {{-240, -326}, {-214, -280}, {-204, -240}, {-193, -228}};
    private static final int[][] VILLAGE_TO_ROAD = {{FrontierPlan.VILLAGE_X - 49, FrontierPlan.VILLAGE_Z + 70}, {-430, -196}, {-364, -120}, {-340, -4}};
    private static final int[][] ALONG_RIVER = {{-44, -286}, {-60, -262}, {-90, -232}, {-88, -170}, {-88, -140}};

    static final Box BOUNDS = new Box(-FrontierPlan.GATE_FRONT - 1, 46, RAMP_Z0 - 4, FrontierPlan.GATE_FRONT + 1, 160, 16);

    private GorgePath() {
    }

    /** Height of the feet twice over, so that half a step is a whole number; ELSEWHERE beside the ramp. */
    private static int ramp(int x, int z) {
        if (x < RAMP_X0 || x >= RAMP_X1 || z < RAMP_Z0 || z >= RAMP_Z1) {
            return ELSEWHERE;
        }
        int leg = (x - RAMP_X0) / LEG;
        int along = (leg & 1) == 0 ? z - RAMP_Z0 : RAMP_Z1 - 1 - z;
        int down = Math.max(0, Math.min(2 * FALL, (along - LANDING) / 4 + (along >= LANDING ? 1 : 0)));
        return 2 * (TOP - leg * FALL) - down;
    }

    /** Height of the feet on the whole blocks below the stairs; the stairs themselves are on top of that. */
    private static int stairs(int x, int z) {
        if (x < STAIR_X0 || x >= STAIR_X1 || z < STAIR_Z0 || z >= STAIR_Z1) {
            return ELSEWHERE;
        }
        int s = x - STAIR_X0;
        return TOP - s / (FLIGHT + REST) * FLIGHT - Math.min(FLIGHT, s % (FLIGHT + REST) + 1);
    }

    private static boolean isTread(int x) {
        return (x - STAIR_X0) % (FLIGHT + REST) < FLIGHT;
    }

    static int ground(int x, int z) {
        int r = ramp(x, z);
        return r != ELSEWHERE ? Math.floorDiv(r, 2) : stairs(x, z);
    }

    /** 1 beside the ways down and 0 far from them: near them the cliffs are as even as the masons left them. */
    static double nearness(int x, int z) {
        double out = Math.hypot(Math.max(0, Math.max(STAIR_X0 - x, x - DOCK.x1())), Math.max(0, Math.max(RAMP_Z0 - 2 - z, z - STAIR_Z1 - 2)));
        return 1.0 - FrontierGround.smooth(out / 24.0);
    }

    /** Feet of somebody in the middle of a leg, twice over. For those who check the way. */
    static int[] rampAt(int leg, int along) {
        int x = RAMP_X0 + leg * LEG + 4;
        int z = (leg & 1) == 0 ? RAMP_Z0 + along : RAMP_Z1 - 1 - along;
        return new int[]{x, ramp(x, z), z};
    }

    static int legs() {
        return LEGS;
    }

    static int legLength() {
        return RUN + 2 * LANDING;
    }

    static void raise(Draft d, Site ground) {
        road(d, ground);
        Draft f = d.in(ArchStyle.FRONTIER);
        for (int[][] way : new int[][][]{VILLAGE_TO_RIM, TO_STAIRS, VILLAGE_TO_ROAD, ALONG_RIVER}) {
            path(f, ground, way);
        }
        ramp(d.in(ArchStyle.CANDELIS));
        stairs(d.in(ArchStyle.CANDELIS));
        dock(f);
        ways(d);
    }

    private static void road(Draft d, Site ground) {
        for (int side = -1; side <= 1; side += 2) {
            Draft q = d.in(side < 0 ? ArchStyle.CANDELIS : ArchStyle.ORDVARG);
            int x0 = side < 0 ? -FrontierPlan.GATE_FRONT : 192;
            int x1 = side < 0 ? -192 : FrontierPlan.GATE_FRONT;
            q.mass(new Box(x0, TOP - 1, -ROAD_HALF - 1, x1, TOP, ROAD_HALF + 1), (x, y, z) -> {
                int out = z < 0 ? -1 - z : z;
                return out == ROAD_HALF ? BlockRole.CURB : out == 2 || out == 5 ? BlockRole.RUT : BlockRole.ROAD;
            });
            // A lamp every 32 blocks, outside of where an army forms up
            for (int x = x0 + 24; x < x1 - 8; x += 32) {
                for (int z : new int[]{-ROAD_HALF - 3, ROAD_HALF + 2}) {
                    q.mass(new Box(x, TOP - 1, z, x + 1, TOP, z + 1), Masonry.of(BlockRole.LAMP));
                }
            }
        }
    }

    /** Trodden, not built: five wide, frayed at the edges. */
    private static void path(Draft d, Site ground, int[][] way) {
        for (int i = 1; i < way.length; i++) {
            int ax = way[i - 1][0];
            int az = way[i - 1][1];
            int bx = way[i][0];
            int bz = way[i][1];
            Box box = new Box(Math.min(ax, bx) - 4, 60, Math.min(az, bz) - 4, Math.max(ax, bx) + 5, TOP + 8, Math.max(az, bz) + 5);
            d.mass(box, (x, y, z) -> {
                int ix = (int) Math.floor(x);
                int iz = (int) Math.floor(z);
                if ((int) Math.floor(y) != ground.surface(ix, iz) - 1 || ground(ix, iz) != ELSEWHERE) {
                    return 1.0;
                }
                double dx = bx - ax;
                double dz = bz - az;
                double t = Math.max(0.0, Math.min(1.0, ((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz)));
                return Math.hypot(x - ax - t * dx, z - az - t * dz) - 2.6 - 0.7 * FrontierGround.hash(ix, iz, 9);
            }, (x, y, z) -> FrontierGround.hash(x, z, 10) > 0.55 ? BlockRole.CURB : BlockRole.EARTH);
        }
    }

    private static void ramp(Draft d) {
        d.mass(new Box(RAMP_X0, BOUNDS.y0(), RAMP_Z0, RAMP_X1 + 1, TOP + 1, RAMP_Z1), (x, y, z) -> {
            int ix = (int) Math.floor(x);
            int iz = (int) Math.floor(z);
            int h = ramp(Math.min(ix, RAMP_X1 - 1), iz);
            return y < Math.floorDiv(h, 2) && y > Math.floorDiv(h, 2) - 24 ? -1.0 : 1.0;
        }, (x, y, z) -> {
            int feet = Math.floorDiv(ramp(Math.min(x, RAMP_X1 - 1), z), 2);
            int across = (x - RAMP_X0) % LEG;
            return y < feet - 1 ? BlockRole.ASHLAR : across == 2 || across == 5 ? BlockRole.RUT : BlockRole.ROAD;
        });
        int half = d.cell(BlockRole.ROAD, BlockShape.SLAB_BOTTOM);
        d.fit(new Box(RAMP_X0, FrontierGround.BANK, RAMP_Z0, RAMP_X1, TOP + 1, RAMP_Z1), (x, y, z) -> {
            int h = ramp(x, z);
            return (h & 1) != 0 && y == h / 2 ? half : -1;
        });
        // A parapet on the side of the river, open where one turns into the next leg
        int wall = d.cell(BlockRole.PARAPET, BlockShape.FULL);
        int lamp = d.cell(BlockRole.LAMP, BlockShape.FULL);
        d.fit(new Box(RAMP_X0, FrontierGround.BANK, RAMP_Z0, RAMP_X1 + 1, TOP + 4, RAMP_Z1), (x, y, z) -> {
            int leg = (x - RAMP_X0) / LEG;
            boolean rail = leg < LEGS && (x - RAMP_X0) % LEG == LEG - 1;
            if (!rail) {
                return -1;
            }
            int along = (leg & 1) == 0 ? z - RAMP_Z0 : RAMP_Z1 - 1 - z;
            if (along >= LANDING + RUN) {
                return -1;
            }
            int feet = Math.floorDiv(ramp(x, z) + 1, 2);
            boolean post = along % 16 == 8;
            return y >= Math.floorDiv(ramp(x, z), 2) && y <= feet || post && y == feet + 1 ? wall : post && y == feet + 2 ? lamp : -1;
        });
    }

    private static void stairs(Draft d) {
        d.mass(new Box(STAIR_X0, BOUNDS.y0(), STAIR_Z0, STAIR_X1, TOP, STAIR_Z1), (x, y, z) -> {
            int h = stairs((int) Math.floor(x), (int) Math.floor(z));
            return y < h && y > h - 20 ? -1.0 : 1.0;
        }, (x, y, z) -> y < stairs(x, z) - 1 ? BlockRole.ASHLAR : BlockRole.STEP);
        int tread = d.cell(BlockRole.STEP, BlockShape.stair(-1, 0));
        int wall = d.cell(BlockRole.PARAPET, BlockShape.FULL);
        int lamp = d.cell(BlockRole.LAMP, BlockShape.FULL);
        d.fit(new Box(STAIR_X0, FrontierGround.BANK, STAIR_Z0, STAIR_X1, TOP + 4, STAIR_Z1), (x, y, z) -> {
            int h = stairs(x, z);
            if (z == STAIR_Z0 || z == STAIR_Z1 - 1) {
                boolean post = (x - STAIR_X0) % (FLIGHT + REST) == FLIGHT + 1;
                return y >= h && y <= h + 1 + (post ? 1 : 0) ? wall : post && y == h + 3 ? lamp : -1;
            }
            return y == h && isTread(x) ? tread : -1;
        });
    }

    private static void dock(Draft d) {
        int y = DOCK.y1() - 1;
        for (int x = DOCK.x0() + 2; x < DOCK.x1(); x += 6) {
            for (int z = DOCK.z0(); z < DOCK.z1(); z += 5) {
                int post = d.cell(BlockRole.BEAM, BlockShape.AXIS_Y);
                d.fit(new Box(x, DOCK.y0(), z, x + 1, y, z + 1), (xx, yy, zz) -> post);
            }
        }
        d.fit(new Box(DOCK.x0(), y, DOCK.z0(), DOCK.x1(), y + 1, DOCK.z1()), BlockRole.FLOOR);
        for (int z : new int[]{DOCK.z0(), DOCK.z1() - 1}) {
            d.fit(new Box(DOCK.x1() - 1, y + 1, z, DOCK.x1(), y + 3, z + 1), (xx, yy, zz) -> d.cell(BlockRole.BEAM, BlockShape.AXIS_Y));
            d.fit(new Box(DOCK.x1() - 1, y + 3, z, DOCK.x1(), y + 4, z + 1), BlockRole.LAMP);
        }
    }

    private static void ways(Draft d) {
        int river = FrontierGround.BANK;
        d.place("rim/ramp", -180, TOP, RAMP_Z0 + 4, Layer.ROAD).place("rim/stairs", -194, TOP, -228, Layer.ROAD).place("village/edge", VILLAGE_TO_RIM[0][0], TOP, VILLAGE_TO_RIM[0][1], Layer.ROAD);
        d.place("fork", -240, TOP, -326, Layer.ROAD).way("village/edge", "fork", Layer.ROAD, 5, 20, true).way("fork", "rim/ramp", Layer.ROAD, 5, 20, true)
                .way("fork", "rim/stairs", Layer.ROAD, 5, 20, true);
        String before = "rim/ramp";
        for (int leg = 0; leg < LEGS; leg++) {
            int[] a = rampAt(leg, 4);
            int[] b = rampAt(leg, legLength() - 5);
            d.place("ramp" + leg + "/upper", a[0], a[1] / 2, a[2], Layer.ROAD).place("ramp" + leg + "/lower", b[0], b[1] / 2, b[2], Layer.ROAD);
            d.way(before, "ramp" + leg + "/upper", Layer.ROAD, 7, 8, true).way("ramp" + leg + "/upper", "ramp" + leg + "/lower", Layer.ROAD, 7, 8, true);
            before = "ramp" + leg + "/lower";
        }
        d.place("bank", -90, river, -232, Layer.VALLEY_FLOOR).place("dock", -42, river, -286, Layer.VALLEY_FLOOR).place("stairs/foot", STAIR_X1 + 1, river, -228, Layer.VALLEY_FLOOR);
        d.place("ramp/foot", RAMP_X1 + 6, river, RAMP_Z0 + 4, Layer.VALLEY_FLOOR);
        d.way(before, "ramp/foot", Layer.ROAD, 7, 20, true).way("ramp/foot", "bank", Layer.VALLEY_FLOOR, 5, 20, true).way("bank", "dock", Layer.VALLEY_FLOOR, 5, 20, true)
                .way("rim/stairs", "stairs/foot", Layer.ROAD, 5, 20, false).way("stairs/foot", "bank", Layer.VALLEY_FLOOR, 5, 20, true);
        d.place("bank/bridge", -88, river, -140, Layer.VALLEY_FLOOR).way("bank", "bank/bridge", Layer.VALLEY_FLOOR, 5, 20, true);
        d.place("road/west", -FrontierPlan.GATE_FRONT + 4, TOP, 0, Layer.ROAD).place("road/village", -340, TOP, 0, Layer.ROAD).place("road/bridge/west", -196, TOP, 0, Layer.ROAD)
                .place("road/bridge/east", 196, TOP, 0, Layer.ROAD).place("road/east", FrontierPlan.GATE_FRONT - 4, TOP, 0, Layer.ROAD).place("village/south", VILLAGE_TO_ROAD[0][0], TOP, VILLAGE_TO_ROAD[0][1], Layer.ROAD);
        d.way("road/west", "road/village", Layer.ROAD, 16, 20, true).way("road/village", "road/bridge/west", Layer.ROAD, 16, 20, true)
                .way("road/bridge/east", "road/east", Layer.ROAD, 16, 20, true).way("village/south", "road/village", Layer.ROAD, 5, 20, true);
    }
}
