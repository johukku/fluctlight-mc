package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CloakChain;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;

/** Everything the soldier's model needs to know about one frame, without knowing any entity. */
public final class LegionPose {
    public LegionClass legionClass = LegionClass.LAMPBEARER_LANCER;
    /** Selects face, scars and small differences; from the UUID. */
    public int individual;
    public float ageInTicks;
    public float limbSwing;
    public float limbSwingAmount;
    /** Degrees, relative to the body. */
    public float headYaw;
    public float headPitch;
    /** 0 open to 1 closed. */
    public float visor;
    public boolean riding;
    public boolean lanceSpent;
    /** 0 upright to 1 couched. */
    public float couch;
    /** 0 at ease to 1 raised. */
    public float shield;
    /** 0 to 1: butt planted, point lowered. */
    public float brace;
    /** Up and down of the saddle in pixels. */
    public float bounce;
    /** How far the saddle has gone back, in pixels, and how it leans, in radians, positive with the pommel down. */
    public float seatBack;
    public float seatPitch;
    /** 0 to 1: how close to full gallop the horse is. The rider goes forward over its neck. */
    public float haste;
    public CavalryCharge.Stage stage = CavalryCharge.Stage.IDLE;
    public WeaponBeat beat = WeaponBeat.NONE;
    public float beatAge;
    public float mud;
    public int filigree;
    /** Null hangs straight down, or streams as {@link #haste} says: good enough from far away. */
    public CloakChain cloak;
    public float partialTick = 1.0f;
}
