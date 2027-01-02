package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.Site;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The signs on the walls are those on the banners of the standard bearers. */
class PageantTest {
    private static final int TOP = 36;
    private static final int[] HALVES = {5, 6, 11};

    /** One row after the other from the beam down: # mark, o deep, + cloth, space for nothing. */
    private static String[] cloth(ArchStyle style, int half) {
        Draft d = new Draft(style);
        d.mass(new Box(-16, 0, -2, 16, 40, 0), Masonry.of(BlockRole.ASHLAR));
        Pageant.banner(d, 0, TOP, half, 30, 1, 0);
        ArchBlueprint plan = d.finish("banner", new Box(-16, 0, -2, 16, 40, 4), Site.flat(0), Side.SOUTH, new int[]{-16, 16, 0, 40}, new Approach(0, 1.62, 200, 0, 0));
        ArchGrid grid = ArchGrid.build(plan);
        String[] rows = new String[30];
        for (int i = 0; i < rows.length; i++) {
            StringBuilder row = new StringBuilder();
            for (int x = -half; x < half; x++) {
                BlockRole role = Cell.role(grid.cell(x, TOP - 1 - i, 1));
                row.append(role == BlockRole.CLOTH_MARK ? '#' : role == BlockRole.CLOTH_DEEP ? 'o' : role == BlockRole.CLOTH ? '+' : ' ');
            }
            rows[i] = row.toString();
        }
        return rows;
    }

    /** A letter stands on two legs and has nothing across it. This is a gate: two beams from side to side, and a roof with one peak. */
    @Test
    void theBlackSignIsAGateWithTwoBeams() {
        for (int half : HALVES) {
            String[] rows = cloth(ArchStyle.ORDVARG, half);
            int across = half >= 8 ? 2 * 5 : 8;
            int beams = 0;
            boolean before = false;
            int first = -1;
            for (int i = 0; i < 24; i++) {
                boolean full = rows[i].substring(half - across / 2, half + across / 2).chars().allMatch(c -> c == '#');
                beams += full && !before ? 1 : 0;
                first = full && first < 0 ? i : first;
                before = full;
            }
            assertTrue(beams >= 2, half + ":\n" + String.join("\n", rows));
            // The uppermost copper is in the middle
            int peak = 0;
            while (rows[peak].charAt(half) != '#') {
                peak++;
            }
            assertTrue(peak < first, "a gable over the beams");
            assertTrue(String.join("", rows).contains("o"), "on a field of soot");
            for (String row : rows) {
                String mirrored = new StringBuilder(row).reverse().toString();
                assertEquals(mirrored, row);
            }
        }
    }

    @Test
    void theWhiteRingIsBroken() {
        for (int half : HALVES) {
            String[] rows = cloth(ArchStyle.CANDELIS, half);
            int left = 0;
            int right = 0;
            for (int i = 0; i < 20; i++) {
                left += (int) rows[i].substring(1, half).chars().filter(c -> c == '#').count();
                right += (int) rows[i].substring(half, 2 * half - 1).chars().filter(c -> c == '#').count();
            }
            assertTrue(right < left, "a piece of it is missing on the right: " + left + " and " + right);
            assertTrue(right * 2 > left);
        }
    }

    @Test
    void theClothIsOneLayerAndHeldByTheWall() {
        for (ArchStyle style : new ArchStyle[]{ArchStyle.CANDELIS, ArchStyle.ORDVARG}) {
            String[] rows = cloth(style, 5);
            assertEquals(10, rows[0].strip().length());
            assertTrue(rows[29].contains(" "), "its hem is cut");
            assertTrue(rows[29].strip().length() > 0, "and as long as was ordered");
        }
    }
}
