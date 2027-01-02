package com.fluctlight.mc.core.arch;

/** Something made of blocks, as an auditor sees it. */
public interface Voxels {
    /** What a body meets there. */
    enum Body {
        AIR,
        /** A whole block: one stands on it and is stopped by it. */
        FULL,
        /** Stairs and lower slabs: one stands on them, and nothing leans against them. */
        STEP,
        /** Bars, panes, lanterns: in the way, and no floor. */
        THIN,
        WATER
    }

    Box bounds();

    /** The building itself; AIR wherever it has nothing. */
    Body body(int x, int y, int z);

    /** Which stone it is, 0 for none. Two blocks look alike if and only if this is the same. */
    int stone(int x, int y, int z);

    /** Gold, red and lamps. */
    boolean isAccent(int x, int y, int z);

    /** A floor somebody is meant to get to. */
    boolean isWay(int x, int y, int z);

    /** The building has dug the land away here. */
    default boolean isDugOut(int x, int y, int z) {
        return false;
    }
}
