package com.fluctlight.mc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active Deprivation Beacon positions and intensities per dimension
 * so nearby mobs can compute d_beacon in O(B) without block-entity scans.
 */
public final class DeprivationBeaconTracker {
    public static final double DEFAULT_RADIUS = 16.0;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Float>> BEACONS = new ConcurrentHashMap<>();

    private DeprivationBeaconTracker() {
    }

    public static void update(ServerLevel level, BlockPos pos, float intensity) {
        Map<BlockPos, Float> map = BEACONS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        if (intensity <= 0.0f) {
            map.remove(pos);
        } else {
            map.put(pos.immutable(), intensity);
        }
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Float> map = BEACONS.get(level.dimension());
        if (map != null) {
            map.remove(pos);
        }
    }

    public static float computeDeficit(ServerLevel level, double x, double y, double z) {
        Map<BlockPos, Float> map = BEACONS.get(level.dimension());
        if (map == null || map.isEmpty()) {
            return 0.0f;
        }
        float max = 0.0f;
        for (Map.Entry<BlockPos, Float> entry : map.entrySet()) {
            BlockPos bp = entry.getKey();
            float intensity = entry.getValue();
            double dx = x - (bp.getX() + 0.5);
            double dy = y - (bp.getY() + 0.5);
            double dz = z - (bp.getZ() + 0.5);
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < DEFAULT_RADIUS) {
                float falloff = dist <= 8.0 ? 1.0f : (float) Math.max(0.0, (DEFAULT_RADIUS - dist) / 8.0);
                float d = intensity * falloff;
                if (d > max) {
                    max = d;
                }
            }
        }
        return max;
    }

    public static void clearLevel(ResourceKey<Level> dimension) {
        BEACONS.remove(dimension);
    }
}
