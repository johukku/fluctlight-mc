package com.fluctlight.mc.core.arch;

/**
 * One thing somebody has put into a finished building: a lamp, a bunk, half a loaf on a table. Nothing of it carries
 * the building, and the masons know nothing about it.
 *
 * @param facing the side its front looks toward; what hangs on a wall looks away from that wall
 * @param tint   one of the sixteen dyes of the game in their usual order, or {@link #PLAIN}
 */
public record Fixture(FixtureKind kind, int x, int y, int z, ArchBlueprint.Side facing, int tint) {
    public static final int PLAIN = -1;
    private static final int[][] TOWARD = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    public Fixture(FixtureKind kind, int x, int y, int z, ArchBlueprint.Side facing) {
        this(kind, x, y, z, facing, PLAIN);
    }

    public int dx() {
        return TOWARD[facing.ordinal()][0];
    }

    public int dz() {
        return TOWARD[facing.ordinal()][1];
    }

    Fixture in(Frame f) {
        return new Fixture(kind, f.worldX(x, z), f.worldY(y), f.worldZ(x, z), toward(f.turnX(dx(), dz()), f.turnZ(dx(), dz())), tint);
    }

    static ArchBlueprint.Side toward(int dx, int dz) {
        return dz < 0 ? ArchBlueprint.Side.NORTH : dx > 0 ? ArchBlueprint.Side.EAST : dz > 0 ? ArchBlueprint.Side.SOUTH : ArchBlueprint.Side.WEST;
    }
}
