package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.village.VillageCloth;

/**
 * The gate of the black nation where it meets the same street. A square tower full of chain stands back on one side and
 * smokes, a forge comes forward in two steps on the other, and the way between them goes through a deep pointed arch
 * with a line of fire around it. It is no mirror of the white one: every room, stair and roof lies elsewhere.
 *
 * The front looks south; (0, 0, 0) is the middle of the way through, and the land behind is north.
 */
public final class CompactBlackGatehouse {
    public static final String NAME = "CompactBlackGatehouse";
    public static final Box BOUNDS = new Box(-31, -6, -23, 28, 42, 5);
    /** The ground under the gate itself. */
    static final Box LOT = new Box(-18, -6, -22, 16, 42, 5);
    static final int HEADROOM = 7;
    private static final int UP = 6;
    private static final int TOP = 12;
    private static final int BACK = -19;
    private static final int FACE = -5;
    private static final Side N = Side.NORTH;
    private static final Side E = Side.EAST;
    private static final Side S = Side.SOUTH;
    private static final Side W = Side.WEST;

    private CompactBlackGatehouse() {
    }

    public static Works draw() {
        Works.Ledger ledger = new Works.Ledger();
        Draft d = new Draft(ArchStyle.ORDVARG);
        raise(new Craft(d, VillageCloth.of(5, 0), ledger));
        d.entry(0, 0, 3).entry(0, 0, -22);
        ArchBlueprint plan = d.finish(NAME, BOUNDS, Site.flat(0), S, new int[]{-17, 15, 0, 26}, new ArchBlueprint.Approach(0.5, 1.62, 60.5, 0.5, 0.0));
        return Works.of(plan, LOT, 0.0, ledger);
    }

    static void raise(Craft at) {
        Craft c = at.in(ArchStyle.ORDVARG);
        c.paint(-17, -1, -22, 14, -1, 4, (x, y, z) -> Math.abs(x) > 4 ? Math.abs(x) == 5 ? BlockRole.CURB : BlockRole.WALKWAY : Math.abs(x) == 2 ? BlockRole.RUT : BlockRole.ROAD);
        tower(c);
        wing(c);
        middle(c);
        stairs(c);
        Stonework.wing(c.move(15, 0, -9), 12, 9, 3);
        Stonework.wing(c.at(-18, 0, -11, N), 12, 11, 3);
        weights(c.under("weights"));
        forge(c.under("forge"));
        mapRoom(c.under("map room"));
        bunks(c.under("bunks"));
        winch(c.under("winch"));
        ways(c);
    }

    // ---- The tower that smokes ------------------------------------------------------------------------

    /** x from -17 to -8, z from -12 to -3. */
    private static void tower(Craft c) {
        int top = 28;
        c.set(BlockRole.ASHLAR, -17, -3, -12, -8, top - 1, -3);
        Craft front = c.move(-17, 0, -3);
        Craft west = c.at(-17, 0, -12, W);
        Craft north = c.at(-8, 0, -12, N);
        Craft east = c.at(-8, 0, -3, E);
        Stonework.wall(front, 10, 0, top - 1, 0, 9);
        Stonework.wall(west, 10, 0, top - 1, 9);
        Stonework.wall(north, 10, 0, top - 1, 9);
        Stonework.wall(east, 10, 0, top - 1);
        // Slits with fire behind them, each higher than the last, as the stair inside would climb
        for (int i = 0; i < 4; i++) {
            slit(front, i % 2 == 0 ? 2 : 7, 3 + 6 * i, i > 0);
            slit(west, 3 + i % 2 * 3, 5 + 6 * i, i > 0);
            slit(north, 6 - i % 2 * 3, 8 + 5 * i, true);
        }
        slit(east, 5, 20, true);
        slit(east, 2, 24, true);
        Stonework.banner(front, 4, 1, 21, 13, true);
        Craft[] crowns = {front, west, north, east};
        for (Craft f : crowns) {
            Stonework.battlement(f.move(0, 0, 0), 10, top);
            f.set(BlockRole.TRIM, BlockShape.EAVE_NORTH, 0, top - 2, 1, 9, top - 2, 1);
            for (int x = 1; x < 9; x += 3) {
                f.set(BlockRole.TRIM, x, top - 3, 1, x, top - 1, 1);
            }
        }
        int ridge = Roof.lay(c, Roof.HIP, BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, -17, -12, -8, -3, top, false, false, true);
        // Two flues of unequal height, and below the taller one all the fires of the gate
        c.set(BlockRole.TRIM, -15, top, -10, -12, 34, -7).set(BlockRole.ASHLAR, -14, 35, -10, -12, 37, -8);
        for (int y = top + 2; y < 35; y += 3) {
            c.set(BlockRole.BELT, -15, y, -10, -12, y, -7);
        }
        c.set(BlockRole.RECESS, -14, 38, -10, -12, 38, -8).set(BlockRole.MOLTEN, -13, 38, -9);
        for (int x = -14; x <= -12; x += 2) {
            for (int z = -10; z <= -8; z += 2) {
                c.set(BlockRole.TRIM, x, 39, z);
            }
        }
        c.put(FixtureKind.CAMPFIRE, -13, 39, -9);
        c.set(BlockRole.TRIM, -10, top, -6, -9, 33, -5).set(BlockRole.MOLTEN, -10, 32, -4, -9, 32, -4).put(FixtureKind.CAMPFIRE, -9, 34, -5).put(FixtureKind.CAMPFIRE, -10, 34, -6);
        for (Side side : new Side[]{S, E}) {
            Craft f = side == S ? c.move(-15, 30, -7) : c.at(-12, 30, -7, E);
            f.set(BlockRole.MOLTEN, 1, 0, 0, 2, 2, 0).set(BlockRole.BARS, BlockShape.THIN_X, 1, 0, 1, 2, 2, 1);
        }
        c.house("winch tower", -17, -12, -8, -3, Math.max(ridge, 38), true);
    }

    /** One block wide, three tall, and it widens where the archer stands. */
    private static void slit(Craft f, int x, int y, boolean lit) {
        f.set(BlockRole.TRIM, x - 1, y - 1, 0, x + 1, y + 3, 0);
        if (lit) {
            f.set(BlockRole.GLASS, x, y, 0, x, y + 2, 0).set(BlockRole.RECESS, x, y, -1, x, y + 2, -1).set(BlockRole.LAMP, x, y + 1, -1);
        } else {
            f.set(BlockRole.BARS, BlockShape.THIN_X, x, y, 0, x, y + 2, 0);
        }
        f.set(BlockRole.TRIM, BlockShape.EAVE_NORTH, x - 1, y - 1, 1, x + 1, y - 1, 1);
    }

    // ---- The forge, and the watch above it ------------------------------------------------------------

    /** x from 5 to 14: in front twelve blocks high, behind that eighteen and a roof. */
    private static void wing(Craft c) {
        c.set(BlockRole.ASHLAR, 5, -3, BACK, 14, 11, 1).set(BlockRole.ASHLAR, 5, 12, BACK, 14, 17, -8);
        Craft front = c.move(5, 0, 1);
        Stonework.wall(front, 10, 0, 11, 0, 9);
        Stonework.wall(c.at(5, 0, -4, W), 6, 0, 11, 5);
        Stonework.wall(c.at(14, 0, 1, E), 21, 0, 11, 0, 7, 20);
        Stonework.wall(c.at(14, 0, BACK, N), 10, 0, 17, 0, 9);
        Craft upper = c.move(5, 0, -8);
        Stonework.wall(upper, 10, 12, 17);
        // The lower step carries a platform for a beacon
        Stonework.battlement(front, 10, 12);
        Stonework.battlement(c.at(14, 0, 1, E), 9, 12);
        c.set(BlockRole.TRIM, 8, 12, -4, 11, 12, -1).set(BlockRole.MOLTEN, 9, 13, -3, 10, 13, -2);
        for (int x : new int[]{8, 11}) {
            for (int z : new int[]{-4, -1}) {
                c.set(BlockRole.TRIM, x, 13, z, x, 15, z);
            }
        }
        c.set(BlockRole.BARS, BlockShape.THIN_X, 9, 13, -1, 10, 13, -1).set(BlockRole.BARS, BlockShape.THIN_X, 9, 13, -4, 10, 13, -4).set(BlockRole.BARS, BlockShape.THIN_Z, 8, 13, -3, 8, 13, -2).set(BlockRole.BARS, BlockShape.THIN_Z, 11, 13, -3, 11, 13, -2);
        c.set(BlockRole.TRIM, 8, 16, -4, 11, 16, -1).set(BlockRole.ACCENT, 9, 17, -3, 10, 17, -2);
        // What looks toward the bridge
        slit(front, 2, 2, false);
        slit(front, 7, 2, false);
        slit(front, 2, 8, false);
        slit(front, 7, 8, false);
        Stonework.banner(front, 4, 0, 10, 8, true);
        front.set(BlockRole.CLOTH, 5, 3, 1, 5, 10, 1).set(BlockRole.CLOTH_MARK, 5, 10, 1).set(BlockRole.CLOTH_DEEP, 5, 6, 1).set(BlockRole.CLOTH_DEEP, 5, 8, 1);
        for (int u : new int[]{2, 5, 11, 17}) {
            slit(c.at(14, 0, 1, E), u, 7, false);
        }
        for (int u : new int[]{11, 17}) {
            slit(c.at(14, 0, 1, E), u, 13, true);
        }
        slit(c.at(14, 0, 1, E), 4, 2, false);
        slit(c.at(14, 0, 1, E), 18, 2, false);
        for (int x : new int[]{3, 6}) {
            slit(c.at(14, 0, BACK, N), x, 7, false);
            slit(c.at(14, 0, BACK, N), x, 13, true);
            slit(c.move(5, 0, -8), x, 14, true);
        }
        int top = Roof.lay(c, (w, e, n, s) -> Math.min(7, Math.min(Math.min(w, e), Math.min(n, s)) * 3 / 2), BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, 4, BACK - 1, 15, -7, 18, false, false, true);
        c.house("forge", 5, BACK, 14, 1, top, true);
        // The flue of the hearth comes out beside the roof
        c.set(BlockRole.TRIM, 12, 12, -13, 14, 26, -11).set(BlockRole.BELT, 12, 20, -13, 14, 20, -11).set(BlockRole.RECESS, 12, 27, -13, 14, 27, -11).put(FixtureKind.CAMPFIRE, 13, 28, -12);
    }

    // ---- Above the road -------------------------------------------------------------------------------

    private static void middle(Craft c) {
        int top = 18;
        c.set(BlockRole.ASHLAR, -7, -3, BACK, 4, top - 1, FACE).set(BlockRole.ASHLAR, -8, -3, BACK, -8, top - 1, -13).set(BlockRole.ASHLAR, 5, 12, -8, 5, top - 1, FACE);
        Craft f = c.move(-7, 0, FACE);
        Stonework.wall(f, 12, 0, top - 1);
        Craft rear = c.at(4, 0, BACK, N);
        Stonework.wall(rear, 13, 0, top - 1, 12);
        Stonework.wall(c.at(-8, 0, BACK, W), 7, 0, top - 1);
        Stonework.Curve curve = Stonework.pointed(4, 4, 11);
        Craft mouth = c.move(0, 0, FACE);
        Craft yard = c.at(0, 0, BACK, N);
        Stonework.tunnel(mouth, 0, 4, curve, 7, FACE - BACK + 2);
        Stonework.frame(mouth, 0, 4, curve, 1, BlockRole.TRIM, BlockRole.ACCENT);
        Stonework.frame(yard, 0, 4, curve, 1, BlockRole.TRIM, BlockRole.ACCENT);
        // A line of fire around it, out of everybody's reach
        for (int dx = -5; dx <= 5; dx++) {
            int y = curve.top(Math.min(4, Math.abs(dx))) + (Math.abs(dx) == 5 ? 0 : 1);
            int high = curve.top(Math.max(0, Math.min(4, Math.abs(dx) - 1))) + 1;
            if (dx < 5) {
                mouth.set(BlockRole.MOLTEN, dx, y, 1, dx, Math.max(y, high), 1);
            } else {
                // Somebody sleeps behind this end of it
                mouth.set(BlockRole.ACCENT, dx, y, 1, dx, high, 1);
            }
        }
        // Teeth of the gate, drawn up as far as they go
        for (int dx = -3; dx <= 3; dx++) {
            c.set(BlockRole.BARS, BlockShape.THIN_X, dx, 8, FACE - 2, dx, Math.max(8, curve.top(dx) - 1), FACE - 2);
            c.set(BlockRole.BARS, BlockShape.THIN_X, dx, 8, BACK + 2, dx, Math.max(8, curve.top(dx) - 1), BACK + 2);
        }
        for (int z = FACE - 4; z > BACK + 2; z -= 3) {
            for (int dx = -4; dx <= 4; dx++) {
                c.set(BlockRole.TRIM, dx, curve.top(dx), z);
            }
            c.set(BlockRole.TRIM, -5, 0, z, -5, 4, z).set(BlockRole.TRIM, 5, 0, z, 5, 4, z);
            c.put(FixtureKind.WALL_TORCH, -4, 3, z, E).put(FixtureKind.WALL_TORCH, 4, 3, z, W);
        }
        for (int z : new int[]{-10, -16}) {
            Stonework.banner(c.at(-5, 0, z, E), 0, 0, 4, 3, true);
        }
        // The small door for whoever comes late
        c.clear(-7, 0, BACK - 1, -6, 2, 4);
        c.set(BlockRole.TRIM, -6, 3, FACE, -7, 4, FACE).set(BlockRole.ACCENT, -7, 4, FACE, -6, 4, FACE);
        c.set(BlockRole.TRIM, BlockShape.EAVE_WEST, -7, 2, FACE).set(BlockRole.TRIM, BlockShape.EAVE_EAST, -6, 2, FACE);
        for (int z : new int[]{-8, -13, -17}) {
            c.put(FixtureKind.WALL_TORCH, -6, 2, z, W);
        }
        for (int z : new int[]{-9, -15}) {
            c.set(BlockRole.TRIM, -8, 0, z, -8, 3, z);
        }
        c.set(BlockRole.LAMP, -8, 2, -11).set(BlockRole.ACCENT, -8, 1, -11);
        // Above the arch somebody looks out through four eyes
        for (int x : new int[]{2, 10}) {
            slit(f, x, 13, false);
        }
        slit(f, 5, 14, false);
        slit(f, 8, 14, false);
        for (int x : new int[]{3, 6, 9}) {
            slit(rear, x, 13, false);
        }
        Stonework.battlement(f.move(1, 0, 0), 11, top);
        for (int x = 1; x < 12; x += 2) {
            f.set(BlockRole.TRIM, BlockShape.EAVE_NORTH, x, top - 2, 1);
        }
        int roof = Roof.lay(c, Roof.EAVES, BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, -7, BACK - 1, 3, FACE - 1, top, false, false, false);
        c.house("middle", -7, BACK, 4, FACE, roof, false);
    }

    /** Iron and steps in the yard behind the tower: up along its back, around the corner, and over the small door. */
    private static void stairs(Craft c) {
        c.steps(BlockRole.STEP, null, -17, 0, -20, 0, 1, UP, 2);
        c.set(BlockRole.WALKWAY, -17, UP - 1, -14, -16, UP - 1, -13);
        c.steps(BlockRole.STEP, null, -15, UP, -14, 1, 0, UP, 2);
        c.set(BlockRole.WALKWAY, -9, TOP - 1, -14, -9, TOP - 1, -13);
        for (int i = 0; i < UP; i++) {
            // Beams below, and bars beside
            c.set(BlockRole.TRIM, BlockShape.EAVE_SOUTH, -17, i - 1, -20 + i, -16, i - 1, -20 + i);
            c.set(BlockRole.TRIM, BlockShape.EAVE_EAST, -15 + i, UP - 1 + i, -14, -15 + i, UP - 1 + i, -13);
            c.set(BlockRole.CHAIN, -18, i, -20 + i).put(FixtureKind.IRON_FENCE, -18, i + 1, -20 + i);
            if (i < 5) {
                c.set(BlockRole.CHAIN, -15, i, -20 + i).put(FixtureKind.IRON_FENCE, -15, i + 1, -20 + i);
            }
            c.set(BlockRole.CHAIN, -15 + i, UP + i, -15).put(FixtureKind.IRON_FENCE, -15 + i, UP + i + 1, -15);
        }
        c.paint(-17, -1, -20, -16, -1, -20, (x, y, z) -> BlockRole.WALKWAY);
        c.set(BlockRole.CHAIN, -18, UP - 1, -14, -18, UP - 1, -13).put(FixtureKind.IRON_FENCE, -18, UP, -14).put(FixtureKind.IRON_FENCE, -18, UP, -13);
        c.set(BlockRole.CHAIN, -9, TOP - 1, -15).put(FixtureKind.IRON_FENCE, -9, TOP, -15).put(FixtureKind.LANTERN, -9, TOP + 1, -15);
        for (int[] at : new int[][]{{-15, -15, UP}, {-18, -15, UP - 1}, {-12, -15, 8}, {-9, -15, TOP - 1}}) {
            c.set(BlockRole.TRIM, at[0], 0, at[1], at[0], at[2], at[1]);
        }
        c.put(FixtureKind.LANTERN, -18, UP + 1, -13);
        // Under the steps lies the coal
        c.row(FixtureKind.DARK_IRON, -16, 0, -13, -14, -13, S).put(FixtureKind.DARK_IRON, -16, 1, -13).put(FixtureKind.BARREL, -13, 0, -13).put(FixtureKind.BARREL, -12, 0, -14).put(FixtureKind.CRATE, -16, 0, -14, E);
        c.put(FixtureKind.HANGING_LANTERN, -11, UP + 2, -14);
        c.at(-8, TOP, -13, W).door("winch room", 0, 0, 0);
        // A rail keeps the yard apart from the land
        c.set(BlockRole.ASHLAR, -14, 0, -22, -9, 0, -22).row(FixtureKind.IRON_FENCE, -14, 1, -22, -9, -22, S).put(FixtureKind.LANTERN, -14, 2, -22).put(FixtureKind.LANTERN, -9, 2, -22);
        c.put(FixtureKind.ANVIL, -11, 0, -20, E).put(FixtureKind.WATER_CAULDRON, -10, 0, -20).put(FixtureKind.TIMBER, -9, 0, -17, W).put(FixtureKind.TIMBER, -9, 1, -17, W).put(FixtureKind.TIMBER, -9, 0, -18, W);
    }

    // ---- Inside ---------------------------------------------------------------------------------------

    private static void lamps(Craft h, int y, int... xz) {
        for (int i = 0; i < xz.length; i += 2) {
            h.put(FixtureKind.HANGING_LANTERN, xz[i], y, xz[i + 1]);
        }
    }

    /** What goes down when the gate goes up. */
    private static void weights(Craft h) {
        h.room("weights", BlockRole.FLOOR, -16, 0, -11, -9, 9, -4);
        h.at(-11, 0, -12, N).door("weights", 0, 0, 0);
        for (int[] at : new int[][]{{-15, -10}, {-15, -6}, {-11, -6}}) {
            int y = at[1] == -10 ? 4 : at[0] == -11 ? 2 : 0;
            h.set(BlockRole.PLINTH, at[0], y, at[1], at[0] + 1, y + 2, at[1] + 1).set(BlockRole.ACCENT, at[0], y + 1, at[1], at[0] + 1, y + 1, at[1] + 1);
            h.set(BlockRole.CHAIN, at[0], y + 3, at[1], at[0], 9, at[1]);
        }
        h.beamX(-16, -9, 9, -8);
        h.row(FixtureKind.BARREL, -9, 0, -11, -9, -10, S).put(FixtureKind.CRATE, -9, 1, -11, W).put(FixtureKind.GRINDSTONE, -12, 0, -4, N).put(FixtureKind.DARK_IRON, -16, 0, -4).put(FixtureKind.DARK_IRON, -15, 0, -4).put(FixtureKind.DARK_IRON, -16, 1, -4);
        h.put(FixtureKind.LEVER, -9, 1, -8, W).put(FixtureKind.LEVER, -9, 1, -7, W).put(FixtureKind.WALL_TORCH, -9, 3, -9, W).put(FixtureKind.WALL_TORCH, -16, 3, -8, E).put(FixtureKind.WALL_TORCH, -13, 3, -4, N);
    }

    private static void forge(Craft h) {
        h.room("forge", BlockRole.FLOOR, 6, 0, BACK + 1, 13, 4, 0);
        // From the road
        h.clear(5, 0, -4, 5, 2, -2).at(5, 0, -4, W).gap("forge", 0, 2, 0, 0, 3);
        for (int z = -15; z < 0; z += 5) {
            h.set(BlockRole.TRIM, 6, 4, z, 13, 4, z);
        }
        // The hearth: embers behind iron, and the smoke goes up through three floors
        h.set(BlockRole.RECESS, 11, 0, -14, 13, 4, -10);
        h.set(BlockRole.MOLTEN, 12, 1, -13, 12, 2, -11).set(BlockRole.LAMP, 12, 1, -12).set(BlockRole.BARS, BlockShape.THIN_Z, 11, 1, -13, 11, 2, -11).set(BlockRole.LAMP, 11, 3, -12).set(BlockRole.BARS, BlockShape.THIN_X, 12, 1, -10, 12, 2, -10);
        h.put(FixtureKind.BLAST_FURNACE, 11, 0, -15, W).put(FixtureKind.BLAST_FURNACE, 11, 0, -9, W);
        h.put(FixtureKind.ANVIL, 9, 0, -12, E).put(FixtureKind.ANVIL, 8, 0, -8, S).put(FixtureKind.WATER_CAULDRON, 9, 0, -14).put(FixtureKind.SMITHING_TABLE, 13, 0, -7).put(FixtureKind.GRINDSTONE, 13, 0, -6, W).put(FixtureKind.STONECUTTER, 13, 0, -5, W);
        h.row(FixtureKind.LANCE, 13, 0, -3, 13, -1, W).put(FixtureKind.PLATE, 13, 2, -3, W).put(FixtureKind.PLATE, 13, 2, -1, W).row(FixtureKind.BARREL, 9, 0, 0, 10, 0, S).put(FixtureKind.CRATE, 11, 0, 0, N).put(FixtureKind.DARK_IRON, 6, 0, -8).put(FixtureKind.DARK_IRON, 6, 0, -9).put(FixtureKind.DARK_IRON, 6, 1, -9);
        h.put(FixtureKind.HOOK, 6, 2, -12, E).put(FixtureKind.HOOK, 6, 2, -11, E).put(FixtureKind.STOOL, 8, 0, -13).put(FixtureKind.WORKBENCH, 6, 0, -12).put(FixtureKind.BARREL, 13, 0, -18);
        lamps(h, 4, 8, -3, 12, -4, 9, -8, 9, -13, 8, -16);
        // Up to the maps along the back wall
        h.steps(BlockRole.STEP, null, 7, 0, BACK + 1, 1, 0, UP, 1);
        h.place("foot", 6, 0, BACK + 1, Layer.INTERIOR_STAIR).place("head", 13, UP, BACK + 1, Layer.INTERIOR_STAIR).way(Layer.INTERIOR_STAIR, 1, 2, false, "foot", "head");
    }

    private static Craft wood(Craft h) {
        return h.in(ArchStyle.FRONTIER);
    }

    /** The whole crossing lies on the table, and a second one on which it goes otherwise. */
    private static void mapRoom(Craft h) {
        int y = UP;
        wood(h).room("map room", BlockRole.FLOOR, 6, y, BACK + 1, 13, y + 4, -8);
        h.set(BlockRole.TRIM, 12, y, -13, 13, y + 4, -11).set(BlockRole.RECESS, 12, y + 1, -12, 12, y + 2, -12);
        for (int i = 2; i < UP; i++) {
            h.clear(7 + i, y - 1, BACK + 1, 7 + i, y + 1, BACK + 1);
        }
        h.set(BlockRole.STEP, BlockShape.STAIR_EAST, 12, y - 1, BACK + 1).row(FixtureKind.RAIL, 9, y, BACK + 2, 12, BACK + 2, S);
        for (int z = -16; z < -8; z += 3) {
            h.beamX(6, 13, y + 4, z);
        }
        h.row(FixtureKind.MAP_TABLE, 8, y, -13, 9, -12, S).put(FixtureKind.CANDLES, 8, y + 1, -13).put(FixtureKind.CARPET, 9, y + 1, -13, S, 14).put(FixtureKind.CARPET, 8, y + 1, -12, S, 13).put(FixtureKind.CARPET, 9, y + 1, -12, S, 7);
        h.put(FixtureKind.BENCH, 7, y, -12, E).put(FixtureKind.BENCH, 9, y, -11, N).put(FixtureKind.LECTERN, 6, y, -15, E).row(FixtureKind.SHELF, 6, y, -18, 6, -17, E).row(FixtureKind.SHELF, 6, y + 1, -18, 6, -17, E);
        h.put(FixtureKind.CHEST_BOARDS, 13, y, -9, W).put(FixtureKind.CANDLES, 13, y + 1, -9).put(FixtureKind.BOLT, 6, y + 2, -10, N).put(FixtureKind.BARREL, 6, y, -8);
        Stonework.banner(h.at(5, y, -14, E), -1, 0, 4, 4, true);
        lamps(h, y + 3, 9, -16, 9, -10);
    }

    /** Twelve hours there, twelve hours here; boards and a blanket, and the boots under them. */
    private static void bunks(Craft h) {
        int y = UP;
        wood(h).room("bunk room", BlockRole.FLOOR, 6, y, -6, 13, y + 4, 0);
        h.at(9, y, -7, N).gap("bunk room", 0, 0, 0, 0, 2);
        h.beamX(6, 13, y + 4, -3);
        h.put(FixtureKind.BUNK, 6, y, -5, S, 14).put(FixtureKind.BUNK, 6, y, -2, S, 7).put(FixtureKind.BUNK, 13, y, -5, S, 14).put(FixtureKind.BUNK, 13, y, -2, S, 15);
        h.put(FixtureKind.CRATE, 6, y, -6, E).put(FixtureKind.CRATE, 13, y, -6, W).put(FixtureKind.CRATE, 6, y, 0, E).put(FixtureKind.CRATE, 13, y, 0, W).put(FixtureKind.CANDLES, 13, y + 1, 0);
        h.row(FixtureKind.TABLE, 9, y, -3, 10, -3, S).put(FixtureKind.STOOL, 9, y, -2).put(FixtureKind.STOOL, 10, y, -4).put(FixtureKind.CAKE, 9, y + 1, -3).put(FixtureKind.CANDLE, 10, y + 1, -3).row(FixtureKind.LANCE, 9, y, 0, 10, 0, N).put(FixtureKind.FURNACE, 11, y, -6, S);
        lamps(h, y + 4, 9, -5, 10, -1);
    }

    /** Two drums as thick as a horse is long, with the chains going down through the floor on both sides of the road. */
    private static void winch(Craft h) {
        int y = TOP;
        h.room("winch room", BlockRole.FLOOR, -7, y, BACK + 1, 3, y + 4, FACE - 1);
        for (int z : new int[]{-16, -9}) {
            h.set(BlockRole.TRIM, -5, y, z, -5, y + 1, z + 2).set(BlockRole.TRIM, 1, y, z, 1, y + 1, z + 2);
            h.set(BlockRole.BEAM, BlockShape.AXIS_X, -4, y + 1, z + 1, 0, y + 1, z + 1).set(BlockRole.CHAIN, -3, y, z, -1, y + 1, z + 2);
            h.set(BlockRole.ACCENT, -4, y + 1, z + 1).set(BlockRole.ACCENT, 0, y + 1, z + 1);
            h.set(BlockRole.CHAIN, -2, y + 2, z + 1, -2, y + 4, z + 1);
            h.put(FixtureKind.LEVER, 2, y + 1, z + 1, E);
        }
        h.set(BlockRole.BEAM, BlockShape.AXIS_X, -7, y + 4, -11, 3, y + 4, -11);
        h.row(FixtureKind.BARREL, 3, y, -12, 3, -11, S).put(FixtureKind.CRATE, 3, y + 1, -12, W).put(FixtureKind.STOOL, -1, y, -11).put(FixtureKind.TABLE, 0, y, -11).put(FixtureKind.CANDLES, 0, y + 1, -11).put(FixtureKind.GRINDSTONE, -7, y, -9, E).put(FixtureKind.DARK_IRON, -7, y, -18).put(FixtureKind.DARK_IRON, -7, y + 1, -18).put(FixtureKind.DARK_IRON, -7, y, -17);
        h.row(FixtureKind.LANCE, -7, y, -7, -7, -6, E).row(FixtureKind.BOLT, 3, y + 2, -9, 3, -8, N).put(FixtureKind.WORKBENCH, 3, y, -18);
        lamps(h, y + 3, -2, -11);
        lamps(h, y + 4, 2, -14, -6, -13, 2, -7, -6, -17);
        h.put(FixtureKind.WALL_TORCH, -7, y + 2, -15, E).put(FixtureKind.WALL_TORCH, 3, y + 2, -15, W).put(FixtureKind.WALL_TORCH, 3, y + 2, -6, W).put(FixtureKind.WALL_TORCH, -7, y + 2, -8, E);
    }

    private static void ways(Craft c) {
        for (int x : new int[]{-4, 4}) {
            c.set(BlockRole.TRIM, x, 0, 2, x, 2, 2).put(FixtureKind.LANTERN, x, 3, 2);
            c.set(BlockRole.TRIM, x, 0, -22, x, 2, -22).put(FixtureKind.LANTERN, x, 3, -22);
        }
        c.put(FixtureKind.WALL_TORCH, -11, 3, -2, S).put(FixtureKind.WALL_TORCH, -15, 3, -2, S).put(FixtureKind.WALL_TORCH, 7, 1, -20, N);
        c.place("field", 0, 0, 2, Layer.ROAD).place("land side", 0, 0, -22, Layer.ROAD);
        c.way(Layer.ROAD, 7, HEADROOM, true, "field", "land side");
        c.d.lane("gate", -3, -23, 4, 5, 0, HEADROOM);
    }
}
