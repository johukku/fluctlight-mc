package com.fluctlight.mc.ai;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Startle;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tier-0 lightweight temperament reactions for ALL mobs with ZERO extra pathfinding.
 *
 * - Detects when a player draws a weapon (Sword / Axe / Trident) within 8.0m and line of sight.
 *   - Low boldness (< 0.35): flinch back briefly (12 ticks) and lower gaze (WEAPON_FLINCH).
 *   - High boldness (> 0.68): step forward slightly and raise gaze (WEAPON_READY).
 *   - Mid boldness: maintain personal space and watch (SHY_PEEK / CALM).
 * - Calm personal-space & gaze differences based on warmth and curiosityTrait.
 * - Uses strictly absolute gameTime deadlines (no modulo tick throttling).
 */
public final class TierZeroGestureHooks {
    private static final double WEAPON_REACT_RADIUS_SQ = 8.0 * 8.0;
    private static final long WEAPON_DRAW_WINDOW_TICKS = 12L;
    private static final long WEAPON_COOLDOWN_TICKS = 80L;

    private static final String NBT_WEAPON_CD = "fluctlight_t0_weapon_cd";
    private static final String NBT_GESTURE_UNTIL = "fluctlight_t0_gesture_until";
    private static final String NBT_LOOK_NEXT = "fluctlight_t0_look_next";

    private static final Map<UUID, Boolean> PLAYER_HOLDING_WEAPON = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PLAYER_LAST_DRAW_TICK = new ConcurrentHashMap<>();

    private TierZeroGestureHooks() {
    }

    public static void clearPlayer(UUID playerId) {
        PLAYER_HOLDING_WEAPON.remove(playerId);
        PLAYER_LAST_DRAW_TICK.remove(playerId);
    }

    public static void clearAll() {
        PLAYER_HOLDING_WEAPON.clear();
        PLAYER_LAST_DRAW_TICK.clear();
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem;
    }

    /**
     * Tracks weapon draw transitions for players in this level (O(players) per tick).
     */
    public static void updatePlayerWeapons(ServerLevel level, long gameTime) {
        for (ServerPlayer player : level.players()) {
            UUID pid = player.getUUID();
            boolean nowWeapon = isWeapon(player.getMainHandItem());
            Boolean prev = PLAYER_HOLDING_WEAPON.put(pid, nowWeapon);
            // First sighting (login) only records the state: nothing was drawn.
            if (nowWeapon && prev != null && !prev) {
                PLAYER_LAST_DRAW_TICK.put(pid, gameTime);
            }
        }
    }

    /**
     * Runs lightweight Tier-0 reactions for an LOD0 mob. Never invokes Navigation#moveTo.
     */
    public static void tickMob(ServerLevel level, Mob mob, FluctlightState s, long gameTime) {
        if (!s.initialized || !s.temperamentInitialized || mob.isNoAi() || mob.isSleeping() || mob instanceof Warden) {
            return;
        }
        GestureState current = s.gesture();
        // Do not interrupt urgent Tier-1 companion gestures
        if (isTierOnePriorityGesture(current)) {
            return;
        }

        CompoundTag data = mob.getPersistentData();

        // Clear expired Tier-0 gesture
        long gestureUntil = data.getLong(NBT_GESTURE_UNTIL);
        if (gestureUntil > 0L && gameTime >= gestureUntil && isTierZeroGesture(current)) {
            s.setGesture(GestureState.CALM);
            data.putLong(NBT_GESTURE_UNTIL, 0L);
            current = GestureState.CALM;
        }

        // A governed animal gets the reaction as an input of its mind (see applyWeaponReaction)
        Cortex cortex = Cortex.of(mob);
        boolean governed = cortex.governs();

        // LookControl forgets a target after two ticks: keep the posture for the whole gesture
        if (gameTime < gestureUntil && (current == GestureState.WEAPON_FLINCH || current == GestureState.WEAPON_READY)) {
            ServerPlayer player = findNearestPlayer(level, mob, 12.0 * 12.0);
            if (player != null && !governed) {
                holdWeaponPosture(mob, player, current);
            }
            return;
        }

        // 1. Weapon draw reaction within 8.0m (cooldown 80 ticks)
        if (gameTime >= data.getLong(NBT_WEAPON_CD)) {
            ServerPlayer drawnPlayer = findNearbyWeaponDrawer(level, mob, WEAPON_REACT_RADIUS_SQ, gameTime);
            if (drawnPlayer != null && !cortex.inBodilyDanger()
                    && ServerTickBudgets.hasLineOfSightBudgeted(mob, drawnPlayer, false) == Sight.VISIBLE) {
                applyWeaponReaction(mob, cortex, governed, s, drawnPlayer, data, gameTime);
                return;
            }
        }

        // 2. Calm temperament gaze / personal space cadence (zero pathfinding)
        if (governed) {
            return; // the mind decides where to look and how close to stand
        }
        long lookNext = data.getLong(NBT_LOOK_NEXT);
        if (gameTime >= lookNext && current == GestureState.CALM) {
            long interval = 25L + Math.round((1.0f - s.curiosityTrait) * 35.0f);
            data.putLong(NBT_LOOK_NEXT, gameTime + interval);

            double gazeRadius = 6.0 + 4.0 * s.curiosityTrait;
            ServerPlayer nearest = findNearestPlayer(level, mob, gazeRadius * gazeRadius);
            if (nearest != null) {
                double distSq = mob.distanceToSqr(nearest);
                double comfortDist = 2.5 + 3.0 * (1.0 - s.warmth) + 1.5 * (1.0 - s.boldness);
                if (s.boldness < 0.30f && s.warmth < 0.45f && distSq < comfortDist * comfortDist) {
                    // Shy peek: briefly glance aside and ease back slightly
                    s.setGesture(GestureState.SHY_PEEK);
                    data.putLong(NBT_GESTURE_UNTIL, gameTime + 15L);
                    Vec3 away = horizontalAway(mob, nearest);
                    Vec3 side = new Vec3(-away.z, 0.0, away.x);
                    cortex.body().nudge(away.x * 0.10, 0.0, away.z * 0.10);
                    cortex.body().lookAt(mob.getX() + side.x * 3.0, mob.getEyeY(), mob.getZ() + side.z * 3.0, 20.0f, 20.0f);
                } else {
                    cortex.body().lookAt(nearest, 20.0f + 15.0f * s.curiosityTrait, 25.0f);
                }
            }
        }
    }

    /** Shows a Tier-0 gesture until then. */
    public static void show(Mob mob, FluctlightState s, GestureState gesture, long until) {
        if (isTierZeroGesture(gesture) && !isTierOnePriorityGesture(s.gesture())) {
            s.setGesture(gesture);
            mob.getPersistentData().putLong(NBT_GESTURE_UNTIL, until);
        }
    }

    private static void applyWeaponReaction(
            Mob mob,
            Cortex cortex,
            boolean governed,
            FluctlightState s,
            ServerPlayer player,
            CompoundTag data,
            long gameTime
    ) {
        UUID pid = player.getUUID();
        float l = s.getLambda(pid.getMostSignificantBits(), pid.getLeastSignificantBits());
        float effectiveBoldness = s.boldness;
        if (l < -0.15f) {
            effectiveBoldness -= 0.15f;
        }
        // Past-hurt memory: this very player struck the mob recently, or abused it as its partner
        int slot = s.findSlot(pid.getMostSignificantBits(), pid.getLeastSignificantBits());
        boolean freshPain = slot >= 0 && s.harmTrace[slot] > 0.05f;
        boolean partnerAbuse = s.partnerAbuseAcc > 0.02f
                && s.isPartnerUuid(pid.getMostSignificantBits(), pid.getLeastSignificantBits());
        if (freshPain || partnerAbuse) {
            effectiveBoldness -= 0.08f;
        }

        Startle startle;
        GestureState gesture;
        long duration;
        double step = 0.0;
        double hop = 0.0;
        if (effectiveBoldness < 0.35f) {
            // Timid: flinch back 12 ticks and lower head
            startle = Startle.TIMID;
            gesture = GestureState.WEAPON_FLINCH;
            duration = 12L;
            step = 0.18;
            hop = 0.05;
        } else if (effectiveBoldness > 0.68f) {
            // Bold: step slightly forward and raise gaze squarely at the wielder
            startle = Startle.BOLD;
            gesture = GestureState.WEAPON_READY;
            duration = 16L;
            if (mob.distanceToSqr(player) > 4.0) {
                step = -0.12;
                hop = 0.02;
            }
        } else {
            // Measured: keep distance and watch cautiously
            startle = Startle.WARY;
            gesture = s.warmth < 0.45f ? GestureState.SHY_PEEK : GestureState.CALM;
            duration = 14L;
        }
        s.setGesture(gesture);
        data.putLong(NBT_GESTURE_UNTIL, gameTime + duration);
        data.putLong(NBT_WEAPON_CD, gameTime + WEAPON_COOLDOWN_TICKS);

        Vec3 away = horizontalAway(mob, player);
        if (governed) {
            cortex.onStartle(startle, player, gameTime + duration, away.x * step, hop, away.z * step, gameTime);
            return;
        }
        if (step != 0.0) {
            cortex.body().nudge(away.x * step, hop, away.z * step);
        }
        if (startle == Startle.WARY) {
            cortex.body().lookAt(player, 25.0f, 25.0f);
        } else {
            holdWeaponPosture(mob, player, gesture);
        }
    }

    private static void holdWeaponPosture(Mob mob, ServerPlayer player, GestureState gesture) {
        BodyController body = BodyController.of(mob);
        if (gesture == GestureState.WEAPON_FLINCH) {
            Vec3 away = horizontalAway(mob, player);
            body.lookAt(mob.getX() + away.x * 2.5, mob.getY() - 0.4, mob.getZ() + away.z * 2.5, 35.0f, 35.0f);
        } else {
            body.lookAt(player, 40.0f, 40.0f);
        }
    }

    private static Vec3 horizontalAway(Mob mob, ServerPlayer player) {
        Vec3 delta = mob.position().subtract(player.position());
        Vec3 horizontal = new Vec3(delta.x, 0.0, delta.z);
        return horizontal.lengthSqr() > 1e-4 ? horizontal.normalize() : new Vec3(1.0, 0.0, 0.0);
    }

    /** Who has just drawn a weapon this close to it, or null. Whether it saw that is another matter. */
    public static ServerPlayer whoDrew(ServerLevel level, Mob mob, double radius, long gameTime) {
        return findNearbyWeaponDrawer(level, mob, radius * radius, gameTime);
    }

    private static ServerPlayer findNearbyWeaponDrawer(ServerLevel level, Mob mob, double radiusSq, long gameTime) {
        ServerPlayer best = null;
        double bestDist = radiusSq;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            Long drawTick = PLAYER_LAST_DRAW_TICK.get(player.getUUID());
            if (drawTick == null || gameTime - drawTick > WEAPON_DRAW_WINDOW_TICKS) {
                continue;
            }
            if (!isWeapon(player.getMainHandItem())) {
                continue;
            }
            double d2 = mob.distanceToSqr(player);
            if (d2 <= bestDist) {
                bestDist = d2;
                best = player;
            }
        }
        return best;
    }

    private static ServerPlayer findNearestPlayer(ServerLevel level, Mob mob, double maxDistSq) {
        ServerPlayer best = null;
        double bestDist = maxDistSq;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            double d2 = mob.distanceToSqr(player);
            if (d2 <= bestDist) {
                bestDist = d2;
                best = player;
            }
        }
        return best;
    }

    private static boolean isTierZeroGesture(GestureState g) {
        return g == GestureState.WEAPON_FLINCH || g == GestureState.WEAPON_READY || g == GestureState.SHY_PEEK;
    }

    private static boolean isTierOnePriorityGesture(GestureState g) {
        return g == GestureState.RESCUE_HESITATE
                || g == GestureState.RESCUE_RUSH
                || g == GestureState.WAIT_LOOK_BACK
                || g == GestureState.FAREWELL_GIFT
                || g == GestureState.NIGHT_VIGIL
                || g == GestureState.AVERTING;
    }
}
