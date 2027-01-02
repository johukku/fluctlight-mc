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
 * The great gate of the black nation, 224 wide and 168 high. Whoever comes in passes a first portcullis between two
 * bastions, then a court without a roof with three rows of slits on either side and two bridges overhead, then a second
 * portcullis, and a third one at the end. Behind all that the keep goes up in three steps to a furnace with three eyes
 * and four chimneys, one of them cold.
 */
public final class BlackGrandGate {
    public static final int WIDTH = 224;
    public static final int HEIGHT = 168;
    public static final int ROAD = 48;

    private static final int HALF = ROAD / 2;
    private static final int WALK = BlackWork.WALK;
    private static final int SPRING = 22;
    private static final int CROWN = 40;
    /** Front faces of the three steps, of the portal and of the outer gate. */
    private static final int PORTAL = 20;
    private static final int OUTER = 72;
    private static final int OUTER_BACK = 56;
    private static final int OUTER_WALK = 56;
    private static final int BACK = -44;

    /** One step of the keep: half of its width, its front, its back and the height of its terrace. */
    private record Step(int half, int front, int back, int walk) {
    }

    private static final Step FIRST = new Step(96, 9, BACK, 64);
    private static final Step SECOND = new Step(76, 3, BACK + 7, 92);
    private static final Step THIRD = new Step(52, -3, BACK + 14, 132);
    private static final int PARAPET = 6;
    /** A floor between the second terrace and the roof. */
    private static final int LOFT = 115;

    /** Foot of the three eyes. */
    private static final int EYE = SECOND.walk + 4;

    private static final int BX = 62;
    private static final int BZ = 44;
    private static final int BASTION_WALK = 78;
    private static final Plan BASTION = new Plan(32, 20);
    /** The rows of slits along the court; the bridges are on the level of the highest. */
    private static final int[] ROWS = {16, 28, 40};
    private static final int[] BRIDGES = {30, 42};

    private BlackGrandGate() {
    }

    public static ArchBlueprint draw() {
        Draft d = new Draft(ArchStyle.ORDVARG);
        raise(d);
        BlackCurtainWall.joint(d, WIDTH / 2, true);
        BlackCurtainWall.joint(d, -WIDTH / 2, false);
        d.front(new Front(true, 8, 80, -WIDTH / 2, WIDTH / 2, 0, 3, -HALF, HALF));
        d.entry(0, 0, 93).entry(0, 0, -61);
        return d.finish("BlackGrandGate", new Box(-WIDTH / 2, -4, -60, WIDTH / 2, HEIGHT, 92), Site.flat(0), Side.SOUTH,
                new int[]{-WIDTH / 2, WIDTH / 2, 0, HEIGHT}, new Approach(0.0, 1.62, 200.0, 0.0, 0.0));
    }

    /**
     * Everything that stands and lies there, and the ways through it; for whoever builds the gate into something larger.
     * The long wall runs on at x = 112 on either side, from the places east/walk/far and east/gallery/far, and west/...
     */
    public static void raise(Draft d) {
        d.mass(new Box(-HALF, -4, -60, HALF, 0, 92), Masonry.of(BlockRole.PLINTH));
        for (int i = 0; i < 2; i++) {
            Draft half = (i == 0 ? d : d.mirror()).named(i == 0 ? "east" : "west");
            BlackCurtainWall.wall(half, 88, WIDTH / 2, true, 101, WIDTH / 2);
        }
        keep(d);
        outerGate(d);
        for (int i = 0; i < 2; i++) {
            Draft half = (i == 0 ? d : d.mirror()).named(i == 0 ? "east" : "west");
            bastion(half.move(BX, 0, BZ).named("bastion"));
            BlackWork.horn(half.move(THIRD.half - 3, 0, THIRD.front - 3), THIRD.walk, 24, 3.4);
            BlackWork.horn(half.move(SECOND.half - 3, 0, SECOND.front - 3), SECOND.walk, 22, 3.0);
            chimney(half.move(10, THIRD.walk, -20), HEIGHT - THIRD.walk, true);
            chimney(half.move(29, THIRD.walk, -20), HEIGHT - THIRD.walk - (i == 0 ? 0 : 7), i == 0);
            BlackRooms.keep(half.named("keep"), i == 0);
            BlackRooms.bastion(half.move(BX, 0, BZ).named("bastion"), i == 0);
        }
        bridges(d);
        road(d);
        for (int i = 0; i < 2; i++) {
            Draft half = (i == 0 ? d : d.mirror()).named(i == 0 ? "east" : "west");
            keepRooms(half);
            half.way("walk/end", "keep/walk", Layer.PARAPET, 6, 6, false).way("gallery/end", "keep/gallery", Layer.INTERIOR, 6, 6, false);
            half.way("keep/gate", "/road/keep", Layer.ROAD, 4, 5, false).way("bastion/gate", "/road/court", Layer.ROAD, 4, 5, false);
            half.way("keep/roof", "/roof", Layer.PARAPET, 5, 4, false);
            half.way("bastion/outer", "/outer", Layer.PARAPET, 5, 4, false);
            for (int b = 0; b < BRIDGES.length; b++) {
                half.way("bastion/row40", "/bridge" + b, Layer.PARAPET, 4, 4, false);
            }
        }
    }

    // ---- The keep -------------------------------------------------------------------------------------

    private static void keep(Draft d) {
        int parapet = 5;
        int seen = 0;
        for (Step s : new Step[]{FIRST, SECOND, THIRD}) {
            int p = s == THIRD ? PARAPET : parapet;
            d.mass(new Box(-s.half, -4, s.back, s.half, s.walk, s.front), Masonry.courses(0));
            d.relief(BlackWork.rampart(-s.half, s.half, s.walk, p, 4, 24, false, 90 + s.half, seen), s.front);
            d.turn(2).relief(BlackWork.rampart(-s.half, s.half, s.walk, p, 4, 24, true, 91 + s.half, seen), -s.back);
            for (int i = 0; i < 2; i++) {
                Draft side = i == 0 ? d : d.mirror();
                side.move(s.half, 0, 0).turn(3).relief(BlackWork.rampart(-s.front, -s.back, s.walk, p, 2, 24, false, 92 + s.half + i, seen));
            }
            // The next step stands in this one; below the terrace there is nothing of it to be seen
            seen = s.walk;
        }
        // The portal stands before the keep like a boulder, its top sloping back to the wall
        d.mass(new Box(-36, -4, 0, 36, 68, PORTAL), (x, y, z) -> Math.max(z - PORTAL, y - 48.0 - (PORTAL - z)), Masonry.courses(0));
        d.relief(BlackWork.emberArch(BlackWork.portal(ReliefSheet.masonry(-36, 36, 48), HALF, SPRING, CROWN, 4), HALF, SPRING, CROWN, 4), PORTAL);
        // The three eyes of the furnace: whoever comes up the road sees them over the outer gate
        for (int side = -1; side <= 1; side++) {
            int x = 12 * side;
            int top = EYE + 30;
            d.carve(new Box(x - 2, EYE, THIRD.front - 4, x + 2, top, THIRD.front + 4), (px, py, pz) -> Math.abs(px - x) + py - top);
            d.fit(new Box(x - 2, EYE, THIRD.front - 5, x + 2, top, THIRD.front - 4), (px, py, pz) -> Math.abs(px + 0.5 - x) + py + 0.5 > top ? -1
                    : d.cell(py % 5 == 1 && (px == x || px == x - 1) ? BlockRole.LAMP : BlockRole.MOLTEN, BlockShape.FULL));
        }
        d.paint(new Box(-THIRD.half, THIRD.walk - 1, THIRD.back, THIRD.half, THIRD.walk, THIRD.front), BlockRole.WALKWAY);
        d.paint(new Box(-SECOND.half, SECOND.walk - 1, SECOND.back, SECOND.half, SECOND.walk, SECOND.front), BlockRole.WALKWAY);
        d.paint(new Box(-FIRST.half, FIRST.walk - 1, FIRST.back, FIRST.half, FIRST.walk, FIRST.front), BlockRole.WALKWAY);
        d.place("roof", 0, THIRD.walk, -18, Layer.PARAPET);
    }

    /** Seen from the middle of the gate toward the east: stairs, and a room on every floor. */
    private static void keepRooms(Draft d) {
        Draft k = d.named("keep");
        for (int y : new int[]{0, 20, WALK, FIRST.walk, 78, SECOND.walk, LOFT}) {
            Joinery.room(k, new Box(34, y, -14, 49, y + 9, y >= SECOND.walk ? -6 : 1));
        }
        Joinery.stairwell(k.move(0, 0, -14).turn(2), -45, 0, 5, 0, 20, WALK, FIRST.walk, 78, SECOND.walk, LOFT, THIRD.walk);
        Joinery.adit(k.turn(1), -10, -6, 0, -36, -22, 6);
        Joinery.adit(k, 46, 49, 0, BACK - 6, -12, 6);
        Joinery.adit(k.turn(1), -3, 3, 20, -104, -44, 8);
        Joinery.adit(k.turn(1), -6, 0, WALK, -104, -44, 9);
        Joinery.adit(k.turn(1), -12, -7, FIRST.walk, -84, -44, 7);
        Joinery.adit(k.turn(1), -12, -7, SECOND.walk, -60, -44, 7);
        k.door("gate", 23, 0, -8, 34, 0, -8);
        k.door("city", 47, 0, BACK - 5, 47, 0, -30);
        k.place("gate", 32, 0, -8, Layer.INTERIOR).place("hall", 42, 0, -8, Layer.INTERIOR).place("city", 47, 0, -30, Layer.INTERIOR);
        k.way("gate", "hall", Layer.INTERIOR, 4, 5, false).way("hall", "city", Layer.INTERIOR, 3, 5, false).way("hall", "stair0", Layer.INTERIOR, 5, 7, false);
        k.place("gallery", 47, 20, -1, Layer.INTERIOR).way("gallery", "stair20", Layer.INTERIOR, 5, 7, false);
        k.place("walk", 47, WALK, -3, Layer.INTERIOR).way("walk", "stair44", Layer.INTERIOR, 5, 7, false);
        k.place("first", 86, FIRST.walk, -10, Layer.PARAPET).way("first", "stair64", Layer.INTERIOR, 5, 6, false);
        k.place("furnace", 42, 78, -8, Layer.INTERIOR).way("furnace", "stair78", Layer.INTERIOR, 5, 7, false);
        k.place("second", 56, SECOND.walk, -10, Layer.PARAPET).way("second", "stair92", Layer.INTERIOR, 5, 6, false);
        k.place("roof", 40, THIRD.walk, -10, Layer.PARAPET).way("roof", "stair" + THIRD.walk, Layer.PARAPET, 5, 4, false);
        k.place("loft", 42, LOFT, -9, Layer.INTERIOR).way("loft", "stair" + LOFT, Layer.INTERIOR, 5, 6, false);
    }

    /** The cold one is lower and has nothing on its ground but soot. */
    private static void chimney(Draft d, int top, boolean burning) {
        Plan out = new Plan(6, 4);
        Plan in = new Plan(3, 2);
        for (int i = 2; i >= 0; i--) {
            Joinery.tier(d, out.grow(i), 0, i == 0 ? top : 15 - 5 * i, Masonry.courses(-8));
        }
        for (int y = 16; y < top - 8; y += 8) {
            Joinery.ring(d, out.grow(1), in, y, y + 1, Masonry.of(BlockRole.TRIM));
        }
        Joinery.ring(d, out.grow(1), in, top - 3, top, Masonry.of(BlockRole.TRIM));
        Joinery.ring(d, out.grow(2), in, top - 1, top, Masonry.of(BlockRole.TRIM));
        Joinery.ring(d, out, in, top - 3, top, Masonry.of(BlockRole.PARAPET));
        d.carve(in.box(top - 5, top + 1), in.body());
        for (int i = 0; i < 4; i++) {
            d.turn(i).carve(new Box(-1, top - 13, 3, 1, top - 5, 9));
        }
        if (burning) {
            d.carve(new Box(-1, 10, 5, 1, top - 16, 9));
            d.fit(new Box(-1, 10, 4, 1, top - 16, 5), BlockRole.MOLTEN);
            d.carve(in.box(top - 14, top - 5), in.body());
            d.fit(in.box(top - 15, top - 14), (x, y, z) -> in.body().holds(x, y, z) ? d.cell(BlockRole.LAMP, BlockShape.FULL) : -1);
        }
    }

    // ---- Before it ------------------------------------------------------------------------------------

    private static void outerGate(Draft d) {
        d.mass(new Box(-46, -4, OUTER_BACK, 46, OUTER_WALK, OUTER), Masonry.courses(0));
        d.relief(BlackWork.emberArch(BlackWork.portal(BlackWork.rampart(-46, 46, OUTER_WALK, 6, 0, 1, false, 51, 0), HALF, SPRING, CROWN, 3), HALF, SPRING, CROWN, 4), OUTER);
        d.turn(2).relief(BlackWork.portal(BlackWork.rampart(-46, 46, OUTER_WALK, 6, 0, 1, true, 52, 0), HALF, SPRING, CROWN, 2), -OUTER_BACK);
        d.paint(new Box(-46, OUTER_WALK - 1, OUTER_BACK, 46, OUTER_WALK, OUTER), BlockRole.WALKWAY);
        for (int x : new int[]{-30, 29}) {
            // What the chains hang from, and what they carry
            d.mass(new Box(x - 2, OUTER_WALK - 5, OUTER, x + 3, OUTER_WALK - 1, OUTER + 9), (px, py, pz) -> OUTER_WALK - 5 + Math.max(0.0, pz - OUTER - 5.0) - py, Masonry.of(BlockRole.TRIM));
            Pageant.chain(d, x, OUTER_WALK - 5, 37, OUTER + 6);
            d.fit(new Box(x - 2, OUTER_WALK - 46, OUTER + 4, x + 3, OUTER_WALK - 42, OUTER + 9), BlockRole.CHAIN);
        }
        d.place("outer", 0, OUTER_WALK, OUTER - 8, Layer.PARAPET);
    }

    /** Over the court, from one row of slits to the other, on brackets of 45 degrees. */
    private static void bridges(Draft d) {
        int y = ROWS[2];
        for (int b = 0; b < BRIDGES.length; b++) {
            int z = BRIDGES[b];
            d.mass(new Box(-34, y - 14, z, 34, y, z + 5), (px, py, pz) -> Math.max(y - 3.0 - py, -1.0) <= 0.0 || Math.abs(px) - 20.0 >= y - 3.0 - py ? -1.0 : 1.0, Masonry.of(BlockRole.TRIM));
            d.mass(new Box(-34, y, z, 34, y + 2, z + 1), Masonry.of(BlockRole.PARAPET));
            d.mass(new Box(-34, y, z + 4, 34, y + 2, z + 5), Masonry.of(BlockRole.PARAPET));
            d.paint(new Box(-34, y - 1, z + 1, 34, y, z + 4), BlockRole.WALKWAY);
            d.place("bridge" + b, 0, y, z + 2, Layer.PARAPET);
        }
    }

    private static void road(Draft d) {
        Solid opening = Solid.hexVault(HALF, SPRING, CROWN);
        for (int i = 0; i < 2; i++) {
            Draft side = i == 0 ? d : d.mirror();
            side.move(HALF, 0, 0).turn(1).relief(BlackWork.passageWall(BACK, PORTAL - 8, SPRING));
            side.move(HALF, 0, 0).turn(1).relief(BlackWork.passageWall(OUTER_BACK + 4, OUTER - 4, SPRING));
        }
        d.carve(new Box(-HALF, 0, -60, HALF, CROWN, PORTAL + 3), opening);
        d.carve(new Box(-HALF, 0, PORTAL, HALF, 24, OUTER_BACK), Solid.all());
        d.carve(new Box(-HALF, 0, OUTER_BACK - 3, HALF, CROWN, 92), opening);
        d.paint(new Box(-HALF, -1, -60, HALF, 0, 92), BlockRole.ROAD);
        for (int i = 0; i < 2; i++) {
            Draft side = i == 0 ? d : d.mirror();
            side.paint(new Box(HALF - 2, -1, -60, HALF, 0, 92), BlockRole.CURB);
            side.paint(new Box(3, -1, -60, 5, 0, 92), BlockRole.RUT);
        }
        // Three portcullises, drawn up; their points show below the crown of the arch
        for (int z : new int[]{OUTER_BACK + 7, 4, BACK + 10}) {
            d.carve(new Box(-HALF - 2, 0, z, HALF + 2, CROWN + 4, z + 2));
            d.fit(new Box(-HALF - 2, 27, z, HALF + 2, CROWN + 4, z + 1), (x, y, zz) -> y < 30 && Math.floorMod(x, 4) != y - 27 && Math.floorMod(x, 4) != 30 - y && y < 29
                    ? -1 : Math.floorMod(y, 5) == 0 ? d.cell(BlockRole.TRIM, BlockShape.FULL) : d.cell(BlockRole.BARS, BlockShape.THIN_X));
        }
        d.lane("road", -HALF, -60, HALF, 92, 0, 6);
        d.place("road/south", 0, 0, 88, Layer.ROAD).place("road/court", 0, 0, 40, Layer.ROAD).place("road/keep", 0, 0, -8, Layer.ROAD)
                .place("road/north", 0, 0, -56, Layer.ROAD);
        d.way("road/south", "road/court", Layer.ROAD, ROAD, 12, true).way("road/court", "road/keep", Layer.ROAD, ROAD, 12, true)
                .way("road/keep", "road/north", Layer.ROAD, ROAD, 12, true);
    }

    private static void bastion(Draft t) {
        int lean = 6;
        int until = 36;
        for (int i = lean; i >= 0; i--) {
            int foot = (lean - i) * until / lean;
            Joinery.tier(t, BASTION.grow(i), i == lean ? -4 : foot, i == 0 ? BASTION_WALK : foot + until / lean, Masonry.courses(0));
        }
        int flat = BASTION.flat();
        ReliefSheet outside = BlackWork.bastionSide(flat, BASTION_WALK, 6, lean, until, 4, true, 55);
        ReliefSheet inside = BlackWork.bastionSide(flat, BASTION_WALK, 6, lean, until, 0, false, 56);
        ReliefSheet keep = BlackWork.bastionSide(flat, BASTION_WALK, 6, lean, until, 0, false, 59).rect(-1, 17, 1, BASTION_WALK - 12, -2, BlockRole.RECESS);
        Joinery.reliefs(t, BASTION, 0, new ReliefSheet[]{outside.scars(57), inside, keep, outside},
                BlackWork.bastionCorner(BASTION.cut() / 2, BASTION_WALK, 6, 4, until, 58));
        Pageant.banner(t, 0, BASTION_WALK - 6, 6, 34, BASTION.half() + 4, BASTION.half());
        t.paint(BASTION.box(BASTION_WALK - 1, BASTION_WALK), BASTION.body(), Masonry.of(BlockRole.WALKWAY));

        for (int y : new int[]{0, 16, 28, 40, OUTER_WALK}) {
            Joinery.room(t, new Box(-11, y, -2, 11, y + 8, 14));
        }
        Joinery.stairwell(t.move(0, 0, -2).turn(2), -3, 0, 5, 0, 16, 28, 40, OUTER_WALK, BASTION_WALK);
        Joinery.adit(t.turn(1), 2, 6, 0, 9, 40, 6);
        t.door("gate", -39, 0, 4, -20, 0, 4);
        t.place("gate", -36, 0, 4, Layer.INTERIOR).place("hall", -6, 0, 4, Layer.INTERIOR);
        t.way("gate", "hall", Layer.INTERIOR, 4, 5, false).way("hall", "stair0", Layer.INTERIOR, 4, 7, false);
        for (int y : ROWS) {
            // A walk behind the wall of the court, and slits every four blocks
            Joinery.adit(t, -28, -24, y, -15, 11, 6);
            Joinery.adit(t.turn(1), 2, 6, y, 9, 26, 6);
            for (int z = -9; z <= 9; z += 4) {
                t.carve(new Box(-40, y + 1, z, -27, y + 4, z + 1));
            }
            t.place("row" + y, -26, y, 4, Layer.INTERIOR).way("row" + y, "stair" + y, Layer.INTERIOR, 4, 5, false);
        }
        for (int z : BRIDGES) {
            Joinery.adit(t.turn(1), z + 1 - BZ, z + 4 - BZ, ROWS[2], 27, 34, 4);
        }
        // To the top of the outer gate
        Joinery.adit(t, -10, -5, OUTER_WALK, 12, 21, 7);
        Joinery.adit(t.turn(1), 16, 21, OUTER_WALK, 5, 36, 7);
        t.place("outer", -8, OUTER_WALK, 10, Layer.INTERIOR).way("outer", "stair56", Layer.INTERIOR, 5, 6, false);
        t.place("top", 0, BASTION_WALK, 6, Layer.PARAPET).way("top", "stair78", Layer.PARAPET, 5, 4, false);
    }
}
