package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.Frame;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.SurvivalAudit;
import com.fluctlight.mc.core.village.VillageCloth;

/**
 * Lays one thing after the other, and the last one wins. All corners are blocks that belong to the thing. Every drawing
 * can be handed on moved and turned, as often as one likes, and knows where its blocks are on the whole plan.
 */
final class Craft {
    /** From floor to floor: three free blocks and the boards above them. */
    static final int STOREY = 4;

    final Draft d;
    final VillageCloth cloth;
    final Works.Ledger ledger;
    private final Frame frame;

    Craft(Draft d, VillageCloth cloth, Works.Ledger ledger) {
        this(d, cloth, ledger, Frame.HERE);
    }

    private Craft(Draft d, VillageCloth cloth, Works.Ledger ledger, Frame frame) {
        this.d = d;
        this.cloth = cloth;
        this.ledger = ledger;
        this.frame = frame;
    }

    /** A drawing of its own whose block (0, 0, 0) is this one, and whose south looks toward the given side of this drawing. */
    Craft at(int x, int y, int z, Side front) {
        int q = switch (front) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
        };
        // Quarter turns go about a corner of the block, not about its middle
        int mx = x + (q == 1 || q == 2 ? 1 : 0);
        int mz = z + (q >= 2 ? 1 : 0);
        return new Craft(d.move(mx, y, mz).turn(q), cloth, ledger, frame.move(mx, y, mz).turn(q));
    }

    Craft move(int x, int y, int z) {
        return at(x, y, z, Side.SOUTH);
    }

    Craft in(ArchStyle style) {
        return new Craft(d.in(style), cloth, ledger, frame);
    }

    Craft under(String part) {
        return new Craft(d.under(part), cloth, ledger, frame);
    }

    private static Box box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new Box(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, Math.max(z0, z1) + 1);
    }

    /** On the whole plan. */
    Box mapped(int x0, int y0, int z0, int x1, int y1, int z1) {
        return frame.world(box(x0, y0, z0, x1, y1, z1));
    }

    /** The same for everybody who draws the same plan, and different from place to place. */
    int dice(int x, int y, int z, int sides) {
        long h = frame.worldX(x, z) * 73428767L ^ frame.worldY(y) * 9122569L ^ frame.worldZ(x, z) * 43831801L;
        h = (h ^ h >>> 13) * 0x5DEECE66DL;
        h = (h ^ h >>> 17) * 0x9E3779B97F4A7C15L;
        return (int) Math.floorMod(h >>> 32, (long) sides);
    }

    // ---- Stone and timber -----------------------------------------------------------------------------

    Craft set(BlockRole role, BlockShape shape, int x0, int y0, int z0, int x1, int y1, int z1) {
        d.fit(box(x0, y0, z0, x1, y1, z1), role, shape);
        return this;
    }

    Craft set(BlockRole role, int x0, int y0, int z0, int x1, int y1, int z1) {
        return set(role, BlockShape.FULL, x0, y0, z0, x1, y1, z1);
    }

    Craft set(BlockRole role, BlockShape shape, int x, int y, int z) {
        return set(role, shape, x, y, z, x, y, z);
    }

    Craft set(BlockRole role, int x, int y, int z) {
        return set(role, BlockShape.FULL, x, y, z, x, y, z);
    }

    /** Whatever is drawn here, block by block; null leaves what was there. */
    Craft paint(int x0, int y0, int z0, int x1, int y1, int z1, Draft.Masonry masonry) {
        d.fit(box(x0, y0, z0, x1, y1, z1), (x, y, z) -> {
            BlockRole role = masonry.at(x, y, z);
            return role == null ? -1 : d.cell(role, BlockShape.FULL);
        });
        return this;
    }

    Craft clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        d.fit(box(x0, y0, z0, x1, y1, z1), (x, y, z) -> Cell.CLEAR);
        return this;
    }

    Craft post(int x, int y0, int y1, int z) {
        return set(BlockRole.BEAM, BlockShape.AXIS_Y, x, y0, z, x, y1, z);
    }

    Craft beamX(int x0, int x1, int y, int z) {
        return set(BlockRole.BEAM, BlockShape.AXIS_X, x0, y, z, x1, y, z);
    }

    Craft beamZ(int x, int y, int z0, int z1) {
        return set(BlockRole.BEAM, BlockShape.AXIS_Z, x, y, z0, x, y, z1);
    }

    /**
     * Steps toward (dx, dz): the first one lies at the given place, and whoever has taken the last one stands so many
     * blocks higher. What is above them is opened, what is below them is filled.
     *
     * @param wide how many steps side by side, toward positive x or z
     */
    Craft steps(BlockRole tread, BlockRole below, int x, int y, int z, int dx, int dz, int rise, int wide) {
        for (int i = 0; i < rise; i++) {
            int x0 = x + i * dx;
            int z0 = z + i * dz;
            int x1 = x0 + (dx == 0 ? wide - 1 : 0);
            int z1 = z0 + (dz == 0 ? wide - 1 : 0);
            clear(x0, y + i + 1, z0, x1, y + i + 3, z1);
            if (i > 0 && below != null) {
                set(below, x0, y, z0, x1, y + i - 1, z1);
            }
            set(tread, BlockShape.stair(dx, dz), x0, y + i, z0, x1, y + i, z1);
        }
        return this;
    }

    // ---- Openings -------------------------------------------------------------------------------------

    /** Panes in a wall that looks south or north. */
    Craft window(int x0, int x1, int y0, int y1, int z) {
        clear(x0, y0, z, x1, y1, z);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                put(FixtureKind.PANE, x, y, z, Side.SOUTH);
            }
        }
        return this;
    }

    /** A door in a wall that looks south, for somebody who lives behind it. */
    Craft door(String name, int x, int y, int z) {
        strip(x, y, z, x, y + 1, z + 2);
        // No window sill of the wall it is broken through stays before it either
        clear(x, y, z, x, y + 1, z + 1);
        put(FixtureKind.DOOR, x, y, z, Side.NORTH);
        d.door(name, x, y, z + 1, x, y, z - 1);
        return this;
    }

    /** No door in it, only a way through. */
    Craft gap(String name, int x0, int x1, int y, int z, int tall) {
        strip(x0, y, z, x1, y + tall - 1, z + 2);
        clear(x0, y, z, x1, y + tall - 1, z);
        d.door(name, x0, y, z + 1, x0, y, z - 1);
        return this;
    }

    /** Nothing of what was set up here so far stays. */
    Craft strip(int x0, int y0, int z0, int x1, int y1, int z1) {
        d.strip(box(x0, y0, z0, x1, y1, z1));
        return this;
    }

    /** A room is swept, floored and written down. */
    Craft room(String name, BlockRole floor, int x0, int y, int z0, int x1, int y1, int z1) {
        clear(x0, y, z0, x1, y1, z1);
        set(floor, x0, y - 1, z0, x1, y - 1, z1);
        ledger.rooms.add(new SurvivalAudit.Room(name, mapped(x0, y, z0, x1, y1, z1)));
        return this;
    }

    Craft house(String name, int x0, int z0, int x1, int z1, int top, boolean sharp) {
        ledger.houses.add(new ArchAudit.House(name, mapped(x0, 0, z0, x1, top, z1), 2 * frame.worldY(top) + (sharp ? 2 : 1)));
        return this;
    }

    // ---- What people have put there -------------------------------------------------------------------

    Craft put(FixtureKind kind, int x, int y, int z, Side side, int tint) {
        d.furnish(kind, x, y, z, side, tint);
        return this;
    }

    Craft put(FixtureKind kind, int x, int y, int z, Side side) {
        return put(kind, x, y, z, side, Fixture.PLAIN);
    }

    Craft put(FixtureKind kind, int x, int y, int z) {
        return put(kind, x, y, z, Side.SOUTH);
    }

    /** The same thing in a row. */
    Craft row(FixtureKind kind, int x0, int y, int z0, int x1, int z1, Side side, int tint) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                put(kind, x, y, z, side, tint);
            }
        }
        return this;
    }

    Craft row(FixtureKind kind, int x0, int y, int z0, int x1, int z1, Side side) {
        return row(kind, x0, y, z0, x1, z1, side, Fixture.PLAIN);
    }

    /** Striped cloth over a front. */
    Craft awning(int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            row(FixtureKind.WOOL, x, y, z0, x, z1, Side.SOUTH, cloth.at(x - x0));
        }
        return this;
    }

    /** A lamp on so many links of chain; y is the block right below the ceiling. */
    Craft hang(int x, int y, int z, int links) {
        for (int i = 0; i < links; i++) {
            put(FixtureKind.CHAIN, x, y - i, z);
        }
        return put(FixtureKind.HANGING_LANTERN, x, y - links, z);
    }

    /** A lamp post with one arm. */
    Craft lamp(int x, int y, int z, int dx, int dz) {
        set(BlockRole.ASHLAR, x, y, z);
        post(x, y + 1, y + 3, z);
        set(BlockRole.BEAM, dx == 0 ? BlockShape.AXIS_Z : BlockShape.AXIS_X, x + dx, y + 3, z + dz);
        return put(FixtureKind.HANGING_LANTERN, x + dx, y + 2, z + dz);
    }

    /** A tree no taller than a house, in flower all year. */
    Craft tree(int x, int y, int z, int trunk, int crown) {
        for (int up = 0; up < trunk; up++) {
            put(FixtureKind.TRUNK, x, y + up, z);
        }
        for (int dx = -crown; dx <= crown; dx++) {
            for (int dz = -crown; dz <= crown; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    if (Math.sqrt(dx * dx + dz * dz + dy * dy * 1.9) <= crown + 0.1 && !(dx == 0 && dz == 0 && dy < 0)) {
                        put(FixtureKind.BLOSSOM, x + dx, y + trunk + dy, z + dz);
                    }
                }
            }
        }
        return this;
    }

    // ---- Ways -----------------------------------------------------------------------------------------

    Craft place(String name, int x, int y, int z, Layer layer) {
        d.place(name, x, y, z, layer);
        return this;
    }

    Craft way(Layer layer, int width, int headroom, boolean mountable, String... places) {
        for (int i = 1; i < places.length; i++) {
            d.way(places[i - 1], places[i], layer, width, headroom, mountable);
        }
        return this;
    }
}
