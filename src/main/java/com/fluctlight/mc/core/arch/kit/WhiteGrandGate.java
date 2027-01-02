package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Front;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.ReliefSheet;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.arch.Solid;
import com.fluctlight.mc.core.arch.kit.Joinery.Plan;

/**
 * The great gate of the white nation. It has no doors: one arch 48 wide and 50 high, always open, two galleries above it
 * in which the lamps are carried past, and two towers of 176 with a bridge from one to the other. One of them holds a
 * bell and the other one a light; below the bell are the horses and the riders, below the light is the chapel.
 */
public final class WhiteGrandGate {
    public static final int WIDTH = 152;
    public static final int HEIGHT = 176;
    public static final int ROAD = 48;

    private static final int WALK = WhiteWork.WALK;
    private static final int SPRING = 26;
    private static final int LOWER = 58;
    private static final int UPPER = 70;
    private static final int ROOF = 84;
    private static final int BELFRY = 98;
    private static final int FACE = 22;
    private static final int BACK = -32;
    private static final int SIDE = 34;
    /** Middle of a tower. */
    private static final int TX = 46;
    private static final int TZ = 10;
    private static final Plan LOW = new Plan(18, 10);
    private static final Plan MID = new Plan(15, 8);
    private static final Plan HIGH = new Plan(12, 6);
    /** So far the sand of the practice yard reaches toward the enemy. */
    private static final int YARD = 68;

    private WhiteGrandGate() {
    }

    public static ArchBlueprint draw() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        raise(d);
        for (int i = 0; i < 2; i++) {
            Joinery.toothing((i == 0 ? d : d.mirror()).move(WIDTH / 2, 0, 0).turn(3), -18, 18, WALK - 2, 16);
        }
        d.front(new Front(true, 8, 24, -WIDTH / 2, WIDTH / 2, 0, 3, -ROAD / 2, ROAD / 2));
        d.entry(0, 0, 41).entry(0, 0, -45);
        return d.finish("WhiteGrandGate", new Box(-WIDTH / 2, -4, -44, WIDTH / 2, HEIGHT, YARD), Site.flat(0), Side.SOUTH,
                new int[]{-WIDTH / 2, WIDTH / 2, 0, 96}, new Approach(0.0, 1.62, 200.0, 0.0, 0.0));
    }

    /** Everything but the promises, for whoever wants to build on to either side. The enemy is where z is positive. */
    public static void raise(Draft d) {
        hall(d);
        for (int i = 0; i < 2; i++) {
            Draft half = (i == 0 ? d : d.mirror()).named(i == 0 ? "east" : "west");
            WhiteCurtainWall.wall(half, 52, WIDTH / 2, true, 66, WIDTH / 2);
            tower(half.move(TX, 0, TZ), i == 0);
            half.way("walk/end", "walk", Layer.PARAPET, 5, 5, false).way("gallery/end", "gallery", Layer.INTERIOR, 5, 4, false);
            half.way("gate", "/road/middle", Layer.ROAD, 4, 5, false);
            half.way("lower", "/gallery/lower", Layer.INTERIOR, 5, 6, false).way("upper", "/gallery/upper", Layer.INTERIOR, 5, 6, false);
            half.way("roof", "/roof", Layer.PARAPET, 5, 4, false);
        }
        skybridge(d);
        pageant(d);
        WhiteRooms.yard(d.move(-56, 0, 54));
    }

    /** Banners over the road: one as long as a house is tall, and a smaller one to each side. */
    private static void pageant(Draft d) {
        Pageant.banner(d, 0, LOWER - 3, 5, 26, FACE + 3, FACE);
        Pageant.banner(d, -18, LOWER - 3, 3, 16, FACE + 3, FACE);
        Pageant.banner(d, 18, LOWER - 3, 3, 16, FACE + 3, FACE);
    }

    /** From belfry to belfry in front of the dome: one flat arch of 62, as thin as somebody dared. */
    private static void skybridge(Draft d) {
        int x = TX - HIGH.half() + 1;
        int z = TZ - 3;
        d.mass(new Box(-x, BELFRY - 20, z, x, BELFRY, z + 6),
                (px, py, pz) -> Math.max(py - BELFRY, BELFRY - 2.2 - 13.0 * Math.pow(Math.abs(px) / x, 2.6) - py), (px, py, pz) -> py == BELFRY - 1 ? BlockRole.WALKWAY
                        : pz == z || pz == z + 5 ? BlockRole.TRIM : BlockRole.ASHLAR);
        for (int side : new int[]{z, z + 5}) {
            d.mass(new Box(-x, BELFRY, side, x, BELFRY + 3, side + 1), (px, py, pz) -> py < BELFRY + 1 || py > BELFRY + 2 || Math.floorMod((int) Math.floor(px), 4) < 2 ? -1.0 : 1.0,
                    Masonry.of(BlockRole.PARAPET));
            for (int c = -24; c <= 24; c += 12) {
                d.fit(new Box(c - 1, BELFRY + 3, side, c + 1, BELFRY + 4, side + 1), Math.floorMod(c, 24) == 0 ? BlockRole.LAMP : BlockRole.ACCENT);
            }
        }
        for (int i = 0; i < 2; i++) {
            Joinery.passage((i == 0 ? d : d.mirror()).move(TX, 0, TZ).turn(1), -2, 2, BELFRY, 8, 14, 6);
        }
        d.place("sky", 0, BELFRY, TZ, Layer.PARAPET);
        d.way("sky", "east/belfry", Layer.PARAPET, 4, 5, false).way("sky", "west/belfry", Layer.PARAPET, 4, 5, false);
    }

    /** The arch, the two galleries above it, and the great lamp on the roof. */
    private static void hall(Draft d) {
        int half = ROAD / 2;
        d.mass(new Box(-half, -4, -44, half, 0, 40), Masonry.of(BlockRole.PLINTH));
        d.mass(new Box(-SIDE, -4, BACK, SIDE, ROOF, FACE), Masonry.courses(0));
        d.relief(front(), FACE);
        d.turn(2).relief(back(), -BACK);
        for (int i = 0; i < 2; i++) {
            (i == 0 ? d : d.mirror()).move(SIDE, 0, BACK).turn(3).relief(WhiteWork.palace(-24, 0, ROOF, false, 71 + i));
            (i == 0 ? d : d.mirror()).move(half, 0, 0).turn(1).relief(passageWall());
        }
        // Between the ribs the vault is a little higher
        d.carve(new Box(-half - 2, 0, -44, half + 2, 54, 40), (x, y, z) -> {
            boolean rib = Math.floorMod((int) Math.floor(z), 8) < 2;
            double r = rib || y < SPRING ? half : half + 1.6;
            return Solid.vault(r, SPRING, r).distance(x, y, z);
        });
        d.paint(new Box(-half, -1, -44, half, 0, 40), BlockRole.ROAD);
        for (int side = -1; side <= 1; side += 2) {
            d.paint(new Box(side < 0 ? -half : half - 2, -1, -44, side < 0 ? 2 - half : half, 0, 40), BlockRole.CURB);
            d.paint(new Box(side < 0 ? -5 : 3, -1, -44, side < 0 ? -3 : 5, 0, 40), BlockRole.RUT);
        }
        d.lane("road", -half, -44, half, 40, 0, 6);
        d.place("road/south", 0, 0, 36, Layer.ROAD).place("road/middle", 0, 0, 12, Layer.ROAD).place("road/north", 0, 0, -40, Layer.ROAD);
        d.way("road/south", "road/middle", Layer.ROAD, ROAD, 12, true).way("road/middle", "road/north", Layer.ROAD, ROAD, 12, true);

        arcade(d, LOWER, FACE - 8, FACE);
        arcade(d, UPPER, FACE - 10, FACE - 2);
        d.place("gallery/lower", 0, LOWER, FACE - 5, Layer.INTERIOR).place("gallery/upper", 0, UPPER, FACE - 7, Layer.INTERIOR);

        d.paint(new Box(-SIDE, ROOF - 1, BACK, SIDE, ROOF, FACE - 2), BlockRole.WALKWAY);
        Draft c = d.move(0, ROOF, -8);
        Plan out = new Plan(13, 8);
        Plan in = new Plan(10, 6);
        Joinery.ring(c, out, in, 0, 15, Masonry.courses(-6));
        Joinery.ring(c, out.grow(1), in, 13, 15, Masonry.of(BlockRole.TRIM));
        c.mass(new Box(-15, 15, -15, 15, 27, 15), Solid.spire(y -> 13.5 * Math.sqrt(Math.max(0.0, 1.0 - (y - 15.0) / 11.5)), 0.6), Masonry.of(BlockRole.ROOF));
        // A lantern on the dome, and on the lantern a needle: seen from the road it stands between the two towers
        Joinery.tier(c, new Plan(6, 4), 23, 38, Masonry.of(BlockRole.ASHLAR));
        Joinery.ring(c, new Plan(7, 4), new Plan(5, 2), 23, 26, Masonry.of(BlockRole.TRIM));
        Joinery.ring(c, new Plan(7, 4), new Plan(5, 2), 37, 39, Masonry.of(BlockRole.TRIM));
        for (int i = 0; i < 4; i++) {
            c.turn(i).mass(new Box(-1, 27, 4, 1, 35, 5), Masonry.of(BlockRole.LAMP));
            c.turn(i).mass(new Box(-1, 27, 5, 1, 35, 6), Masonry.of(BlockRole.GLASS));
        }
        Pageant.spire(c, 0, 0, 39, 30, 7.9, 0.5, BlockRole.ROOF);
        c.carve(new Box(-10, 0, -10, 10, 22, 10), Solid.spire(y -> y < 15.0 ? 10.0 : 10.0 * Math.sqrt(Math.max(0.0, 1.0 - (y - 15.0) / 7.0)), 0.6));
        for (int i = 0; i < 4; i++) {
            Joinery.passage(c.turn(i), -4, 4, 0, 8, 15, 12);
            slanted(c.turn(i), 2 * out.half() - out.cut(), 2, 2, 11);
        }
        c.fit(new Box(-2, 0, -2, 2, 2, 2), BlockRole.TRIM);
        c.fit(new Box(-1, 2, -1, 1, 4, 1), BlockRole.TRIM);
        c.fit(new Box(-2, 4, -2, 2, 8, 2), BlockRole.LAMP);
        d.place("roof", 0, ROOF, 10, Layer.PARAPET);
    }

    /** An opening through a diagonal wall; its plane is where x + z is this much. */
    static void slanted(Draft d, int plane, int half, int y0, int y1) {
        d.carve(new Box(0, y0, 0, plane, y1, plane), (x, y, z) -> Math.max(Math.abs(x - z) * 0.5 - half - 0.4, Math.max(plane - 11 - x - z, (y - y1) + Math.abs(x - z) * 0.5)));
    }

    /** Open toward the south: arches four wide on posts of two, and a walk of five behind them from tower to tower. */
    private static void arcade(Draft d, int y, int z0, int face) {
        Joinery.passage(d.turn(1), z0 + 1, z0 + 6, y, -SIDE - 2, SIDE + 2, 8);
        for (int c = -24; c <= 24; c += 6) {
            Joinery.passage(d, c - 2, c + 2, y + 1, z0 + 5, face + 2, 7);
            if (Math.floorMod(c, 12) == 0) {
                d.fit(new Box(c - 1, y + 7, z0 + 3, c + 1, y + 8, z0 + 4), BlockRole.LAMP);
            }
        }
    }

    private static ReliefSheet front() {
        ReliefSheet s = ReliefSheet.masonry(-SIDE, SIDE, ROOF + 4);
        int[] depth = {1, -2, -4, -6, -8, -10};
        for (int i = 0; i < depth.length; i++) {
            double r = ROAD / 2.0 + 6.0 - i;
            s.arch(0, r, 0, SPRING, r, depth[i], i % 2 == 0 ? BlockRole.TRIM : BlockRole.ASHLAR);
        }
        s.ledge(-SIDE, LOWER - 2, SIDE, LOWER, 2, BlockRole.TRIM);
        for (int c = -24; c <= 24; c += 6) {
            s.hood(c, 2, 1, LOWER + 1, LOWER + 6, 2, 1, BlockRole.TRIM);
        }
        s.rect(-SIDE, UPPER - 2, SIDE, UPPER, 1, BlockRole.TRIM);
        s.raise(-SIDE, UPPER, SIDE, ROOF, -2, null);
        for (int c = -24; c <= 24; c += 6) {
            s.hood(c, 2, 1, UPPER + 1, UPPER + 6, 2, -1, BlockRole.TRIM);
        }
        WhiteWork.balustrade(s, -SIDE, SIDE, ROOF);
        return s.rain(61);
    }

    /** Toward the city: the same arch, and windows of rooms. */
    private static ReliefSheet back() {
        ReliefSheet s = ReliefSheet.masonry(-SIDE, SIDE, ROOF + 4).batter(2, 12);
        for (int i = 0; i < 4; i++) {
            double r = ROAD / 2.0 + 4.0 - i;
            s.arch(0, r, 0, SPRING, r, 1 - 2 * i, i % 2 == 0 ? BlockRole.TRIM : BlockRole.ASHLAR);
        }
        for (int side = -1; side <= 1; side += 2) {
            int middle = side * 27;
            for (int i = 0; i < 3; i++) {
                int inset = i;
                s.stroke(-SIDE, 40, SIDE, 60, (u, v) -> Math.hypot(u - middle, v - 50) <= 5 - inset, (u, v, was) -> 1 - 2 * inset,
                        i == 2 ? BlockRole.GLASS : i == 1 ? BlockRole.GLASS_MARK : BlockRole.TRIM);
            }
            s.buttress(side * 32 - 2, side * 32 + 2, 5, 30, 3, 58, 2, ROOF - 5);
        }
        for (int c = -28; c <= 28; c += 8) {
            s.arch(c, 3, 62, 72, 3, -1, BlockRole.TRIM);
            s.arch(c, 2, 62, 72, 2, -3, BlockRole.GLASS);
            s.rect(c - 3, 61, c + 3, 62, 1, BlockRole.TRIM);
        }
        WhiteWork.balustrade(s, -SIDE, SIDE, ROOF);
        return s.moss(63).rain(64);
    }

    /** Niches with a bench, two blocks deep, never a stone in the road. */
    private static ReliefSheet passageWall() {
        ReliefSheet s = ReliefSheet.masonry(BACK, FACE - 10, SPRING);
        for (int u = BACK + 4; u + 4 <= FACE - 10; u += 8) {
            s.arch(u, 3, 1, 9, 3, -1, BlockRole.TRIM);
            s.arch(u, 2, 2, 9, 2, -2, BlockRole.RECESS);
            s.arch(u, 2, 16, 20, 2, -2, BlockRole.RECESS);
            s.rect(u - 1, 21, u + 1, 22, -1, BlockRole.LAMP);
        }
        return s;
    }

    private static void tower(Draft t, boolean light) {
        Joinery.tier(t, LOW.grow(2), -4, 6, Masonry.courses(0));
        Joinery.tier(t, LOW.grow(1), 6, 12, Masonry.courses(0));
        Joinery.tier(t, LOW, 12, 60, Masonry.courses(0));
        Joinery.tier(t, MID, 60, 96, Masonry.courses(0));
        Joinery.tier(t, HIGH, 96, 118, Masonry.courses(0));
        // Plain where the hall and the wall run into it: a niche there would be a hollow nobody knows of
        ReliefSheet plain = WhiteWork.storey(LOW.flat(), 60, 3, 80).ledge(-1, 12, 1, 57, 1, null).batter(2, 12);
        ReliefSheet open = WhiteWork.storey(LOW.flat(), 60, 3, 81, 12, 30, 42, 50).batter(2, 12);
        // Toward the enemy one window, as wide as the chapel behind it; the rest of the wall belongs to the banner
        ReliefSheet front = WhiteWork.storey(LOW.flat(), 60, 3, 81, 12, 22).batter(2, 12)
                .rect(-4, 14, 4, 18, -2, BlockRole.TRIM).stroke(-4, 18, 4, 26, ReliefSheet.round(0, 4, 22, 4), (u, v, was) -> -3, BlockRole.GLASS)
                .stroke(-2, 19, 2, 25, (u, v) -> Math.abs(u) + Math.abs(v - 22.0) * 0.7 < 2.0, (u, v, was) -> -3, BlockRole.GLASS_MARK)
                .ledge(-6, 35, 6, 36, 1, BlockRole.TRIM).ledge(-6, 43, 6, 44, 1, BlockRole.TRIM).ledge(-6, 51, 6, 52, 1, BlockRole.TRIM);
        Joinery.reliefs(t, LOW, 0, new ReliefSheet[]{front, plain, open, plain}, WhiteWork.storeyCorner(LOW.cut() / 2, 60, 82, 12, 30, 42, 50).batter(1, 12));
        Joinery.reliefs(t, MID, 60, WhiteWork.storey(MID.flat(), 36, 2, 83, 5, 24), WhiteWork.storeyCorner(MID.cut() / 2, 36, 84, 5, 24));
        Joinery.ring(t, HIGH.grow(1), HIGH, 96, 98, Masonry.of(BlockRole.TRIM));
        Joinery.ring(t, HIGH.grow(1), HIGH, 115, 118, Masonry.of(BlockRole.TRIM));
        Joinery.ring(t, HIGH.grow(2), HIGH, 117, 119, Masonry.of(BlockRole.TRIM));
        // A steep roof that swings outward at its foot
        Pageant.spire(t, 0, 0, 118, HEIGHT - 118 - 4, 13.9, 0.55, BlockRole.ROOF);
        for (int y : new int[]{126, 138, 150}) {
            t.paint(new Box(-14, y, -14, 14, y + 1, 14), BlockRole.TRIM);
        }
        for (int i = 0; i < 4; i++) {
            lucarne(t.turn(i));
            WhiteWork.turret(t.turn(i).move(13, 59, 13), 3, 16);
            WhiteWork.turret(t.turn(i).move(11, 95, 11), 2, 15);
        }
        Pageant.banner(t, 0, 57, 5, 29, LOW.half() + 2, LOW.half());

        Joinery.lining(t.turn(1), -14, -9, 16, -22, -12, 6);
        belfry(t, light);
        rooms(t);
        // One layer of blue glass is all that is left between the room behind it and the enemy
        t.carve(new Box(-3, 18, 10, 3, 26, LOW.half() - 4));
        if (light) {
            WhiteRooms.chapel(t.named("chapel"));
        } else {
            WhiteRooms.stable(t.named("stable"));
            WhiteRooms.tack(t.move(0, 16, 0).named("tack"));
            WhiteRooms.ready(t.move(0, WALK, 0).named("ready"));
        }
    }

    /** A window with a gable of its own, out of the slope of the great roof. */
    private static void lucarne(Draft t) {
        t.mass(new Box(-3, 118, 6, 3, 130, 14), (x, y, z) -> Math.max(Math.abs(x) + Math.max(0.0, y - 126.0) - 3.0, Math.abs(x) - 3.0), (x, y, z) -> y >= 126 ? BlockRole.ROOF : BlockRole.TRIM);
        t.mass(new Box(-1, 120, 13, 1, 126, 14), Masonry.of(BlockRole.GLASS));
        t.mass(new Box(-1, 120, 12, 1, 126, 13), Masonry.of(BlockRole.LAMP));
    }

    private static void belfry(Draft t, boolean light) {
        Plan in = new Plan(9, 4);
        t.carve(in.box(BELFRY, 117), in.body());
        t.paint(in.box(BELFRY - 1, BELFRY), in.body(), Masonry.of(BlockRole.WALKWAY));
        for (int i = 0; i < 4; i++) {
            t.turn(i).carve(new Box(-4, BELFRY + 2, 7, 4, BELFRY + 16, 15), Solid.vault(4, 10, 4).at(0, BELFRY + 2, 0));
            slanted(t.turn(i), 2 * HIGH.half() - HIGH.cut(), 1, BELFRY + 2, 114);
        }
        // It hangs from a beam, in the middle of the front half, where the stairs do not come up
        Draft m = t.move(0, 0, 4);
        m.fit(new Box(-9, 115, -1, 9, 117, 1), BlockRole.TRIM);
        m.fit(new Box(-1, 111, -1, 1, 115, 1), BlockRole.TRIM);
        if (light) {
            m.fill(new Box(-3, 105, -3, 3, 112, 3), Solid.octagon(3, 2), BlockRole.LAMP);
            m.fill(new Box(-4, 104, -4, 4, 105, 4), Solid.octagon(4, 2), BlockRole.TRIM);
            m.fill(new Box(-4, 112, -4, 4, 113, 4), Solid.octagon(4, 2), BlockRole.TRIM);
        } else {
            Solid bell = Solid.spire(y -> y < 105.0 ? 4.0 : y < 109.0 ? 3.0 : 2.0, 0.5);
            Solid hollow = Solid.spire(y -> y < 105.0 ? 3.0 : y < 109.0 ? 2.0 : 0.0, 0.5);
            m.fill(new Box(-4, 103, -4, 4, 112, 4), bell.minus(hollow), BlockRole.ACCENT);
        }
    }

    private static void rooms(Draft t) {
        int front = 10;
        for (int y : new int[]{0, 16, WALK, LOWER, UPPER, ROOF}) {
            int half = y < 60 ? 11 : 9;
            Joinery.room(t, new Box(-half, y, -2, half, y + (y == WALK || y == 0 ? 10 : 8), front));
        }
        Joinery.stairwell(t.move(0, 0, -2).turn(2), -1, 0, 5, 0, 16, WALK, LOWER, UPPER, ROOF, BELFRY);
        // Beside the stairs to the wall, on its two floors, and to the city
        Joinery.passage(t, 4, 9, 16, -14, 0, 6);
        Joinery.passage(t, 4, 9, WALK, -14, 0, 7);
        Joinery.passage(t.turn(1), -14, -8, WALK, -20, -4, 7);
        Joinery.passage(t, 4, 8, 0, -24, 0, 5);
        // To the road, to the galleries and onto the roof
        Joinery.passage(t.turn(1), 2, 6, 0, 9, 23, 6);
        Joinery.passage(t.turn(1), FACE - 7 - TZ, FACE - 2 - TZ, LOWER, 8, 18, 7);
        Joinery.passage(t.turn(1), FACE - 9 - TZ, FACE - 4 - TZ, UPPER, 8, 18, 7);
        Joinery.passage(t.turn(1), 0, 5, ROOF, 8, 18, 6);
        t.door("gate", -23, 0, 4, -14, 0, 4);
        t.door("city", 6, 0, -22, 6, 0, -8);
        t.place("gate", -16, 0, 4, Layer.INTERIOR).place("hall", 6, 0, 2, Layer.INTERIOR).place("city", 6, 0, -12, Layer.INTERIOR);
        t.way("gate", "hall", Layer.INTERIOR, 4, 5, false).way("hall", "city", Layer.INTERIOR, 4, 4, false).way("hall", "stair0", Layer.INTERIOR, 4, 7, false);
        t.place("gallery", 6, 16, -10, Layer.INTERIOR).way("gallery", "stair16", Layer.INTERIOR, 5, 4, false);
        t.place("walk", 6, WALK, -10, Layer.INTERIOR).way("walk", "stair37", Layer.INTERIOR, 5, 5, false);
        t.place("lower", -6, LOWER, 7, Layer.INTERIOR).way("lower", "stair58", Layer.INTERIOR, 5, 6, false);
        t.place("upper", -6, UPPER, 5, Layer.INTERIOR).way("upper", "stair70", Layer.INTERIOR, 5, 6, false);
        t.place("roof", -7, ROOF, 2, Layer.INTERIOR).way("roof", "stair84", Layer.INTERIOR, 5, 5, false);
        t.place("belfry", 0, BELFRY, 0, Layer.PARAPET).way("belfry", "stair98", Layer.PARAPET, 3, 5, false);
    }
}
