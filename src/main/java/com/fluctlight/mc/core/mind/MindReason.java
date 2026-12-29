package com.fluctlight.mc.core.mind;

/**
 * Why the current intent was chosen. Every decision carries one, for the shadow log and for tests.
 */
public enum MindReason {
    NONE,
    // YIELD
    BODY_DANGER, OWNER_HOLD, BREEDING, VANILLA_DUTY, VANILLA_COMBAT,
    // Companion scenes
    PARTNER_CRISIS, FAREWELL_SCENE, WAITING_FOR_LAGGARD, REFUSING_CRISIS,
    // Threat
    SHIELDING, SHELTERING_BEHIND, FEAR, BADLY_HURT, CORNERED, STANDING_BY_ALLY,
    // Weapon drawn nearby
    WEAPON_TIMID, WEAPON_BOLD, WEAPON_WARY,
    // Partner
    PARTNER_AWAY, PARTNER_HEARD, PARTNER_OUT_OF_SIGHT, LOOKING_AROUND, SEARCH_GIVEN_UP,
    NO_WAY_THROUGH, AVERTING_GAZE, SLEEPLESS_NIGHT, GRUDGE,
    // Everyday
    AT_EASE, STROLL, CURIOUS_DETOUR, CURIOSITY, AFFECTION, MALICE, LET_GO
}
