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
import com.fluctlight.mc.core.arch.kit.Joinery.Plan;

/**
 * The long wall of the black nation: 26 blocks thick at its foot and 18 at the top, 52 high. Inside runs a vaulted
 * gallery six blocks wide, high enough for a rider. One tower of 62 with horns of twenty more, and the wall to the next
 * one. South is the enemy.
 */
public final class BlackCurtainWall {
    public static final int HEIGHT = BlackWork.TOP;
    /** With the horns. */
    public static final int TOWER_HEIGHT = 82;
    public static final int EAST = 214;
    public static final int WEST = -46;

    private static final int WALK = BlackWork.WALK;
    private static final int TERRACE = 56;
    private static final int BATTLEMENT = 62;
    private static final int HORN = TOWER_HEIGHT - BATTLEMENT;
    /** From one tower of a long line to the next. */
    private static final int PITCH = 192;
    private static final int GALLERY = 20;
    private static final int HALF = 9;
    private static final Plan TOWER = new Plan(22, 8);

    private BlackCurtainWall() {
    }

    public static ArchBlueprint draw() {
        Draft d = new Draft(ArchStyle.ORDVARG);
        wall(d.named("east"), 22, EAST, true);
        wall(d.named("west"), WEST, -22, false);
        joint(d, EAST, true);
        joint(d, WEST, false);
        tower(d, true, true);
        d.way("/east/walk/end", "/tower/walk", Layer.PARAPET, 6, 5, true).way("/west/walk/end", "/tower/walk", Layer.PARAPET, 6, 5, true);
        d.way("/east/gallery/end", "/tower/gallery", Layer.INTERIOR, 6, 5, true).way("/west/gallery/end", "/tower/gallery", Layer.INTERIOR, 6, 5, true);
        d.front(new Front(true, 0, 24, WEST, EAST, 0, 3, 0, 0));
        d.entry(0, 0, -30).entry(0, 0, 30);
        return d.finish("BlackCurtainWall", new Box(WEST, -4, -28, EAST, TOWER_HEIGHT, 28), Site.flat(0), Side.SOUTH,
                new int[]{22, EAST, 0, HEIGHT}, new Approach(200.0, 1.62, 32.0, 0.0, 32.0));
    }

    /**
     * The wall as it stands in the world: from x = 0, where it runs on from the flank of the gate in the same plane, to
     * the given length. Its places are called w0/walk/end, w0/walk/far, w0/gallery/end, t0/tower/walk and so on, after
     * the name of the draft; w0/walk/end and w0/gallery/end are the ones to join to the gate.
     *
     * @param firstTower where the middle of the first tower is; one more stands every 192 blocks as long as there is room
     */
    public static void line(Draft d, int length, int firstTower) {
        int from = 0;
        int n = 0;
        for (int at = firstTower; at + TOWER.half() + 4 <= length; at += PITCH) {
            wall(d.named("w" + n), from, at - TOWER.half(), true, from == 0 ? 0 : from + 5, at - TOWER.half());
            from = at + TOWER.half();
            n++;
        }
        boolean further = length - from >= BlackWork.BAY;
        if (further) {
            wall(d.named("w" + n), from, length, true, from == 0 ? 0 : from + 5, length - 2, length - 4);
            end(d.move(length, 0, 0).turn(3));
        }
        for (int i = 0; i < n; i++) {
            tower(d.named("t" + i).move(firstTower + i * PITCH, 0, 0), true, i < n - 1 || further);
            for (String way : new String[]{"walk", "gallery"}) {
                Layer layer = way.equals("walk") ? Layer.PARAPET : Layer.INTERIOR;
                d.way("w" + i + "/" + way + "/far", "t" + i + "/tower/" + way, layer, 6, 5, true);
                if (i < n - 1 || further) {
                    d.way("t" + i + "/tower/" + way, "w" + (i + 1) + "/" + way + "/end", layer, 6, 5, true);
                }
            }
        }
    }

    /** Where nobody has built on: a face like any other, and teeth across the walkway. */
    private static void end(Draft d) {
        ReliefSheet s = ReliefSheet.masonry(-HALF, HALF, HEIGHT);
        BlackWork.fin(s, -HALF, 3 - HALF, 38, 2);
        BlackWork.fin(s, HALF - 3, HALF, 38, 2);
        BlackWork.slot(s, 0, 2, 15, 35, 1);
        BlackWork.fin(s, -2, 2, 12, 2);
        s.raise(-HALF, 0, HALF, ReliefSheet.PLINTH, 1, null);
        BlackWork.crown(s, -HALF, HALF, WALK, 3);
        BlackWork.merlons(s, -HALF, HALF, WALK, 49, HEIGHT, 3);
        d.relief(s.rain(77));
    }

    /** Stones that wait for the next piece of wall. */
    static void joint(Draft d, int x, boolean eastward) {
        Joinery.toothing(eastward ? d.move(x, 0, 0).turn(3) : d.move(x, 0, 0).turn(1), -21, 21, WALK - 2, GALLERY);
    }

    static void wall(Draft d, int x0, int x1, boolean eastward) {
        wall(d, x0, x1, eastward, eastward ? x0 + 5 : x0, eastward ? x1 : x1 - 5);
    }

    /**
     * @param open0 where the walkway comes out of the tower at one end...
     * @param open1 ...and where it goes into one at the other
     */
    static void wall(Draft d, int x0, int x1, boolean eastward, int open0, int open1) {
        wall(d, x0, x1, eastward, open0, open1, x1);
    }

    /** @param dug how far east the gallery goes */
    private static void wall(Draft d, int x0, int x1, boolean eastward, int open0, int open1, int dug) {
        d.mass(new Box(x0, -4, -HALF, x1, WALK, HALF), Masonry.courses(0));
        d.relief(BlackWork.curtain(x0, x1, true, false, 13), HALF);
        d.turn(2).relief(BlackWork.curtain(-x1, -x0, false, true, 31), HALF);
        d.paint(new Box(x0, WALK - 1, -HALF, x1, WALK, HALF), BlockRole.WALKWAY);
        gallery(d, x0, dug);
        for (int c = BlackWork.firstBay(x0, x1); c + BlackWork.BAY / 2 <= x1; c += BlackWork.BAY) {
            // One can see out of the middle slot of every bay, and the gallery is lit from there
            d.carve(new Box(c - 1, GALLERY + 1, 3, c + 1, GALLERY + 4, HALF + 2));
            if (c + 11 >= open0 && c + 12 < open1) {
                d.fit(new Box(c + 11, WALK + 2, HALF, c + 12, WALK + 3, HALF + 1), BlockRole.LAMP);
            }
        }
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                d.fit(new Box(open0, WALK, 6 + i, open1, WALK + i, 7 + i), BlockRole.STEP);
            }
            d.fit(new Box(open0, WALK + i, 6 + i, open1, WALK + i + 1, 7 + i), BlockRole.STEP, BlockShape.STAIR_SOUTH);
        }
        int near = eastward ? open0 + 1 : open1 - 2;
        int far = eastward ? Math.min(x1, dug) - 5 : x0 + 4;
        d.place("walk/end", near, WALK, 0, Layer.PARAPET).place("walk/far", far, WALK, 0, Layer.PARAPET);
        d.way("walk/end", "walk/far", Layer.PARAPET, 12, 8, true);
        d.place("gallery/end", near, GALLERY, 0, Layer.INTERIOR).place("gallery/far", far, GALLERY, 0, Layer.INTERIOR);
        d.way("gallery/end", "gallery/far", Layer.INTERIOR, 6, 6, true);
        d.lane("walk", open0, -6, open1, 6, WALK, 6);
        d.lane("gallery", open0, -2, Math.min(open1, dug), 2, GALLERY, 6);
    }

    /** Ribs every eight blocks, and two worn lines where the ammunition carts run. */
    private static void gallery(Draft d, int x0, int x1) {
        Draft along = d.turn(1);
        Joinery.adit(along, -3, 3, GALLERY, -x1, -x0, 8);
        for (int x = Math.floorDiv(x0, 8) * 8 + 4; x < x1; x += 8) {
            d.fit(new Box(x, GALLERY + 7, -1, x + 1, GALLERY + 8, 1), BlockRole.TRIM);
            if (Math.floorMod(x, 16) == 4) {
                d.fit(new Box(x, GALLERY + 7, -1, x + 1, GALLERY + 8, 1), BlockRole.LAMP);
            }
        }
        d.paint(new Box(x0, GALLERY - 1, -2, x1, GALLERY, -1), BlockRole.RUT);
        d.paint(new Box(x0, GALLERY - 1, 1, x1, GALLERY, 2), BlockRole.RUT);
    }

    /** @param west whether the wall goes on to that side, and so for the other */
    private static void tower(Draft d, boolean west, boolean east) {
        Draft t = d.named("tower");
        for (int i = BlackWork.LEAN; i >= 0; i--) {
            int step = BlackWork.STRAIGHT / BlackWork.LEAN;
            int foot = (BlackWork.LEAN - i) * step;
            Joinery.tier(t, TOWER.grow(i), i == BlackWork.LEAN ? -4 : foot, i == 0 ? TERRACE : foot + step, Masonry.courses(0));
        }
        int flat = TOWER.flat();
        int parapet = BATTLEMENT - TERRACE;
        ReliefSheet flank = BlackWork.towerFlank(flat, TERRACE, parapet, 37);
        ReliefSheet last = BlackWork.towerSide(flat, TERRACE, parapet, 2, false, 44);
        Joinery.reliefs(t, TOWER, 0, new ReliefSheet[]{BlackWork.towerSide(flat, TERRACE, parapet, 5, false, 41), west ? flank : last,
                BlackWork.towerSide(flat, TERRACE, parapet, 2, true, 42), east ? flank : last}, BlackWork.towerCorner(TOWER.cut() / 2, TERRACE, parapet, 43));
        t.paint(TOWER.box(TERRACE - 1, TERRACE), BlockRole.WALKWAY);
        for (int i = 0; i < 4; i++) {
            BlackWork.horn(t.turn(i).move(TOWER.half() - TOWER.cut() / 2, 0, TOWER.half() - TOWER.cut() / 2), TERRACE, BATTLEMENT - TERRACE + HORN, 3.0);
        }
        Pageant.banner(t, 0, TERRACE - 5, 5, 30, TOWER.half() + 4, TOWER.half());

        Joinery.room(t, new Box(-12, 0, -6, 12, 9, 12));
        Joinery.room(t, new Box(-12, GALLERY, -6, 12, GALLERY + 9, 12));
        Joinery.adit(t.turn(1), -3, 3, GALLERY, east ? -27 : -12, west ? 27 : 12, 8);
        Joinery.adit(t.turn(1), -6, 6, WALK, east ? -28 : -12, west ? 28 : 12, 9);
        Joinery.stairwell(t.move(0, 0, -6).turn(2), -1, 0, 5, 0, GALLERY, WALK, TERRACE);
        Joinery.adit(t, 4, 8, 0, -28, -6, 5);
        t.door("door", 6, 0, -27, 6, 0, -14);
        t.place("room", 6, 0, 2, Layer.INTERIOR).place("door", 6, 0, -14, Layer.INTERIOR).way("door", "room", Layer.INTERIOR, 4, 3, false);
        t.place("gallery", 6, GALLERY, 0, Layer.INTERIOR).place("walk", 0, WALK, 0, Layer.PARAPET).place("terrace", 0, TERRACE, 6, Layer.PARAPET);
        t.way("room", "stair0", Layer.INTERIOR, 5, 7, false).way("gallery", "stair20", Layer.INTERIOR, 5, 7, false);
        t.way("walk", "stair44", Layer.INTERIOR, 5, 3, false).way("terrace", "stair56", Layer.PARAPET, 5, 3, false);
        t.lane("walk", west ? -27 : -12, -3, east ? 27 : 12, 3, WALK, 6);
    }
}
