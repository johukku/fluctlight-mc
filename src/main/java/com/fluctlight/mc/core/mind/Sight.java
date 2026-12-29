package com.fluctlight.mc.core.mind;

/**
 * Result of one line-of-sight question. UNKNOWN (no raycast budget this tick) is neither seen nor lost:
 * callers must keep what they believed before.
 */
public enum Sight {
    VISIBLE,
    HIDDEN,
    UNKNOWN
}
