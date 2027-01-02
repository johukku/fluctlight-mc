package com.fluctlight.mc.core.frontier;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.kit.BlackCurtainWall;
import com.fluctlight.mc.core.arch.kit.BlackGrandGate;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
import com.fluctlight.mc.core.arch.kit.WhiteCurtainWall;
import com.fluctlight.mc.core.arch.kit.WhiteGrandGate;
import com.fluctlight.mc.core.village.SpoolVillage;
import com.fluctlight.mc.core.village.VillageCloth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The frontier: two long walls that look at each other over a gorge, a gate in each of them, the bridge between the
 * gates, and a village that belongs to nobody. West is white, east is black, and the middle of the bridge is at 0.
 * Never changes once it is drawn, and is the same in every world.
 */
public final class FrontierPlan {
    /** How far from the middle of the bridge the gates begin: 288 blocks of open field behind each rim of the gorge. */
    public static final int GATE_FRONT = 464;
    /** Where the middle line of each wall runs; the gates reach out from there by what their drawings say. */
    static final int WHITE_X = -GATE_FRONT - 40;
    static final int BLACK_X = GATE_FRONT + 92;
    /** The bell of the village: about a hundred blocks in front of the white wall, three hundred north of the road. */
    public static final int VILLAGE_X = WHITE_X + 108;
    public static final int VILLAGE_Z = -300;
    static final Box VILLAGE = new Box(VILLAGE_X + SpoolVillage.BOUNDS.x0(), 0, VILLAGE_Z + SpoolVillage.BOUNDS.z0(), VILLAGE_X + SpoolVillage.BOUNDS.x1(), 400, VILLAGE_Z + SpoolVillage.BOUNDS.z1());
    /** One tower of each wall stands right behind the village, on the level of its bell. */
    private static final int WALL_END = 1098;
    private static final int TOWER_Z = -VILLAGE_Z;

    /** Around the square, x and z from the bell. */
    private static final int[][] NEIGHBOURS = {{19, 5}, {18, -7}, {16, -15}, {9, -17}, {-9, -18}, {-17, -15}, {-19, -6}, {-19, 6}, {-17, 15}, {-10, 18}, {-3, 16}, {4, 18}, {12, 17}, {17, 11}};

    private static final int FOOT = FrontierGround.PLAIN - 4;
    /** A crown of a tree is no wider than that. */
    private static final int CROWN = 10;

    private static final class Drawn {
        private static final FrontierPlan ONCE = new FrontierPlan();
    }

    private final FrontierGround ground;
    private final List<ArchBlueprint> works;
    private final List<Box> reserved;
    private final ArchBlueprint village;

    private FrontierPlan() {
        ground = new FrontierGround((x, z) -> FrontierGround.PLAIN + SpoolVillage.ground(x - VILLAGE_X, z - VILLAGE_Z));
        village = village(SpoolVillage.CLOTH);
        works = List.of(paths(), white(), black(), bridge(), village);
        List<Box> keep = new ArrayList<>(FrontierGround.level());
        works.forEach(w -> keep.add(w.bounds()));
        keep.add(new Box(-FrontierGround.RIM - 8, 0, GorgePath.RAMP_Z0 - 8, 0, 200, 200));
        reserved = List.copyOf(keep);
    }

    public static FrontierPlan get() {
        return Drawn.ONCE;
    }

    public FrontierGround ground() {
        return ground;
    }

    /** What is built, in the order it is built: later ones win where two meet. */
    public List<ArchBlueprint> works() {
        return works;
    }

    public ArchBlueprint settlement() {
        return village;
    }

    /** Whether this place belongs to what has been planned, buildings and fields alike. */
    public boolean isReserved(int x, int z) {
        return touches(x, z, x + 1, z + 1);
    }

    /** Whether anything that grows in this chunk might reach over a wall, a field or a road. */
    public boolean isNearWorks(int chunkX, int chunkZ) {
        return touches(chunkX * 16 - CROWN, chunkZ * 16 - CROWN, chunkX * 16 + 16 + CROWN, chunkZ * 16 + 16 + CROWN);
    }

    /** Whether a place as large as a village, begun here, might reach over what has been planned. */
    public boolean isFarFromWorks(int chunkX, int chunkZ, int margin) {
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        return !touches(x - margin, z - margin, x + margin, z + margin) && !(Math.abs(x) < 260 + margin);
    }

    private boolean touches(int x0, int z0, int x1, int z1) {
        for (Box b : reserved) {
            if (x0 < b.x1() && x1 > b.x0() && z0 < b.z1() && z1 > b.z0()) {
                return true;
            }
        }
        return false;
    }

    public static boolean isVillage(int x, int z) {
        return VILLAGE.contains(x, 0, z);
    }

    /** Feet of somebody who has just come out of the inn, with the white tower over the roofs in front of them. */
    public static int[] awakening() {
        int[] at = SpoolVillage.spawn();
        return new int[]{VILLAGE_X + at[0], FrontierGround.PLAIN + at[1], VILLAGE_Z + at[2]};
    }

    /** Yaw and pitch, in the degrees of the game, of somebody who wakes up there and looks at the top of that tower. */
    public static float[] awakeningLook() {
        int[] at = SpoolVillage.spawn();
        double dx = at[3] - at[0];
        double dz = at[5] - at[2];
        return new float[]{(float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(at[4] - at[1] - 1.62, Math.hypot(dx, dz)))};
    }

    /** Feet of everybody who stands about the square when the world begins: one for each bed there is. */
    public static List<int[]> neighbours() {
        return Arrays.stream(NEIGHBOURS).map(at -> new int[]{VILLAGE_X + at[0], FrontierGround.PLAIN, VILLAGE_Z + at[1]}).toList();
    }

    /** A single tree may stand here: not on a field, not in the village, and not where its crown would touch a wall. */
    public boolean mayGrow(int x, int z) {
        if (ground.isGorge(x, z) || isVillage(x, z) || Math.abs(z) <= 200 && Math.abs(x) < GATE_FRONT || Math.abs(x) < FrontierGround.RIM + 6) {
            return false;
        }
        for (ArchBlueprint w : works) {
            Box b = w.bounds().grow(CROWN);
            if (!w.name().equals("FrontierPaths") && x >= b.x0() && x < b.x1() && z >= b.z0() && z < b.z1()) {
                return false;
            }
        }
        return true;
    }

    // ---- The works ------------------------------------------------------------------------------------

    private ArchBlueprint paths() {
        Draft d = new Draft(ArchStyle.FRONTIER);
        GorgePath.raise(d, ground);
        return finish(d, "FrontierPaths", GorgePath.BOUNDS);
    }

    private ArchBlueprint bridge() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        CanopyBridgePrototype.raise(d);
        return finish(d, "CanopyBridge", CanopyBridgePrototype.BOUNDS);
    }

    private ArchBlueprint white() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        raiseWhite(d, "");
        return finish(d, "WhiteFrontier", new Box(WHITE_X - 46, FOOT, -WALL_END, -GATE_FRONT, FrontierGround.PLAIN + WhiteGrandGate.HEIGHT, WALL_END));
    }

    private static void raiseWhite(Draft all, String tag) {
        // What looks south on paper looks east here, so east on paper is north
        Draft d = all.move(WHITE_X, FrontierGround.PLAIN, 0).turn(3);
        int flank = WhiteGrandGate.WIDTH / 2;
        WhiteGrandGate.raise(d.under(tag + "white/gate"));
        WhiteCurtainWall.line(d.move(flank, 0, 0).under(tag + "white/north"), WALL_END - flank, TOWER_Z - flank - WhiteCurtainWall.PITCH);
        WhiteCurtainWall.line(d.mirror().move(flank, 0, 0).under(tag + "white/south"), WALL_END - flank, TOWER_Z - flank - WhiteCurtainWall.PITCH);
    }

    private ArchBlueprint black() {
        Draft d = new Draft(ArchStyle.ORDVARG);
        raiseBlack(d, "");
        return finish(d, "BlackFrontier", new Box(GATE_FRONT, FOOT, -WALL_END, BLACK_X + 60, FrontierGround.PLAIN + BlackGrandGate.HEIGHT, WALL_END));
    }

    private static void raiseBlack(Draft all, String tag) {
        Draft d = all.move(BLACK_X, FrontierGround.PLAIN, 0).turn(1);
        int flank = BlackGrandGate.WIDTH / 2;
        BlackGrandGate.raise(d.under(tag + "black/gate"));
        BlackCurtainWall.line(d.move(flank, 0, 0).under(tag + "black/south"), WALL_END - flank, TOWER_Z - flank);
        BlackCurtainWall.line(d.mirror().move(flank, 0, 0).under(tag + "black/north"), WALL_END - flank, TOWER_Z - flank);
    }

    /** The furniture of the village, in the cloth it mends with. Everything else about it is always the same. */
    public List<Fixture> settled(VillageCloth cloth) {
        return village(cloth).fixtures();
    }

    private ArchBlueprint village(VillageCloth cloth) {
        Draft d = new Draft(ArchStyle.FRONTIER);
        SpoolVillage.raise(d.move(VILLAGE_X, FrontierGround.PLAIN, VILLAGE_Z), cloth);
        Box b = SpoolVillage.BOUNDS;
        return finish(d, "SpoolVillage", new Box(b.x0() + VILLAGE_X, b.y0() + FrontierGround.PLAIN, b.z0() + VILLAGE_Z, b.x1() + VILLAGE_X, b.y1() + FrontierGround.PLAIN, b.z1() + VILLAGE_Z));
    }

    private ArchBlueprint finish(Draft d, String name, Box bounds) {
        return d.finish(name, bounds, ground, ArchBlueprint.Side.SOUTH, new int[]{0, 1, 0, 1}, new ArchBlueprint.Approach(0.0, 0.0, 0.0, 0.0, 0.0));
    }

    // ---- Ways -----------------------------------------------------------------------------------------

    /** Every way there is from one end of the frontier to the other. Drawn anew for whoever asks. */
    public RouteGraph routes() {
        Draft d = new Draft(ArchStyle.FRONTIER);
        raiseWhite(d, "");
        raiseBlack(d, "");
        CanopyBridgePrototype.raise(d.in(ArchStyle.CANDELIS).under("bridge"));
        SpoolVillage.raise(d.move(VILLAGE_X, FrontierGround.PLAIN, VILLAGE_Z).under("village"));
        GorgePath.raise(d.under("path"), ground);
        int[] inn = awakening();
        d.place("inn", inn[0], inn[1], inn[2], RouteGraph.Layer.ROAD);
        d.way("inn", "village/foot of the inn", RouteGraph.Layer.ROAD, 3, 6, true).way("village/east end", "path/village/edge", RouteGraph.Layer.ROAD, 4, 6, true);
        d.way("village/south way out", "path/village/south", RouteGraph.Layer.ROAD, 3, 6, true);
        d.way("path/road/west", "white/gate/road/south", RouteGraph.Layer.ROAD, 16, 12, true).way("path/road/east", "black/gate/road/south", RouteGraph.Layer.ROAD, 16, 12, true);
        d.way("path/road/bridge/west", "bridge/deck/west", RouteGraph.Layer.ROAD, 16, 12, true).way("path/road/bridge/east", "bridge/deck/east", RouteGraph.Layer.ROAD, 16, 12, true);
        d.way("path/bank/bridge", "bridge/valley/west/north", RouteGraph.Layer.VALLEY_FLOOR, 8, 20, true);
        return finish(d, "Frontier", new Box(0, 0, 0, 1, 1, 1)).routes();
    }
}
