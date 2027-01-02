package com.fluctlight.mc.core.arch;

/**
 * The face of a wall as a map: for every place along it (u) and above its foot (v) how far the stone stands out of the
 * plane of the wall or is set into it, and what it does there. One map serves a wall, a tower and a pier.
 *
 * On a diagonal wall one step of u is one block of the staircase the wall consists of, about 1.41 blocks long, and one
 * step of depth is a whole layer of that staircase. So a diagonal wall gets drawings of its own, and never turns into a
 * chessboard.
 */
public interface ReliefBay {
    /** Stone in front of the plane, in blocks; negative if it is behind. */
    int depth(int u, int v);

    /** NONE if the wall behind is left as it is. */
    BlockRole role(int u, int v);
}
