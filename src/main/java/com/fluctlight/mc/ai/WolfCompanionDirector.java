package com.fluctlight.mc.ai;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.core.mind.CompanionScene;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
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
    /** Within arm's reach, measured to where the partner really stands. */
    private static final double FAREWELL_HANDOVER_RADIUS_SQ = 3.2 * 3.2;
    private static final double FAREWELL_APPROACH = 2.4;
    private static final long FAREWELL_APPROACH_TICKS = 160L;
    private static final long FAREWELL_RETRY_TICKS = 200L;
    private static final double REST_CONTROL_MAX_DIST_SQ = 11.5 * 11.5;

    private static final String NBT_RESCUE_ATK_MOST = "fluctlight_rescue_atk_most";
    private static final String NBT_RESCUE_ATK_LEAST = "fluctlight_rescue_atk_least";
    private static final String NBT_RESCUE_HESITATE_UNTIL = "fluctlight_rescue_hesitate_until";
    private static final String NBT_RESCUE_RUSH_UNTIL = "fluctlight_rescue_rush_until";
    private static final String NBT_RESCUE_WOUND_WINDOW = "fluctlight_rescue_wound_window";
    private static final String NBT_RESCUE_NEXT_LOOK = "fluctlight_rescue_next_look";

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
    private static final String NBT_FAREWELL_NEXT_LOOK = "fluctlight_farewell_next_look";
    private static final String NBT_FAREWELL_RETRY = "fluctlight_farewell_retry";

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

    /**
     * The owner of a tamed animal is its partner, whatever the species.
     */
    public static void bindOwner(TamableAnimal pet, FluctlightState s) {
        UUID ownerId = pet.getOwnerUUID();
        if (!pet.isTame() || ownerId == null) {
            return;
        }
        long most = ownerId.getMostSignificantBits();
        long least = ownerId.getLeastSignificantBits();
        if (s.isPartnerUuid(most, least)) {
            return;
        }
        s.bindPrimaryPartner(most, least);
        // Accepting the bone is the start of the bond. The animal has almost always observed the player
        // before being tamed, so an existing neutral slot must be raised too; an earned grudge is kept.
        float current = s.getLambda(most, least);
        if (current > -0.30f && current < TAMED_LAMBDA) {
            s.forceSetLambda(most, least, TAMED_LAMBDA, TAMED_LAMBDA);
        }
        int slot = s.findOrInsertSlot(most, least, TAMED_LAMBDA);
        if (slot >= 0 && s.lambda[slot] >= TAMED_LAMBDA) {
            s.baselineLambda[slot] = Math.max(s.baselineLambda[slot], TAMED_LAMBDA);
        }
    }

    private static void bindPartnerIfNeeded(ServerLevel level, Wolf wolf, FluctlightState s) {
        if (wolf.isTame() && wolf.getOwnerUUID() != null) {
            bindOwner(wolf, s);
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
     * Clears gestures whose performer lost goal control (sit order, leash, breeding) and follows day/night for the vigil.
     */
    private static void dropInterruptedGesture(ServerLevel level, Wolf wolf, FluctlightState s) {
        GestureState g = s.gesture();
        // An interrupted farewell stays pending and begins anew once the wolf is free
        boolean interrupted = (isHeldByOwner(wolf) || wolf.isInLove()) && (g == GestureState.RESCUE_HESITATE
                || g == GestureState.RESCUE_RUSH
                || g == GestureState.WAIT_LOOK_BACK
                || g == GestureState.FAREWELL_GIFT);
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
        // Fire, lava and drowning come before every gesture: vanilla panics and swims
        return !Cortex.of(wolf).inBodilyDanger()
                && (scene(wolf, s, gameTime) != CompanionScene.NONE
                || (s.isCastMember && holdsRestingDistance(level, wolf, s, partnerInLevel(level, s))));
    }

    /**
     * The scene this wolf is in the middle of. Changes nothing.
     */
    public static CompanionScene scene(Wolf wolf, FluctlightState s, long gameTime) {
        if (!s.isCastMember || isHeldByOwner(wolf)) {
            return CompanionScene.NONE;
        }
        return switch (s.gesture()) {
            case FAREWELL_GIFT -> CompanionScene.FAREWELL;
            case RESCUE_HESITATE, RESCUE_RUSH -> CompanionScene.RESCUE;
            case WAIT_LOOK_BACK -> CompanionScene.LOOK_BACK;
            default -> isStaring(wolf, gameTime) ? CompanionScene.REFUSAL : CompanionScene.NONE;
        };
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
                || isHeldByOwner(wolf) || Cortex.of(wolf).inBodilyDanger()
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
        if (scene(wolf, s, gameTime) != CompanionScene.NONE) {
            performScene(level, wolf, s, gameTime);
        } else {
            ServerPlayer partner = partnerInLevel(level, s);
            if (partner != null) {
                // Safe resting distance (1.8m - 8.5m, never colliding with the 12m warp)
                tickSafeRestingDistance(wolf, s, partner, wolf.getPersistentData(), gameTime);
            }
        }
        return true;
    }

    /**
     * Plays the current scene for one tick. Used by the v0.3 goal and by the cortex alike.
     *
     * @return BLOCKED if a rescue finds no way; everything else goes on by itself
     */
    public static MindActionResult performScene(ServerLevel level, Wolf wolf, FluctlightState s, long gameTime) {
        CompoundTag data = wolf.getPersistentData();
        ServerPlayer partner = partnerInLevel(level, s);
        // Real coordinates of the partner are not used below: only where the wolf saw or heard them
        Sighting known = Cortex.of(wolf).partnerSighting(level, gameTime);
        BodyController body = BodyController.of(wolf);
        body.lieDown(false);
        switch (s.gesture()) {
            // 1. On-camera farewell choreography (highest priority)
            case FAREWELL_GIFT -> tickFarewellGift(level, wolf, s, partner, known, data, gameTime);
            // 2. Crisis rescue hesitation & rush
            case RESCUE_HESITATE -> tickRescueHesitate(level, wolf, s, known, data, gameTime);
            case RESCUE_RUSH -> {
                return tickRescueRush(level, wolf, s, data, gameTime);
            }
            // 3. Laggard look-back wait
            case WAIT_LOOK_BACK -> tickLaggardWait(level, wolf, s, known, data, gameTime);
            // 4. Averting wolf that refuses this crisis: it stops and only watches
            default -> {
                body.halt();
                body.lookAt(known, 25.0f, 25.0f, gameTime);
            }
        }
        return MindActionResult.RUNNING;
    }

    /**
     * Vanilla OwnerHurtByTargetGoal would send every tamed wolf at the partner's attacker. A wolf that let go,
     * or that is refusing this crisis, must not come back through that side door. Self-defence stays allowed.
     */
    public static boolean refusesTarget(ServerLevel level, Wolf wolf, LivingEntity newTarget) {
        FluctlightState s = wolf.getData(FluctlightAttachments.FLUCTLIGHT);
        if (newTarget == wolf.getLastHurtByMob()) {
            return false;
        }
        boolean refusing = s.isCastMember && level.getGameTime() < wolf.getPersistentData().getLong(NBT_REFUSE_UNTIL);
        if (!s.bondReleased && !refusing) {
            return false;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        // One that let go no longer hunts what its former partner hunts, either
        return partner != null && (partner.getLastHurtByMob() == newTarget
                || (s.bondReleased && partner.getLastHurtMob() == newTarget));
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
            if (wolf == attacker || wolf.isAlliedTo(attacker)) {
                continue;
            }
            // An order to sit is absolute unless the server allows breaking it; a leash or a boat always holds
            boolean seated = wolf.isOrderedToSit() && !wolf.isLeashed() && !wolf.isPassenger()
                    && FluctlightConfig.allowSitBreakOnCrisis();
            if (isHeldByOwner(wolf) && !seated) {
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
                if (seated) {
                    continue; // it simply stays where it was told to
                }
                s.setGesture(GestureState.AVERTING);
                wolf.getPersistentData().putLong(NBT_AVERT_STARE_UNTIL, gameTime + 30L);
                wolf.getPersistentData().putLong(NBT_REFUSE_UNTIL, gameTime + 200L);
                if (wolf.getLastHurtByMob() != attacker) {
                    BodyController.of(wolf).spare(attacker);
                }
                continue;
            }

            if (seated) {
                wolf.setOrderedToSit(false);
                wolf.setInSittingPose(false);
            }
            Cortex.of(wolf).hearFoe(partner, attacker, gameTime);
            CompoundTag data = wolf.getPersistentData();
            data.putLong(NBT_RESCUE_NEXT_LOOK, 0L);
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
                BodyController.of(wolf).halt();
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
                || wolf.getTarget() != null || isHeldByOwner(wolf) || wolf.isInLove()
                || gameTime < wolf.getPersistentData().getLong(NBT_FAREWELL_RETRY)
                || Cortex.of(wolf).inBodilyDanger()) {
            return;
        }
        ServerPlayer partner = partnerInLevel(level, s);
        if (!canReceive(wolf, partner, FAREWELL_EYE_RADIUS_SQ)) {
            return;
        }
        // Without a raycast left this tick (UNKNOWN), try again on the next update
        if (ServerTickBudgets.hasLineOfSightBudgeted(wolf, partner, true) == Sight.VISIBLE) {
            beginFarewellGift(wolf, s, wolf.getPersistentData(), gameTime);
        }
    }

    private static boolean canReceive(Wolf wolf, ServerPlayer partner, double radiusSq) {
        return partner != null && partner.isAlive() && !partner.isSleeping() && !partner.isSpectator()
                && wolf.distanceToSqr(partner) <= radiusSq;
    }

    private static void beginFarewellGift(Wolf wolf, FluctlightState s, CompoundTag data, long gameTime) {
        s.setGesture(GestureState.FAREWELL_GIFT);
        data.putInt(NBT_FAREWELL_STAGE, 1);
        data.putLong(NBT_FAREWELL_DEADLINE, gameTime + FAREWELL_APPROACH_TICKS);
    }

    private static void tickFarewellGift(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            ServerPlayer partner,
            Sighting known,
            CompoundTag data,
            long gameTime
    ) {
        int stage = data.getInt(NBT_FAREWELL_STAGE);
        long deadline = data.getLong(NBT_FAREWELL_DEADLINE);
        BodyController body = BodyController.of(wolf);

        if (stage <= 1) {
            // Stage 1: quietly walk to ~3.0m from partner and hand over the keepsake
            if (s.mementoDelivered || !canReceive(wolf, partner, FAREWELL_ABORT_RADIUS_SQ)) {
                abortFarewell(s, data, gameTime);
                return;
            }
            body.lookAt(known, 25.0f, 25.0f, gameTime);
            if (known.known()) {
                body.walkTo(known, 0.95, FAREWELL_APPROACH, PathLane.URGENT, gameTime);
            }
            // The world may have changed since the scene began: everything is checked again right here
            Sight sight = Sight.HIDDEN;
            if (canReceive(wolf, partner, FAREWELL_HANDOVER_RADIUS_SQ) && gameTime >= data.getLong(NBT_FAREWELL_NEXT_LOOK)) {
                sight = ServerTickBudgets.hasLineOfSightBudgeted(wolf, partner, true);
                data.putLong(NBT_FAREWELL_NEXT_LOOK, gameTime + (sight == Sight.HIDDEN ? 5L : 1L));
            }
            if (sight != Sight.VISIBLE) {
                // Too far, behind something, or no raycast left for too long: nothing is dropped from afar
                if (gameTime >= deadline) {
                    body.halt();
                    abortFarewell(s, data, gameTime);
                }
                return;
            }
            if (!handOverMemento(level, wolf, s)) {
                body.halt();
                abortFarewell(s, data, gameTime);
                return;
            }
            body.halt();
            wolf.playSound(SoundEvents.WOLF_WHINE, 0.7f, 0.85f);
            sendLifeRecord(wolf, s, partner, true);
            FluctlightServerHandler.sendSync(level, wolf, s, true);
            data.putInt(NBT_FAREWELL_STAGE, 2);
            data.putLong(NBT_FAREWELL_DEADLINE, gameTime + 30L); // 1.5s quiet gaze
        } else if (partner == null) {
            endFarewell(level, wolf, s, data);
        } else if (stage == 2) {
            // Stage 2: gaze quietly for 1.5s
            body.halt();
            body.lookAt(known, 20.0f, 20.0f, gameTime);
            if (gameTime >= deadline) {
                data.putInt(NBT_FAREWELL_STAGE, 3);
                data.putLong(NBT_FAREWELL_DEADLINE, gameTime + 45L);
            }
        } else {
            // Stage 3: turn face away and walk ~8.0m away
            Vec3 from = known.known() ? new Vec3(known.x, known.y, known.z) : wolf.position();
            Vec3 away = wolf.position().subtract(from).multiply(1.0, 0.0, 1.0);
            Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
            Vec3 dest = from.add(dir.scale(8.0));
            body.lookAt(dest.x, wolf.getEyeY(), dest.z, 30.0f, 30.0f);
            if (wolf.distanceToSqr(partner) >= 49.0 || gameTime >= deadline) {
                body.halt();
                endFarewell(level, wolf, s, data);
            } else {
                body.walkTo(dest.x, dest.y, dest.z, 0.95, 1.0, PathLane.URGENT, gameTime);
            }
        }
    }

    /**
     * Drops the Gnawed Bone, once per lifetime. It counts as delivered only when the world really took it:
     * another mod may refuse the entity, and joining the level may call back into this wolf.
     */
    private static boolean handOverMemento(ServerLevel level, Wolf wolf, FluctlightState s) {
        if (s.mementoDelivered || s.mementoInFlight || !wolf.isAlive() || wolf.isRemoved()) {
            return false;
        }
        s.mementoInFlight = true;
        try {
            ItemStack bone = new ItemStack(ModItems.GNAWED_BONE.get());
            ItemEntity drop = new ItemEntity(level, wolf.getX(), wolf.getY() + 0.2, wolf.getZ(), bone);
            drop.setPickUpDelay(10);
            if (!level.addFreshEntity(drop)) {
                return false;
            }
            s.mementoDelivered = true;
            s.pendingFarewell = false;
            return true;
        } finally {
            s.mementoInFlight = false;
        }
    }

    /** Nothing was handed over: the farewell stays pending for a better moment. */
    private static void abortFarewell(FluctlightState s, CompoundTag data, long gameTime) {
        s.setGesture(GestureState.AVERTING);
        data.putInt(NBT_FAREWELL_STAGE, 0);
        data.putLong(NBT_FAREWELL_RETRY, gameTime + FAREWELL_RETRY_TICKS);
    }

    private static void endFarewell(ServerLevel level, Wolf wolf, FluctlightState s, CompoundTag data) {
        data.putInt(NBT_FAREWELL_STAGE, 0);
        s.setGesture(GestureState.AVERTING);
        FluctlightServerHandler.sendSync(level, wolf, s, true);
    }

    private static void tickRescueHesitate(
            ServerLevel level,
            Wolf wolf,
            FluctlightState s,
            Sighting partner,
            CompoundTag data,
            long gameTime
    ) {
        BodyController body = BodyController.of(wolf);
        body.halt();
        if (partner.known()) {
            boolean lookAtPartner = ((gameTime / 4L) & 1L) == 0L;
            if (lookAtPartner) {
                body.lookAt(partner, 40.0f, 40.0f, gameTime);
            } else {
                // Glance toward escape direction (opposite partner)
                Vec3 away = wolf.position().subtract(partner.x, partner.y, partner.z);
                Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                body.lookAt(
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

    private static MindActionResult tickRescueRush(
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

        Cortex cortex = Cortex.of(wolf);
        Sighting foe = cortex.foe();
        if (attacker == null || !foe.is(aMost, aLeast) || gameTime >= data.getLong(NBT_RESCUE_RUSH_UNTIL)
                || wolf.getHealth() < wolf.getMaxHealth() * 0.20f) {
            endRescue(level, wolf, s, data, gameTime);
            return MindActionResult.RUNNING;
        }
        if (gameTime >= data.getLong(NBT_RESCUE_NEXT_LOOK)) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(wolf, attacker, true);
            Vec3 heading = attacker.getKnownMovement();
            foe.look(sight, aMost, aLeast, attacker.getX(), attacker.getY(), attacker.getZ(), heading.x, heading.z, gameTime);
            data.putLong(NBT_RESCUE_NEXT_LOOK, gameTime + (sight == Sight.UNKNOWN ? 1L : 5L));
        }

        BodyController body = cortex.body();
        body.engage(attacker);
        // Runs to where it last saw or heard the attacker, not to where it is behind a wall
        body.lookAt(foe, 35.0f, 35.0f, gameTime);
        MindActionResult way = body.walkTo(foe, 1.35, foe.visible() ? 1.0 : 1.8, PathLane.URGENT, gameTime);
        if (way == MindActionResult.SUCCEEDED && foe.sight == Sight.HIDDEN) {
            endRescue(level, wolf, s, data, gameTime); // nobody here any more
            return MindActionResult.RUNNING;
        }
        if (body.strike(attacker, gameTime)) {
            s.helpedCount++;
            data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 60L);
        }
        return way == MindActionResult.BLOCKED ? way : MindActionResult.RUNNING;
    }

    private static void endRescue(ServerLevel level, Wolf wolf, FluctlightState s, CompoundTag data, long gameTime) {
        BodyController.of(wolf).disengage();
        data.putLong(NBT_RESCUE_WOUND_WINDOW, gameTime + 60L);
        s.setGesture(restingGesture(level, s));
        FluctlightServerHandler.sendSync(level, wolf, s, true);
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
            Sighting partner,
            CompoundTag data,
            long gameTime
    ) {
        BodyController body = BodyController.of(wolf);
        body.halt();
        boolean lookBack = ((gameTime / 5L) & 1L) == 0L;
        if (lookBack) {
            body.lookAt(
                    data.getDouble(NBT_LAGGARD_X),
                    data.getDouble(NBT_LAGGARD_Y),
                    data.getDouble(NBT_LAGGARD_Z),
                    30.0f, 30.0f
            );
        } else {
            body.lookAt(partner, 30.0f, 30.0f, gameTime);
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
        BodyController body = BodyController.of(wolf);
        boolean averting = s.nightChoiceOutcome() == NightChoiceOutcome.AVERT || s.bondReleased;
        double targetDist = s.targetRestingDistance(); // strictly clamped [1.8, 8.5]
        double dist = Math.sqrt(wolf.distanceToSqr(partner));

        Vec3 fromPartner = wolf.position().subtract(partner.position());
        Vec3 flat = new Vec3(fromPartner.x, 0.0, fromPartner.z);
        Vec3 dir = flat.lengthSqr() > 1e-4 ? flat.normalize() : new Vec3(1.0, 0.0, 0.0);

        if (averting) {
            // Gaze perpendicular to the partner
            body.lookAt(
                    wolf.getX() - dir.z * 4.0,
                    wolf.getEyeY() - 0.2,
                    wolf.getZ() + dir.x * 4.0,
                    20.0f, 20.0f
            );
        } else {
            body.lookAt(partner, 15.0f, 15.0f);
        }

        if (dist >= targetDist - 1.2 && dist <= targetDist + 1.2) {
            body.halt();
            data.putLong(NBT_REST_REACT_AT, 0L);
            // The averting wolf lies down where it is; the hesitating one stays on its feet all night
            body.lieDown(averting);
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
        }
        body.lieDown(false);
        Vec3 dest = partner.position().add(dir.scale(targetDist));
        body.walkTo(dest.x, dest.y, dest.z, 0.95, 1.0, PathLane.COMPANION, gameTime);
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
            return "epithet.flickermark.walked_away";
        }
        for (int i = 0; i < s.lifeRecordCount; i++) {
            if (s.lifeTypes[i] == FactType.RETURNED_TO_RESCUE.id()) {
                return "epithet.flickermark.shield_bearer";
            }
        }
        if (s.temptedKeptNights > 0 || s.partnerLambda() >= 0.45f) {
            return "epithet.flickermark.stayed_to_end";
        }
        return "epithet.flickermark.wary_soul";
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
