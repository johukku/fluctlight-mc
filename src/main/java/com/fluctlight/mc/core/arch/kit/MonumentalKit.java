package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint;

import java.util.List;

/** The great buildings there are so far. */
public final class MonumentalKit {
    private MonumentalKit() {
    }

    public static List<ArchBlueprint> all() {
        return List.of(WhiteCurtainWall.draw(), BlackCurtainWall.draw(), WhiteGrandGate.draw(), BlackGrandGate.draw(), CanopyBridgePrototype.draw());
    }
}
