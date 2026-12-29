package com.fluctlight.mc.ai.body;

/** Implemented by every {@code Mob} through {@code MobBrainMixin}: gives O(1) access to its {@link Cortex}. */
public interface CortexHost {
    Cortex fluctlight$cortex();

    float fluctlight$handDropChance();
}
