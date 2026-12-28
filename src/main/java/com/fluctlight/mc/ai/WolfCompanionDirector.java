package com.fluctlight.mc.ai;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.network.LifeRecordPayload;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.server.FluctlightServerHandler;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Tier-1 Companion Director for Wolves (max 4 per player, max 16 server-wide).
 *
 * Orchestrates:
 * - Daytime crisis rescue with 12-24 tick hesitation gaze (or immediate rush under lethal self-danger)
 * - Real combat wound tracking, real HP restoration care, mutual rescue, and partner abuse
 * - Laggard look-back wait when a companion falls behind
 * - Deterministic dawn evaluation (strictly once per day, bed-skip safe)
 * - Safe resting distance [1.8m, 8.5m] avoiding vanilla 12m teleport conflict
 * - On-camera farewell keepsake drop (Gnawed Bone, strictly once per lifetime) + LifeRecordPayload
 */
public final class WolfCompanionDirector {
    private static final double RESCUE_DETECT_RADIUS = 24.0;
    private static final double RESCUE_DETECT_RADIUS_SQ = RESCUE_DETECT_RADIUS * RESCUE_DETECT_RADIUS;
    private static final double FAREWELL_EYE_RADIUS_SQ = 12.0 * 12.0;
    private static final double FAREWELL_ABORT_RADIUS_SQ = 16.0 * 16.0;
    private static final double REST_CONTROL_MAX_DIST_SQ = 11.5 * 11.5;

    private static final String NBT_RESCUE_ATK_MOST = "fluctlight_rescue_atk_most";
    private static final String NBT_RESCUE_ATK_LEAST = "fluctlight_rescue_atk_least";
    private static final String NBT_RESCUE_HESITATE_UNTIL = "fluctlight_rescue_hesitate_until";
    private static final String NBT_RESCUE_RUSH_UNTIL = "fluctlight_rescue_rush_until";
    private static final String NBT_RESCUE_WOUND_WINDOW = "fluctlight_rescue_wound_window";
    private static final String NBT_RESCUE_NEXT_MOVE = "fluctlight_rescue_next_move";
    private static final String NBT_RESCUE_NEXT_ATK = "fluctlight_rescue_next_atk";

    private static final String NBT_PINCH_ATK_MOST = "fluctlight_pinch_atk_most";
    private static final String NBT_PINCH_ATK_LEAST = "fluctlight_pinch_atk_least";
    private static final String NBT_PINCH_UNTIL = "fluctlight_pinch_until";

    private static final String NBT_LAGGARD_UNTIL = "fluctlight_laggard_until";
    private static final String NBT_LAGGARD_CD = "fluctlight_laggard_cd";
    private static final String NBT_LAGGARD_X = "fluctlight_laggard_x";
    private static final String NBT_LAGGARD_Y = "fluctlight_laggard_y";
    private static final String NBT_LAGGARD_Z = "fluctlight_laggard_z";
    private static final String NBT_LAGGARD_SINCE = "fluctlight_laggard_since";

    private static final String NBT_FAREWELL_STAGE = "fluctlight_farewell_stage";
    private static final String NBT_FAREWELL_DEADLINE = "fluctlight_farewell_deadline";
    private static final String NBT_FAREWELL_NEXT_MOVE = "fluctlight_farewell_next_move";

    private static final String NBT_REST_NEXT_MOVE = "fluctlight_rest_next_move";
    private static final String NBT_REST_REACT_AT = "fluctlight_rest_react_at";
    private static final String NBT_AVERT_STARE_UNTIL = "fluctlight_avert_stare_until";
    private static final String NBT_REFUSE_UNTIL = "fluctlight_refuse_until";

    /** Bond granted by taming: above the 0.35 rescue threshold, so one accidental hit does not end it. */
    private static final float TAMED_LAMBDA = 0.45f;

    private WolfCompanionDirector() {
    }

    /**
     * Synchronizes cast membership (max 4/player, max 16 global) and triggers dawn evaluation once per day.
     */
    public static void updateCastStatusAndDawn(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        if (!wolf.isAlive() || wolf.isRemoved()) {
            return;
        }
        bindPartnerIfNeeded(level, wolf, s);

        UUID partnerId = getPartnerUuid(s);
        boolean eligible = partnerId != null && (wolf.isTame() || Math.abs(s.partnerLambda()) >= 0.35f);
        boolean acquired = eligible && ServerTickBudgets.tryAcquireCastSlot(wolf.getUUID(), partnerId);
        if (!acquired) {
            if (s.isCastMember) {
                // Demoted: memories stay, but no Tier-1 gesture may linger on an ordinary wolf
                s.isCastMember = false;
                ServerTickBudgets.releaseCastSlot(wolf.getUUID());
                s.setGesture(GestureState.CALM);
            }
            return;
        }
        s.isCastMember = true;

        evaluateDawn(level, wolf, s);
        dropInterruptedGesture(level, wolf, s);
        tryBeginFarewell(level, wolf, s, gameTime);
        checkLaggardCompanion(level, wolf, s, gameTime);
    }

    private static void bindPartnerIfNeeded(ServerLevel level, Wolf wolf, FluctlightState s) {
        UUID ownerId = wolf.getOwnerUUID();
        if (wolf.isTame() && ownerId != null) {
            long most = ownerId.getMostSignificantBits();
            long least = ownerId.getLeastSignificantBits();
            if (s.isPartnerUuid(most, least)) {
                return;
            }
            s.bindPrimaryPartner(most, least);
            // Accepting the bone is the start of the bond. The wolf has almost always observed the player
            // before being tamed, so an existing neutral slot must be raised too; an earned grudge is kept.
            float current = s.getLambda(most, least);
            if (current > -0.30f && current < TAMED_LAMBDA) {
                s.forceSetLambda(most, least, TAMED_LAMBDA, TAMED_LAMBDA);
            }
            int slot = s.findOrInsertSlot(most, least, TAMED_LAMBDA);
            if (slot >= 0 && s.lambda[slot] >= TAMED_LAMBDA) {
                s.baselineLambda[slot] = Math.max(s.baselineLambda[slot], TAMED_LAMBDA);
            }
            return;
        }
        // Untamed wolf: its strongest bond (|lambda| >= 0.35) with a player present here is its partner
        if (getPartnerUuid(s) != null && Math.abs(s.partnerLambda()) >= 0.35f) {
            return;
        }
        int best = -1;
        for (int k = 0; k < s.count; k++) {
            if (Math.abs(s.lambda[k]) >= 0.35f
                    && (best < 0 || Math.abs(s.lambda[k]) > Math.abs(s.lambda[best]))
                    && level.getPlayerByUUID(new UUID(s.uuidMost[k], s.uuidLeast[k])) != null) {
                best = k;
            }
        }
        if (best >= 0) {
            s.bindPrimaryPartner(s.uuidMost[best], s.uuidLeast[best]);
        }
    }

    /**
     * Dawn evaluation: strictly once per day (bed-skip safe via currentDay > lastEvaluatedDay).
     */
    private static void evaluateDawn(ServerLevel level, Wolf wolf, FluctlightState s) {
        long currentDay = level.getDayTime() / 24000L;
        if (s.lastEvaluatedDay < 0L || currentDay < s.lastEvaluatedDay) {
            // First sighting, or the clock was turned back (/time set): anchor without evaluating
            s.lastEvaluatedDay = currentDay;
            return;
        }
        if (currentDay == s.lastEvaluatedDay) {
            return;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        float partnerDeficit = 0.0f;
        if (partner != null && partner.distanceToSqr(wolf) <= 32.0 * 32.0) {
            partnerDeficit = FluctlightMath.clamp01(
                    1.0f - partner.getHealth() / Math.max(1.0f, partner.getMaxHealth())
            );
        }
        NightChoiceOutcome outcome = FluctlightMath.evaluateNightChoice(s, currentDay, partnerDeficit, partnerName(level, s));
        if (outcome == NightChoiceOutcome.HOLD && s.bondReleased && !s.pendingFarewell && s.partnerLambda() >= 0.35f) {
            // Care and rescues rebuilt the bond the hard way: the wolf is a companion again
            s.bondReleased = false;
            s.syncRevision++;
        }
        GestureState g = s.gesture();
        if (g != GestureState.RESCUE_HESITATE && g != GestureState.RESCUE_RUSH && g != GestureState.FAREWELL_GIFT) {
            s.setGesture(restingGesture(level, s));
        }
        FluctlightServerHandler.sendSync(level, wolf, s, true);
    }

    /**
     * The gesture a cast wolf falls back to when nothing urgent is going on.
     */
    private static GestureState restingGesture(ServerLevel level, FluctlightState s) {
        NightChoiceOutcome outcome = s.nightChoiceOutcome();
        if (outcome == NightChoiceOutcome.AVERT || s.bondReleased) {
            return GestureState.AVERTING;
        }
        if (outcome == NightChoiceOutcome.HESITATE && !level.isDay()) {
            return GestureState.NIGHT_VIGIL;
        }
        return GestureState.CALM;
    }

    /**
     * Clears gestures whose performer lost goal control (sit order, leash) and follows day/night for the vigil.
     */
    private static void dropInterruptedGesture(ServerLevel level, Wolf wolf, FluctlightState s) {
        GestureState g = s.gesture();
        boolean interrupted = isHeldByOwner(wolf) && (g == GestureState.RESCUE_HESITATE
                || g == GestureState.RESCUE_RUSH
                || g == GestureState.WAIT_LOOK_BACK);
        boolean resting = g == GestureState.CALM || g == GestureState.AVERTING || g == GestureState.NIGHT_VIGIL;
        if (interrupted || resting) {
            s.setGesture(restingGesture(level, s));
        }
    }

    private static boolean isHeldByOwner(Wolf wolf) {
        return wolf.isOrderedToSit() || wolf.isLeashed() || wolf.isPassenger();
    }

    /**
     * Returns true when FluctlightOverrideGoal should take Priority-0 MOVE/LOOK control for this Tier-1 wolf.
     * Must be true only while {@link #tryTickWolfGoal} really acts: holding the flags without acting would
     * freeze the wolf and disable vanilla follow, sit and combat.
     */
    public static boolean needsGoalControl(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        if (!s.isCastMember) {
            return false;
        }
        GestureState g = s.gesture();
        if (g == GestureState.FAREWELL_GIFT) {
            return true;
        }
        if (isHeldByOwner(wolf)) {
            return false;
        }
        return g == GestureState.RESCUE_HESITATE
                || g == GestureState.RESCUE_RUSH
                || g == GestureState.WAIT_LOOK_BACK
                || isStaring(wolf, gameTime)
                || holdsRestingDistance(level, wolf, s, partnerInLevel(level, s));
    }

    private static boolean isStaring(Wolf wolf, long gameTime) {
        return wolf.getTarget() == null && gameTime < wolf.getPersistentData().getLong(NBT_AVERT_STARE_UNTIL);
    }

    /**
     * Averting / released wolves keep their resting distance at night and whenever the partner is not
     * travelling; a hesitating wolf stands vigil at night. Combat and departures belong to vanilla.
     */
    private static boolean holdsRestingDistance(ServerLevel level, Wolf wolf, FluctlightState s, ServerPlayer partner) {
        if (partner == null || partner.isSpectator() || wolf.getTarget() != null || wolf.isInLove()
                || wolf.distanceToSqr(partner) > REST_CONTROL_MAX_DIST_SQ) {
            return false;
        }
        boolean night = !level.isDay();
        if (s.nightChoiceOutcome() == NightChoiceOutcome.AVERT || s.bondReleased) {
            return night || !isTravelling(partner);
        }
        return night && s.nightChoiceOutcome() == NightChoiceOutcome.HESITATE;
    }

    /**
     * Players move client-side, so getDeltaMovement() stays near zero on the server: use the known movement.
     */
    private static boolean isTravelling(ServerPlayer player) {
        return player.getKnownMovement().horizontalDistanceSqr() > 0.01;
    }

    /**
     * Executes Priority-0 Tier-1 companion behavior inside FluctlightOverrideGoal#tick.
     * Returns true if handled completely for this tick.
     */
    public static boolean tryTickWolfGoal(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        if (!needsGoalControl(level, wolf, s, gameTime)) {
            return false;
        }
        CompoundTag data = wolf.getPersistentData();
        ServerPlayer partner = partnerInLevel(level, s);
        GestureState g = s.gesture();
        boolean lyingAllowed = g == GestureState.AVERTING && !isStaring(wolf, gameTime);
        if (!lyingAllowed && wolf.isInSittingPose()) {
            wolf.setInSittingPose(false);
        }

        switch (g) {
            // 1. On-camera farewell choreography (highest priority)
            case FAREWELL_GIFT -> tickFarewellGift(level, wolf, s, partner, data, gameTime);
            // 2. Crisis rescue hesitation & rush
            case RESCUE_HESITATE -> tickRescueHesitate(level, wolf, s, partner, data, gameTime);
            case RESCUE_RUSH -> tickRescueRush(level, wolf, s, data, gameTime);
            // 3. Laggard look-back wait
            case WAIT_LOOK_BACK -> tickLaggardWait(level, wolf, s, partner, data, gameTime);
            default -> {
                if (isStaring(wolf, gameTime)) {
                    // 4. Averting wolf that refuses this crisis: it stops and only watches
                    wolf.getNavigation().stop();
                    if (partner != null) {
                        wolf.getLookControl().setLookAt(partner, 25.0f, 25.0f);
                    }
                } else if (partner != null) {
                    // 5. Safe resting distance (1.8m - 8.5m, never colliding with the 12m warp)
                    tickSafeRestingDistance(wolf, s, partner, data, gameTime);
                }
            }
        }
        return true;
    }

    /**
     * Vanilla OwnerHurtByTargetGoal would send every tamed wolf at the partner's attacker. A wolf that let go,
     * or that is refusing this crisis, must not come back through that side door. Self-defence stays allowed.
     */
    public static boolean refusesTarget(ServerLevel level, Wolf wolf, LivingEntity newTarget) {
        FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.isCastMember || newTarget == wolf.getLastHurtByMob()) {
            return false;
        }
        if (!s.bondReleased && level.getGameTime() >= wolf.getPersistentData().getLong(NBT_REFUSE_UNTIL)) {
            return false;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        return partner != null && partner.getLastHurtByMob() == newTarget;
    }

    /**
     * Called when a player takes damage from a living attacker.
     * Nearby Tier-1 wolves (<= 24m) evaluate turning back to rescue.
     */
    public static void onPartnerDamaged(ServerLevel level, ServerPlayer partner, LivingEntity attacker, float damage) {
        if (damage <= 0.0f || attacker == null || !attacker.isAlive() || attacker == partner
                || (attacker instanceof TamableAnimal pet && partner.getUUID().equals(pet.getOwnerUUID()))) {
            return;
        }
        long gameTime = level.getGameTime();
        long currentDay = level.getDayTime() / 24000L;
        UUID partnerId = partner.getUUID();
        long pMost = partnerId.getMostSignificantBits();
        long pLeast = partnerId.getLeastSignificantBits();

        List<Wolf> nearbyWolves = level.getEntitiesOfClass(
                Wolf.class,
                partner.getBoundingBox().inflate(RESCUE_DETECT_RADIUS),
                w -> w.isAlive() && !w.isRemoved()
        );

        for (Wolf wolf : nearbyWolves) {
            if (wolf == attacker || isHeldByOwner(wolf) || wolf.isAlliedTo(attacker)) {
                continue;
            }
            if (wolf.distanceToSqr(partner) > RESCUE_DETECT_RADIUS_SQ) {
                continue;
            }
            if (wolf.getHealth() < wolf.getMaxHealth() * 0.25f) {
                continue;
            }
            FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
            if (!s.isCastMember || s.partnerUuidMost != pMost || s.partnerUuidLeast != pLeast) {
                continue;
            }
            if (s.bondReleased) {
                continue;
            }
            GestureState g = s.gesture();
            if (g == GestureState.RESCUE_HESITATE || g == GestureState.RESCUE_RUSH || g == GestureState.FAREWELL_GIFT) {
                continue;
            }
            if (s.partnerLambda() < 0.35f) {
                continue;
            }

            // Deterministic AVERT 50% hesitation-failure check
            if (!FluctlightMath.shouldReturnOnPartnerCrisis(s, currentDay, wolf.getId())) {
                s.setGesture(GestureState.AVERTING);
                wolf.getPersistentData().putLong(NBT_AVERT_STARE_UNTIL, gameTime + 30L);
                wolf.getPersistentData().putLong(NBT_REFUSE_UNTIL, gameTime + 200L);
                if (wolf.getTarget() == attacker && wolf.getLastHurtByMob() != attacker) {
                    wolf.setTarget(null);
                }
                continue;
            }

            CompoundTag data = wolf.getPersistentData();
            UUID atkId = attacker.getUUID();
            data.putLong(NBT_RESCUE_ATK_MOST, atkId.getMostSignificantBits());
            data.putLong(NBT_RESCUE_ATK_LEAST, atkId.getLeastSignificantBits());
            data.putLong(NBT_RESCUE_RUSH_UNTIL, gameTime + 160L);
            data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 180L);

            boolean lethalSelfDanger = wolf.isOnFire()
                    || wolf.getHealth() < wolf.getMaxHealth() * 0.35f
                    || hasImminentCreeperWithin3m(level, wolf);

            // Already biting this attacker: there is nothing left to hesitate about
            boolean engaged = wolf.getTarget() == attacker && wolf.distanceToSqr(attacker) < 16.0;

            if (lethalSelfDanger || engaged) {
                s.setGesture(GestureState.RESCUE_RUSH);
                data.putLong(NBT_RESCUE_HESITATE_UNTIL, gameTime);
            } else {
                long hesitateTicks = 12L + Math.round(12.0f * (1.0f - s.boldness));
                s.setGesture(GestureState.RESCUE_HESITATE);
                data.putLong(NBT_RESCUE_HESITATE_UNTIL, gameTime + hesitateTicks);
                wolf.getNavigation().stop();
            }
            FluctlightServerHandler.sendSync(level, wolf, s, true);
        }
    }

    /**
     * Records real combat wounds during rescue, partner abuse, or pinch state for mutual rescue.
     */
    public static void onWolfDamaged(ServerLevel level, Wolf wolf, Entity attacker, float damage) {
        if (damage <= 0.0f) {
            return;
        }
        FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.isCastMember) {
            return;
        }
        long gameTime = level.getGameTime();
        int day = (int) (level.getDayTime() / 24000L) + 1;
        float dmgNorm = FluctlightMath.clamp01(damage / Math.max(1.0f, wolf.getMaxHealth()));
        CompoundTag data = wolf.getPersistentData();

        if (attacker instanceof LivingEntity livingAttacker) {
            UUID aid = livingAttacker.getUUID();
            if (aid.getMostSignificantBits() == s.partnerUuidMost && aid.getLeastSignificantBits() == s.partnerUuidLeast) {
                s.recordPartnerAbuse(dmgNorm, day, livingAttacker.getName().getString());
                FluctlightServerHandler.sendSync(level, wolf, s, true);
                return;
            }
            // Mark pinch state if wolf HP drops below 50% so partner can earn mutual rescue
            if (wolf.getHealth() < wolf.getMaxHealth() * 0.50f) {
                data.putLong(NBT_PINCH_ATK_MOST, aid.getMostSignificantBits());
                data.putLong(NBT_PINCH_ATK_LEAST, aid.getLeastSignificantBits());
                data.putLong(NBT_PINCH_UNTIL, gameTime + 100L);
            }
        }

        if (s.gesture() == GestureState.RESCUE_RUSH || gameTime <= data.getLong(NBT_RESCUE_WOUND_WINDOW)) {
            s.recordRescueWound(dmgNorm, day, partnerName(level, s));
            FluctlightServerHandler.sendSync(level, wolf, s, true);
        }
    }

    /**
     * Records mutual rescue when the partner strikes/kills an attacker that had a Tier-1 wolf in a pinch.
     */
    public static void onAttackerDamagedByPlayer(ServerLevel level, LivingEntity attacked, ServerPlayer player) {
        if (attacked == player || attacked == null) {
            return;
        }
        long gameTime = level.getGameTime();
        int day = (int) (level.getDayTime() / 24000L) + 1;
        UUID pid = player.getUUID();
        long pMost = pid.getMostSignificantBits();
        long pLeast = pid.getLeastSignificantBits();
        UUID aid = attacked.getUUID();
        long aMost = aid.getMostSignificantBits();
        long aLeast = aid.getLeastSignificantBits();

        List<Wolf> nearbyWolves = level.getEntitiesOfClass(
                Wolf.class,
                player.getBoundingBox().inflate(RESCUE_DETECT_RADIUS),
                w -> w.isAlive() && !w.isRemoved()
        );
        for (Wolf wolf : nearbyWolves) {
            FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
            if (!s.isCastMember || s.partnerUuidMost != pMost || s.partnerUuidLeast != pLeast) {
                continue;
            }
            CompoundTag data = wolf.getPersistentData();
            if (gameTime <= data.getLong(NBT_PINCH_UNTIL)
                    && data.getLong(NBT_PINCH_ATK_MOST) == aMost
                    && data.getLong(NBT_PINCH_ATK_LEAST) == aLeast) {
                data.putLong(NBT_PINCH_UNTIL, 0L);
                s.recordMutualRescue(day, player.getName().getString());
                FluctlightServerHandler.sendSync(level, wolf, s, true);
            }
        }
    }

    /**
     * Records partner care ONLY for actual HP restored (> 1% max HP). Full-HP feeding spam is ignored.
     */
    public static void onWolfHealed(ServerLevel level, Wolf wolf, Player carer, float actualRestoredNorm) {
        if (actualRestoredNorm <= 0.01f || carer == null) {
            return;
        }
        FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.isCastMember) {
            return;
        }
        UUID pid = carer.getUUID();
        if (!s.isPartnerUuid(pid.getMostSignificantBits(), pid.getLeastSignificantBits())) {
            return;
        }
        int day = (int) (level.getDayTime() / 24000L) + 1;
        s.recordPartnerCare(actualRestoredNorm, day, carer.getName().getString());
        s.addEligibility(pid.getMostSignificantBits(), pid.getLeastSignificantBits(), 0.0f,
                FluctlightMath.clamp01(0.80f * actualRestoredNorm));
        FluctlightServerHandler.sendSync(level, wolf, s, true);
    }

    /**
     * Sends the wolf's Life Record to its partner upon death and releases its cast slot.
     */
    public static void onWolfDeath(ServerLevel level, Wolf wolf) {
        FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
        if (s.isCastMember) {
            // The partner may be in another dimension: the record still reaches them
            ServerPlayer partner = partnerOnline(level, s);
            if (partner != null) {
                sendLifeRecord(wolf, s, partner, false);
            }
            s.isCastMember = false;
        }
        ServerTickBudgets.releaseCastSlot(wolf.getUUID());
    }

    /**
     * The keepsake is only ever handed over on camera: partner awake, within 12m, in real line of sight.
     */
    private static void tryBeginFarewell(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        if (!s.pendingFarewell || s.mementoDelivered || s.gesture() == GestureState.FAREWELL_GIFT
                || wolf.getTarget() != null || wolf.isPassenger()) {
            return;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        if (partner == null || partner.isSleeping() || partner.isSpectator()
                || wolf.distanceToSqr(partner) > FAREWELL_EYE_RADIUS_SQ) {
            return;
        }
        // No distance fallback here: without a raycast this tick, try again on the next update
        if (ServerTickBudgets.tryConsumeLos() && wolf.hasLineOfSight(partner)) {
            beginFarewellGift(wolf, s, wolf.getPersistentData(), gameTime);
        }
    }

    private static void beginFarewellGift(Wolf wolf, FluctlightState s, CompoundTag data, long gameTime) {
        s.setGesture(GestureState.FAREWELL_GIFT);
        data.putInt(NBT_FAREWELL_STAGE, 1);
        data.putLong(NBT_FAREWELL_DEADLINE, gameTime + 80L);
        data.putLong(NBT_FAREWELL_NEXT_MOVE, 0L);
    }

    private static void tickFarewellGift(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            ServerPlayer partner,
            CompoundTag data,
            long gameTime
    ) {
        int stage = data.getInt(NBT_FAREWELL_STAGE);
        long deadline = data.getLong(NBT_FAREWELL_DEADLINE);

        if (partner == null || !partner.isAlive()
                || (stage <= 1 && wolf.distanceToSqr(partner) > FAREWELL_ABORT_RADIUS_SQ)) {
            // Abort gracefully without dropping off-camera; keep pendingFarewell armed if undelivered
            s.setGesture(GestureState.AVERTING);
            data.putInt(NBT_FAREWELL_STAGE, 0);
            return;
        }

        if (stage <= 1) {
            // Stage 1: quietly walk to ~3.0m from partner
            wolf.getLookControl().setLookAt(partner, 25.0f, 25.0f);
            double d2 = wolf.distanceToSqr(partner);
            if (d2 <= 10.24 || gameTime >= deadline) {
                wolf.getNavigation().stop();
                // Drop Gnawed Bone strictly once per lifetime
                if (!s.mementoDelivered) {
                    s.mementoDelivered = true;
                    s.pendingFarewell = false;
                    ItemStack bone = new ItemStack(ModItems.GNAWED_BONE.get());
                    ItemEntity drop = new ItemEntity(level, wolf.getX(), wolf.getY() + 0.2, wolf.getZ(), bone);
                    drop.setPickUpDelay(10);
                    level.addFreshEntity(drop);
                    wolf.playSound(SoundEvents.WOLF_WHINE, 0.7f, 0.85f);
                    sendLifeRecord(wolf, s, partner, true);
                    FluctlightServerHandler.sendSync(level, wolf, s, true);
                }
                data.putInt(NBT_FAREWELL_STAGE, 2);
                data.putLong(NBT_FAREWELL_DEADLINE, gameTime + 30L); // 1.5s quiet gaze
            } else if (gameTime >= data.getLong(NBT_FAREWELL_NEXT_MOVE) && ServerTickBudgets.tryConsumePathfind(true)) {
                wolf.getNavigation().moveTo(partner, 0.95);
                data.putLong(NBT_FAREWELL_NEXT_MOVE, gameTime + 10L);
            }
        } else if (stage == 2) {
            // Stage 2: gaze quietly for 1.5s
            wolf.getNavigation().stop();
            wolf.getLookControl().setLookAt(partner, 20.0f, 20.0f);
            if (gameTime >= deadline) {
                data.putInt(NBT_FAREWELL_STAGE, 3);
                data.putLong(NBT_FAREWELL_DEADLINE, gameTime + 45L);
                data.putLong(NBT_FAREWELL_NEXT_MOVE, 0L);
            }
        } else {
            // Stage 3: turn face away and walk ~8.0m away
            Vec3 away = wolf.position().subtract(partner.position());
            Vec3 dir = away.lengthSqr() > 1e-4 ? new Vec3(away.x, 0.0, away.z).normalize() : new Vec3(1.0, 0.0, 0.0);
            Vec3 dest = partner.position().add(dir.scale(8.0));
            wolf.getLookControl().setLookAt(dest.x, wolf.getEyeY(), dest.z, 30.0f, 30.0f);

            if (wolf.distanceToSqr(partner) >= 49.0 || gameTime >= deadline) {
                wolf.getNavigation().stop();
                data.putInt(NBT_FAREWELL_STAGE, 0);
                s.setGesture(GestureState.AVERTING);
                FluctlightServerHandler.sendSync(level, wolf, s, true);
            } else if (gameTime >= data.getLong(NBT_FAREWELL_NEXT_MOVE) && ServerTickBudgets.tryConsumePathfind(true)) {
                wolf.getNavigation().moveTo(dest.x, dest.y, dest.z, 0.95);
                data.putLong(NBT_FAREWELL_NEXT_MOVE, gameTime + 12L);
            }
        }
    }

    private static void tickRescueHesitate(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            ServerPlayer partner,
            CompoundTag data,
            long gameTime
    ) {
        wolf.getNavigation().stop();
        if (partner != null) {
            boolean lookAtPartner = ((gameTime / 4L) & 1L) == 0L;
            if (lookAtPartner) {
                wolf.getLookControl().setLookAt(partner, 40.0f, 40.0f);
            } else {
                // Glance toward escape direction (opposite partner)
                Vec3 away = wolf.position().subtract(partner.position());
                Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                wolf.getLookControl().setLookAt(
                        wolf.getX() + dir.x * 5.0,
                        wolf.getEyeY(),
                        wolf.getZ() + dir.z * 5.0,
                        40.0f, 40.0f
                );
            }
        }

        if (gameTime >= data.getLong(NBT_RESCUE_HESITATE_UNTIL)) {
            s.setGesture(GestureState.RESCUE_RUSH);
            data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 120L);
            FluctlightServerHandler.sendSync(level, wolf, s, true);
        }
    }

    private static void tickRescueRush(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            CompoundTag data,
            long gameTime
    ) {
        long aMost = data.getLong(NBT_RESCUE_ATK_MOST);
        long aLeast = data.getLong(NBT_RESCUE_ATK_LEAST);
        Entity e = (aMost != 0L || aLeast != 0L) ? level.getEntity(new UUID(aMost, aLeast)) : null;
        LivingEntity attacker = (e instanceof LivingEntity living && living.isAlive()) ? living : null;

        if (attacker == null || gameTime >= data.getLong(NBT_RESCUE_RUSH_UNTIL)
                || wolf.getHealth() < wolf.getMaxHealth() * 0.20f) {
            wolf.setTarget(null);
            data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 60L);
            s.setGesture(restingGesture(level, s));
            FluctlightServerHandler.sendSync(level, wolf, s, true);
            return;
        }

        wolf.setTarget(attacker);
        wolf.getLookControl().setLookAt(attacker, 35.0f, 35.0f);
        if (gameTime >= data.getLong(NBT_RESCUE_NEXT_MOVE) && ServerTickBudgets.tryConsumePathfind(true)) {
            wolf.getNavigation().moveTo(attacker, 1.35);
            data.putLong(NBT_RESCUE_NEXT_MOVE, gameTime + 8L);
        }
        if (wolf.distanceToSqr(attacker) < 6.25 && gameTime >= data.getLong(NBT_RESCUE_NEXT_ATK)) {
            if (FluctlightOverrideGoal.safeAttack(wolf, attacker)) {
                s.helpedCount++;
            }
            data.putLong(NBT_RESCUE_NEXT_ATK, gameTime + 20L);
            data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 60L);
        }
    }

    private static void checkLaggardCompanion(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        CompoundTag data = wolf.getPersistentData();
        if (isHeldByOwner(wolf) || wolf.getTarget() != null || s.gesture() != GestureState.CALM) {
            data.putLong(NBT_LAGGARD_SINCE, 0L);
            return;
        }
        if (gameTime < data.getLong(NBT_LAGGARD_CD)) {
            return;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        if (partner == null || !isTravelling(partner) || wolf.distanceToSqr(partner) > 144.0) {
            data.putLong(NBT_LAGGARD_SINCE, 0L);
            return;
        }
        Vec3 heading = partner.getKnownMovement();
        // Check if another wolf owned by the same partner is lagging 8..18m behind
        UUID ownerId = partner.getUUID();
        Wolf laggard = null;
        List<Wolf> peers = level.getEntitiesOfClass(
                Wolf.class,
                wolf.getBoundingBox().inflate(18.0),
                w -> w != wolf && w.isAlive() && !w.isOrderedToSit() && ownerId.equals(w.getOwnerUUID())
        );
        for (Wolf peer : peers) {
            double d2 = wolf.distanceToSqr(peer);
            // "Behind" = against the partner's heading
            Vec3 toPeer = peer.position().subtract(wolf.position());
            if (d2 >= 64.0 && d2 <= 324.0 && toPeer.x * heading.x + toPeer.z * heading.z < 0.0) {
                laggard = peer;
                break;
            }
        }
        if (laggard != null) {
            long since = data.getLong(NBT_LAGGARD_SINCE);
            if (since <= 0L) {
                data.putLong(NBT_LAGGARD_SINCE, gameTime);
            } else if (gameTime - since >= 30L) {
                data.putLong(NBT_LAGGARD_SINCE, 0L);
                data.putLong(NBT_LAGGARD_UNTIL, gameTime + 20L);
                data.putLong(NBT_LAGGARD_CD, gameTime + 400L);
                data.putDouble(NBT_LAGGARD_X, laggard.getX());
                data.putDouble(NBT_LAGGARD_Y, laggard.getEyeY());
                data.putDouble(NBT_LAGGARD_Z, laggard.getZ());
                s.setGesture(GestureState.WAIT_LOOK_BACK);
                int day = (int) (level.getDayTime() / 24000L) + 1;
                s.recordEpisode(FactType.WAITED_FOR_LAGGARD, day, laggard.getName().getString(), false);
                FluctlightServerHandler.sendSync(level, wolf, s, true);
            }
        } else {
            data.putLong(NBT_LAGGARD_SINCE, 0L);
        }
    }

    private static void tickLaggardWait(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            ServerPlayer partner,
            CompoundTag data,
            long gameTime
    ) {
        wolf.getNavigation().stop();
        boolean lookBack = ((gameTime / 5L) & 1L) == 0L;
        if (lookBack) {
            wolf.getLookControl().setLookAt(
                    data.getDouble(NBT_LAGGARD_X),
                    data.getDouble(NBT_LAGGARD_Y),
                    data.getDouble(NBT_LAGGARD_Z),
                    30.0f, 30.0f
            );
        } else if (partner != null) {
            wolf.getLookControl().setLookAt(partner, 30.0f, 30.0f);
        }

        if (gameTime >= data.getLong(NBT_LAGGARD_UNTIL)) {
            s.setGesture(restingGesture(level, s));
        }
    }

    private static void tickSafeRestingDistance(
            Wolf wolf,
            FluctlightState s,
            ServerPlayer partner,
            CompoundTag data,
            long gameTime
    ) {
        boolean averting = s.nightChoiceOutcome() == NightChoiceOutcome.AVERT || s.bondReleased;
        double targetDist = s.targetRestingDistance(); // strictly clamped [1.8, 8.5]
        double dist = Math.sqrt(wolf.distanceToSqr(partner));

        Vec3 fromPartner = wolf.position().subtract(partner.position());
        Vec3 flat = new Vec3(fromPartner.x, 0.0, fromPartner.z);
        Vec3 dir = flat.lengthSqr() > 1e-4 ? flat.normalize() : new Vec3(1.0, 0.0, 0.0);

        if (averting) {
            // Gaze perpendicular to the partner
            wolf.getLookControl().setLookAt(
                    wolf.getX() - dir.z * 4.0,
                    wolf.getEyeY() - 0.2,
                    wolf.getZ() + dir.x * 4.0,
                    20.0f, 20.0f
            );
        } else {
            wolf.getLookControl().setLookAt(partner, 15.0f, 15.0f);
        }

        if (dist >= targetDist - 1.2 && dist <= targetDist + 1.2) {
            wolf.getNavigation().stop();
            data.putLong(NBT_REST_REACT_AT, 0L);
            // The averting wolf lies down where it is; the hesitating one stays on its feet all night
            if (averting && !wolf.isInSittingPose()) {
                wolf.setInSittingPose(true);
            }
            return;
        }

        if (averting) {
            // It answers late: 20-35 ticks, fixed per individual
            long reactAt = data.getLong(NBT_REST_REACT_AT);
            if (reactAt <= 0L) {
                reactAt = gameTime + 20L + Math.floorMod(wolf.getId(), 16);
                data.putLong(NBT_REST_REACT_AT, reactAt);
            }
            if (gameTime < reactAt) {
                return;
            }
            if (wolf.isInSittingPose()) {
                wolf.setInSittingPose(false);
            }
        }
        if (gameTime >= data.getLong(NBT_REST_NEXT_MOVE) && ServerTickBudgets.tryConsumePathfind(false)) {
            Vec3 dest = partner.position().add(dir.scale(targetDist));
            wolf.getNavigation().moveTo(dest.x, dest.y, dest.z, 0.95);
            data.putLong(NBT_REST_NEXT_MOVE, gameTime + 20L);
        }
    }

    private static void sendLifeRecord(Wolf wolf, FluctlightState s, ServerPlayer partner, boolean partedByRelease) {
        // Fake players of other mods have no channel; sending would throw inside the entity tick
        if (partner.connection == null || !partner.connection.hasChannel(LifeRecordPayload.TYPE)) {
            return;
        }
        List<FluctlightSyncPayload.FactEntry> entries = new ArrayList<>(s.lifeRecordCount);
        for (int i = 0; i < s.lifeRecordCount; i++) {
            String subj = s.lifeSubjects[i] != null ? s.lifeSubjects[i] : "";
            entries.add(new FluctlightSyncPayload.FactEntry(s.lifeTypes[i], s.lifeDays[i], subj));
        }
        String epithetKey = selectEpithetKey(s, partedByRelease);
        int totalDays = Math.max(1, s.totalCompanionDays);
        int tempted = Math.max(0, s.temptedKeptNights + (partedByRelease ? 1 : 0));
        int kept = Math.max(0, s.temptedKeptNights);

        PacketDistributor.sendToPlayer(
                partner,
                new LifeRecordPayload(
                        wolf.getName().getString(),
                        epithetKey,
                        totalDays,
                        tempted,
                        kept,
                        partedByRelease,
                        entries
                )
        );
    }

    private static String selectEpithetKey(FluctlightState s, boolean partedByRelease) {
        if (partedByRelease || s.bondReleased) {
            return "epithet.fluctlight.walked_away";
        }
        for (int i = 0; i < s.lifeRecordCount; i++) {
            if (s.lifeTypes[i] == FactType.RETURNED_TO_RESCUE.id()) {
                return "epithet.fluctlight.shield_bearer";
            }
        }
        if (s.temptedKeptNights > 0 || s.partnerLambda() >= 0.45f) {
            return "epithet.fluctlight.stayed_to_end";
        }
        return "epithet.fluctlight.wary_soul";
    }

    private static boolean hasImminentCreeperWithin3m(ServerLevel level, Wolf wolf) {
        List<Creeper> creepers = level.getEntitiesOfClass(
                Creeper.class,
                wolf.getBoundingBox().inflate(3.0),
                c -> c.isAlive() && c.getSwellDir() > 0
        );
        return !creepers.isEmpty();
    }

    private static String partnerName(ServerLevel level, FluctlightState s) {
        ServerPlayer online = partnerOnline(level, s);
        if (online != null) {
            return online.getName().getString();
        }
        UUID id = getPartnerUuid(s);
        GameProfileCache cache = level.getServer().getProfileCache();
        return id == null || cache == null ? "" : cache.get(id).map(GameProfile::getName).orElse("");
    }

    private static UUID getPartnerUuid(FluctlightState s) {
        if (s.partnerUuidMost == 0L && s.partnerUuidLeast == 0L) {
            return null;
        }
        return new UUID(s.partnerUuidMost, s.partnerUuidLeast);
    }

    /**
     * The partner, only if present in the same level (coordinates of other dimensions are not comparable).
     */
    private static ServerPlayer partnerInLevel(ServerLevel level, FluctlightState s) {
        UUID id = getPartnerUuid(s);
        return id != null && level.getPlayerByUUID(id) instanceof ServerPlayer sp && sp.isAlive() ? sp : null;
    }

    private static ServerPlayer partnerOnline(ServerLevel level, FluctlightState s) {
        UUID id = getPartnerUuid(s);
        if (id == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(id);
    }
}
