package com.fluctlight.mc.core.arch;

import java.util.Arrays;

/** Sixteen by sixteen columns of a building, as high as the building is. */
public final class ArchChunk {
    public static final int SIZE = 16;

    private final int cx;
    private final int cz;
    private final int y0;
    private final int tall;
    private final short[] cells;

    ArchChunk(int cx, int cz, int y0, int tall, short[] cells) {
        this.cx = cx;
        this.cz = cz;
        this.y0 = y0;
        this.tall = tall;
        this.cells = cells;
    }

    public int chunkX() {
        return cx;
    }

    public int chunkZ() {
        return cz;
    }

    public int lowest() {
        return y0;
    }

    public int height() {
        return tall;
    }

    /** @param x from 0 to 15, as z; y is the height in the world of the building */
    public int cell(int x, int y, int z) {
        return y < y0 || y >= y0 + tall ? Cell.NONE : cells[(x * SIZE + z) * tall + y - y0];
    }

    short[] cells() {
        return cells;
    }

    /** Whether the building has no say in this chunk. */
    public boolean isEmpty() {
        for (short c : cells) {
            if (c != Cell.NONE) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ArchChunk c && c.cx == cx && c.cz == cz && c.y0 == y0 && Arrays.equals(c.cells, cells);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(cells) * 31 + cx * 31 + cz;
    }
}
