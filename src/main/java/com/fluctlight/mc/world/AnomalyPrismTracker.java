package com.fluctlight.mc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active Anomaly Prism positions and modes per dimension in O(P)
 * without any chunk or block-entity scanning.
 * Mode values: 0 = OFF, 1 = LURE, 2 = DISSONANCE.
 */
public final class AnomalyPrismTracker {
    public static final double LURE_RADIUS = 16.0;
    public static final double SHOCK_RADIUS = 5.5;
    public static final int SHOCK_COOLDOWN_TICKS = 160;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> PRISMS = new ConcurrentHashMap<>();

    private AnomalyPrismTracker() {
    }

    public static void update(ServerLevel level, BlockPos pos, int mode) {
        Map<BlockPos, Integer> map = PRISMS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        if (mode <= 0) {
            map.remove(pos);
        } else {
            map.put(pos.immutable(), mode);
        }
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Integer> map = PRISMS.get(level.dimension());
        if (map != null) {
            map.remove(pos);
        }
    }

    public static Map<BlockPos, Integer> getActivePrisms(ServerLevel level) {
        Map<BlockPos, Integer> map = PRISMS.get(level.dimension());
        return map == null ? Collections.emptyMap() : map;
    }

    public static void clearLevel(ResourceKey<Level> dimension) {
        PRISMS.remove(dimension);
    }
}
