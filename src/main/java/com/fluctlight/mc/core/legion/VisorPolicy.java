package com.fluctlight.mc.core.legion;

/**
 * White hides its face only to fight. Black shows its face only to someone it trusts, while no officer is looking.
 * Hiding is the custom of the black iron alone: everyone else, those who serve nobody included, does as the white do.
 */
public final class VisorPolicy {
    public static final float TRUST = 0.45f;
    /** Once open it stays open until trust has fallen this far: a visor does not chatter. */
    public static final float TRUST_KEPT = 0.38f;
    public static final double FACE_TO_FACE = 5.0;
    public static final double OFFICER_NEAR = 16.0;

    private VisorPolicy() {
    }

    /**
     * @param down         whether it is down now
     * @param fighting     in a fight, or riding toward one
     * @param officerNear  a superior is around, or the one it trusts is not alone with it
     * @param trust        what the one it stands face to face with means to it; negative infinity if there is nobody.
     *                     What is not a number is no trust
     */
    public static boolean isDown(NationId nation, boolean down, boolean fighting, boolean officerNear, float trust) {
        if (nation != NationId.ORDVARG) {
            return fighting;
        }
        return fighting || officerNear || !(trust >= (down ? TRUST : TRUST_KEPT));
    }
}
