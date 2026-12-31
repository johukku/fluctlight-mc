package com.fluctlight.mc.server;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightConfig.PerformanceTier;
import com.fluctlight.mc.core.legion.BattleRelief;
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
 * Hard per-tick limits across all dimensions, by {@link PerformanceTier} (standard / high / unleashed):
 * - Line-of-sight raycasts (hasLineOfSight): <= 24 / 64 / 128, of which everyday perception gets two thirds
 * - Mod-initiated Navigation#moveTo pathfinds: <= 2 / 6 / 12
 * - LOD0 detailed FluctlightMath steps: <= 10 / 24 / 48
 *
 * The same in every tier:
 * - Raycasts in search of cover: 1 / tick, out of the everyday ones
 * - Looks at the ground when a path is walked in a straighter line: <= 96 / tick
 * - First-sight reflexes: <= 16 / tick
 *
 * With more than {@link BattleRelief#FROM} soldiers under arms all of these grow evenly with their number, up to five
 * times as much and never beyond the ceilings below. They are caps as hard as the others, and nothing gets past them.
 *
 * Tier-1 cast wolf limits:
 * - Max 4 active cast wolves per player
 * - Max 16 active cast wolves server-wide
 */
public final class ServerTickBudgets {
    private static final int MAX_FLOOR_CHECKS = 96;
    private static final int MAX_REFLEXES = 16;

    // What a great battle may make of these numbers at most: how many times as much, and never more than that
    private static final double RELIEF = 5.0;
    private static final int LOS_CEILING = 320;
    private static final int PATHFIND_CEILING = 30;
    private static final int LOD0_CEILING = 120;
    private static final int FLOOR_CEILING = 480;
    private static final int REFLEX_CEILING = 48;

    public static final int MAX_CAST_PER_PLAYER = 4;
    public static final int MAX_CAST_GLOBAL = 16;

    private static long currentTick = Long.MIN_VALUE;
    /** Read once per tick, so that a change of the config never splits one. */
    private static PerformanceTier tier = PerformanceTier.HIGH;
    /** Under arms in all worlds together, as of the beginning of this tick. */
    private static int soldiers;
    private static int losUsed;
    private static int lod0Used;
    private static boolean coverClipUsed;
    private static int floorChecksUsed;
    private static int reflexesUsed;
    private static final PathBudgetQueue PATHFINDS = new PathBudgetQueue(PerformanceTier.HIGH.pathfinds);

    private static final Map<UUID, UUID> CAST_WOLF_TO_OWNER = new HashMap<>();
    private static final Map<UUID, Set<UUID>> OWNER_TO_CAST_WOLVES = new HashMap<>();

    private ServerTickBudgets() {
    }

    /** @param underArms how many soldiers there are in all worlds together */
    public static void beginTick(long tick, int underArms) {
        if (tick != currentTick) {
            currentTick = tick;
            soldiers = underArms;
            tier = FluctlightConfig.performanceTier();
            resetUsed();
            PATHFINDS.setCapacity(pathfindsPerTick());
            PATHFINDS.beginTick(tick);
        }
    }

    private static void resetUsed() {
        losUsed = 0;
        lod0Used = 0;
        coverClipUsed = false;
        floorChecksUsed = 0;
        reflexesUsed = 0;
    }

    public static int losPerTick() {
        return BattleRelief.relieved(tier.lineOfSight, soldiers, RELIEF, LOS_CEILING);
    }

    /** Everyday perception may not use up the raycasts that attacks and rescues need. */
    private static int ambientLosPerTick() {
        return losPerTick() * 2 / 3;
    }

    public static int pathfindsPerTick() {
        return BattleRelief.relieved(tier.pathfinds, soldiers, RELIEF, PATHFIND_CEILING);
    }

    public static int lod0UpdatesPerTick() {
        return BattleRelief.relieved(tier.lod0, soldiers, RELIEF, LOD0_CEILING);
    }

    public static int floorChecksPerTick() {
        return BattleRelief.relieved(MAX_FLOOR_CHECKS, soldiers, RELIEF, FLOOR_CEILING);
    }

    private static int reflexesPerTick() {
        return BattleRelief.relieved(MAX_REFLEXES, soldiers, RELIEF, REFLEX_CEILING);
    }

    /** For those who have a small number of their own per tick: the same, grown like everything else here. */
    public static int inBattle(int base) {
        return BattleRelief.relieved(base, soldiers, RELIEF, Integer.MAX_VALUE);
    }

    /**
     * Checks line of sight within the global budget of this tick. Without budget the answer is UNKNOWN: distance
     * says nothing about walls, so callers must keep their previous belief or ask again next tick.
     *
     * @param urgent an attack, rescue or farewell depends on the answer
     */
    public static Sight hasLineOfSightBudgeted(LivingEntity looker, Entity target, boolean urgent) {
        if (losUsed >= (urgent ? losPerTick() : ambientLosPerTick())) {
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
        if (losUsed >= losPerTick()) {
            return Sight.UNKNOWN;
        }
        losUsed++;
        return looker.hasLineOfSight(target) ? Sight.VISIBLE : Sight.HIDDEN;
    }

    /** One raycast in search of cover: at most one per tick, and one of those of everyday perception. */
    public static boolean tryConsumeCoverClip() {
        if (coverClipUsed || losUsed >= ambientLosPerTick()) {
            return false;
        }
        coverClipUsed = true;
        losUsed++;
        return true;
    }

    /** Asks to look at so many places on the ground at once, or not at all. */
    public static boolean tryConsumeFloorChecks(int cells) {
        if (floorChecksUsed + cells > floorChecksPerTick()) {
            return false;
        }
        floorChecksUsed += cells;
        return true;
    }

    /** One first-sight reflex. */
    public static boolean tryConsumeReflex() {
        if (reflexesUsed >= reflexesPerTick()) {
            return false;
        }
        reflexesUsed++;
        return true;
    }

    /**
     * Asks for one mod-initiated path computation (capped per tick, shared fairly). A refused mob keeps its
     * place in the queue as long as it keeps asking.
     */
    public static boolean tryConsumePathfind(Mob mob, PathLane lane) {
        return PATHFINDS.request(mob.getId(), lane);
    }

    public static boolean tryConsumeLod0Update() {
        if (lod0Used < lod0UpdatesPerTick()) {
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
        soldiers = 0;
        resetUsed();
        PATHFINDS.clear();
    }
}
