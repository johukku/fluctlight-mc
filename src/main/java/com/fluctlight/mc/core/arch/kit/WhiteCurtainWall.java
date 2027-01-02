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
 * The long wall of the white nation: 20 blocks thick at its foot and 16 at the top, 46 high, with a walkway ten blocks
 * wide and a passage inside. One tower of 86 and the wall from there to the next one. South is the enemy.
 */
public final class WhiteCurtainWall {
    public static final int HEIGHT = WhiteWork.TOP;
    public static final int TOWER_HEIGHT = 86;
    /** From the middle of the tower to the end of this piece. */
    public static final int EAST = 212;
    public static final int WEST = -44;

    private static final int WALK = WhiteWork.WALK;
    private static final int TERRACE = 49;
    private static final int GALLERY = 16;
    private static final int HALF = 8;
    private static final int HALF_TOWER = 20;
    private static final Plan TOWER = new Plan(HALF_TOWER, 12);
    /** From tower to tower on a long wall. */
    public static final int PITCH = 192;

    private WhiteCurtainWall() {
    }

    public static ArchBlueprint draw() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        wall(d.named("east"), 20, EAST, true);
        wall(d.named("west"), WEST, -20, false);
        Joinery.toothing(d.move(EAST, 0, 0).turn(3), -18, 18, WALK - 2, GALLERY);
        Joinery.toothing(d.move(WEST, 0, 0).turn(1), -18, 18, WALK - 2, GALLERY);
        tower(d, false);
        d.way("/east/walk/end", "/tower/walk", Layer.PARAPET, 6, 5, true).way("/west/walk/end", "/tower/walk", Layer.PARAPET, 6, 5, true);
        d.way("/east/gallery/end", "/tower/gallery", Layer.INTERIOR, 5, 4, false).way("/west/gallery/end", "/tower/gallery", Layer.INTERIOR, 5, 4, false);
        d.front(new Front(true, 0, 20, WEST, EAST, 0, 3, 0, 0));
        d.entry(0, 0, -28).entry(0, 0, 28);
        return d.finish("WhiteCurtainWall", new Box(WEST, -4, -26, EAST, TOWER_HEIGHT, 26), Site.flat(0), Side.SOUTH,
                new int[]{20, EAST, 0, HEIGHT}, new Approach(200.0, 1.62, 30.0, 0.0, 30.0));
    }

    /**
     * A long wall toward positive x that begins at x = 0, where it meets the flank of something built like it, and ends
     * in a tower that nothing leads out of again.
     *
     * @param length     so far at most
     * @param firstTower where the middle of the first tower is; from there on there is one every {@link #PITCH} blocks
     */
    public static void line(Draft d, int length, int firstTower) {
        int from = 0;
        String before = null;
        int n = 0;
        for (int at = firstTower; at + HALF_TOWER <= length; n++) {
            int next = at + PITCH;
            boolean last = next + HALF_TOWER > length;
            if (last && length - HALF_TOWER - at >= PITCH / 2) {
                next = length - HALF_TOWER;
                last = false;
            }
            Draft part = d.named("wall" + n);
            wall(part, from, at - HALF_TOWER, true, from == 0 ? 0 : from + 4, at - HALF_TOWER - 4);
            tower(d.named("t" + n).move(at, 0, 0), last);
            if (before != null) {
                d.way("wall" + n + "/walk/end", before + "/tower/walk", Layer.PARAPET, 6, 5, true);
                d.way("wall" + n + "/gallery/end", before + "/tower/gallery", Layer.INTERIOR, 5, 4, false);
            }
            d.way("wall" + n + "/walk/far", "t" + n + "/tower/walk", Layer.PARAPET, 6, 5, true);
            d.way("wall" + n + "/gallery/far", "t" + n + "/tower/gallery", Layer.INTERIOR, 5, 4, false);
            before = "t" + n;
            from = at + HALF_TOWER;
            if (last) {
                return;
            }
            at = next;
        }
        throw new IllegalArgumentException("no room for a tower on a wall of " + length);
    }

    /** Between two heights along x; the walkway, the passage and the relief of both sides. */
    static void wall(Draft d, int x0, int x1, boolean eastward) {
        wall(d, x0, x1, eastward, eastward ? x0 + 4 : x0, eastward ? x1 : x1 - 4);
    }

    /**
     * @param open0 where the walkway comes out of the tower at one end...
     * @param open1 ...and where it goes into one at the other
     */
    static void wall(Draft d, int x0, int x1, boolean eastward, int open0, int open1) {
        d.mass(new Box(x0, -4, -HALF, x1, WALK, HALF), Masonry.courses(0));
        d.relief(WhiteWork.curtain(x0, x1, true, false, 11), HALF);
        d.turn(2).relief(WhiteWork.curtain(-x1, -x0, false, true, 29), HALF);
        d.paint(new Box(x0, WALK - 1, -HALF, x1, WALK, HALF), BlockRole.WALKWAY);
        // Passage, and the windows to either side of every post
        Joinery.passage(d.turn(1), -4, 1, GALLERY, -x1, -x0, 6);
        for (int c = WhiteWork.firstBay(x0, x1); c + WhiteWork.BAY / 2 <= x1; c += WhiteWork.BAY) {
            for (int side = -1; side <= 1; side += 2) {
                int x = side < 0 ? c - 4 : c + 3;
                d.carve(new Box(x, GALLERY + 1, 0, x + 1, GALLERY + 5, HALF + 1));
                d.carve(new Box(x, GALLERY + 1, -HALF - 1, x + 1, GALLERY + 5, -3));
            }
            if (c >= open0 && c < open1) {
                d.fit(new Box(c, WALK + 3, HALF, c + 1, WALK + 4, HALF + 1), BlockRole.LAMP);
            }
        }
        // Three steps up to the merlons
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                d.fit(new Box(open0, WALK, 5 + i, open1, WALK + i, 6 + i), BlockRole.STEP);
            }
            d.fit(new Box(open0, WALK + i, 5 + i, open1, WALK + i + 1, 6 + i), BlockRole.STEP, BlockShape.STAIR_SOUTH);
        }
        int near = eastward ? open0 + 1 : open1 - 2;
        int far = eastward ? x1 - 5 : x0 + 4;
        d.place("walk/end", near, WALK, 0, Layer.PARAPET).place("walk/far", far, WALK, 0, Layer.PARAPET);
        d.way("walk/end", "walk/far", Layer.PARAPET, 10, 8, true);
        d.place("gallery/end", near, GALLERY, -2, Layer.INTERIOR).place("gallery/far", far, GALLERY, -2, Layer.INTERIOR);
        d.way("gallery/end", "gallery/far", Layer.INTERIOR, 5, 4, false);
        d.lane("walk", open0, -5, open1, 5, WALK, 6);
    }

    /** @param last whether nothing goes on toward positive x */
    private static void tower(Draft d, boolean last) {
        Draft t = d.named("tower");
        Joinery.tier(t, TOWER.grow(2), -4, 6, Masonry.courses(0));
        Joinery.tier(t, TOWER, 6, TERRACE, Masonry.courses(0));
        ReliefSheet flank = WhiteWork.towerFlank(TOWER.flat(), TERRACE, 37);
        Joinery.reliefs(t, TOWER, 0, new ReliefSheet[]{WhiteWork.towerSide(TOWER.flat(), TERRACE, 5, false, 41), flank,
                WhiteWork.towerSide(TOWER.flat(), TERRACE, 2, true, 42), last ? WhiteWork.towerSide(TOWER.flat(), TERRACE, 2, false, 44) : flank}, WhiteWork.towerCorner(TOWER.cut() / 2, TERRACE, 43));
        t.paint(TOWER.box(TERRACE - 1, TERRACE), BlockRole.WALKWAY);

        // The lantern stands over the stairs, and so not in the middle
        Draft l = t.move(-2, TERRACE, -9);
        Plan lantern = new Plan(8, 4);
        Plan inside = new Plan(6, 4);
        Joinery.ring(l, lantern, inside, 0, 6, Masonry.of(BlockRole.ASHLAR));
        Joinery.ring(l, lantern.grow(1), new Plan(0, 0), 5, 6, Masonry.of(BlockRole.TRIM));
        Pageant.spire(l, 0, 0, 6, TOWER_HEIGHT - TERRACE - 10, 9.9, 0.5, BlockRole.ROOF);
        WhiteWork.turret(t.move(14, TERRACE + 1, 14), 3, 15);
        WhiteWork.turret(t.move(-14, TERRACE + 1, 14), 3, 15);
        Pageant.banner(t, 0, TERRACE - 6, 4, 26, 22, 20);
        for (int i = 0; i < 4; i++) {
            Joinery.passage(l.turn(i), -3, 3, 1, 5, 10, 4);
        }
        l.carve(new Box(-3, 0, 5, 3, 1, 10));
        l.fit(new Box(-1, 4, -1, 1, 5, 1), BlockRole.LAMP);

        // Rooms on three floors, and the walkway goes straight through
        Joinery.room(t, new Box(-11, 0, -5, 11, 8, 10));
        Joinery.room(t, new Box(-11, GALLERY, -5, 11, GALLERY + 8, 10));
        Joinery.passage(t.turn(1), -4, 1, GALLERY, last ? -11 : -24, 24, 6);
        Joinery.passage(t.turn(1), -5, 5, WALK, last ? -12 : -26, 26, 7);
        Joinery.stairwell(t.move(0, 0, -5).turn(2), -1, 0, 5, 0, GALLERY, WALK, TERRACE);
        // The door is on the side of the friends
        Joinery.passage(t, 4, 8, 0, -26, -5, 5);
        t.door("door", 6, 0, -24, 6, 0, -12);
        t.place("room", 6, 0, 2, Layer.INTERIOR).place("door", 6, 0, -12, Layer.INTERIOR).way("door", "room", Layer.INTERIOR, 4, 3, false);
        t.place("gallery", 6, GALLERY, 0, Layer.INTERIOR).place("walk", 0, WALK, 0, Layer.PARAPET).place("terrace", 0, TERRACE, 4, Layer.PARAPET);
        t.way("room", "stair0", Layer.INTERIOR, 5, 7, false).way("gallery", "stair16", Layer.INTERIOR, 5, 7, false);
        t.way("walk", "stair37", Layer.INTERIOR, 5, 3, false).way("terrace", "stair49", Layer.PARAPET, 5, 3, false);
        t.lane("walk", -24, -3, last ? 11 : 24, 3, WALK, 5);
    }
}
