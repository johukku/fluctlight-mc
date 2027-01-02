package com.fluctlight.mc.core.arch;

/**
 * One step of the work. Within a phase the later part wins; a later phase always wins over an earlier one. So whatever
 * is carved stays open, no matter how many buttresses somebody puts in front of it.
 */
record Part(Phase phase, Box local, Frame frame, Box world, Brush brush) {
    enum Phase {
        /** Bodies and the relief of their walls. */
        MASS,
        /** Roads, passages, vaults, slots for daylight, stairwells. */
        CARVE,
        /** Another stone for what is there. */
        PAINT,
        /** What is put into carved space on purpose: treads, floors, rails, bars, lamps. */
        FIT
    }

    /** What becomes of a place. */
    @FunctionalInterface
    interface Brush {
        int KEEP = -1;

        /** @return the new cell in the frame of the part, or KEEP */
        int at(int x, int y, int z, int present);
    }

    static Part of(Phase phase, Box local, Frame frame, Brush brush) {
        return new Part(phase, local, frame, frame.world(local), brush);
    }
}
