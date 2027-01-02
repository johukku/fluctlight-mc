package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Front;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.ReliefSheet;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.arch.Solid;
import com.fluctlight.mc.core.arch.kit.Joinery.Plan;

/**
 * The bridge between the two nations: 384 long, and 93 from its feet in the river to the road on top, on three arches of
 * 96 each. The third dynasty set the piers, and laid a road through them at half the height. Much later the white nation
 * built on them from the west and the black one from the east, each in its own way, and where they met there is a seam.
 * In the middle the road widens to a square of 192 by 224 without a single pillar.
 *
 * Drawn on the heights it will have in the world: river bed 51, valley 64, old road 96, deck 144.
 */
public final class CanopyBridgePrototype {
    public static final int LENGTH = 384;
    public static final int BED = 51;
    public static final int RIVER = 63;
    public static final int VALLEY = 64;
    public static final int UNDER = 96;
    public static final int DECK = 144;
    public static final int ROAD = 48;
    /** Half of the square: along the bridge, and across it. */
    public static final int SQUARE_X = 96;
    public static final int SQUARE_Z = 112;

    private static final int END = LENGTH / 2;
    private static final int HALF = ROAD / 2;
    private static final int SPAN = 48;
    private static final int PIER = 48;
    private static final int PIER_END = 72;
    private static final int SIDE_ARCH = 120;
    /** The road widens toward the square by a corner of 45 degrees. */
    private static final int GUSSET = 24;
    private static final int TX = 60;
    private static final int TZ = SQUARE_Z + 15;
    private static final Plan TOWER = new Plan(14, 6);
    private static final Plan FOOT = new Plan(18, 8);
    /** Upper edge of the tower, and the floor on top of it: two higher, so that one can see over the parapet. */
    private static final int CROWN = 158;
    private static final int TOP = CROWN + 2;
    private static final int HEIGHT = 187;
    private static final int BANK = 36;
    private static final int FAR = 148;
    /** Heights of the relief are counted from the old road. */
    private static final int V0 = UNDER;
    private static final int OLD = 8;

    /** Everything the bridge has a say in. */
    public static final Box BOUNDS = new Box(-END, 46, -FAR, END, HEIGHT, FAR);

    private CanopyBridgePrototype() {
    }

    /** A valley with a river, a ledge on either side where the old road comes out of the hill, and a cliff above it. */
    public static final Site GORGE = new Site() {
        @Override
        public int surface(int x, int z) {
            int a = x < 0 ? -1 - x : x;
            return a < BANK ? BED : a < 100 ? VALLEY : a < 136 ? VALLEY + (a - 100) * (UNDER - VALLEY) / 36 : a < 166 ? UNDER : Math.min(DECK, UNDER + (a - 165) * 8);
        }

        @Override
        public int water(int x, int z) {
            return (x < 0 ? -1 - x : x) < BANK ? RIVER : Integer.MIN_VALUE;
        }
    };

    public static ArchBlueprint draw() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        raise(d);
        return d.finish("CanopyBridgePrototype", BOUNDS, GORGE, Side.SOUTH,
                new int[]{-SIDE_ARCH, SIDE_ARCH, BED, DECK + 4}, new Approach(88.0, VALLEY + 1.62, 180.0, 0.0, 0.0));
    }

    /** The whole bridge on the heights of the world, its middle at 0 and its ends in the west and the east. */
    public static void raise(Draft d) {
        Draft[] quarters = {d.named("east/south"), d.mirror().named("west/south"), d.turn(2).mirror().named("east/north"), d.turn(2).named("west/north")};
        for (int i = 0; i < 4; i++) {
            quarters[i] = quarters[i].in(i % 2 == 0 ? ArchStyle.ORDVARG : ArchStyle.CANDELIS);
        }
        for (Draft q : quarters) {
            body(q, white(q, quarters));
        }
        for (Draft q : quarters) {
            q.cut(new Box(0, V0, 0, SPAN + 2, DECK, SQUARE_Z + 2), vault(0, white(q, quarters)));
            q.cut(new Box(PIER_END - 2, V0, 0, SIDE_ARCH + SPAN + 2, DECK, SQUARE_Z + 2), vault(SIDE_ARCH, white(q, quarters)));
        }
        for (int i = 0; i < 2; i++) {
            oldRoad((i == 0 ? d : d.mirror()).in(i == 0 ? ArchStyle.ORDVARG : ArchStyle.CANDELIS).named(i == 0 ? "east" : "west"));
        }
        for (Draft q : quarters) {
            tower(q.move(TX, 0, TZ).named("tower"), white(q, quarters));
            inside(q, white(q, quarters));
            deck(q);
        }
        ways(d);
    }

    private static boolean white(Draft q, Draft[] quarters) {
        return q == quarters[1] || q == quarters[3];
    }

    // ---- What the two nations built on top ------------------------------------------------------------

    /** An ellipse in the west, straight lines and 45 degrees in the east. Between its ribs it is two blocks higher. */
    private static Solid vault(int middle, boolean white) {
        return (x, y, z) -> {
            int k = Math.floorMod((int) Math.floor(z), AncientWork.BAY);
            int more = z > SQUARE_Z - 8 || k < 2 || k >= 14 ? 0 : k == 7 || k == 8 ? 1 : 2;
            Solid s = white ? Solid.vault(SPAN + more, 98, 38 + more) : Solid.hexVault(SPAN + more, 108, 136 + more);
            return s.distance(x - middle, y, z);
        };
    }

    private static boolean carries(double x, double z) {
        return x <= SQUARE_X ? z <= SQUARE_Z : z <= HALF || x - SQUARE_X + z - HALF <= GUSSET;
    }

    private static void body(Draft q, boolean white) {
        q.mass(new Box(0, V0, 0, END, DECK, SQUARE_Z), (x, y, z) -> carries(x, z) ? -1.0 : 1.0, Masonry.courses(V0));
        q.mass(new Box(PIER, 46, 0, PIER_END, V0, SQUARE_Z + 1), (x, y, z) -> AncientWork.course(y - 50));
        q.mass(new Box(PIER, V0, SQUARE_Z, PIER_END, DECK, SQUARE_Z + 1), Masonry.courses(V0));
        q.move(PIER, 50, 0).turn(1).relief(AncientWork.pier(0, SQUARE_Z, V0 - 50, 21));
        q.move(PIER_END, 50, 0).turn(3).relief(AncientWork.pier(-SQUARE_Z, 0, V0 - 50, 23));
        // The corner of the square, hung out on brackets, with a light for whoever comes up the valley at night
        Draft c = q.move(SQUARE_X + 5, 0, SQUARE_Z + 5);
        for (int i = 0; i < 5; i++) {
            Joinery.tier(c, new Plan(2 + i, 2), DECK - 16 + 2 * i, DECK - 14 + 2 * i, Masonry.of(BlockRole.TRIM));
        }
        Joinery.tier(c, new Plan(6, 2), DECK - 6, DECK + 6, Masonry.courses(V0));
        Joinery.tier(c, new Plan(7, 4), DECK + 6, DECK + 7, Masonry.of(BlockRole.TRIM));
        Joinery.tier(c, new Plan(3, 2), DECK + 7, DECK + 11, Masonry.of(BlockRole.LAMP));
        Joinery.tier(c, new Plan(4, 2), DECK + 11, DECK + 12, Masonry.of(BlockRole.ROOF));
        Joinery.tier(c, new Plan(2, 2), DECK + 12, DECK + 14, Masonry.of(BlockRole.ROOF));

        q.move(0, V0, 0).relief(face(0, SQUARE_X, white, 31), SQUARE_Z);
        q.move(SQUARE_X, V0, 0).turn(3).relief(edge(-SQUARE_Z, -HALF - GUSSET, white, 33));
        q.move(0, V0, 0).relief(face(SQUARE_X + GUSSET, END, white, 35), HALF);
        q.move(SQUARE_X, V0, HALF).diagonal(edge(-GUSSET / 2, GUSSET / 2, white, 37), GUSSET);
    }

    /** One half of the middle arch, and the side arch as far as the sheet goes. */
    private static ReliefSheet face(int u0, int u1, boolean white, int seed) {
        int top = DECK - V0;
        ReliefSheet s = ReliefSheet.masonry(u0, u1, top + 6);
        int[] depth = {2, 1, -1, -2, -3, -5};
        for (int middle : new int[]{0, SIDE_ARCH}) {
            for (int i = 0; i < depth.length; i++) {
                int k = 6 - i;
                BlockRole stone = i % 2 == 0 ? BlockRole.TRIM : white ? BlockRole.ASHLAR : BlockRole.PARAPET;
                if (white) {
                    s.arch(middle, SPAN + k, 0, 2, 38 + k, depth[i], stone);
                } else {
                    s.gable(middle, SPAN + k, 0, 12, 40 + k, depth[i], stone);
                }
            }
            for (int away = 27; away <= 45; away += 6) {
                for (int side = -1; side <= 1; side += 2) {
                    int c = middle + side * away;
                    if (c - 3 < u0 || c + 3 > u1) {
                        continue;
                    }
                    if (white) {
                        int foot = 11 + (int) Math.ceil(44 * Math.sqrt(1.0 - Math.pow((away - 2) / 54.0, 2)));
                        s.hood(c, 2, 1, foot, 41, 2, 1, BlockRole.TRIM).arch(c, 2, foot, 41, 2, -3, BlockRole.RECESS);
                    } else {
                        int foot = 12 + SPAN + 8 - away + 3;
                        BlackWork.slot(s, c, 2, foot, Math.max(foot + 2, 39), 3);
                    }
                }
            }
        }
        return rim(s, u0, u1, white).rain(seed);
    }

    /** Where the square ends above the side arches, and at its corners. Nothing below what the arches leave of it. */
    private static ReliefSheet edge(int u0, int u1, boolean white, int seed) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, DECK - V0 + 6);
        s.gap(u0, 0, u1, 37);
        for (int u = u0 + 4; u + 2 <= u1; u += 8) {
            s.rect(u - 2, 38, u + 2, 41, -1, BlockRole.RECESS);
        }
        return rim(s, u0, u1, white).rain(seed);
    }

    private static ReliefSheet rim(ReliefSheet s, int u0, int u1, boolean white) {
        int top = DECK - V0;
        if (white) {
            WhiteWork.crown(s, u0, u1, top, 4, 2);
            s.gap(u0, top + 5, u1, top + 6);
        } else {
            BlackWork.crown(s, u0, u1, top, 4);
            BlackWork.merlons(s, u0, u1, top, top + 3, top + 6, 4);
        }
        return s;
    }

    // ---- What was there before ------------------------------------------------------------------------

    /** From the middle of the river to the hill. */
    private static void oldRoad(Draft d) {
        int out = OLD + 2;
        int spring = 70;
        d.mass(new Box(0, 46, -out, 140, UNDER, out), (x, y, z) -> AncientWork.course(y - 50));
        ReliefSheet side = AncientWork.masonry(0, 136, UNDER - 50 + 2);
        for (int middle : new int[]{28, 96}) {
            AncientWork.voussoirs(side, middle, 20, 4, spring - 50, 17, 1);
            AncientWork.jamb(side, middle - 20, -1, 7, spring - 50, 1);
            AncientWork.jamb(side, middle + 20, 1, 7, spring - 50, 1);
        }
        side.rect(0, UNDER - 52, 136, UNDER - 50, 2, BlockRole.ANCIENT_LIGHT);
        side.rect(0, UNDER - 50, 136, UNDER - 48, 1, BlockRole.ANCIENT_WALL);
        d.move(0, 50, 0).relief(side, out);
        d.move(0, 50, 0).turn(2).mirror().relief(side, out);
        for (int middle : new int[]{28, 96}) {
            d.cut(new Box(middle - 21, 50, -out - 3, middle + 21, 92, out + 3), (x, y, z) -> {
                double r = Math.abs(z) > OLD + 1 || Math.abs(z) < 1.0 ? 20.0 : 19.0;
                return y < spring ? Math.abs(x - middle) - r : Math.hypot(x - middle, y - spring) - r;
            });
        }
        // An opening for high water in the pier that stands in the river, and a prow against the ice
        d.cut(new Box(0, 74, -out - 3, 5, 90, out + 3), (x, y, z) -> Solid.vault(Math.abs(z) < 1.0 ? 4 : 3, 82, 3).distance(x, y, z));
        d.mass(new Box(0, 46, -out - 9, 9, 68, out + 9), (x, y, z) -> x + Math.abs(z) - out - 8.0 + Math.max(0.0, y - 62.0), Masonry.of(BlockRole.ANCIENT_DARK));
        d.cut(new Box(8, 50, -out - 9, 20, 68, out + 9), Solid.all());
        for (int i = 0; i < 2; i++) {
            Draft h = i == 0 ? d : d.turn(2).mirror();
            h.mass(new Box(0, UNDER, OLD, 136, UNDER + 2, out), (x, y, z) -> BlockRole.ANCIENT_WALL);
            for (int x = 4; x < 136; x += 12) {
                h.mass(new Box(x - 1, UNDER, OLD, x + 1, UNDER + 3, out), Masonry.of(BlockRole.ANCIENT_LIGHT));
                h.fit(new Box(x - 1, UNDER + 3, OLD, x + 1, UNDER + 4, out), BlockRole.LAMP);
            }
            h.paint(new Box(0, UNDER - 1, OLD - 2, 140, UNDER, OLD), BlockRole.CURB);
            // The bank of the river, and the road along the valley
            h.mass(new Box(BANK, 47, 0, BANK + 4, VALLEY, FAR), (x, y, z) -> y == VALLEY - 1 ? BlockRole.ANCIENT_LIGHT : BlockRole.ANCIENT_DARK);
            h.mass(new Box(80, VALLEY - 1, 0, SQUARE_X, VALLEY, FAR), (x, y, z) -> x < 82 || x >= 94 ? BlockRole.CURB : x == 85 || x == 90 ? BlockRole.RUT : BlockRole.ROAD);
            h.mass(new Box(0, BED - 1, 0, BANK, BED, FAR), Masonry.of(BlockRole.BED));
            h.fill(new Box(0, BED, 0, BANK, RIVER, FAR), Solid.all(), BlockRole.WATER);
        }
        d.carve(new Box(0, UNDER, -OLD, 140, UNDER + 8, OLD), (x, y, z) -> x > PIER - 1 && x < PIER_END + 1 ? 1.0 : -1.0);
        d.carve(new Box(PIER - 4, UNDER, -OLD - 2, PIER_END + 4, UNDER + 16, OLD + 2), AncientWork.ribbed(OLD, 4, 8, 2).at(0, UNDER, 0).across());
        d.paint(new Box(0, UNDER - 1, 2 - OLD, 140, UNDER, OLD - 2), Solid.all(), (x, y, z) -> z == -3 || z == 2 ? BlockRole.RUT : BlockRole.ROAD);
    }

    // ---- Stairs, and the walk through the pier --------------------------------------------------------

    /** Seen from the river toward the land, and from the middle of the bridge outward. */
    private static void tower(Draft t, boolean white) {
        int flat = TOWER.flat();
        t.mass(FOOT.box(46, V0 + 2), FOOT.body(), (x, y, z) -> AncientWork.course(y - 50));
        ReliefSheet foot = AncientWork.foot(FOOT.flat(), V0 - 50, 41);
        Joinery.reliefs(t, FOOT, 50, new ReliefSheet[]{foot, foot, null, foot}, AncientWork.footCorner(FOOT.cut() / 2, V0 - 50, 43));
        for (int i = 3; i > 0; i--) {
            Joinery.tier(t, TOWER.grow(i), V0, V0 + 8 - 2 * i, Masonry.of(BlockRole.PLINTH));
        }
        Joinery.tier(t, TOWER, V0, TOP, Masonry.courses(V0));
        int tall = CROWN - V0;
        if (white) {
            ReliefSheet side = WhiteWork.towerSide(flat, tall, 3, false, 45);
            Joinery.reliefs(t, TOWER, V0, new ReliefSheet[]{side, side, WhiteWork.towerFlank(flat, tall, 46), side}, WhiteWork.towerCorner(TOWER.cut() / 2, tall, 47));
            belvedere(t);
        } else {
            ReliefSheet side = BlackWork.towerSide(flat, tall, 6, 3, false, 45);
            Joinery.reliefs(t, TOWER, V0, new ReliefSheet[]{side, side, BlackWork.towerFlank(flat, tall, 6, 46), side}, BlackWork.towerCorner(TOWER.cut() / 2, tall, 6, 47));
            beacon(t);
        }
        Plan floor = white ? new Plan(11, 5) : TOWER;
        t.paint(floor.box(TOP - 1, TOP), floor.body(), Masonry.of(BlockRole.WALKWAY));

        for (int y : new int[]{VALLEY, UNDER, DECK}) {
            Joinery.room(t, new Box(-6, y, -10, 6, y + 8, 0));
        }
        Joinery.stairwell(t.move(0, 0, -1), -3, 0, 5, VALLEY, UNDER, DECK, TOP);
        Joinery.adit(t.turn(3), 4, 8, VALLEY, 5, 22, 6);
        Joinery.adit(t, -2, 3, DECK, -20, -9, 6);
        for (int y = VALLEY + 14; y < TOP - 8; y += 10) {
            if (Math.abs(y - UNDER) > 4 && Math.abs(y - DECK) > 4) {
                t.carve(new Box(0, y, 9, 1, y + 3, 24));
            }
        }
        t.door("valley", 21, VALLEY, -6, 5, VALLEY, -6);
        t.door("deck", 0, DECK, -18, 0, DECK, -8);
        t.place("valley", 4, VALLEY, -6, Layer.INTERIOR).way("valley", "stair" + VALLEY, Layer.INTERIOR, 4, 5, false);
        t.place("under", 0, UNDER, -8, Layer.INTERIOR).way("under", "stair" + UNDER, Layer.INTERIOR, 4, 5, false);
        t.place("deck", 0, DECK, -8, Layer.INTERIOR).way("deck", "stair" + DECK, Layer.INTERIOR, 4, 5, false);
        t.place("top", 7, TOP, 0, Layer.PARAPET).way("top", "stair" + TOP, Layer.PARAPET, 4, 4, false);
    }

    /** Eight posts and a roof of copper: one can see both capitals from there, if the air is clear. */
    private static void belvedere(Draft t) {
        Plan out = new Plan(13, 6);
        Plan in = new Plan(11, 5);
        Joinery.ring(t, out, in, TOP, TOP + 11, Masonry.courses(TOP - 6));
        Joinery.ring(t, out.grow(1), in, TOP + 9, TOP + 11, Masonry.of(BlockRole.TRIM));
        t.mass(new Box(-15, TOP + 11, -15, 15, TOP + 24, 15), Solid.spire(y -> 1.0 + 13.0 * Math.pow(Math.max(0.0, (TOP + 23.0 - y) / 12.0), 0.85), 0.6), Masonry.of(BlockRole.ROOF));
        t.carve(new Box(-11, TOP, -11, 11, TOP + 18, 11), Solid.spire(y -> y < TOP + 11.0 ? 11.0 : Math.max(0.0, 11.0 - 1.5 * (y - TOP - 11.0)), 0.5));
        t.mass(new Box(-1, TOP + 23, -1, 1, TOP + 26, 1), Masonry.of(BlockRole.ACCENT));
        for (int i = 0; i < 4; i++) {
            t.turn(i).carve(new Box(-5, TOP + 1, 10, 5, TOP + 9, 15), Solid.vault(5, 4, 4).at(0, TOP + 1, 0));
            WhiteGrandGate.slanted(t.turn(i), 2 * out.half() - out.cut(), 2, TOP + 1, TOP + 8);
        }
        t.fit(new Box(-1, TOP + 10, -6, 1, TOP + 14, -4), BlockRole.LAMP);
        t.fit(new Box(-11, TOP + 11, -6, 11, TOP + 12, -4), BlockRole.TRIM);
    }

    /** A fire on a block of stone. */
    private static void beacon(Draft t) {
        Draft b = t.move(0, TOP, -7);
        b.mass(new Box(-5, 0, -4, 5, 2, 4), Masonry.of(BlockRole.TRIM));
        b.mass(new Box(-4, 2, -3, 4, 8, 3), (x, y, z) -> Math.max(Math.abs(x) - 4.0, Math.abs(z) - 3.0) + Math.max(0.0, y - 5.0) * 0.4, Masonry.courses(-8));
        b.mass(new Box(-5, 8, -4, 5, 11, 4), Masonry.of(BlockRole.TRIM));
        b.carve(new Box(-3, 9, -2, 3, 12, 2));
        b.fit(new Box(-3, 9, -2, 3, 10, 2), BlockRole.LAMP);
        for (int side = -1; side <= 1; side += 2) {
            b.mass(new Box(side < 0 ? -5 : 3, 11, -4, side < 0 ? -3 : 5, 16, 4), (x, y, z) -> Math.abs(z) + y - 16.0, Masonry.of(BlockRole.PARAPET));
        }
    }

    private static void inside(Draft q, boolean white) {
        Joinery.adit(q, TX - 2, TX + 2, UNDER, OLD - 1, TZ - 9, 6);
        for (int c = 24; c < SQUARE_Z; c += AncientWork.BAY) {
            q.carve(new Box(PIER - 4, UNDER + 1, c - 1, TX - 1, UNDER + 4, c));
            q.fit(new Box(TX - 1, UNDER + 5, c + 7, TX + 1, UNDER + 6, c + 8), BlockRole.LAMP);
        }
        // Through the head of the pier, so that the wind and the light go from one arch into the next
        for (int c = 24; c < SQUARE_Z; c += 2 * AncientWork.BAY) {
            int middle = c;
            q.carve(new Box(PIER - 3, UNDER + 10, c - 6, PIER_END + 3, UNDER + 26, c + 6), (x, y, z) -> {
                double r = Math.floorMod((int) Math.floor(x), 6) < 2 ? 4.0 : 5.0;
                double v = y - UNDER - 10;
                return white ? Solid.vault(r, 8, r).distance(z - middle, v, 0) : Solid.hexVault(r, 7, 7 + r).distance(z - middle, v, 0);
            });
        }
        q.place("walk", TX, UNDER, 60, Layer.INTERIOR).way("walk", "tower/under", Layer.INTERIOR, 4, 5, false);
    }

    // ---- The road on top ------------------------------------------------------------------------------

    private static void deck(Draft q) {
        int y = DECK - 1;
        q.paint(new Box(0, y, 0, END, DECK, SQUARE_Z), Solid.all(), (x, yy, z) -> {
            if (z < HALF) {
                return z == 3 || z == 4 ? BlockRole.RUT : BlockRole.ROAD;
            }
            int ring = Math.max(x + z - 84, Math.max(x, z) - 60);
            return z < HALF + 2 || x % 24 == 23 || z % 24 == 23 || ring == 0 || ring == 1 ? BlockRole.CURB : BlockRole.WALKWAY;
        });
        // The seam between the two halves
        q.paint(new Box(0, y, 0, 1, DECK, SQUARE_Z), BlockRole.BELT);
        q.carve(new Box(0, DECK, 0, SQUARE_X, DECK + 12, SQUARE_Z), (x, yy, z) -> Math.abs(x - TX) < 20 && z > SQUARE_Z - 4 ? 1.0 : -1.0);
        q.carve(new Box(SQUARE_X, DECK, 0, END, DECK + 12, HALF));
        for (int z = 30; z < SQUARE_Z - 10; z += 24) {
            slit(q, 0, 2, z, z + 12);
            slit(q, 24, 27, z, z + 12);
        }
        slit(q, 12, 22, 0, 1);
        slit(q, 30, 38, 0, 1);
        slit(q, SIDE_ARCH - 14, SIDE_ARCH - 4, 0, 1);
        slit(q, SIDE_ARCH + 4, SIDE_ARCH + 14, 0, 1);
    }

    /** Daylight for the old road and for the river, wider toward the bottom; a grating that carries a horse. */
    private static void slit(Draft q, int x0, int x1, int z0, int z1) {
        q.carve(new Box(x0, DECK - 20, z0, x1, DECK, z1));
        q.carve(new Box(Math.max(0, x0 - 1), DECK - 20, Math.max(0, z0 - 1), x1 + 1, DECK - 5, z1 + 1));
        q.fit(new Box(x0, DECK - 1, z0, x1, DECK, z1), BlockRole.GRATE, BlockShape.FULL);
    }

    private static void ways(Draft d) {
        d.place("deck/west", 4 - END, DECK, 0, Layer.BRIDGE_DECK).place("deck/middle", 0, DECK, 0, Layer.BRIDGE_DECK).place("deck/east", END - 4, DECK, 0, Layer.BRIDGE_DECK);
        d.way("deck/west", "deck/middle", Layer.BRIDGE_DECK, ROAD, 12, true).way("deck/middle", "deck/east", Layer.BRIDGE_DECK, ROAD, 12, true);
        d.place("under/west", -150, UNDER, 0, Layer.UNDER_ROAD).place("under/west/pier", -TX, UNDER, 0, Layer.UNDER_ROAD).place("under/middle", 0, UNDER, 0, Layer.UNDER_ROAD)
                .place("under/east/pier", TX, UNDER, 0, Layer.UNDER_ROAD).place("under/east", 150, UNDER, 0, Layer.UNDER_ROAD);
        d.way("under/west", "under/west/pier", Layer.UNDER_ROAD, 2 * OLD, 8, true).way("under/west/pier", "under/middle", Layer.UNDER_ROAD, 2 * OLD, 8, true)
                .way("under/middle", "under/east/pier", Layer.UNDER_ROAD, 2 * OLD, 8, true).way("under/east/pier", "under/east", Layer.UNDER_ROAD, 2 * OLD, 8, true);
        for (String side : new String[]{"east", "west"}) {
            int x = side.equals("east") ? 88 : -89;
            int edge = side.equals("east") ? 80 : -SQUARE_X;
            d.place("valley/" + side + "/south", x, VALLEY, TZ - 6, Layer.VALLEY_FLOOR).place("valley/" + side + "/north", x, VALLEY, 5 - TZ, Layer.VALLEY_FLOOR);
            d.way("valley/" + side + "/south", "valley/" + side + "/north", Layer.VALLEY_FLOOR, 16, 20, true);
            d.lane("valley/" + side, edge, -FAR, edge + 16, FAR, VALLEY, 6);
            for (String end : new String[]{"south", "north"}) {
                String part = side + "/" + end;
                int z = end.equals("south") ? SQUARE_Z - 8 : 7 - SQUARE_Z;
                int tx = side.equals("east") ? TX : -1 - TX;
                d.way("valley/" + part, part + "/tower/valley", Layer.VALLEY_FLOOR, 4, 5, false);
                d.place("deck/" + part, tx, DECK, z, Layer.BRIDGE_DECK);
                d.way("deck/middle", "deck/" + part, Layer.BRIDGE_DECK, 16, 12, true).way("deck/" + part, part + "/tower/deck", Layer.BRIDGE_DECK, 5, 5, false);
                d.way("under/" + side + "/pier", part + "/walk", Layer.INTERIOR, 4, 5, false);
            }
        }
        d.lane("square", -SQUARE_X, -SQUARE_Z, SQUARE_X, SQUARE_Z, DECK, 6);
        d.lane("deck/west", -END, -HALF, -SQUARE_X, HALF, DECK, 6).lane("deck/east", SQUARE_X, -HALF, END, HALF, DECK, 6);
        d.lane("under", -150, -OLD, 150, OLD, UNDER, 5);
        for (int z : new int[]{SQUARE_Z + 2, -SQUARE_Z - 3}) {
            for (int[] part : new int[][]{{-SQUARE_X, -TX - 4}, {4 - TX, TX - 4}, {TX + 4, SQUARE_X}}) {
                d.front(new Front(true, z, 2, part[0], part[1], DECK, 3, 0, 0));
            }
        }
        d.entry(1 - END, DECK, 0).entry(END - 2, DECK, 0).entry(-150, UNDER, 0).entry(150, UNDER, 0);
        d.entry(88, VALLEY, FAR - 1).entry(-88, VALLEY, FAR - 1);
    }
}
