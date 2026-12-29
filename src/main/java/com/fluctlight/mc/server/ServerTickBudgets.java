package com.fluctlight.mc.server;

import com.fluctlight.mc.core.mind.PathBudgetQueue;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-wide 20 TPS hard budget gate and Tier-1 cast capacity manager.
 *
 * Hard per-tick limits across all dimensions:
 * - Line-of-sight raycasts (hasLineOfSight): <= 24 / tick
 * - Mod-initiated Navigation#moveTo pathfinds: <= 2 / tick
 * - LOD0 detailed FluctlightMath steps: <= 10 / tick
 *
 * Tier-1 cast wolf limits:
 * - Max 4 active cast wolves per player
 * - Max 16 active cast wolves server-wide
 */
public final class ServerTickBudgets {
    public static final int MAX_LOS_PER_TICK = 24;
    /** Everyday perception may not use up the raycasts that attacks and rescues need. */
    private static final int MAX_AMBIENT_LOS_PER_TICK = 16;
    public static final int MAX_PATHFINDS_PER_TICK = 2;
    public static final int MAX_LOD0_UPDATES_PER_TICK = 10;

    public static final int MAX_CAST_PER_PLAYER = 4;
    public static final int MAX_CAST_GLOBAL = 16;

    private static long currentTick = Long.MIN_VALUE;
    private static int losUsed;
    private static int lod0Used;
    private static final PathBudgetQueue PATHFINDS = new PathBudgetQueue(MAX_PATHFINDS_PER_TICK);

    private static final Map<UUID, UUID> CAST_WOLF_TO_OWNER = new HashMap<>();
    private static final Map<UUID, Set<UUID>> OWNER_TO_CAST_WOLVES = new HashMap<>();

    private ServerTickBudgets() {
    }

    public static void beginTick(long tick) {
        if (tick != currentTick) {
            currentTick = tick;
            losUsed = 0;
            lod0Used = 0;
            PATHFINDS.beginTick(tick);
        }
    }

    /**
     * Checks line of sight within the 24/tick global budget. Without budget the answer is UNKNOWN: distance
     * says nothing about walls, so callers must keep their previous belief or ask again next tick.
     *
     * @param urgent an attack, rescue or farewell depends on the answer
     */
    public static Sight hasLineOfSightBudgeted(LivingEntity looker, Entity target, boolean urgent) {
        if (losUsed >= (urgent ? MAX_LOS_PER_TICK : MAX_AMBIENT_LOS_PER_TICK)) {
            return Sight.UNKNOWN;
        }
        losUsed++;
        return looker.hasLineOfSight(target) ? Sight.VISIBLE : Sight.HIDDEN;
    }

    /**
     * For observers without influence (shadow mode). They run after everyone who acts in this tick and share the
     * same hard cap, so they can only use what would have been wasted.
     */
    public static Sight hasLineOfSightLeftover(LivingEntity looker, Entity target) {
        if (losUsed >= MAX_LOS_PER_TICK) {
            return Sight.UNKNOWN;
        }
        losUsed++;
        return looker.hasLineOfSight(target) ? Sight.VISIBLE : Sight.HIDDEN;
    }

    /**
     * Asks for one mod-initiated path computation (hard cap 2/tick, shared fairly). A refused mob keeps its
     * place in the queue as long as it keeps asking.
     */
    public static boolean tryConsumePathfind(Mob mob, PathLane lane) {
        return PATHFINDS.request(mob.getId(), lane);
    }

    public static boolean tryConsumeLod0Update() {
        if (lod0Used < MAX_LOD0_UPDATES_PER_TICK) {
            lod0Used++;
            return true;
        }
        return false;
    }

    /**
     * Attempts to claim or retain a Tier-1 cast slot for a wolf under the given owner UUID.
     */
    public static boolean tryAcquireCastSlot(UUID wolfId, UUID ownerId) {
        if (wolfId == null || ownerId == null) {
            return false;
        }
        UUID existingOwner = CAST_WOLF_TO_OWNER.get(wolfId);
        if (ownerId.equals(existingOwner)) {
            return true;
        }
        if (existingOwner != null) {
            releaseCastSlot(wolfId);
        }
        if (CAST_WOLF_TO_OWNER.size() >= MAX_CAST_GLOBAL) {
            return false;
        }
        Set<UUID> owned = OWNER_TO_CAST_WOLVES.computeIfAbsent(ownerId, k -> new HashSet<>());
        if (owned.size() >= MAX_CAST_PER_PLAYER) {
            return false;
        }
        owned.add(wolfId);
        CAST_WOLF_TO_OWNER.put(wolfId, ownerId);
        return true;
    }

    public static void releaseCastSlot(UUID wolfId) {
        if (wolfId == null) {
            return;
        }
        UUID ownerId = CAST_WOLF_TO_OWNER.remove(wolfId);
        if (ownerId != null) {
            Set<UUID> owned = OWNER_TO_CAST_WOLVES.get(ownerId);
            if (owned != null) {
                owned.remove(wolfId);
                if (owned.isEmpty()) {
                    OWNER_TO_CAST_WOLVES.remove(ownerId);
                }
            }
        }
    }

    public static void pruneMissing(Set<UUID> seenWolfIds) {
        Iterator<Map.Entry<UUID, UUID>> it = CAST_WOLF_TO_OWNER.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> entry = it.next();
            if (!seenWolfIds.contains(entry.getKey())) {
                UUID wolfId = entry.getKey();
                UUID ownerId = entry.getValue();
                it.remove();
                Set<UUID> owned = OWNER_TO_CAST_WOLVES.get(ownerId);
                if (owned != null) {
                    owned.remove(wolfId);
                    if (owned.isEmpty()) {
                        OWNER_TO_CAST_WOLVES.remove(ownerId);
                    }
                }
            }
        }
    }

    public static void clearAll() {
        CAST_WOLF_TO_OWNER.clear();
        OWNER_TO_CAST_WOLVES.clear();
        currentTick = Long.MIN_VALUE;
        losUsed = 0;
        lod0Used = 0;
        PATHFINDS.clear();
    }
}
