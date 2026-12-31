package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.NationId;

/** Everything the model of a great banner needs to know about one frame, whoever holds it. */
public final class BannerPose {
    public NationId nation = NationId.CANDELIS;
    /** Ticks of the world, with the part of the present one. The wind goes on when everything else stands still. */
    public float time;
    /** Where in the wind it stands, so that a gust runs through a row of them. */
    public float place;
    /** 0 to 1: how hard the air pushes from the front. Then the cloth lies against the pole, and its sides stream behind. */
    public float push;
    /** 0 to 1: how fast it is falling, back first. The cloth comes after. */
    public float rush;
    /** 0 in the air to 1 flat on the ground, with the cloth on top. */
    public float lying;
    /** Radians by which the cloth hangs away from the pole, because the pole is not upright and the cloth would like to be. */
    public float hang;

    /**
     * How far the cloth can hang away from a pole that leans forward, before its hem would be in the ground.
     *
     * @param lean of the pole, in radians
     * @param foot height of the lower end of the pole above the ground, in pixels
     */
    public static float hang(float lean, float foot) {
        float bar = foot + GreatBannerModel.BAR * (float) Math.cos(lean);
        float reach = Math.max(0.0f, Math.min(1.0f, (bar - 1.0f) / GreatBannerModel.CLOTH));
        return Math.max(0.0f, lean - (float) Math.acos(reach));
    }
}
