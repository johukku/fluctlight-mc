package com.fluctlight.mc.core.arch;

/** Whose masons were at work. The old stones have roles of their own, so they look the same in either style. */
public enum ArchStyle {
    /** White: level, round, open. */
    CANDELIS,
    /** Black: upright, angular, closed. */
    ORDVARG,
    /** Nobody's: timber, lime and whatever the two others have left lying about. */
    FRONTIER;

    private static final ArchStyle[] ALL = values();

    static ArchStyle of(int ordinal) {
        return ALL[ordinal];
    }
}
