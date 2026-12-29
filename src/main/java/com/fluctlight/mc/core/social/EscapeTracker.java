package com.fluctlight.mc.core.social;

/**
 * Watches one flight of one animal and tells at its end whether it was an escape worth remembering.
 */
public final class EscapeTracker {
    /** So far away from where it began, and this long without the danger in sight. */
    static final double FAR_ENOUGH = 6.0;
    static final long CALM = 40L;
    static final long TOO_LONG = 600L;

    private boolean fleeing;
    private double fromX;
    private double fromZ;
    private long begunAt;
    private long dangerAt;
    private boolean hasGate;
    private double gateX;
    private double gateY;
    private double gateZ;

    public boolean isFleeing() {
        return fleeing;
    }

    /** Running from something. Called again and again while the flight lasts. */
    public void flee(double x, double z, long now) {
        if (!fleeing) {
            fleeing = true;
            fromX = x;
            fromZ = z;
            begunAt = now;
            hasGate = false;
        }
        dangerAt = now;
    }

    /** It stopped running, but the danger is still right there: not safe yet. */
    public void stillInDanger(long now) {
        dangerAt = now;
    }

    /** It is just passing a narrow place. The last one before safety is the one that counts. */
    public void passGap(double x, double y, double z) {
        if (fleeing) {
            hasGate = true;
            gateX = x;
            gateY = y;
            gateZ = z;
        }
    }

    /** Someone else took over the legs, or it got hurt again: this flight proves nothing. */
    public void abort() {
        fleeing = false;
    }

    /**
     * @return true once, when it is safe: the way was learned just now
     */
    public boolean settle(int world, double x, double y, double z, EscapeMemory memory, long now) {
        if (!fleeing || now - dangerAt < CALM) {
            return false;
        }
        fleeing = false;
        double dx = x - fromX;
        double dz = z - fromZ;
        if (dx * dx + dz * dz < FAR_ENOUGH * FAR_ENOUGH || now - begunAt > TOO_LONG) {
            return false;
        }
        memory.learn(world, hasGate ? gateX : x, hasGate ? gateY : y, hasGate ? gateZ : z, x, y, z, false, now);
        return true;
    }
}
