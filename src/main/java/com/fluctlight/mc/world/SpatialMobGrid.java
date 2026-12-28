package com.fluctlight.mc.world;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 8x8x8 spatial hash grid rebuilt every 10 ticks per ServerLevel.
 * Queries reuse a caller-provided buffer and cap results to MAX_CANDIDATES = 16.
 */
public final class SpatialMobGrid {
    public static final int CELL_SHIFT = 3; // 8x8x8 blocks
    public static final int MAX_CANDIDATES = 16;

    private final Map<Long, List<LivingEntity>> buckets = new HashMap<>();
    private final List<List<LivingEntity>> pool = new ArrayList<>();
    private int poolCursor;

    public void clear() {
        for (List<LivingEntity> list : buckets.values()) {
            list.clear();
        }
        buckets.clear();
        poolCursor = 0;
    }

    private List<LivingEntity> borrowList() {
        if (poolCursor < pool.size()) {
            return pool.get(poolCursor++);
        }
        List<LivingEntity> list = new ArrayList<>(8);
        pool.add(list);
        poolCursor++;
        return list;
    }

    public void insert(LivingEntity entity) {
        int cx = Mth.floor(entity.getX()) >> CELL_SHIFT;
        int cy = Mth.floor(entity.getY()) >> CELL_SHIFT;
        int cz = Mth.floor(entity.getZ()) >> CELL_SHIFT;
        long key = packKey(cx, cy, cz);
        List<LivingEntity> bucket = buckets.get(key);
        if (bucket == null) {
            bucket = borrowList();
            buckets.put(key, bucket);
        }
        bucket.add(entity);
    }

    public void queryNearby(LivingEntity self, double radius, List<LivingEntity> out) {
        out.clear();
        double r2 = radius * radius;
        double sx = self.getX();
        double sy = self.getY();
        double sz = self.getZ();

        int minX = Mth.floor(sx - radius) >> CELL_SHIFT;
        int maxX = Mth.floor(sx + radius) >> CELL_SHIFT;
        int minY = Mth.floor(sy - radius) >> CELL_SHIFT;
        int maxY = Mth.floor(sy + radius) >> CELL_SHIFT;
        int minZ = Mth.floor(sz - radius) >> CELL_SHIFT;
        int maxZ = Mth.floor(sz + radius) >> CELL_SHIFT;

        for (int cx = minX; cx <= maxX; cx++) {
            for (int cy = minY; cy <= maxY; cy++) {
                for (int cz = minZ; cz <= maxZ; cz++) {
                    List<LivingEntity> bucket = buckets.get(packKey(cx, cy, cz));
                    if (bucket == null) {
                        continue;
                    }
                    for (int i = 0; i < bucket.size(); i++) {
                        LivingEntity other = bucket.get(i);
                        if (other == self || !other.isAlive() || other.isRemoved()) {
                            continue;
                        }
                        if (other.distanceToSqr(sx, sy, sz) <= r2) {
                            out.add(other);
                            if (out.size() >= MAX_CANDIDATES) {
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static long packKey(int x, int y, int z) {
        return (((long) x & 0x3FFFFFL) << 42) | (((long) z & 0x3FFFFFL) << 20) | ((long) y & 0xFFFFFL);
    }
}
