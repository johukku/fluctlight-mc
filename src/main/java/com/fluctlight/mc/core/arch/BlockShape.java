package com.fluctlight.mc.core.arch;

/** How much of its cube a stone fills. Stairs are named after the side they go up to. */
public enum BlockShape {
    FULL,
    SLAB_BOTTOM,
    SLAB_TOP,
    STAIR_NORTH,
    STAIR_EAST,
    STAIR_SOUTH,
    STAIR_WEST,
    /** Upside down: the full side is the one it is named after. */
    EAVE_NORTH,
    EAVE_EAST,
    EAVE_SOUTH,
    EAVE_WEST,
    /** Something thin that runs from west to east. */
    THIN_X,
    /** The same from north to south. */
    THIN_Z,
    /** A whole block with a grain: beams from west to east, upright, and from north to south. */
    AXIS_X,
    AXIS_Y,
    AXIS_Z;

    private static final BlockShape[] ALL = values();

    static BlockShape of(int ordinal) {
        return ALL[ordinal];
    }

    public boolean isStair() {
        return ordinal() >= STAIR_NORTH.ordinal() && ordinal() <= STAIR_WEST.ordinal();
    }

    public boolean isEave() {
        return ordinal() >= EAVE_NORTH.ordinal() && ordinal() <= EAVE_WEST.ordinal();
    }

    /** 0 north, 1 east, 2 south, 3 west; only for stairs. */
    public int side() {
        return isStair() ? ordinal() - STAIR_NORTH.ordinal() : isEave() ? ordinal() - EAVE_NORTH.ordinal() : 0;
    }

    /** The stair that goes up toward the given direction. */
    public static BlockShape stair(int dx, int dz) {
        return ALL[STAIR_NORTH.ordinal() + sideOf(dx, dz)];
    }

    public static BlockShape eave(int dx, int dz) {
        return ALL[EAVE_NORTH.ordinal() + sideOf(dx, dz)];
    }

    private static int sideOf(int dx, int dz) {
        return dz < 0 ? 0 : dx > 0 ? 1 : dz > 0 ? 2 : 3;
    }

    BlockShape turned(Frame frame) {
        if (this == THIN_X || this == THIN_Z) {
            return frame.swapsAxes() ? this == THIN_X ? THIN_Z : THIN_X : this;
        }
        if (this == AXIS_X || this == AXIS_Z) {
            return frame.swapsAxes() ? this == AXIS_X ? AXIS_Z : AXIS_X : this;
        }
        if (!isStair() && !isEave()) {
            return this;
        }
        int side = side();
        int dx = side == 1 ? 1 : side == 3 ? -1 : 0;
        int dz = side == 2 ? 1 : side == 0 ? -1 : 0;
        int wx = frame.turnX(dx, dz);
        int wz = frame.turnZ(dx, dz);
        return isStair() ? stair(wx, wz) : eave(wx, wz);
    }
}
