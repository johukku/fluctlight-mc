package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.kit.WhiteCurtainWall;
import org.junit.jupiter.api.Test;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Bodies, what is carved out of them, the relief on their walls, and the sweep at the end. */
class ArchCompilerTest {
    private static final Masonry WALL = Masonry.of(BlockRole.ASHLAR);

    private static ArchGrid build(Consumer<Draft> drawing) {
        Draft d = new Draft(ArchStyle.CANDELIS);
        drawing.accept(d);
        return ArchGrid.build(d.finish("test", new Box(-40, -2, -40, 40, 40, 40), Site.flat(0), Side.SOUTH, new int[]{-40, 40, 0, 40}, new Approach(0, 1.62, 200, 0, 0)));
    }

    private static BlockRole role(ArchGrid g, int x, int y, int z) {
        return Cell.role(g.cell(x, y, z));
    }

    @Test
    void whatIsCarvedStaysOpenWhateverIsBuiltLater() {
        ArchGrid g = build(d -> d.carve(new Box(-2, 0, -40, 2, 6, 40)).mass(new Box(-10, -1, -4, 10, 20, 4), WALL).relief(ReliefSheet.masonry(-10, 10, 20).rect(-10, 0, 10, 20, 2, BlockRole.TRIM), 4)
                .paint(new Box(-10, 0, -10, 10, 20, 10), BlockRole.BELT));
        for (int z = -10; z < 10; z++) {
            assertEquals(Cell.CLEAR, g.cell(0, 3, z));
        }
        assertEquals(BlockRole.BELT, role(g, 3, 3, 0));
    }

    @Test
    void reliefGoesInAndOutButNeverClosesARoom() {
        ArchGrid g = build(d -> d.mass(new Box(-10, -1, -6, 10, 20, 0), WALL).cut(new Box(4, 2, -3, 8, 6, -1), Solid.all())
                .relief(ReliefSheet.masonry(-10, 10, 20).rect(-4, 4, 0, 10, -3, BlockRole.RECESS).rect(0, 12, 4, 14, 2, BlockRole.TRIM)));
        assertEquals(BlockRole.NONE, role(g, -2, 6, -3), "three deep");
        assertEquals(BlockRole.RECESS, role(g, -2, 6, -4), "and another stone at the back");
        assertEquals(BlockRole.TRIM, role(g, 1, 12, 1), "two out");
        assertEquals(BlockRole.NONE, role(g, 1, 12, 2));
        assertEquals(BlockRole.NONE, role(g, 5, 3, -2), "the room behind the wall is still there");
        assertEquals(BlockRole.BELT, role(g, 9, 7, -1), "every eighth course");
        assertEquals(BlockRole.BELT, role(g, 9, 15, -1));
        assertEquals(BlockRole.PLINTH, role(g, 9, 5, -1));
    }

    /** One pair of blocks is one step of √2: the same sheet fits a diagonal wall without a gap. */
    @Test
    void aDiagonalWallGoesByPairs() {
        ArchGrid g = build(d -> d.mass(new Box(-12, -1, -12, 12, 10, 12), Solid.octagon(12, 8), WALL).diagonal(ReliefSheet.masonry(-4, 4, 10).rect(-4, 0, 4, 10, 1, BlockRole.TRIM), 16));
        for (int u = -4; u < 4; u++) {
            int x = 8 + u;
            int z = 7 - u;
            assertEquals(15, x + z);
            assertEquals(BlockRole.TRIM, role(g, x, 4, z), "body at " + u);
            assertEquals(BlockRole.TRIM, role(g, x, 4, z + 1), "one pair further out at " + u);
        }
        assertThrows(IllegalArgumentException.class, () -> new Draft(ArchStyle.CANDELIS).diagonal(ReliefSheet.masonry(-4, 4, 10), 15));
    }

    @Test
    void aTurnedDraftTurnsItsStairsToo() {
        ArchGrid g = build(d -> {
            d.mass(new Box(-20, -2, -20, 20, 0, 20), WALL);
            for (int i = 0; i < 4; i++) {
                d.turn(i).fit(new Box(2, 0, 10, 3, 1, 11), BlockRole.STEP, BlockShape.STAIR_SOUTH);
            }
            d.mirror().fit(new Box(5, 0, 5, 6, 1, 6), BlockRole.STEP, BlockShape.STAIR_EAST);
        });
        assertEquals(BlockShape.STAIR_SOUTH, Cell.shape(g.cell(2, 0, 10)));
        int found = 0;
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                int c = g.cell(x, 0, z);
                if (c == 0 || x == -6 && z == 5) {
                    continue;
                }
                found++;
                // Every one of them goes up away from the middle
                int side = Cell.shape(c).side();
                int dx = side == 1 ? 1 : side == 3 ? -1 : 0;
                int dz = side == 2 ? 1 : side == 0 ? -1 : 0;
                assertTrue(dx * (x + 0.5) + dz * (z + 0.5) > 10.0, x + " " + z + " " + Cell.shape(c));
            }
        }
        assertEquals(4, found);
        assertEquals(BlockShape.STAIR_WEST, Cell.shape(g.cell(-6, 0, 5)));
    }

    // ---- The sweep ------------------------------------------------------------------------------------

    @Test
    void aLooseStoneIsTiedToTheWallOrTakenAway() {
        ArchGrid g = build(d -> d.mass(new Box(-10, -1, -4, 10, 20, 0), WALL)
                .fit(new Box(0, 10, 4, 2, 12, 6), BlockRole.LAMP)
                .fit(new Box(20, 30, 20, 22, 32, 22), BlockRole.LAMP));
        assertEquals(BlockRole.LAMP, role(g, 0, 10, 4));
        int held = 0;
        for (int x = 0; x < 2; x++) {
            for (int y = 10; y < 12; y++) {
                held += role(g, x, y, 0) == BlockRole.TRIM && role(g, x, y, 3) == BlockRole.TRIM ? 1 : 0;
            }
        }
        assertEquals(1, held, "one bracket, and no more");
        assertEquals(BlockRole.NONE, role(g, 20, 30, 20), "nothing near enough to hold it");
    }

    /** The bracket crosses the line between two chunks, and both of them know about it. */
    @Test
    void neighbouringChunksAgreeOnABracket() {
        Draft d = new Draft(ArchStyle.CANDELIS);
        d.mass(new Box(4, -1, 0, 13, 20, 4), WALL).fit(new Box(18, 9, 1, 19, 10, 2), BlockRole.LAMP);
        ArchBlueprint plan = d.finish("test", new Box(0, -1, 0, 40, 24, 16), Site.flat(0), Side.SOUTH, new int[]{0, 40, 0, 24}, new Approach(0, 1.62, 200, 0, 0));
        ArchChunk east = new ArchCompiler(plan).chunk(1, 0);
        ArchChunk west = new ArchCompiler(plan).chunk(0, 0);
        ArchGrid g = ArchGrid.build(plan);
        for (int x = 13; x < 18; x++) {
            assertEquals(BlockRole.TRIM, role(g, x, 9, 1), "bracket at " + x);
            int alone = (x < 16 ? west : east).cell(x & 15, 9, 1);
            assertEquals(g.cell(x, 9, 1), alone, "asked for alone");
        }
    }

    @Test
    void waterGetsABed() {
        ArchGrid g = build(d -> d.fill(new Box(-3, 5, -3, 3, 7, 3), Solid.all(), BlockRole.WATER));
        for (int y = 5; y < 7; y++) {
            assertEquals(BlockRole.BED, role(g, 3, y, 0));
            assertEquals(BlockRole.BED, role(g, -4, y, 0));
        }
        assertEquals(BlockRole.BED, role(g, 0, 4, 0));
        assertEquals(BlockRole.NONE, role(g, 0, 7, 0), "open toward the sky");
    }

    @Test
    void twiceTheSameDrawingIsTwiceTheSameBuilding() {
        ArchGrid one = ArchGrid.build(WhiteCurtainWall.draw());
        ArchGrid two = ArchGrid.build(WhiteCurtainWall.draw());
        assertEquals(one, two);
        assertTrue(one.count() > 100_000);
    }
}
