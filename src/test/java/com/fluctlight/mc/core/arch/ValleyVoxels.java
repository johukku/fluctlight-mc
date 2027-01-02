package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Front;
import com.fluctlight.mc.core.arch.ArchBlueprint.Lane;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchBlueprint.Vows;
import com.fluctlight.mc.world.valley.ValleyGrid;
import com.fluctlight.mc.world.valley.ValleyLayout;

import java.util.List;

/** The valley of v0.7 on the same scales as everything that comes after it. */
public final class ValleyVoxels implements Voxels {
    private static final int F = ValleyLayout.HEIGHT;
    private static final int HALF = ValleyGrid.HALF;
    /** Where the two gates stand, to either side of the river. */
    private static final int GATE = 38;

    private final ValleyGrid grid = ValleyLayout.get();

    public static ArchAudit.Report audit() {
        // The same questions as for any gate: a road for riders with a banner, a front nobody walks around
        Vows vows = new Vows(Side.EAST, new int[]{-HALF, HALF + 1, 0, ValleyGrid.HIGHEST + 1}, new Approach(-200.0, 1.62, 0.5, 0.0, 0.5),
                List.of(new Lane("road", -42, -3, 44, 4, F, 6)), List.of(),
                List.of(new Front(false, -GATE, 8, -HALF, HALF + 1, F, 3, -3, 4), new Front(false, GATE, 8, -HALF, HALF + 1, F, 3, -3, 4)),
                List.of(new int[]{-HALF - 3, 0, 0}, new int[]{HALF + 3, 0, 0}));
        return ArchAudit.audit("LegacyValleyLayout", new ValleyVoxels(), Site.flat(0), vows);
    }

    @Override
    public Box bounds() {
        return new Box(-HALF, ValleyGrid.LOWEST, -HALF, HALF + 1, ValleyGrid.HIGHEST + 1, HALF + 1);
    }

    @Override
    public Body body(int x, int y, int z) {
        String s = grid.at(x, y, z);
        if (ValleyGrid.isAir(s) || ValleyGrid.isPlant(s) || ValleyGrid.isFree(s)) {
            return Body.AIR;
        }
        if (ValleyGrid.isWater(s)) {
            return Body.WATER;
        }
        if (ValleyGrid.isFull(s) || s.contains("type=top") || s.contains("half=top")) {
            return Body.FULL;
        }
        String b = ValleyGrid.block(s);
        return b.endsWith("_slab") || b.endsWith("_stairs") ? Body.STEP : Body.THIN;
    }

    @Override
    public int stone(int x, int y, int z) {
        return grid.idAt(x, y, z);
    }

    @Override
    public boolean isAccent(int x, int y, int z) {
        String b = ValleyGrid.block(grid.at(x, y, z));
        return b.contains("gold") || b.contains("glowstone") || b.contains("lantern") || b.contains("shroomlight") || b.contains("red_");
    }

    /** Floors with a roof over them. */
    @Override
    public boolean isWay(int x, int y, int z) {
        if (body(x, y, z) != Body.FULL || y < F - 1) {
            return false;
        }
        for (int up = 3; up < 12; up++) {
            if (body(x, y + up, z) != Body.AIR) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isDugOut(int x, int y, int z) {
        return grid.at(x, y, z) != null;
    }
}
