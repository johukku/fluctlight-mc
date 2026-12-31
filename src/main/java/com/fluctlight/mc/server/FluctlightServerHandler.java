package com.fluctlight.mc.server;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.ai.TierZeroGestureHooks;
import com.fluctlight.mc.ai.WolfCompanionDirector;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.RewriteEvent;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.item.LambdaInjectorItem;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.network.RewriteEffectPayload;
import com.fluctlight.mc.entity.TossedItem;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.TreatyLedger;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.Stillness;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.realm.RealmDirector;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import com.fluctlight.mc.society.Ecology;
import com.fluctlight.mc.society.MonsterConduct;
import com.fluctlight.mc.society.VillageToss;
import com.fluctlight.mc.society.PackHunt;
import com.fluctlight.mc.society.SlimeConduct;
import com.fluctlight.mc.society.SocietyDirector;
import com.fluctlight.mc.society.VexBond;
import com.fluctlight.mc.society.VillagerEcho;
import com.fluctlight.mc.core.social.Appetite;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.SpeciesTemperament;
import com.fluctlight.mc.world.DeprivationBeaconTracker;
import com.fluctlight.mc.world.SpatialMobGrid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class FluctlightServerHandler {
    private static final double OBSERVATION_RADIUS = 16.0;
    private static final double LOD0_SQ = 24.0 * 24.0;
    private static final double LOD1_SQ = 48.0 * 48.0;
    private static final double LOD2_SQ = 96.0 * 96.0;
    private static final float SPAWN_TEMPERAMENT_SIGMA = 0.16f;

    /** Neither injector nor anchor nor grief gets anywhere with a warden. */
    private static final float WARDEN_UNMOVED = 0.95f;

    private static final long HEARTBEAT_TICKS = 40L;
    private static final long COMMAND_LEASE_TICKS = 100L;

    private final Map<ResourceKey<Level>, SpatialMobGrid> grids = new HashMap<>();
    private final Map<ResourceKey<Level>, Long> nextGridRebuild = new HashMap<>();
    /** Mobs of each level, refreshed together with its grid. Between two refreshes only newcomers are added. */
    private final Map<ResourceKey<Level>, Set<Mob>> mobs = new HashMap<>();
    private final List<Mob> newcomers = new ArrayList<>();
    private final List<LivingEntity> candidateBuffer = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
    private final Set<UUID> activeWolvesScratch = new HashSet<>();
    private final Random rng = new Random();
    private final List<Mob> dueLod0 = new ArrayList<>();
    private final List<Mob> shadowMinds = new ArrayList<>();
    private int shadowCursor;
    private long nextCastPruneTick;

    // Last player -> mob interaction. Feeding heals synchronously inside the same interaction, so a heal
    // on the same mob in the same tick is that player's care; any other heal (regeneration...) is not.
    private UUID careMobId;
    private Player carePlayer;
    private long careTick = Long.MIN_VALUE;

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }

        newcomers.add(mob);
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.temperamentInitialized) {
            float lived = s.integrity;
            initSpeciesTemperament(mob, s, rng);
            if (s.initialized) {
                // v0.2 save: the integrity it earned (or lost) through its rewrites is its will
                s.integrity = lived;
                s.willTrait = lived;
            }
        }
        s.initialized = true;
        s.unmoved = mob instanceof Warden ? WARDEN_UNMOVED : 0.0f;
        // A tether trial lives in server memory only; a mob that comes back from disk is not in one
        s.trialDeficit = 0.0f;
        // Cast slots live in server memory only too: re-claimed within 10 ticks if there is room
        s.isCastMember = false;

        boolean hasGoal = false;
        for (WrappedGoal wg : mob.goalSelector.getAvailableGoals()) {
            if (wg.getGoal() instanceof FluctlightOverrideGoal) {
                hasGoal = true;
                break;
            }
        }
        if (!hasGoal) {
            mob.goalSelector.addGoal(0, new FluctlightOverrideGoal(mob));
            if (mob instanceof ZombieVillager zombie) {
                mob.goalSelector.addGoal(VillagerEcho.Gaze.PRIORITY, new VillagerEcho.Gaze(zombie));
            }
        }
    }

    @SubscribeEvent
    public void onBabyEntitySpawn(BabyEntitySpawnEvent event) {
        if (!(event.getParentA() instanceof Mob parentA)
                || !(event.getParentB() instanceof Mob parentB)
                || !(event.getChild() instanceof Mob child)) {
            return;
        }
        if (child.level().isClientSide()) {
            return;
        }
        FluctlightState sa = parentA.getData(FluctlightAttachments.FLUCTLIGHT);
        FluctlightState sb = parentB.getData(FluctlightAttachments.FLUCTLIGHT);
        FluctlightState sc = child.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!sa.temperamentInitialized) {
            initSpeciesTemperament(parentA, sa, rng);
        }
        if (!sb.temperamentInitialized) {
            initSpeciesTemperament(parentB, sb, rng);
        }
        // Baldwin inheritance: inherit ONLY 4-axis temperament (never acquired memories/lambda/wounds)
        FluctlightState.inheritTemperament(sa, sb, sc, rng);
        sc.initialized = true;
    }

    /** What is left of a slime remembers who did that. */
    @SubscribeEvent
    public void onSplit(MobSplitEvent event) {
        if (event.getParent().level() instanceof ServerLevel level) {
            SlimeConduct.onSplit(level, event.getParent(), event.getChildren(), level.getGameTime());
        }
    }

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide()) {
            careMobId = event.getTarget().getUUID();
            carePlayer = event.getEntity();
            careTick = event.getLevel().getGameTime();
        }
        if (!(event.getItemStack().getItem() instanceof LambdaInjectorItem)) {
            return;
        }
        if (!(event.getTarget() instanceof Mob mob)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer serverPlayer) {
            LambdaInjectorItem.handleEntityInteract(serverPlayer, mob, event.getHand());
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TierZeroGestureHooks.clearPlayer(event.getEntity().getUUID());
    }

    /**
     * Static and handler-level state outlives a server: without this, the next world opened in the same
     * client session would inherit the previous one's cast slots and timers.
     */
    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        ServerTickBudgets.clearAll();
        TierZeroGestureHooks.clearAll();
        SocietyDirector.clearAll();
        RealmDirector.clearAll();
        TossedItem.clearAll();
        grids.clear();
        nextGridRebuild.clear();
        mobs.clear();
        newcomers.clear();
        candidateBuffer.clear();
        dueLod0.clear();
        shadowMinds.clear();
        nextCastPruneTick = 0L;
        careMobId = null;
        carePlayer = null;
        careTick = Long.MIN_VALUE;
    }

    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Mob mob && event.getEntity() instanceof ServerPlayer player
                && mob.level() instanceof ServerLevel level
                && player.connection != null && player.connection.hasChannel(FluctlightSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, buildSync(level, mob, mob.getData(FluctlightAttachments.FLUCTLIGHT)));
            if (mob instanceof Villager villager) {
                RealmDirector.onSeen(villager, player);
            }
        }
    }

    @SubscribeEvent
    public void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Wolf wolf && event.getNewAboutToBeSetTarget() != null
                && wolf.level() instanceof ServerLevel level
                && WolfCompanionDirector.refusesTarget(level, wolf, event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
        if (!event.isCanceled() && event.getEntity() instanceof Vex vex && event.getNewAboutToBeSetTarget() != null
                && !vex.level().isClientSide() && VexBond.refuses(vex, vex.level().getGameTime())) {
            event.setCanceled(true);
        }
        if (!event.isCanceled() && event.getEntity() instanceof Mob hunter && event.getNewAboutToBeSetTarget() != null
                && hunter.level() instanceof ServerLevel level
                && PackHunt.refuses(level, hunter, event.getNewAboutToBeSetTarget(), Cortex.of(hunter).governs(), level.getGameTime())) {
            event.setCanceled(true);
        }
        if (!event.isCanceled() && event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() != null
                && mob.level() instanceof ServerLevel level) {
            LivingEntity chosen = MonsterConduct.choose(mob, event.getNewAboutToBeSetTarget(), level.getGameTime());
            if (chosen == null) {
                event.setCanceled(true);
            } else if (chosen != event.getNewAboutToBeSetTarget()) {
                event.setNewAboutToBeSetTarget(chosen);
            }
        }
    }

    @SubscribeEvent
    public void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            grids.remove(serverLevel.dimension());
            nextGridRebuild.remove(serverLevel.dimension());
            mobs.remove(serverLevel.dimension());
            newcomers.removeIf(m -> m.level() == serverLevel);
            SocietyDirector.clearLevel(serverLevel.dimension());
            RealmDirector.clearLevel(serverLevel.dimension());
            DeprivationBeaconTracker.clearLevel(serverLevel.dimension());
        }
    }

    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            VillageToss.pickedUp(player, event.getItemEntity(), event.getOriginalStack());
        }
    }

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            VillageToss.ate(player, event.getItem());
        }
    }

    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        float damage = event.getNewDamage();
        if (damage <= 0.0f) {
            return;
        }

        Entity attacker = event.getSource().getEntity();
        if (victim instanceof Mob mobVictim) {
            if (mobVictim instanceof Villager) {
                Cortex.of(mobVictim).society().toss().hurt(level.getGameTime());
            }
            FluctlightState vs = mobVictim.getData(FluctlightAttachments.FLUCTLIGHT);
            float dmgNorm = FluctlightMath.clamp01(damage / Math.max(1.0f, mobVictim.getMaxHealth()));
            vs.threatRaw = FluctlightMath.clamp(vs.threatRaw + 0.35f + dmgNorm, 0.0f, 2.0f);
            if (attacker instanceof LivingEntity livingAttacker && attacker != victim) {
                UUID aid = livingAttacker.getUUID();
                float base = baselineLambda(mobVictim, livingAttacker);
                // Step 0 Bug #4 fix: route harm credit strictly to harmTrace (never positive eTrace)
                vs.addHarmEligibility(aid.getMostSignificantBits(), aid.getLeastSignificantBits(), base, 0.90f);
                Cortex.of(mobVictim).onHurt(livingAttacker, level.getGameTime());
                SocietyDirector.of(level).onHurt(mobVictim, livingAttacker, dmgNorm, level.getGameTime());
                RealmDirector.onHurt(level, mobVictim, livingAttacker);
            }
            if (mobVictim instanceof Wolf wolf) {
                WolfCompanionDirector.onWolfDamaged(level, wolf, attacker, damage);
            }
        }

        if (victim instanceof ServerPlayer serverPlayer && attacker instanceof LivingEntity livingAttacker) {
            WolfCompanionDirector.onPartnerDamaged(level, serverPlayer, livingAttacker, damage);
        }

        if (attacker instanceof ServerPlayer serverPlayer) {
            WolfCompanionDirector.onAttackerDamagedByPlayer(level, victim, serverPlayer);
        }

        if (attacker instanceof Mob shooter && event.getSource().getDirectEntity() != attacker) {
            Cortex.of(shooter).body().combat().onProjectileHit(victim, level.getGameTime());
        }

        // Everyone near who cares hears the cry; only who really sees the attacker holds it against them
        if (attacker instanceof LivingEntity livingAttacker) {
            SpatialMobGrid grid = grids.get(level.dimension());
            if (grid != null) {
                grid.queryNearby(victim, 14.0, candidateBuffer);
                UUID vId = victim.getUUID();
                UUID aId = livingAttacker.getUUID();
                for (int i = 0; i < candidateBuffer.size(); i++) {
                    LivingEntity observer = candidateBuffer.get(i);
                    if (!(observer instanceof Mob obsMob) || observer == attacker) {
                        continue;
                    }
                    FluctlightState os = obsMob.getData(FluctlightAttachments.FLUCTLIGHT);
                    float care = os.getLambda(vId.getMostSignificantBits(), vId.getLeastSignificantBits());
                    if (care <= 0.30f || os.findSlot(vId.getMostSignificantBits(), vId.getLeastSignificantBits()) < 0) {
                        continue;
                    }
                    os.raiseAlarm(vId.getMostSignificantBits(), vId.getLeastSignificantBits());
                    if (ServerTickBudgets.hasLineOfSightBudgeted(obsMob, livingAttacker, false) == Sight.VISIBLE) {
                        os.addDirectCredit(aId.getMostSignificantBits(), aId.getLeastSignificantBits(),
                                baselineLambda(obsMob, livingAttacker), -0.45f * care);
                        Cortex.of(obsMob).onWitness(victim, livingAttacker, level.getGameTime());
                    }
                }
            }
        }
    }

    /** A blow or a shot that met a shield teaches the attacker something. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onShieldBlock(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getDamageSource().getEntity() instanceof Mob attacker && !attacker.level().isClientSide()) {
            Cortex.of(attacker).body().combat().onShieldBlock(event.getEntity(), attacker.level().getGameTime());
        }
    }

    /** Two that parted in anger do not ride together again at once; and whoever gets off lets go of the reins. */
    @SubscribeEvent
    public void onMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntityMounting() instanceof Mob rider)
                || event.getEntityBeingMounted() == null) {
            return;
        }
        Cortex cortex = Cortex.of(rider);
        if (event.isDismounting()) {
            cortex.body().halt();
        } else if (cortex.riding().forbids(event.getEntityBeingMounted(), event.getLevel().getGameTime())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingHeal(LivingHealEvent event) {
        LivingEntity healed = event.getEntity();
        if (!(healed instanceof Mob mob) || !(healed.level() instanceof ServerLevel level)) {
            return;
        }
        // Step 0 Bug #4 fix: count ONLY actual HP restored (> 1% max HP). Full-HP feeding spam = 0.
        float maxHp = Math.max(1.0f, mob.getMaxHealth());
        float missingHp = Math.max(0.0f, maxHp - mob.getHealth());
        float actualRestored = Math.min(missingHp, Math.max(0.0f, event.getAmount()));
        float restoredNorm = actualRestored / maxHp;
        if (restoredNorm <= 0.01f) {
            return;
        }

        if (careTick != level.getGameTime() || !mob.getUUID().equals(careMobId)) {
            return;
        }
        if (mob instanceof Wolf wolf) {
            WolfCompanionDirector.onWolfHealed(level, wolf, carePlayer, restoredNorm);
            return;
        }

        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        UUID pid = carePlayer.getUUID();
        s.addEligibility(pid.getMostSignificantBits(), pid.getLeastSignificantBits(), 0.0f,
                FluctlightMath.clamp01(0.80f * restoredNorm));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (event.getEntity() instanceof Wolf wolf) {
            WolfCompanionDirector.onWolfDeath(level, wolf);
        }
        LivingEntity killer = event.getSource().getEntity() instanceof LivingEntity living ? living : null;
        SocietyDirector.of(level).onDeath(event.getEntity(), killer, level.getGameTime());
        RealmDirector.onDeath(level, event.getEntity(), killer);
    }

    /** Before the entities tick, so that their AI and the Post handler below share one budget window. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onServerTickStart(ServerTickEvent.Pre event) {
        ServerTickBudgets.beginTick(event.getServer().getTickCount(), SocietyDirector.soldiersUnderArms());
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        long serverTick = event.getServer().getTickCount();

        boolean pruneCast = serverTick >= nextCastPruneTick;
        if (pruneCast) {
            activeWolvesScratch.clear();
            nextCastPruneTick = serverTick + 200L;
        }

        for (int i = 0; i < newcomers.size(); i++) {
            Mob mob = newcomers.get(i);
            Set<Mob> known = mobs.get(mob.level().dimension());
            if (known != null) {
                known.add(mob);
            }
        }
        newcomers.clear();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            tickLevel(level, pruneCast);
        }

        stepDueLod0Mobs();
        observeShadowMinds();

        if (pruneCast) {
            ServerTickBudgets.pruneMissing(activeWolvesScratch);
        }
    }

    /**
     * LOD0 mobs of every dimension share the per-tick budget, most overdue first: a crowd slows everyone
     * down evenly instead of permanently starving whoever comes last in the entity list.
     */
    private void stepDueLod0Mobs() {
        dueLod0.sort(Comparator.comparingLong(m -> m.getData(FluctlightAttachments.FLUCTLIGHT).nextStepTick));
        for (Mob mob : dueLod0) {
            if (!ServerTickBudgets.tryConsumeLod0Update()) {
                break;
            }
            if (mob.level() instanceof ServerLevel level) {
                stepScheduled(level, mob, mob.getData(FluctlightAttachments.FLUCTLIGHT), 0, 10);
            }
        }
        dueLod0.clear();
    }

    /**
     * Shadow minds come last, after everything in this tick that acts, and start with another one each tick so
     * that the leftover raycasts reach all of them.
     */
    private void observeShadowMinds() {
        int n = shadowMinds.size();
        if (n > 0) {
            shadowCursor = (shadowCursor + 1) % n;
            for (int i = 0; i < n; i++) {
                Mob mob = shadowMinds.get((shadowCursor + i) % n);
                if (mob.level() instanceof ServerLevel level) {
                    Cortex.of(mob).observe(level, level.getGameTime());
                }
            }
            shadowMinds.clear();
        }
    }

    /**
     * Steps with the time that really passed since the previous step (the core is time-normalized).
     */
    private void stepScheduled(ServerLevel level, Mob mob, FluctlightState s, int lod, int interval) {
        SpatialMobGrid grid = grids.get(level.dimension());
        if (grid == null) {
            return;
        }
        long gameTime = level.getGameTime();
        long elapsed = Math.max(interval, Math.min(40L, gameTime - s.lastStepTick));
        s.lastStepTick = gameTime;
        s.nextStepTick = gameTime + interval;
        stepMob(level, grid, mob, s, elapsed / 20.0f, lod, gameTime);
    }

    private void tickLevel(ServerLevel level, boolean collectActiveWolves) {
        if (level.players().isEmpty()) {
            mobs.remove(level.dimension());
            nextGridRebuild.remove(level.dimension()); // look again as soon as someone is back
            RealmDirector.rest(level);
            return;
        }
        long gameTime = level.getGameTime();
        TierZeroGestureHooks.updatePlayerWeapons(level, gameTime);

        SpatialMobGrid grid = grids.computeIfAbsent(level.dimension(), k -> new SpatialMobGrid());
        long nextRebuild = nextGridRebuild.getOrDefault(level.dimension(), 0L);
        if (gameTime >= nextRebuild) {
            nextGridRebuild.put(level.dimension(), gameTime + 10L);
            grid.clear();
            Set<Mob> index = mobs.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>());
            index.clear();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof LivingEntity living && living.isAlive() && !living.isRemoved() && !living.isSpectator()) {
                    grid.insert(living);
                    if (living instanceof Mob mob) {
                        index.add(mob);
                    }
                }
            }
        }

        SocietyDirector society = SocietyDirector.of(level);
        society.useGrid(grid);
        society.tick(gameTime);
        RealmDirector.tick(level, gameTime);

        for (Mob mob : mobs.get(level.dimension())) {
            if (!mob.isAlive() || mob.isRemoved() || !mob.isAddedToLevel() || mob.level() != level || Stillness.holds(mob)) {
                continue;
            }
            if (collectActiveWolves && mob instanceof Wolf) {
                activeWolvesScratch.add(mob.getUUID());
            }

            int lod = computeLod(level, mob);
            if (lod >= 3) {
                continue;
            }

            FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
            if (Cortex.of(mob).housekeeping(level, gameTime)) {
                shadowMinds.add(mob);
            }
            if (lod == 0) {
                TierZeroGestureHooks.tickMob(level, mob, s, gameTime);
            }

            if (mob instanceof Wolf wolf && Math.floorMod(gameTime + mob.getId(), 10) == 0) {
                WolfCompanionDirector.updateCastStatusAndDawn(level, wolf, s, gameTime);
            }

            int interval = lod == 0 ? 10 : (lod == 1 ? 20 : 40);
            if (s.nextStepTick == 0L) {
                // First sighting since load: spread mobs over the interval by entity id
                s.nextStepTick = gameTime + Math.floorMod(mob.getId(), interval);
                s.lastStepTick = s.nextStepTick - interval;
            } else if (s.nextStepTick > gameTime + interval) {
                s.nextStepTick = gameTime + interval; // moved to a closer LOD
            }
            if (gameTime < s.nextStepTick) {
                continue;
            }
            if (lod == 0) {
                dueLod0.add(mob);
            } else {
                stepScheduled(level, mob, s, lod, interval);
            }
        }
    }

    private void stepMob(ServerLevel level, SpatialMobGrid grid, Mob mob, FluctlightState s,
                         float dtSec, int lod, long gameTime) {
        s.beaconDeficit = DeprivationBeaconTracker.computeDeficit(level, mob.getX(), mob.getY(), mob.getZ());

        float hpDeficit = FluctlightMath.clamp01(1.0f - mob.getHealth() / Math.max(1.0f, mob.getMaxHealth()));
        float fatigue = computeFatigue(mob);
        if (Ecology.isWildHunter(mob)) {
            fatigue = Math.min(1.0f, fatigue + Appetite.strain(s));
        }

        if (lod <= 1) {
            int cap = lod == 0 ? FluctlightState.MAX_LINKS : 4;
            s.beginObservationWindow();
            grid.queryNearby(mob, OBSERVATION_RADIUS, candidateBuffer, s);
            int added = 0;
            for (int i = 0; i < candidateBuffer.size() && added < cap; i++) {
                LivingEntity other = candidateBuffer.get(i);
                UUID id = other.getUUID();
                float base = baselineLambda(mob, other);
                float otherX = estimateOtherDeficit(other);
                s.markObserved(id.getMostSignificantBits(), id.getLeastSignificantBits(), other.getId(), base, otherX);

                if (other.distanceToSqr(mob) <= 36.0 && mob.getTarget() != other) {
                    int slot = s.findSlot(id.getMostSignificantBits(), id.getLeastSignificantBits());
                    if (slot >= 0) {
                        // Quiet company; a warm-hearted mob bonds faster (w = 0.5 + warmth)
                        s.eTrace[slot] = FluctlightMath.clamp01(s.eTrace[slot] + 0.04f * (0.5f + s.warmth) * dtSec);
                    }
                }
                added++;
            }
            Cortex.of(mob).notice(candidateBuffer, gameTime);
            SocietyDirector.of(level).observe(mob, s, candidateBuffer, dtSec, gameTime);
        }

        RewriteEvent rewrite = FluctlightMath.step(s, hpDeficit, fatigue, dtSec, lod, rng);
        if (lod <= 1) {
            SocietyDirector.of(level).afterStep(mob, s, dtSec, gameTime);
            // Only a core step that re-selected the command renews its lease
            s.cmdExpiryTick = s.command() == IntentCommand.VANILLA_DEFAULT ? 0L : gameTime + COMMAND_LEASE_TICKS;
        }

        if (rewrite != null) {
            int targetEntityId = -1;
            String targetName = "Unknown";
            if (rewrite.targetUuidMost() != 0L || rewrite.targetUuidLeast() != 0L) {
                Entity target = level.getEntity(new UUID(rewrite.targetUuidMost(), rewrite.targetUuidLeast()));
                if (target != null) {
                    targetEntityId = target.getId();
                    targetName = target.getName().getString();
                }
            }
            recordChronicle(mob, gameTime, rewrite, targetName);
            PacketDistributor.sendToPlayersTrackingEntity(
                    mob,
                    new RewriteEffectPayload(
                            mob.getId(),
                            targetEntityId,
                            mob.getX(), mob.getY() + mob.getBbHeight() * 0.65, mob.getZ(),
                            rewrite.crystallized(),
                            rewrite.oldLambda(),
                            rewrite.newLambda(),
                            rewrite.fractureCount(),
                            rewrite.stigmaLevel()
                    )
            );
            sendSync(level, mob, s, true);
            return;
        }

        // Delta sync: at once when gesture/fact/night state changed; otherwise every 40 ticks at most,
        // and only if a value the Lab view shows has visibly moved.
        if (lod <= 1) {
            boolean revisionChanged = s.syncRevision != s.lastSentRevision;
            if (revisionChanged || gameTime >= s.nextHeartbeatTick) {
                s.nextHeartbeatTick = gameTime + HEARTBEAT_TICKS;
                sendSync(level, mob, s, revisionChanged);
            }
        }
    }

    private static void initSpeciesTemperament(Mob mob, FluctlightState s, Random rng) {
        float mBold;
        float mWarm;
        float mCur;
        float mWill;

        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        SpeciesTemperament species = ResourceLocation.DEFAULT_NAMESPACE.equals(type.getNamespace())
                ? SpeciesTemperament.of(type.getPath()) : null;
        if (species != null) {
            mBold = species.boldness();
            mWarm = species.warmth();
            mCur = species.curiosity();
            mWill = species.will();
        } else if (mob instanceof RetainerEntity soldier) {
            boolean black = soldier.nation() == NationId.ORDVARG;
            mBold = black ? 0.70f : 0.65f;
            mWarm = black ? 0.35f : 0.60f;
            mCur = black ? 0.15f : 0.20f;
            mWill = black ? 0.70f : 0.65f;
        } else if (mob instanceof WarhorseEntity) {
            mBold = 0.60f;
            mWarm = 0.60f;
            mCur = 0.20f;
            mWill = 0.60f;
        } else if (mob instanceof AbstractVillager) {
            mBold = 0.30f;
            mWarm = 0.50f;
            mCur = 0.50f;
            mWill = 0.55f;
        } else if (mob instanceof IronGolem) {
            mBold = 0.90f;
            mWarm = 0.55f;
            mCur = 0.20f;
            mWill = 0.95f;
        } else if (mob instanceof Animal) {
            mBold = 0.25f;
            mWarm = 0.55f;
            mCur = 0.45f;
            mWill = 0.40f;
        } else if (mob instanceof Creeper) {
            mBold = 0.35f;
            mWarm = 0.45f;
            mCur = 0.70f;
            mWill = 0.35f;
        } else if (mob instanceof EnderMan) {
            mBold = 0.50f;
            mWarm = 0.30f;
            mCur = 0.90f;
            mWill = 0.70f;
        } else if (mob instanceof Monster) {
            mBold = 0.75f;
            mWarm = 0.15f;
            mCur = 0.25f;
            mWill = 0.35f;
        } else {
            mBold = 0.50f;
            mWarm = 0.50f;
            mCur = 0.50f;
            mWill = 0.55f;
        }

        float b = FluctlightMath.clamp01(mBold + (float) (rng.nextGaussian() * SPAWN_TEMPERAMENT_SIGMA));
        float w = FluctlightMath.clamp01(mWarm + (float) (rng.nextGaussian() * SPAWN_TEMPERAMENT_SIGMA));
        float c = FluctlightMath.clamp01(mCur + (float) (rng.nextGaussian() * SPAWN_TEMPERAMENT_SIGMA));
        float will = FluctlightMath.clamp01(mWill + (float) (rng.nextGaussian() * SPAWN_TEMPERAMENT_SIGMA));
        s.initTemperament(b, w, c, will);
        s.hunger = 0.15f + 0.25f * rng.nextFloat();
    }

    private static final String CHRONICLE_KEY = "fluctlight_chronicle";
    private static final int MAX_CHRONICLE_ENTRIES = 6;

    private static void recordChronicle(Mob mob, long gameTime, RewriteEvent rewrite, String targetName) {
        CompoundTag data = mob.getPersistentData();
        ListTag list = data.getList(CHRONICLE_KEY, Tag.TAG_COMPOUND);
        CompoundTag entry = new CompoundTag();
        entry.putLong("tick", gameTime);
        entry.putBoolean("cryst", rewrite.crystallized());
        entry.putFloat("oldL", rewrite.oldLambda());
        entry.putFloat("newL", rewrite.newLambda());
        entry.putLong("targetMost", rewrite.targetUuidMost());
        entry.putLong("targetLeast", rewrite.targetUuidLeast());
        entry.putString("targetName", targetName);
        list.add(entry);
        while (list.size() > MAX_CHRONICLE_ENTRIES) {
            list.remove(0);
        }
        data.put(CHRONICLE_KEY, list);
    }

    public static void sendSync(ServerLevel level, Mob mob, FluctlightState s) {
        sendSync(level, mob, s, true);
    }

    /**
     * @param force send even if nothing visible changed since the previous packet
     */
    public static void sendSync(ServerLevel level, Mob mob, FluctlightState s, boolean force) {
        FluctlightSyncPayload payload = buildSync(level, mob, s);
        int digest = visibleDigest(payload);
        if (!force && digest == s.lastSentDigest) {
            return;
        }
        s.lastSentRevision = s.syncRevision;
        s.lastSentDigest = digest;
        PacketDistributor.sendToPlayersTrackingEntity(mob, payload);
    }

    private static int visibleDigest(FluctlightSyncPayload p) {
        int h = Objects.hash(
                Math.round(p.x() * 50.0f), Math.round(p.crisisAcc() * 50.0f), Math.round(p.rewriteThreshold() * 50.0f),
                Math.round(p.integrity() * 50.0f), p.intentTargetId(), p.fractureCount(), p.stigmaLevel(),
                p.archetypeId(), p.commandId(), p.gestureId(), p.nightOutcomeId(), p.castMember(), p.recentFacts(),
                p.groupKindId(), p.roleId(), p.stanceId(), p.hungerPct() < 0 ? -1 : p.hungerPct() / 5);
        for (FluctlightSyncPayload.LinkEntry link : p.links()) {
            h = 31 * h + Objects.hash(link.targetEntityId(),
                    Math.round(link.lambda() * 50.0f), Math.round(link.targetX() * 20.0f));
        }
        return h;
    }

    private static FluctlightSyncPayload buildSync(ServerLevel level, Mob mob, FluctlightState s) {
        List<FluctlightSyncPayload.LinkEntry> links = new ArrayList<>(s.count);
        int intentTargetId = -1;
        for (int k = 0; k < s.count; k++) {
            int hintId = s.entityIdHint[k];
            Entity target = hintId >= 0 ? level.getEntity(hintId) : null;
            if (target == null && (s.uuidMost[k] != 0L || s.uuidLeast[k] != 0L)) {
                target = level.getEntity(new UUID(s.uuidMost[k], s.uuidLeast[k]));
                if (target != null) {
                    s.entityIdHint[k] = target.getId();
                    hintId = target.getId();
                }
            }
            if (target != null && target.isAlive()) {
                if (s.uuidMost[k] == s.targetUuidMost && s.uuidLeast[k] == s.targetUuidLeast
                        && (s.targetUuidMost != 0L || s.targetUuidLeast != 0L)) {
                    intentTargetId = hintId;
                }
                if (Math.abs(s.lambda[k]) >= 0.12f) {
                    links.add(new FluctlightSyncPayload.LinkEntry(hintId, s.lambda[k], s.xOtherCurr[k]));
                }
            }
        }
        if (intentTargetId < 0 && (s.targetUuidMost != 0L || s.targetUuidLeast != 0L)) {
            Entity intentTarget = level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast));
            if (intentTarget != null && intentTarget.isAlive()) {
                intentTargetId = intentTarget.getId();
            }
        }

        List<FluctlightSyncPayload.FactEntry> recentFacts = new ArrayList<>(s.factCount);
        for (int i = 0; i < s.factCount; i++) {
            String subj = s.factSubjects[i] != null ? s.factSubjects[i] : "";
            recentFacts.add(new FluctlightSyncPayload.FactEntry(s.factTypes[i], s.factDays[i], subj));
        }

        return new FluctlightSyncPayload(
                mob.getId(),
                s.x,
                s.c,
                s.crisisAcc,
                s.rewriteThreshold,
                s.integrity,
                intentTargetId,
                s.fractureCount,
                s.stigmaLevel,
                s.archetype,
                s.activeCmd,
                s.gestureState,
                s.nightOutcome,
                s.isCastMember,
                links,
                recentFacts,
                s.allegiance.belongs() ? s.allegiance.kind.id() : (byte) -1,
                s.allegiance.belongs() ? (byte) s.allegiance.role.ordinal() : (byte) -1,
                s.allegiance.belongs() && (s.allegiance.kind == CollectiveKind.SQUAD || s.allegiance.kind == CollectiveKind.GARRISON)
                        ? (byte) s.allegiance.stance.ordinal() : (byte) -1,
                Ecology.isWildHunter(mob) ? (byte) Math.round(s.hunger * 100.0f) : (byte) -1
        );
    }

    private static int computeLod(ServerLevel level, Mob mob) {
        double best = Double.POSITIVE_INFINITY;
        for (Player p : level.players()) {
            double d2 = p.distanceToSqr(mob);
            if (d2 < best) {
                best = d2;
            }
        }
        if (best <= LOD0_SQ) return 0;
        if (best <= LOD1_SQ) return 1;
        if (LegionConduct.isInBattle(level, mob, best, level.getGameTime())) {
            return best <= LOD2_SQ ? 1 : 2; // a battle on the horizon does not stand still
        }
        if (best <= LOD2_SQ) return 2;
        return 3;
    }

    public static float baselineLambda(Mob self, LivingEntity other) {
        if (isOfRealm(self) && isOfRealm(other)) {
            NationId own = RealmTreaties.nationOf(self);
            NationId theirs = RealmTreaties.nationOf(other);
            return own == theirs ? 0.20f : RealmTreaties.ledger().between(own, theirs) == TreatyLedger.Stance.WAR ? -0.20f : 0.0f;
        }
        if (self.getType() == other.getType()) {
            return 0.20f;
        }
        return 0.0f;
    }

    private static boolean isOfRealm(LivingEntity e) {
        return e instanceof RetainerEntity || e instanceof WarhorseEntity;
    }

    private static float estimateOtherDeficit(LivingEntity other) {
        if (other instanceof Mob m) {
            FluctlightState os = m.getData(FluctlightAttachments.FLUCTLIGHT);
            if (os.initialized) {
                return os.x;
            }
        }
        float hpDeficit = FluctlightMath.clamp01(1.0f - other.getHealth() / Math.max(1.0f, other.getMaxHealth()));
        float extra = other.isOnFire() ? 0.35f : 0.0f;
        if (other instanceof Player p) {
            float hunger = 1.0f - p.getFoodData().getFoodLevel() / 20.0f;
            extra = Math.max(extra, 0.35f * hunger);
        }
        return FluctlightMath.clamp01(hpDeficit + extra);
    }

    private static float computeFatigue(Mob mob) {
        float f = 0.0f;
        if (mob.isOnFire()) f += 0.45f;
        if (mob.isInWater() && mob.getAirSupply() < mob.getMaxAirSupply() / 2) f += 0.35f;
        if (mob.level().getMaxLocalRawBrightness(mob.blockPosition()) <= 2 && !(mob instanceof Monster)) f += 0.20f;
        return FluctlightMath.clamp01(f);
    }
}
