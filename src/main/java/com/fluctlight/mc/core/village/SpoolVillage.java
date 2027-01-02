package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.village.Dwelling.Trade;

import java.util.ArrayList;
import java.util.List;

/**
 * The village nobody owns, twenty-four houses between two walls. The bell hangs over (0, 0), twelve blocks above the
 * square; east is toward the gorge, and to the west, at the end of the one straight street, stands a tower of the white
 * wall. Heights are counted from the feet of somebody on the square.
 *
 * Coordinates are those of the village. Whoever puts it on the map moves the draft, and lays the land with {@link #ground}.
 */
public final class SpoolVillage {
    public static final String NAME = "SpoolVillage";
    public static final Box BOUNDS = new Box(-96, -8, -84, 84, 20, 72);
    /** Feet of whoever stands by the bell. */
    public static final int DAIS = 12;
    /** Where the mast of the village stands, beside the bell. */
    public static final int[] BANNER_SEAT = {-3, DAIS, -3};
    /** The yarn the blueprint is drawn with, unless it is told another: a green like deep water. */
    public static final VillageCloth CLOTH = VillageCloth.of(5, 0);
    public static final int MOST_BEDS = 14;
    /** How deep the hollow at the end of the south alley lies. */
    private static final int HOLLOW = 4;

    private SpoolVillage() {
    }

    public static ArchBlueprint draw() {
        return draw(CLOTH);
    }

    public static ArchBlueprint draw(VillageCloth cloth) {
        Draft d = new Draft(ArchStyle.FRONTIER);
        raise(d, cloth);
        return d.finish(NAME, BOUNDS, new Site() {
            @Override
            public int surface(int x, int z) {
                return ground(x, z);
            }
        }, Side.WEST, new int[]{-40, 40, 0, 14}, new ArchBlueprint.Approach(-94.5, 1.62, 0.0, 1.0, 0.0));
    }

    /** With the origin of the draft on the square, right below the bell. */
    public static void raise(Draft d) {
        raise(d, CLOTH);
    }

    public static void raise(Draft d, VillageCloth cloth) {
        new SpoolVillage.Plan(new Carpenter(d, cloth)).lay();
    }

    /** The houses, for an auditor who looks at each of them. */
    public static List<ArchAudit.House> houses() {
        return new Plan(new Carpenter(new Draft(ArchStyle.FRONTIER), CLOTH)).lay();
    }

    /** Feet of a new player in front of the inn, and the point of the white wall the player looks at. */
    public static int[] spawn() {
        return new int[]{9, 0, 18, -110, 62, 0};
    }

    /** Feet beside every real bed there is: as many villagers as the place can hold. */
    public static List<int[]> beds() {
        List<int[]> out = new ArrayList<>();
        for (Fixture f : draw().fixtures()) {
            if (f.kind() == FixtureKind.BED) {
                out.add(new int[]{f.x(), f.y(), f.z()});
            }
        }
        return out;
    }

    /** Height of the lowest free block. Level with the square, but for the alley and the hollow in the south-west. */
    public static int ground(int x, int z) {
        if (x >= -1 && x <= 3 && z >= 24 && z < 37) {
            return -(z - 20) / 4;
        }
        if (x > 3 || z < 36) {
            return 0;
        }
        // Steep on the side of the village, where walls hold the earth, and a meadow on the others
        int out = Math.max(Math.max(-38 - x, z - 62), 0);
        return Math.min(0, -HOLLOW + (out + 1) / 2);
    }

    private static final class Plan {
        private final Carpenter c;
        private final List<ArchAudit.House> houses = new ArrayList<>();

        Plan(Carpenter c) {
            this.c = c;
        }

        List<ArchAudit.House> lay() {
            streets();
            water();
            dais();
            hollow();
            houses.add(Landmarks.inn(c.at(18, 0, 14, Side.WEST)));
            houses.add(Landmarks.smithy(c.at(20, 0, -12, Side.WEST)));
            houses.add(new Dwelling("bakery", 4, 9, 3, true, false, BlockRole.TILE, BlockRole.PLASTER, false, Trade.AWNING).raise(c.at(10, 0, 23, Side.NORTH)));
            houses.add(new Dwelling("tailor", 3, 11, 5, true, true, BlockRole.COPPER, BlockRole.PATCH, false, Trade.AWNING).raise(c.at(-6, 0, 23, Side.NORTH)));
            houses.add(new Dwelling("herbalist", 3, 9, 3, true, false, BlockRole.TILE, BlockRole.PATCH, false, Trade.FLOWERS).raise(c.at(-18, 0, 22, Side.NORTH)));
            houses.add(Landmarks.store(c.at(8, 0, -25, Side.SOUTH)));
            houses.add(Landmarks.hall(c.at(-8, 0, -25, Side.SOUTH)));
            houses.add(Landmarks.carriage(c.at(40, 0, 1, Side.NORTH)));
            west();
            rows();
            alley();
            houses.add(Landmarks.mill(c.at(52, 0, -26, Side.SOUTH)));
            houses.add(new Dwelling("lookout", 3, 7, 2, true, false, BlockRole.COPPER, BlockRole.PLASTER, true, Trade.FLOWERS).raise(c.at(58, 0, 3, Side.NORTH)));
            houses.add(new Dwelling("empty house", 4, 9, 2, true, false, BlockRole.SLATE, BlockRole.PATCH, true, Trade.LEFT_ALONE).raise(c.at(-44, 0, -30, Side.SOUTH)));
            trades();
            secret();
            outside();
            ways();
            return houses;
        }

        // ---- Streets ------------------------------------------------------------------------------

        private void pave(BlockRole role, int x0, int z0, int x1, int z1) {
            c.set(role, x0, -1, z0, x1, -1, z1);
        }

        private void streets() {
            pave(BlockRole.EARTH, -96, -4, -21, 3);
            pave(BlockRole.ROAD, -96, -2, -21, 1);
            pave(BlockRole.ROAD, -20, -19, 19, 19);
            // Two rings in the paving
            for (int r : new int[]{15, 19}) {
                pave(BlockRole.RUT, -r - 1, -r, r, -r);
                pave(BlockRole.RUT, -r - 1, r - 1, r, r - 1);
                pave(BlockRole.RUT, -r - 1, -r, -r - 1, r - 1);
                pave(BlockRole.RUT, r, -r, r, r - 1);
            }
            pave(BlockRole.EARTH, 20, -6, 83, -1);
            pave(BlockRole.ROAD, 20, -5, 60, -2);
            // To the south between bakery and inn, and into the lane of the rows
            pave(BlockRole.EARTH, 15, 20, 17, 30);
            pave(BlockRole.EARTH, 15, 31, 57, 37);
            pave(BlockRole.ROAD, 16, 20, 16, 33);
            pave(BlockRole.ROAD, 16, 34, 57, 34);
            pave(BlockRole.EARTH, 58, 13, 60, 37);
            pave(BlockRole.EARTH, 50, 13, 57, 15);
            pave(BlockRole.EARTH, 50, -1, 52, 12);
            // Along the water, in front of store and hall
            pave(BlockRole.EARTH, -22, -24, 28, -22);
            pave(BlockRole.EARTH, 28, -24, 56, -22);
            pave(BlockRole.EARTH, -24, -24, -21, -4);
            // To the house nobody lives in
            pave(BlockRole.EARTH, -45, -28, -43, -5);
            pave(BlockRole.EARTH, -43, -28, -25, -27);
            pave(BlockRole.EARTH, -25, -28, -24, -22);
            // The back gardens of the west lane
            pave(BlockRole.EARTH, -24, 4, -22, 20);
            pave(BlockRole.EARTH, -22, 20, 14, 21);
            // Low walls of field stone as far as the lane has no houses
            for (int s = -1; s <= 1; s += 2) {
                int z = s < 0 ? -5 : 4;
                for (int x = -95; x < -64; x += 8) {
                    c.set(BlockRole.PLINTH, x, 0, z, x + 5, 0, z).set(BlockRole.TRIM, x, 0, z, x, 1, z);
                    c.row(FixtureKind.FLOWER, x + 1, 0, z + s, x + 4, z + s, Side.SOUTH, s < 0 ? 4 : 11);
                }
            }
            for (int x : new int[]{-29, -53, -70, -86}) {
                c.lamp(x, 0, -4, Side.SOUTH);
                c.lamp(x + (x < -60 ? 0 : 1), 0, 3, Side.NORTH);
            }
            c.lamp(-19, 0, -18, Side.EAST).lamp(18, 0, -18, Side.WEST).lamp(-19, 0, 17, Side.EAST).lamp(17, 0, 3, Side.WEST);
            c.lamp(33, 0, -7, Side.SOUTH).lamp(50, 0, -7, Side.SOUTH).lamp(66, 0, 0, Side.NORTH).lamp(26, 0, 30, Side.SOUTH).lamp(57, 0, 20, Side.EAST).lamp(-25, 0, -18, Side.EAST);
        }

        // ---- Water --------------------------------------------------------------------------------

        /** Two levels and boards between them: nothing flows, so nothing has to be reckoned. */
        private void water() {
            // The upper one comes from the north on arches
            c.set(BlockRole.ASHLAR, 56, 0, -84, 59, 0, -38).set(BlockRole.ASHLAR, 56, 1, -84, 56, 2, -38).set(BlockRole.ASHLAR, 59, 1, -84, 59, 2, -38);
            c.set(BlockRole.ASHLAR, 56, 1, -84, 59, 2, -84).set(BlockRole.WATER, 57, 1, -83, 58, 1, -38);
            for (int z = -84; z <= -38; z += 6) {
                c.set(BlockRole.TRIM, 55, -2, z, 60, 1, z);
                c.set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, 55, 2, z, 55, 2, z).set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, 60, 2, z, 60, 2, z);
            }
            c.set(BlockRole.BEAM, BlockShape.AXIS_X, 56, 0, -37, 59, 1, -37).post(56, 0, 4, -37).post(59, 0, 4, -37).beamX(56, 59, 4, -37);
            c.set(BlockRole.STREAK, 57, 2, -37, 58, 2, -37);
            // The lower one: past the mill, along the houses, to the trough below the bell
            ditch(57, -36, 58, -20);
            ditch(-4, -21, 58, -20);
            ditch(59, -21, 83, -20);
            ditch(-4, -19, 3, -15);
            c.set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, -5, 0, -19, -5, 0, -14).set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, 4, 0, -19, 4, 0, -14);
            for (int[] b : new int[][]{{7, 9}, {-10, -6}, {26, 29}, {58, 60}, {-5, -5}}) {
                bridge(b[0], b[1]);
            }
        }

        private void ditch(int x0, int z0, int x1, int z1) {
            c.clear(x0, -1, z0, x1, -1, z1);
            c.set(BlockRole.WATER, x0, -2, z0, x1, -2, z1);
        }

        private void bridge(int x0, int x1) {
            if (x0 < -4) {
                pave(BlockRole.ROAD, x0, -21, x1, -20);
                return;
            }
            c.set(BlockRole.STREAK, x0, -1, -21, x1, -1, -20);
            pave(BlockRole.ROAD, x0, -21, x1, -20);
            for (int x : new int[]{x0 - 1, x1 + 1}) {
                c.set(BlockRole.TRIM, x, -1, -19, x, 0, -19);
                c.put(FixtureKind.LANTERN, x, 1, -19);
            }
        }

        // ---- The steps below the bell -------------------------------------------------------------

        private void dais() {
            tier(12, 0, 3);
            tier(9, 4, 7);
            tier(6, 8, 11);
            // Straight up from the east and from the west
            for (int i = 0; i < 12; i++) {
                for (int side = 0; side < 2; side++) {
                    int x = side == 0 ? 17 - i : -18 + i;
                    c.set(BlockRole.ASHLAR, x, 0, -3, x, i, 2);
                    c.set(BlockRole.STEP, BlockShape.stair(side == 0 ? -1 : 1, 0), x, i, -2, x, i, 1);
                    c.clear(x, i + 1, -2, x, i + 4, 1);
                    c.set(BlockRole.TRIM, x, i, -3, x, i, -3).set(BlockRole.TRIM, x, i, 2, x, i, 2);
                    if (i % 4 == 0) {
                        c.set(BlockRole.TRIM, x, i + 1, -3, x, i + 1, -3).set(BlockRole.TRIM, x, i + 1, 2, x, i + 1, 2);
                        c.put(FixtureKind.LANTERN, x, i + 2, -3).put(FixtureKind.LANTERN, x, i + 2, 2);
                    }
                }
            }
            // The floor below the bell: a great spool, thread and all
            c.set(BlockRole.WALKWAY, -6, 11, -6, 5, 11, 5);
            for (int x = -5; x <= 4; x++) {
                for (int z = -5; z <= 4; z++) {
                    double r = Math.hypot(x + 0.5, z + 0.5);
                    boolean rim = r > 3.9 && r < 5.0;
                    boolean thread = r <= 3.9 && Math.floorMod(x + z, 3) == 0;
                    if (rim || thread) {
                        c.set(rim ? BlockRole.COPPER : BlockRole.RECESS, x, 11, z, x, 11, z);
                    }
                }
            }
            c.put(FixtureKind.BELL, 0, DAIS, 0, Side.WEST);
            // A store below, and the door to it in the south
            c.clear(-8, 0, 4, 7, 2, 9).set(BlockRole.FLOOR, -8, -1, 4, 7, -1, 9);
            c.clear(-1, 0, 10, 0, 2, 11).set(BlockRole.ROAD, -1, -1, 10, 0, -1, 12);
            c.d.door("store below the bell", -1, 0, 12, -1, 0, 9);
            c.beamX(-2, 1, 3, 12).put(FixtureKind.HANGING_LANTERN, -2, 2, 12).put(FixtureKind.HANGING_LANTERN, 1, 2, 12);
            for (int x = -7; x <= 5; x += 4) {
                c.set(BlockRole.TRIM, x, 0, 4, x, 2, 4).put(FixtureKind.BARREL, x + 1, 0, 4).put(FixtureKind.BARREL, x + 2, 0, 4).put(FixtureKind.CRATE, x + 1, 1, 4, Side.SOUTH);
            }
            c.row(FixtureKind.HAY, -8, 0, 8, -8, 9, Side.SOUTH).row(FixtureKind.CRATE, 7, 0, 7, 7, 9, Side.WEST).put(FixtureKind.LANTERN, 7, 1, 8).put(FixtureKind.HANGING_LANTERN, -4, 2, 7);
            stalls();
            flights(c);
            flights(c.at(-1, 0, -1, Side.NORTH));
            // Old people sit on the middle step, among the flowers
            for (int s = -1; s <= 1; s += 2) {
                int edge = s < 0 ? -12 : 11;
                int seat = s < 0 ? -10 : 9;
                int bench = s < 0 ? 0 : -4;
                Side out = s < 0 ? Side.NORTH : Side.SOUTH;
                for (int x : new int[]{-8, 2}) {
                    c.set(BlockRole.TURF, x, 4, edge, x + 2, 4, edge);
                    c.row(FixtureKind.FLOWER, x, 5, edge, x + 2, edge, Side.SOUTH, s < 0 ? 4 : 14);
                }
                c.row(FixtureKind.BENCH, bench, 4, seat, bench + 2, seat, out).put(FixtureKind.LANTERN, -4, 5, edge).put(FixtureKind.LANTERN, 8, 5, edge);
            }
            for (int x : new int[]{-7, 6}) {
                for (int z : new int[]{-8, 7}) {
                    c.set(BlockRole.TURF, x, 8, z, x, 8, z).put(FixtureKind.FLOWER_BOX, x, 9, z, Side.SOUTH);
                }
            }
        }

        /** Courses, piers and a parapet with gaps in it. */
        private void tier(int half, int y0, int y1) {
            int a = -half;
            int b = half - 1;
            c.set(BlockRole.ASHLAR, a, y0, a, b, y1, b);
            c.set(BlockRole.PLASTER, a, y0 + 1, a, b, y1 - 1, b);
            c.set(BlockRole.PLINTH, a, y0, a, b, y0, a).set(BlockRole.PLINTH, a, y0, b, b, y0, b).set(BlockRole.PLINTH, a, y0, a, a, y0, b).set(BlockRole.PLINTH, b, y0, a, b, y0, b);
            c.set(BlockRole.WALKWAY, a, y1, a, b, y1, b);
            for (int u = a; u <= b; u++) {
                boolean pier = Math.floorMod(u - a, 4) == 0 || u == b;
                for (int side = 0; side < 4; side++) {
                    int out = side < 2 ? a - 1 : b + 1;
                    int in = side < 2 ? a : b;
                    boolean alongX = side % 2 == 0;
                    BlockShape lean = alongX ? BlockShape.stair(0, side < 2 ? 1 : -1) : BlockShape.stair(side < 2 ? 1 : -1, 0);
                    int x = alongX ? u : out;
                    int z = alongX ? out : u;
                    if (pier) {
                        c.set(BlockRole.TRIM, x, y0, z, x, y1 - 1, z).set(BlockRole.TRIM, lean, x, y1, z, x, y1, z);
                    } else {
                        c.set(BlockRole.TRIM, alongX ? BlockShape.eave(0, side < 2 ? 1 : -1) : BlockShape.eave(side < 2 ? 1 : -1, 0), x, y1, z, x, y1, z);
                    }
                    int rx = alongX ? u : in;
                    int rz = alongX ? in : u;
                    c.set(BlockRole.PARAPET, pier ? BlockShape.FULL : BlockShape.SLAB_BOTTOM, rx, y1 + 1, rz, rx, y1 + 1, rz);
                }
            }
        }

        /** To the two lower steps, one narrow stair each in the corner of the wall. */
        private void flights(Carpenter s) {
            for (int i = 0; i < 4; i++) {
                s.clear(5 + i, i + 1, 12, 5 + i, 6, 13).set(BlockRole.ASHLAR, 5 + i, 0, 12, 5 + i, i, 13).set(BlockRole.STEP, BlockShape.stair(1, 0), 5 + i, i, 12, 5 + i, i, 13);
                s.clear(3 + i, i + 5, 9, 3 + i, 10, 9).set(BlockRole.ASHLAR, 3 + i, 4, 9, 3 + i, 4 + i, 9).set(BlockRole.STEP, BlockShape.stair(1, 0), 3 + i, 4 + i, 9, 3 + i, 4 + i, 9);
            }
            s.set(BlockRole.ASHLAR, 9, 0, 12, 9, 2, 13).set(BlockRole.WALKWAY, 9, 3, 12, 9, 3, 13).clear(9, 4, 11, 9, 6, 13);
            s.set(BlockRole.ASHLAR, 7, 4, 9, 7, 6, 9).set(BlockRole.WALKWAY, 7, 7, 9, 7, 7, 9).clear(7, 8, 8, 7, 10, 9);
        }

        /** Four of them against the east side of the lowest step, two to either hand of the stairs. */
        private void stalls() {
            int n = 0;
            for (int z : new int[]{-12, -7, 3, 8}) {
                Carpenter s = c.at(12, 0, z + (z < 0 ? 1 : 2), Side.EAST);
                // Along the front x runs from south to north
                s.clear(-1, 0, 0, 1, 2, 1);
                s.row(FixtureKind.FENCE, -1, 0, 2, -1, 2, Side.SOUTH).row(FixtureKind.FENCE, 1, 0, 2, 1, 2, Side.SOUTH);
                s.row(FixtureKind.FENCE, -1, 1, 2, -1, 2, Side.SOUTH).row(FixtureKind.FENCE, 1, 1, 2, 1, 2, Side.SOUTH);
                s.awning(-1, 1, 2, 0, 2);
                s.put(FixtureKind.BARREL, -1, 0, 1).put(FixtureKind.TABLE, 0, 0, 2).put(FixtureKind.CRATE, 1, 0, 1, Side.SOUTH);
                s.put(new FixtureKind[]{FixtureKind.PUMPKIN_HEAD, FixtureKind.FLOWER_POT, FixtureKind.CAKE, FixtureKind.POT}[n], 0, 1, 2);
                s.put(new FixtureKind[]{FixtureKind.HAY, FixtureKind.POT, FixtureKind.CANDLES, FixtureKind.CRATE}[n++], -1, 1, 1);
            }
        }

        // ---- Houses -------------------------------------------------------------------------------

        /** Low, all four of them: the tower at the end of the street belongs to everybody. */
        private void west() {
            houses.add(new Dwelling("west lane 1", 3, 9, 2, true, false, BlockRole.TILE, BlockRole.PLASTER, true, Trade.FLOWERS).raise(c.at(-35, 0, -5, Side.SOUTH)));
            houses.add(new Dwelling("west lane 2", 3, 9, 3, false, false, BlockRole.COPPER, BlockRole.PATCH, true, Trade.FLOWERS).raise(c.at(-39, 0, 4, Side.NORTH)));
            houses.add(new Dwelling("west lane 3", 3, 9, 3, true, false, BlockRole.TILE, BlockRole.PATCH, true, Trade.FLOWERS).raise(c.at(-51, 0, -5, Side.SOUTH)));
            houses.add(new Dwelling("west lane 4", 3, 9, 2, true, false, BlockRole.TILE, BlockRole.PLASTER, true, Trade.FLOWERS).raise(c.at(-57, 0, 4, Side.NORTH)));
            // Behind them, what one family eats
            garden(-38, -24, -32, -18);
            garden(-56, -22, -50, -17);
            garden(-42, 16, -36, 22);
            garden(-60, 16, -54, 22);
        }

        private void garden(int x0, int z0, int x1, int z1) {
            for (int x = x0 + 1; x < x1; x += 2) {
                c.row(FixtureKind.FLOWER, x, 0, z0 + 1, x, z1 - 1, Side.SOUTH, new int[]{11, 14, 4}[Math.floorMod(x / 2, 3)]);
            }
            c.row(FixtureKind.RAIL, x0, 0, z0, x1, z0, Side.SOUTH).row(FixtureKind.RAIL, x0, 0, z1, x1, z1, Side.SOUTH);
            c.row(FixtureKind.RAIL, x0, 0, z0 + 1, x0, z1 - 1, Side.EAST).put(FixtureKind.COMPOSTER, x1, 0, z0 + 2);
        }

        /** Two rows that lean toward each other until only a cart's width of sky is left. */
        private void rows() {
            BlockRole[] tiles = {BlockRole.TILE, BlockRole.COPPER, BlockRole.TILE, BlockRole.TILE, BlockRole.TILE, BlockRole.COPPER};
            int[] eave = {5, 7, 6, 7, 6, 5};
            boolean[] sharp = {true, true, true, false, false, false};
            for (int i = 0; i < 6; i++) {
                boolean north = i < 3;
                int x = 35 + 9 * (i % 3);
                houses.add(new Dwelling("row " + (i + 1), 3, 11, eave[i], sharp[i], true, tiles[i], i % 2 == 0 ? BlockRole.PLASTER : BlockRole.PATCH, i % 2 == 0, Trade.FLOWERS)
                        .raise(c.at(x, 0, north ? 30 : 38, north ? Side.SOUTH : Side.NORTH)));
            }
            // From loft to loft, over the heads of everybody: boards, rails and a line for the washing
            c.set(BlockRole.STREAK, BlockShape.SLAB_TOP, 48, 4, 32, 49, 4, 36).beamZ(48, 4, 31, 31).beamZ(49, 4, 31, 31).beamZ(48, 4, 37, 37).beamZ(49, 4, 37, 37);
            c.beamZ(47, 4, 31, 37).beamZ(50, 4, 31, 37);
            c.row(FixtureKind.RAIL, 47, 5, 32, 47, 36, Side.EAST).row(FixtureKind.RAIL, 50, 5, 32, 50, 36, Side.EAST);
            for (int x : new int[]{35, 44, 53}) {
                c.row(FixtureKind.ROPE, x, 6, 32, x, 36, Side.EAST);
                c.put(FixtureKind.WOOL, x, 5, x == 44 ? 33 : 35, Side.SOUTH, x == 44 ? c.cloth.dye() : VillageCloth.WHITE).put(FixtureKind.HANGING_LANTERN, x, 5, 34);
            }
            well(23, 0, 42);
            c.tree(18, 0, 44, 5, 4).row(FixtureKind.BENCH, 18, 0, 47, 18, 48, Side.EAST).tree(26, 0, 50, 4, 3);
        }

        /** A roof on two posts, and a rim in the colours of the village. */
        private void well(int x, int y, int z) {
            c.set(BlockRole.ASHLAR, x - 1, y - 4, z - 1, x + 1, y, z + 1).clear(x, y - 1, z, x, y, z).set(BlockRole.WATER, x, y - 3, z, x, y - 2, z);
            for (int i = -1; i <= 1; i += 2) {
                c.post(x + i, y + 1, y + 2, z);
                c.put(FixtureKind.CARPET, x + i, y + 1, z - 1, Side.SOUTH, c.cloth.dye()).put(FixtureKind.CARPET, x + i, y + 1, z + 1, Side.SOUTH, c.cloth.dye());
            }
            c.put(FixtureKind.CARPET, x, y + 1, z - 1, Side.SOUTH, VillageCloth.WHITE).put(FixtureKind.CARPET, x, y + 1, z + 1, Side.SOUTH, VillageCloth.WHITE);
            c.beamX(x - 1, x + 1, y + 3, z);
            c.set(BlockRole.TILE, BlockShape.stair(0, 1), x - 1, y + 3, z - 1, x + 1, y + 3, z - 1).set(BlockRole.TILE, BlockShape.stair(0, -1), x - 1, y + 3, z + 1, x + 1, y + 3, z + 1);
            c.set(BlockRole.RIDGE, BlockShape.SLAB_BOTTOM, x - 1, y + 4, z, x + 1, y + 4, z).put(FixtureKind.CHAIN, x, y + 2, z);
        }

        // ---- The alley down to the hollow ---------------------------------------------------------

        private void hollow() {
            // The walls that hold the village up
            c.set(BlockRole.ASHLAR, -3, -5, 24, -2, 0, 35).set(BlockRole.ASHLAR, 4, -5, 24, 5, 0, 36);
            c.set(BlockRole.ASHLAR, -40, -6, 34, -2, -1, 35).set(BlockRole.ASHLAR, 4, -6, 36, 5, -1, 62);
            for (int x = -36; x <= -4; x += 4) {
                c.set(BlockRole.TRIM, x, -5, 36, x, -3, 36).set(BlockRole.TRIM, BlockShape.stair(0, -1), x, -2, 36, x, -2, 36);
            }
            for (int z = 38; z <= 58; z += 4) {
                c.set(BlockRole.TRIM, 3, -5, z, 3, -3, z).set(BlockRole.TRIM, BlockShape.stair(1, 0), 3, -2, z, 3, -2, z);
            }
            for (int z = 26; z <= 34; z += 4) {
                c.set(BlockRole.TRIM, 3, -5, z, 3, 1, z).set(BlockRole.TRIM, -1, -5, z, -1, 1, z);
            }
            c.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, -40, 0, 35, -4, 0, 35).set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, 4, 0, 37, 4, 0, 62);
            c.set(BlockRole.PARAPET, -2, 1, 24, -2, 1, 35).set(BlockRole.PARAPET, 4, 1, 24, 4, 1, 36);
            // Three blocks wide, and four steps with a landing after each
            pave(BlockRole.ROAD, 0, 20, 2, 23);
            for (int z = 24; z <= 36; z++) {
                int y = ground(1, z);
                c.set(BlockRole.ROAD, 0, y - 1, z, 2, y - 1, z);
                if (y < ground(1, z - 1)) {
                    c.set(BlockRole.STEP, BlockShape.stair(0, -1), 0, y, z, 2, y, z);
                }
            }
            for (int i = 0; i <= 12; i++) {
                c.set(BlockRole.ROAD, 0 - i, -5, 36 + i, 3 - i, -5, 36 + i);
            }
            c.set(BlockRole.ROAD, -36, -5, 46, -11, -5, 48);
            // And up again, where the land opens
            for (int x = -50; x < -36; x++) {
                int y = ground(x, 47);
                c.set(BlockRole.ROAD, x, y - 1, 46, x, y - 1, 48);
                if (y > ground(x + 1, 47)) {
                    c.set(BlockRole.STEP, BlockShape.stair(-1, 0), x + 1, y - 1, 46, x + 1, y - 1, 48);
                }
            }
            pave(BlockRole.EARTH, -50, 46, -47, 71);
            // A line of lamps along the wall, for whoever comes home late
            c.lamp(-2, -4, 50, Side.WEST).lamp(-34, -4, 50, Side.EAST).lamp(-37, -4, 44, Side.EAST).lamp(-51, 0, 60, Side.EAST);
            c.put(FixtureKind.LANTERN, -2, 2, 24).put(FixtureKind.LANTERN, 4, 2, 24).put(FixtureKind.LANTERN, -2, 2, 35).put(FixtureKind.LANTERN, 4, 2, 36);
            well(-5, -4, 55);
            c.tree(-33, -4, 41, 5, 3);
            c.row(FixtureKind.BENCH, -8, -4, 57, -6, 57, Side.NORTH);
        }

        private void alley() {
            houses.add(new Dwelling("alley 1", 3, 9, 4, true, true, BlockRole.TILE, BlockRole.PLASTER, false, Trade.FLOWERS).raise(c.at(-22, -4, 45, Side.SOUTH)));
            houses.add(new Dwelling("alley 2", 3, 9, 4, false, true, BlockRole.COPPER, BlockRole.PATCH, false, Trade.FLOWERS).raise(c.at(-15, -4, 52, Side.NORTH)));
            houses.add(new Dwelling("alley 3", 3, 9, 5, false, true, BlockRole.TILE, BlockRole.PLASTER, true, Trade.FLOWERS).raise(c.at(-27, -4, 52, Side.NORTH)));
        }

        // ---- What the houses are known by ---------------------------------------------------------

        private void trades() {
            // Baker: the oven is in the back, and the first loaves are in the window before it is light
            Carpenter b = c.at(10, 0, 23, Side.NORTH);
            b.row(FixtureKind.OVEN, -1, 0, -7, 0, -7, Side.SOUTH).row(FixtureKind.TABLE, -3, 0, -2, -2, -2, Side.SOUTH).put(FixtureKind.CAKE, -2, 1, -2).put(FixtureKind.CANDLE, -3, 1, -2);
            b.put(FixtureKind.HAY, -4, 0, 1).put(FixtureKind.CRATE, -4, 1, 1, Side.SOUTH).put(FixtureKind.CRATE, 4, 0, 1, Side.SOUTH).put(FixtureKind.BARREL, 3, 0, 1);
            // Tailor: three looms, and sixteen colours under the eaves
            Carpenter t = c.at(-6, 0, 23, Side.NORTH);
            for (int i = 0; i < 3; i++) {
                t.put(FixtureKind.LOOM, -2, 0, -3 - i, Side.EAST);
            }
            for (int i = 0; i < 16; i++) {
                int side = i < 8 ? -1 : 1;
                int x = side * (4 + (i % 8) % 2);
                int z = 1 + (i % 8) / 4;
                int y = (i % 8) / 2 % 2;
                if (side < 0) {
                    t.put(FixtureKind.WOOL, x, y, z, Side.SOUTH, i);
                }
            }
            for (int i = 8; i < 16; i++) {
                t.put(FixtureKind.CARPET, i < 14 ? i % 2 : 1, 0, i < 14 ? -8 + (i - 8) / 2 : i - 19, Side.SOUTH, i);
            }
            // Herbs: a dozen pots, and what is left of a wreath
            Carpenter h = c.at(-18, 0, 22, Side.NORTH);
            h.row(FixtureKind.TABLE, -4, 0, 1, -4, 3, Side.SOUTH).row(FixtureKind.FLOWER_POT, -4, 1, 1, -4, 3, Side.SOUTH).put(FixtureKind.WATER_CAULDRON, 4, 0, 1);
            h.row(FixtureKind.TABLE, -2, 0, -4, -2, -3, Side.SOUTH).put(FixtureKind.DRIED_FLOWERS, -2, 1, -4).put(FixtureKind.FLOWER_POT, -2, 1, -3);
            garden(-30, 24, -24, 31);
            // The old one by the gorge: a chair that looks east, and a second one
            pave(BlockRole.EARTH, 62, 2, 64, 8);
            c.put(FixtureKind.BENCH, 63, 0, 5, Side.EAST).put(FixtureKind.BENCH, 63, 0, 7, Side.EAST).put(FixtureKind.TABLE, 63, 0, 6).put(FixtureKind.CANDLE, 63, 1, 6);
        }

        /** The boxes at the empty house are watered. Nobody has asked by whom; behind it, a path without a roof. */
        private void secret() {
            Carpenter e = c.at(-44, 0, -30, Side.SOUTH);
            e.boxes(-3, -3, 0, 1);
            e.put(FixtureKind.BED, 0, 0, -6, Side.NORTH, 7).put(FixtureKind.CRATE, 1, 0, -7, Side.SOUTH).put(FixtureKind.COLD_CANDLES, 1, 1, -7);
            e.put(FixtureKind.COBWEB, 3, 1, -7).put(FixtureKind.BENCH, 3, 0, -5, Side.WEST).put(FixtureKind.TABLE, 3, 0, -3).put(FixtureKind.CAKE, 3, 1, -3);
            e.clear(-3, 0, -8, -3, 1, -8).put(FixtureKind.DOOR, -3, 0, -8, Side.SOUTH);
            c.d.door("back door", -47, 0, -39, -47, 0, -37);
            c.set(BlockRole.FLOOR, -47, -1, -38, -47, -1, -38);
            // Forty-five to the west, thirty-five to the north, two wide, and never on the skyline
            pave(BlockRole.EARTH, -48, -74, -47, -39);
            pave(BlockRole.EARTH, -95, -74, -47, -73);
            pave(BlockRole.EARTH, -51, -40, -49, -27);
            pave(BlockRole.EARTH, -51, -28, -46, -27);
            for (int z = -71; z <= -44; z += 6) {
                c.row(FixtureKind.LEAVES, -50, 0, z, -50, z + 2, Side.SOUTH);
            }
            for (int x = -90; x <= -55; x += 7) {
                c.row(FixtureKind.LEAVES, x, 0, -71, x + 3, -71, Side.SOUTH);
            }
        }

        // ---- Fields and trees ---------------------------------------------------------------------

        private void outside() {
            field(62, -18, 82, -10, true);
            field(66, 11, 82, 19, true);
            field(66, 24, 74, 48, false);
            field(0, -62, 20, -54, true);
            field(28, -64, 36, -42, false);
            field(-32, -64, -12, -56, true);
            c.tree(-26, 0, -11, 5, 4).tree(-27, 0, 13, 4, 3).tree(30, 0, -28, 5, 4).tree(64, 0, 22, 4, 3).tree(-64, 0, -10, 5, 4).tree(-72, 0, 10, 5, 4).tree(-82, 0, -11, 4, 3).tree(-36, 0, -42, 4, 3);
        }

        /** Nine wide, with a furrow of water in the middle: no ear is farther than four blocks from it. */
        private void field(int x0, int z0, int x1, int z1, boolean alongX) {
            c.set(BlockRole.SOIL, x0, -1, z0, x1, -1, z1);
            int mx = (x0 + x1) / 2;
            int mz = (z0 + z1) / 2;
            c.set(BlockRole.PLINTH, alongX ? x0 : mx - 1, -1, alongX ? mz - 1 : z0, alongX ? x1 : mx + 1, -1, alongX ? mz + 1 : z1);
            c.set(BlockRole.WATER, alongX ? x0 : mx, -1, alongX ? mz : z0, alongX ? x1 : mx, -1, alongX ? mz : z1);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (Math.abs(alongX ? z - mz : x - mx) > 1) {
                        c.put(FixtureKind.WHEAT, x, 0, z);
                    }
                }
            }
        }

        // ---- Ways ---------------------------------------------------------------------------------

        private void ways() {
            Draft d = c.d;
            d.entry(-95, 0, 0).entry(83, 0, -3).entry(14, 0, 15);
            d.lane("west lane", -96, -2, -21, 2, 0, 6).lane("east slope", 30, -5, 61, -1, 0, 6);
            place("west end", -94, 0, 0).place("west lane", -45, 0, 0).place("square west", -20, 0, 0).place("square east", 19, 0, 0);
            place("north-west corner", -15, 0, -15).place("south-west corner", -15, 0, 15).place("south-east corner", 15, 0, 16).place("north-east corner", 16, 0, -15);
            place("bell", 3, DAIS, 1).place("inn", 16, 0, 14).place("common room", 19, 1, 14).place("rows", 16, 0, 34).place("rows east", 59, 0, 34);
            place("alley", 1, 0, 20).place("foot of the alley", 1, -4, 37).place("hollow", -9, -4, 47).place("south way", -49, 0, 47).place("south way out", -49, 0, 70);
            place("slope", 51, 0, -3).place("behind the rows", 59, 0, 14).place("coach yard", 51, 0, 14).place("foot of the inn", 15, 0, 5).place("east end", 82, 0, -3).place("garden gate", -44, 0, -5).place("empty house", -44, 0, -28).place("beside it", -50, 0, -28).place("behind it", -50, 0, -40).place("back step", -48, 0, -40).place("end of the hedge", -48, 0, -73).place("sluice", -94, 0, -73);
            place("water west", -23, 0, -15).place("hall", -8, 0, -22).place("store", 8, 0, -22).place("mill", 50, 0, -22).place("bridge of the store", 8, 0, -18);
            way("west end", "west lane", 4, true).way("west lane", "square west", 4, true);
            way("square west", "north-west corner", 3, false).way("square west", "south-west corner", 3, false).way("north-west corner", "north-east corner", 1, false);
            way("south-west corner", "south-east corner", 4, false).way("south-east corner", "foot of the inn", 2, false).way("foot of the inn", "square east", 2, false).way("square east", "north-east corner", 3, false);
            way("square west", "bell", 4, false).way("square east", "bell", 4, false).way("south-east corner", "inn", 2, false).way("inn", "common room", 1, false);
            way("south-east corner", "rows", 3, false).way("rows", "rows east", 3, false).way("rows east", "behind the rows", 3, false).way("behind the rows", "coach yard", 3, false).way("coach yard", "slope", 3, false).way("square east", "slope", 5, false).way("slope", "east end", 5, false);
            way("south-west corner", "alley", 3, false).way("south-east corner", "alley", 3, false).way("alley", "foot of the alley", 3, false).way("foot of the alley", "hollow", 3, false);
            way("hollow", "south way", 3, false).way("south way", "south way out", 3, false);
            way("west lane", "garden gate", 3, false).way("garden gate", "empty house", 3, false).way("empty house", "beside it", 2, false).way("beside it", "behind it", 2, false).way("behind it", "back step", 2, false).way("back step", "end of the hedge", 2, false).way("end of the hedge", "sluice", 2, false).way("square west", "water west", 3, false);
            way("water west", "hall", 3, false).way("hall", "store", 3, false).way("store", "mill", 3, false).way("store", "bridge of the store", 3, false).way("bridge of the store", "north-east corner", 3, false);
        }

        private Plan place(String name, int x, int y, int z) {
            c.d.place(name, x, y, z, Layer.ROAD);
            return this;
        }

        private Plan way(String a, String b, int width, boolean mountable) {
            c.d.way(a, b, Layer.ROAD, width, mountable ? 6 : 3, mountable);
            return this;
        }
    }
}
