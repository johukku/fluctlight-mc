package com.fluctlight.mc.core.mind;

/** Repeatable irregularity: the same individual on the same occasion always gets the same number. */
final class Noise {
    private Noise() {
    }

    /** In [0, 1). */
    static double of(long seed, long n) {
        long h = (seed * 0x9E3779B97F4A7C15L) ^ (n * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h & 0xFFFFFFL) / (double) 0x1000000;
    }

    /** One of lowest..highest, both included. */
    static int between(long seed, long n, int lowest, int highest) {
        return lowest + (int) (of(seed, n) * (highest - lowest + 1));
    }
}
