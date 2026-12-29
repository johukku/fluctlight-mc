package com.fluctlight.mc.core.mind;

/**
 * What came of the last attempt to carry out a decision.
 */
public enum MindActionResult {
    RUNNING,
    SUCCEEDED,
    /** No way through, or no progress along it. */
    BLOCKED,
    /** The server had no path or sight budget left this tick. Not a failure. */
    BUDGET_WAIT,
    CANCELLED,
    TARGET_LOST
}
