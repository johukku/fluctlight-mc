package com.fluctlight.mc.core.arch;

/** The land a building stands on, as the building needs to know it. */
@FunctionalInterface
public interface Site {
    /** Height of the lowest free block: whoever stands on the land has the feet there. */
    int surface(int x, int z);

    /** Where a river stands above the land, the height of its surface; otherwise no more than the land. */
    default int water(int x, int z) {
        return Integer.MIN_VALUE;
    }

    static Site flat(int y) {
        return (x, z) -> y;
    }
}
