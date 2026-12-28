package com.fluctlight.mc.server;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.RewriteEvent;
import com.fluctlight.mc.item.LambdaInjectorItem;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.network.RewriteEffectPayload;
import com.fluctlight.mc.world.DeprivationBeaconTracker;
import com.fluctlight.mc.world.SpatialMobGrid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class FluctlightServerHandler {
    private static final double OBSERVATION_RADIUS = 16.0;
    private static final double LOD0_SQ = 24.0 * 24.0;
    private static final double LOD1_SQ = 48.0 * 48.0;
    private static final double LOD2_SQ = 96.0 * 96.0;

    private final Map<ResourceKey<Level>, SpatialMobGrid> grids = new HashMap<>();
    private final List<LivingEntity> candidateBuffer = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
    private final Random rng = new Random();

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }

        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.initialized) {
            if (mob instanceof AbstractVillager) {
                s.integrity = 0.65f;
            } else if (mob instanceof Monster) {
                s.integrity = 0.35f;
            } else {
                s.integrity = 0.55f;
            }
            s.initialized = true;
        }

        boolean hasGoal = false;
        for (WrappedGoal wg : mob.goalSelector.getAvailableGoals()) {
            if (wg.getGoal() instanceof FluctlightOverrideGoal) {
                hasGoal = true;
                break;
            }
        }
        if (!hasGoal) {
            mob.goalSelector.addGoal(0, new FluctlightOverrideGoal(mob));
        }
    }

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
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
    public void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            grids.remove(serverLevel.dimension());
            DeprivationBeaconTracker.clearLevel(serverLevel.dimension());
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
            FluctlightState vs = mobVictim.getData(FluctlightAttachments.FLUCTLIGHT);
            float dmgNorm = FluctlightMath.clamp01(damage / Math.max(1.0f, mobVictim.getMaxHealth()));
            vs.threatRaw = FluctlightMath.clamp(vs.threatRaw + 0.35f + dmgNorm, 0.0f, 2.0f);
            if (attacker instanceof LivingEntity livingAttacker && attacker != victim) {
                UUID aid = livingAttacker.getUUID();
                float base = baselineLambda(mobVictim, livingAttacker);
                vs.addEligibility(aid.getMostSignificantBits(), aid.getLeastSignificantBits(), base, 0.90f);
            }
        }

        // Ally-harm credit penalty for nearby observers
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
                    int vSlot = os.findSlot(vId.getMostSignificantBits(), vId.getLeastSignificantBits());
                    if (vSlot >= 0 && os.lambda[vSlot] > 0.30f) {
                        float base = baselineLambda(obsMob, livingAttacker);
                        os.addDirectCredit(aId.getMostSignificantBits(), aId.getLeastSignificantBits(),
                                base, -0.45f * os.lambda[vSlot]);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onLivingHeal(LivingHealEvent event) {
        LivingEntity healed = event.getEntity();
        if (!(healed instanceof Mob mob) || !(healed.level() instanceof ServerLevel level)) {
            return;
        }
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        Player nearest = level.getNearestPlayer(mob, 6.0);
        if (nearest != null) {
            UUID pid = nearest.getUUID();
            s.addEligibility(pid.getMostSignificantBits(), pid.getLeastSignificantBits(), 0.0f, 0.80f);
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            tickLevel(level);
        }
    }

    private void tickLevel(ServerLevel level) {
        if (level.players().isEmpty()) {
            return;
        }
        long gameTime = level.getGameTime();
        SpatialMobGrid grid = grids.computeIfAbsent(level.dimension(), k -> new SpatialMobGrid());
        if (gameTime % 10 == 0) {
            grid.clear();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof LivingEntity living && living.isAlive() && !living.isRemoved()) {
                    grid.insert(living);
                }
            }
        }

        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob mob) || !mob.isAlive() || mob.isRemoved()) {
                continue;
            }
            int lod = computeLod(level, mob);
            if (lod >= 3) {
                continue;
            }
            int interval = lod == 0 ? 10 : (lod == 1 ? 20 : 40);
            if ((gameTime + mob.getId()) % interval != 0) {
                continue;
            }
            float dtSec = interval / 20.0f;
            stepMob(level, grid, mob, dtSec, lod);
        }
    }

    private void stepMob(ServerLevel level, SpatialMobGrid grid, Mob mob, float dtSec, int lod) {
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        s.beaconDeficit = DeprivationBeaconTracker.computeDeficit(level, mob.getX(), mob.getY(), mob.getZ());

        float hpDeficit = FluctlightMath.clamp01(1.0f - mob.getHealth() / Math.max(1.0f, mob.getMaxHealth()));
        float fatigue = computeFatigue(mob);

        if (lod <= 1) {
            int cap = lod == 0 ? FluctlightState.MAX_LINKS : 4;
            s.beginObservationWindow();
            grid.queryNearby(mob, OBSERVATION_RADIUS, candidateBuffer);
            int added = 0;
            for (int i = 0; i < candidateBuffer.size() && added < cap; i++) {
                LivingEntity other = candidateBuffer.get(i);
                UUID id = other.getUUID();
                float base = baselineLambda(mob, other);
                float otherX = estimateOtherDeficit(other);
                s.markObserved(id.getMostSignificantBits(), id.getLeastSignificantBits(), other.getId(), base, otherX);

                // Calm coexistence builds subtle eligibility
                if (other.distanceToSqr(mob) <= 36.0 && mob.getTarget() != other) {
                    int slot = s.findSlot(id.getMostSignificantBits(), id.getLeastSignificantBits());
                    if (slot >= 0) {
                        s.eTrace[slot] = FluctlightMath.clamp01(s.eTrace[slot] + 0.04f * dtSec);
                    }
                }
                added++;
            }
        }

        RewriteEvent rewrite = FluctlightMath.step(s, hpDeficit, fatigue, dtSec, lod, rng);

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
            recordChronicle(mob, level.getGameTime(), rewrite, targetName);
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
        }

        // Send compact sync payload to tracking clients for LOD0 and LOD1
        if (lod <= 1) {
            sendSync(level, mob, s);
        }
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
        PacketDistributor.sendToPlayersTrackingEntity(
                mob,
                new FluctlightSyncPayload(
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
                        links
                )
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
        if (best <= LOD2_SQ) return 2;
        return 3;
    }

    public static float baselineLambda(Mob self, LivingEntity other) {
        if (self.getType() == other.getType()) {
            return 0.20f;
        }
        return 0.0f;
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
