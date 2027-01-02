package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;

/**
 * Builds as a carpenter does, one thing after the other, and the last one wins. All corners are blocks that belong to
 * the thing. The front of a house is in the south of its own drawing, whatever way it faces in the village.
 */
final class Carpenter {
    final Draft d;
    final VillageCloth cloth;
    /** The drawing of the whole village. */
    private final Draft map;
    private final int ox;
    private final int oy;
    private final int oz;
    private final int quarters;

    Carpenter(Draft d, VillageCloth cloth) {
        this(d, d, cloth, 0, 0, 0, 0);
    }

    private Carpenter(Draft map, Draft d, VillageCloth cloth, int ox, int oy, int oz, int quarters) {
        this.map = map;
        this.d = d;
        this.cloth = cloth;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.quarters = quarters;
    }

    /** A drawing of its own whose block (0, 0, 0) is this one, and whose south is the given side, all in the measure of the map. */
    Carpenter at(int x, int y, int z, Side front) {
        int q = switch (front) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
        };
        // Quarter turns go about a corner of the block, not about its middle
        return new Carpenter(map, map.move(x + (q == 1 || q == 2 ? 1 : 0), y, z + (q >= 2 ? 1 : 0)).turn(q), cloth, x, y, z, q);
    }

    /** Where a block of this drawing is on the map. */
    int[] map(int x, int y, int z) {
        return switch (quarters) {
            case 0 -> new int[]{ox + x, oy + y, oz + z};
            case 1 -> new int[]{ox - z, oy + y, oz + x};
            case 2 -> new int[]{ox - x, oy + y, oz - z};
            default -> new int[]{ox + z, oy + y, oz - x};
        };
    }

    Box mapped(int x0, int y0, int z0, int x1, int y1, int z1) {
        int[] a = map(x0, y0, z0);
        int[] b = map(x1, y1, z1);
        return box(a[0], a[1], a[2], b[0], b[1], b[2]);
    }

    private static Box box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new Box(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, Math.max(z0, z1) + 1);
    }

    // ---- Stone and timber -----------------------------------------------------------------------------

    Carpenter set(BlockRole role, BlockShape shape, int x0, int y0, int z0, int x1, int y1, int z1) {
        d.fit(box(x0, y0, z0, x1, y1, z1), role, shape);
        return this;
    }

    Carpenter set(BlockRole role, int x0, int y0, int z0, int x1, int y1, int z1) {
        return set(role, BlockShape.FULL, x0, y0, z0, x1, y1, z1);
    }

    Carpenter clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        d.fit(box(x0, y0, z0, x1, y1, z1), (x, y, z) -> Cell.CLEAR);
        return this;
    }

    /** Four walls, no floor and no roof. */
    Carpenter walls(BlockRole role, int x0, int y0, int z0, int x1, int y1, int z1) {
        set(role, x0, y0, z0, x1, y1, z0);
        set(role, x0, y0, z1, x1, y1, z1);
        set(role, x0, y0, z0, x0, y1, z1);
        return set(role, x1, y0, z0, x1, y1, z1);
    }

    Carpenter post(int x, int y0, int y1, int z) {
        return set(BlockRole.BEAM, BlockShape.AXIS_Y, x, y0, z, x, y1, z);
    }

    Carpenter beamX(int x0, int x1, int y, int z) {
        return set(BlockRole.BEAM, BlockShape.AXIS_X, x0, y, z, x1, y, z);
    }

    Carpenter beamZ(int x, int y, int z0, int z1) {
        return set(BlockRole.BEAM, BlockShape.AXIS_Z, x, y, z0, x, y, z1);
    }

    // ---- Roofs ----------------------------------------------------------------------------------------

    /**
     * A gable roof whose ridge runs from south to north over x = 0. At a full pitch every row is one higher than the
     * last; at half a pitch, every other one.
     *
     * @param h     the walls below are at -h and h; the roof reaches one farther
     * @param eave  height of the lowest row
     * @param z0    first and last row of tiles
     * @param sharp the ridge is a whole beam, else half of one
     */
    Carpenter roof(BlockRole tiles, int h, int eave, int z0, int z1, boolean steep, boolean sharp) {
        for (int k = 0; k <= h; k++) {
            int y = eave + (steep ? k : k / 2);
            for (int side = -1; side <= 1; side += 2) {
                int x = side * (h + 1 - k);
                BlockShape shape = steep ? BlockShape.stair(-side, 0) : (k & 1) == 0 ? BlockShape.SLAB_BOTTOM : BlockShape.FULL;
                set(tiles, shape, x, y, z0, x, y, z1);
                // The boards along the gables are of wood
                set(BlockRole.RIDGE, shape, x, y, z0, x, y, z0);
                set(BlockRole.RIDGE, shape, x, y, z1, x, y, z1);
            }
        }
        int y = top(h, eave, steep);
        boolean half = steep ? !sharp : (h & 1) == 1;
        set(BlockRole.RIDGE, half ? BlockShape.SLAB_BOTTOM : BlockShape.AXIS_Z, 0, y, z0, 0, y, z1);
        return this;
    }

    /** Where the ridge lies. */
    static int top(int h, int eave, boolean steep) {
        return eave + (steep ? h + 1 : (h + 1) / 2);
    }

    /** The wall below the roof, from the given height up; the roof has to be there already or come later. */
    Carpenter gable(BlockRole wall, int h, int eave, int z, boolean steep, int from) {
        for (int y = from; y < top(h, eave, steep); y++) {
            int over = y - eave;
            int half = over < 0 ? h : steep ? h - over : h - 1 - 2 * over;
            if (half >= 0) {
                set(wall, -half, y, z, half, y, z);
            }
        }
        return this;
    }

    // ---- Openings -------------------------------------------------------------------------------------

    /** Panes in a wall that looks south or north. */
    Carpenter windowX(int x0, int x1, int y0, int y1, int z) {
        clear(x0, y0, z, x1, y1, z);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                put(FixtureKind.PANE, x, y, z, Side.SOUTH);
            }
        }
        return this;
    }

    Carpenter windowZ(int x, int y0, int y1, int z0, int z1) {
        clear(x, y0, z0, x, y1, z1);
        for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
            for (int y = y0; y <= y1; y++) {
                put(FixtureKind.PANE, x, y, z, Side.EAST);
            }
        }
        return this;
    }

    /** A door in the south wall, with the step before it. */
    Carpenter door(String name, int x, int y, int z) {
        clear(x, y, z, x, y + 1, z);
        put(FixtureKind.DOOR, x, y, z, Side.NORTH);
        d.door(name, x, y, z + 1, x, y, z - 1);
        return this;
    }

    /** No door in it, only a way through. */
    Carpenter gap(String name, int x0, int x1, int y, int z, int tall) {
        clear(x0, y, z, x1, y + tall - 1, z);
        d.door(name, x0, y, z + 1, x0, y, z - 1);
        return this;
    }

    /** Green boxes under a window that looks south; z is the block they fill. */
    Carpenter boxes(int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) {
            put(FixtureKind.FLOWER_BOX, x, y, z, Side.SOUTH);
            put(FixtureKind.TRAPDOOR_OPEN, x, y, z + 1, Side.SOUTH);
        }
        return this;
    }

    /** Striped cloth, held by the wall behind it. */
    Carpenter awning(int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                put(FixtureKind.WOOL, x, y, z, Side.SOUTH, cloth.at(x - x0));
            }
        }
        return this;
    }

    /** On the end of a ridge: a pole and three ells of cloth. */
    Carpenter pennant(int x, int y, int z) {
        set(BlockRole.RIDGE, BlockShape.AXIS_Z, x, y - 1, z, x, y - 1, z);
        put(FixtureKind.FENCE, x, y, z, Side.SOUTH);
        put(FixtureKind.FENCE, x, y + 1, z, Side.SOUTH);
        put(FixtureKind.WOOL, x + 1, y + 1, z, Side.SOUTH, cloth.dye());
        return put(FixtureKind.WOOL, x + 2, y + 1, z, Side.SOUTH, VillageCloth.WHITE);
    }

    /** A chimney of brick on the outside of a wall. */
    Carpenter chimney(int x0, int z0, int x1, int z1, int y0, int y1, boolean smokes) {
        set(BlockRole.RECESS, x0, y0, z0, x1, y1, z1);
        set(BlockRole.TRIM, x0, y1, z0, x1, y1, z1);
        return smokes ? put(FixtureKind.CAMPFIRE, x0, y1 + 1, z0, Side.SOUTH) : set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, x0, y1 + 1, z0, x1, y1 + 1, z1);
    }

    // ---- What is inside -------------------------------------------------------------------------------

    Carpenter put(FixtureKind kind, int x, int y, int z, Side side) {
        return put(kind, x, y, z, side, Fixture.PLAIN);
    }

    Carpenter put(FixtureKind kind, int x, int y, int z, Side side, int tint) {
        d.furnish(kind, x, y, z, side, tint);
        return this;
    }

    Carpenter put(FixtureKind kind, int x, int y, int z) {
        return put(kind, x, y, z, Side.SOUTH);
    }

    /** The same thing in a row. */
    Carpenter row(FixtureKind kind, int x0, int y, int z0, int x1, int z1, Side side, int tint) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                put(kind, x, y, z, side, tint);
            }
        }
        return this;
    }

    Carpenter row(FixtureKind kind, int x0, int y, int z0, int x1, int z1, Side side) {
        return row(kind, x0, y, z0, x1, z1, side, Fixture.PLAIN);
    }

    /** A lamp post with one arm. */
    Carpenter lamp(int x, int y, int z, Side arm) {
        int dx = arm == Side.EAST ? 1 : arm == Side.WEST ? -1 : 0;
        int dz = arm == Side.SOUTH ? 1 : arm == Side.NORTH ? -1 : 0;
        set(BlockRole.ASHLAR, x, y, z, x, y, z);
        post(x, y + 1, y + 4, z);
        set(BlockRole.BEAM, dx == 0 ? BlockShape.AXIS_Z : BlockShape.AXIS_X, x + dx, y + 4, z + dz, x + dx, y + 4, z + dz);
        return put(FixtureKind.HANGING_LANTERN, x + dx, y + 3, z + dz);
    }

    /** A tree no taller than a house, in flower all year. */
    Carpenter tree(int x, int y, int z, int trunk, int crown) {
        row(FixtureKind.TRUNK, x, y, z, x, z, Side.SOUTH);
        for (int up = 1; up < trunk; up++) {
            put(FixtureKind.TRUNK, x, y + up, z);
        }
        for (int dx = -crown; dx <= crown; dx++) {
            for (int dz = -crown; dz <= crown; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    double r = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.9);
                    if (r <= crown + (Math.floorMod(dx * 7 + dz * 13 + dy * 5, 4) == 0 && r > crown - 0.5 && dx * dz * dy == 0 ? -0.5 : 0.1) && !(dx == 0 && dz == 0 && dy < 0)) {
                        put(FixtureKind.BLOSSOM, x + dx, y + trunk + dy, z + dz);
                    }
                }
            }
        }
        return this;
    }
}
