package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.entity.legion.WarhorseEntity.Gait;

/** Everything the warhorse's model needs to know about one frame, without knowing any entity. */
public final class SteedPose {
    public Gait gait = Gait.STAND;
    /** Strides so far; the fraction is the place within the stride. */
    public float stride;
    /** 0 standing to 1 at full gallop. */
    public float speed;
    public float ageInTicks;
    /** Degrees, relative to the body. */
    public float headYaw;
    public float headPitch;
    /** 0 to 1. */
    public float rear;
    public boolean guarding;
    /** 0 to 1, on the way into guarding or out of it; {@code guarding} means all the way. */
    public float guard;
    public boolean ridden;
    public float mud;
    public float partialTick = 1.0f;

    float guardShare() {
        return guarding ? 1.0f : guard;
    }
}
