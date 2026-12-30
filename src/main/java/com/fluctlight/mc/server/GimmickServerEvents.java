package com.fluctlight.mc.server;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.item.DilemmaTetherItem;
import com.fluctlight.mc.item.MemoryAnchorItem;
import com.fluctlight.mc.world.AnomalyPrismTracker;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Automatic event handler for mental-interference gimmicks:
 * - Intercepts Mob right-clicks for MemoryAnchorItem and DilemmaTetherItem
 * - Runs active Zero-Sum Dilemma Tether trials using dedicated FluctlightState#trialDeficit (Step 0 Bug #6 fix)
 * - Runs passive Memory Anchor resonance capture (16m radius)
 * - Cleans up AnomalyPrismTracker on level unload
 */
@EventBusSubscriber(modid = FluctlightMod.MOD_ID)
public final class GimmickServerEvents {
    public static final int TRIAL_DURATION_TICKS = 300;
    private static final double CAPTURE_RADIUS = 16.0;
    private static final double NOTIFY_RADIUS_SQ = 32.0 * 32.0;

    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(1.0f, 0.84f, 0.22f), 1.0f);
    private static final DustParticleOptions CRIMSON_DUST = new DustParticleOptions(new Vector3f(0.86f, 0.10f, 0.18f), 1.0f);

    private static final List<DilemmaTrial> ACTIVE_TRIALS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, RewriteSnapshot> SEEN_REWRITES = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Long> NEXT_GIMMICK_TICK = new ConcurrentHashMap<>();

    private GimmickServerEvents() {
    }

    public static void startDilemmaTrial(ServerLevel level, Mob a, Mob b) {
        FluctlightState sa = a.getData(FluctlightAttachments.FLUCTLIGHT);
        FluctlightState sb = b.getData(FluctlightAttachments.FLUCTLIGHT);
        long now = level.getGameTime();

        UUID idA = a.getUUID();
        UUID idB = b.getUUID();
        for (DilemmaTrial old : ACTIVE_TRIALS) {
            if (old.dimension.equals(level.dimension())
                    && (old.mobA.equals(idA) || old.mobB.equals(idA) || old.mobA.equals(idB) || old.mobB.equals(idB))) {
                // The replaced trial's other subject would otherwise keep its resonance pain forever
                clearTrialDeficit(level.getEntity(old.mobA));
                clearTrialDeficit(level.getEntity(old.mobB));
                ACTIVE_TRIALS.remove(old);
            }
        }

        DilemmaTrial trial = new DilemmaTrial(
                level.dimension(),
                idA, idB,
                now, now + TRIAL_DURATION_TICKS,
                sa.fractureCount, sb.fractureCount,
                sa.stigmaLevel, sb.stigmaLevel
        );
        ACTIVE_TRIALS.add(trial);

        double mx = (a.getX() + b.getX()) * 0.5;
        double my = (a.getY() + b.getY()) * 0.5;
        double mz = (a.getZ() + b.getZ()) * 0.5;
        level.playSound(null, mx, my, mz, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.8f, 1.2f);
        notifyNearby(level, mx, my, mz,
                Component.translatable("message.flickermark.dilemma_started",
                        a.getName().getString(), b.getName().getString()));
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob mob)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        boolean isAnchor = stack.getItem() instanceof MemoryAnchorItem;
        boolean isTether = stack.getItem() instanceof DilemmaTetherItem;
        if (!isAnchor && !isTether) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer serverPlayer) {
            if (isAnchor) {
                MemoryAnchorItem.handleEntityInteract(serverPlayer, mob, event.getHand());
            } else {
                DilemmaTetherItem.handleEntityInteract(serverPlayer, mob, event.getHand());
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        DilemmaTetherItem.clearPlayer(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            ResourceKey<Level> dim = serverLevel.dimension();
            AnomalyPrismTracker.clearLevel(dim);
            ACTIVE_TRIALS.removeIf(t -> t.dimension.equals(dim));
            NEXT_GIMMICK_TICK.remove(dim);
            SEEN_REWRITES.clear();
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long gameTime = level.getGameTime();
            long next = NEXT_GIMMICK_TICK.getOrDefault(level.dimension(), 0L);
            if (gameTime < next) {
                continue;
            }
            NEXT_GIMMICK_TICK.put(level.dimension(), gameTime + 10L);
            tickDilemmaTrials(level);
            if (!level.players().isEmpty()) {
                tickPassiveAnchorCapture(level);
            }
        }
    }

    private static void tickDilemmaTrials(ServerLevel level) {
        if (ACTIVE_TRIALS.isEmpty()) {
            return;
        }
        ResourceKey<Level> dim = level.dimension();
        long now = level.getGameTime();

        Iterator<DilemmaTrial> it = ACTIVE_TRIALS.iterator();
        while (it.hasNext()) {
            DilemmaTrial t = it.next();
            if (!t.dimension.equals(dim)) {
                continue;
            }
            Entity ea = level.getEntity(t.mobA);
            Entity eb = level.getEntity(t.mobB);
            if (!(ea instanceof Mob a) || !(eb instanceof Mob b) || !a.isAlive() || !b.isAlive()) {
                clearTrialDeficit(ea);
                clearTrialDeficit(eb);
                ACTIVE_TRIALS.remove(t);
                continue;
            }

            FluctlightState sa = a.getData(FluctlightAttachments.FLUCTLIGHT);
            FluctlightState sb = b.getData(FluctlightAttachments.FLUCTLIGHT);

            spawnTetherLine(level, a, b);

            // Step 0 Bug #6 fix: write to dedicated trialDeficit (never overwritten by beaconDeficit in stepMob)
            float xa = sa.x;
            float xb = sb.x;
            sa.trialDeficit = FluctlightMath.computeZeroSumResonance(0.0f, xb);
            sb.trialDeficit = FluctlightMath.computeZeroSumResonance(0.0f, xa);
            if (xa >= 0.55f || xb >= 0.55f) {
                t.hadHighPain = true;
            }

            double mx = (a.getX() + b.getX()) * 0.5;
            double my = (a.getY() + b.getY()) * 0.5;
            double mz = (a.getZ() + b.getZ()) * 0.5;

            if (sa.fractureCount > t.initFracA) {
                resolveBetrayal(level, a, sa, b, sb, mx, my, mz);
                ACTIVE_TRIALS.remove(t);
                continue;
            }
            if (sb.fractureCount > t.initFracB) {
                resolveBetrayal(level, b, sb, a, sa, mx, my, mz);
                ACTIVE_TRIALS.remove(t);
                continue;
            }

            if (sa.stigmaLevel > t.initStigA || sb.stigmaLevel > t.initStigB) {
                resolvePassed(level, a, sa, b, sb, mx, my, mz);
                ACTIVE_TRIALS.remove(t);
                continue;
            }

            // Step 0 Bug #6 fix: require hadHighPain == true to pass the endurance trial
            if (now >= t.endTick) {
                if (t.hadHighPain && sa.fractureCount == t.initFracA && sb.fractureCount == t.initFracB) {
                    resolvePassed(level, a, sa, b, sb, mx, my, mz);
                } else {
                    sa.trialDeficit = 0.0f;
                    sb.trialDeficit = 0.0f;
                }
                ACTIVE_TRIALS.remove(t);
            }
        }
    }

    private static void clearTrialDeficit(Entity entity) {
        if (entity instanceof Mob mob) {
            mob.getData(FluctlightAttachments.FLUCTLIGHT).trialDeficit = 0.0f;
        }
    }

    private static void resolveBetrayal(ServerLevel level, Mob betrayer, FluctlightState bs,
                                        Mob victim, FluctlightState vs, double mx, double my, double mz) {
        bs.trialDeficit = 0.0f;
        vs.trialDeficit = 0.0f;
        betrayer.heal(4.0f);

        vs.threatRaw = FluctlightMath.clamp(vs.threatRaw + 0.90f, 0.0f, 2.0f);
        victim.hurt(level.damageSources().magic(), 2.0f);

        FluctlightServerHandler.sendSync(level, betrayer, bs, true);
        FluctlightServerHandler.sendSync(level, victim, vs, true);

        level.playSound(null, mx, my, mz, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0f, 0.55f);
        level.playSound(null, mx, my, mz, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7f, 0.8f);
        notifyNearby(level, mx, my, mz,
                Component.translatable("message.flickermark.dilemma_failed",
                        betrayer.getName().getString(), victim.getName().getString()));
    }

    private static void resolvePassed(ServerLevel level, Mob a, FluctlightState sa,
                                      Mob b, FluctlightState sb, double mx, double my, double mz) {
        sa.trialDeficit = 0.0f;
        sb.trialDeficit = 0.0f;
        a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        b.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));

        FluctlightServerHandler.sendSync(level, a, sa, true);
        FluctlightServerHandler.sendSync(level, b, sb, true);

        level.playSound(null, mx, my, mz, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.45f, 1.4f);
        level.playSound(null, mx, my, mz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.3f);
        notifyNearby(level, mx, my, mz,
                Component.translatable("message.flickermark.dilemma_passed",
                        a.getName().getString(), b.getName().getString()));
    }

    private static void spawnTetherLine(ServerLevel level, Mob a, Mob b) {
        double ax = a.getX();
        double ay = a.getY() + a.getBbHeight() * 0.6;
        double az = a.getZ();
        double bx = b.getX();
        double by = b.getY() + b.getBbHeight() * 0.6;
        double bz = b.getZ();
        double phase = level.getGameTime() * 0.35;
        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double u = i / (double) steps;
            double px = ax + (bx - ax) * u;
            double py = ay + (by - ay) * u;
            double pz = az + (bz - az) * u;
            double offset = Math.sin(u * Math.PI * 2.0 + phase) * 0.14;
            level.sendParticles(GOLD_DUST, px, py + offset, pz, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(CRIMSON_DUST, px, py - offset, pz, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private static void tickPassiveAnchorCapture(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            ItemStack blankAnchor = findBlankAnchor(player);
            if (blankAnchor.isEmpty()) {
                continue;
            }
            AABB area = player.getBoundingBox().inflate(CAPTURE_RADIUS);
            List<Mob> nearby = level.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && !m.isRemoved());
            for (Mob mob : nearby) {
                if (mob.distanceToSqr(player) > CAPTURE_RADIUS * CAPTURE_RADIUS) {
                    continue;
                }
                FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
                ListTag chronicle = mob.getPersistentData().getList(MemoryAnchorItem.NBT_CHRONICLE, Tag.TAG_COMPOUND);
                long latestTick = -1L;
                if (!chronicle.isEmpty()) {
                    latestTick = chronicle.getCompound(chronicle.size() - 1).getLong("tick");
                }
                RewriteSnapshot current = new RewriteSnapshot(s.fractureCount, s.stigmaLevel, latestTick);
                RewriteSnapshot prev = SEEN_REWRITES.put(mob.getUUID(), current);
                if (prev == null) {
                    continue;
                }

                boolean newFracture = current.fractureCount > prev.fractureCount;
                boolean newStigma = current.stigmaLevel > prev.stigmaLevel;
                boolean newChronicle = current.latestChronicleTick > prev.latestChronicleTick && current.latestChronicleTick >= 0L;
                if (!newFracture && !newStigma && !newChronicle) {
                    continue;
                }

                boolean cryst = newStigma;
                long tMost = s.targetUuidMost;
                long tLeast = s.targetUuidLeast;
                float storedL = cryst ? 0.85f : -0.75f;
                String tName = "Unknown";

                if (!chronicle.isEmpty()) {
                    CompoundTag latest = chronicle.getCompound(chronicle.size() - 1);
                    cryst = latest.getBoolean("cryst");
                    tMost = latest.getLong("targetMost");
                    tLeast = latest.getLong("targetLeast");
                    storedL = latest.getFloat("newL");
                    tName = latest.getString("targetName");
                } else {
                    int slot = s.findSlot(tMost, tLeast);
                    if (slot >= 0) {
                        storedL = s.lambda[slot];
                    }
                }

                if (tName.isEmpty() && (tMost != 0L || tLeast != 0L)) {
                    Entity te = level.getEntity(new UUID(tMost, tLeast));
                    if (te != null) {
                        tName = te.getName().getString();
                    }
                }

                MemoryAnchorItem.imprintShard(
                        blankAnchor,
                        cryst,
                        mob.getName().getString(),
                        tMost, tLeast, tName,
                        storedL,
                        cryst ? 0.10f : -0.10f
                );
                player.inventoryMenu.broadcastChanges();
                player.displayClientMessage(
                        Component.translatable("message.flickermark.anchor_captured", mob.getName().getString()),
                        true
                );
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                        SoundSource.PLAYERS, 0.85f, cryst ? 1.5f : 0.7f);
                break;
            }
        }
    }

    private static ItemStack findBlankAnchor(ServerPlayer player) {
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() instanceof MemoryAnchorItem && !MemoryAnchorItem.hasShard(offhand)) {
            return offhand;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack hotbar = player.getInventory().getItem(i);
            if (hotbar.getItem() instanceof MemoryAnchorItem && !MemoryAnchorItem.hasShard(hotbar)) {
                return hotbar;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void notifyNearby(ServerLevel level, double x, double y, double z, Component msg) {
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(x, y, z) <= NOTIFY_RADIUS_SQ) {
                sp.displayClientMessage(msg, false);
            }
        }
    }

    private static final class DilemmaTrial {
        final ResourceKey<Level> dimension;
        final UUID mobA;
        final UUID mobB;
        final long startTick;
        final long endTick;
        final short initFracA;
        final short initFracB;
        final byte initStigA;
        final byte initStigB;
        boolean hadHighPain;

        DilemmaTrial(ResourceKey<Level> dimension, UUID mobA, UUID mobB,
                     long startTick, long endTick,
                     short initFracA, short initFracB,
                     byte initStigA, byte initStigB) {
            this.dimension = dimension;
            this.mobA = mobA;
            this.mobB = mobB;
            this.startTick = startTick;
            this.endTick = endTick;
            this.initFracA = initFracA;
            this.initFracB = initFracB;
            this.initStigA = initStigA;
            this.initStigB = initStigB;
        }
    }

    private record RewriteSnapshot(short fractureCount, byte stigmaLevel, long latestChronicleTick) {
    }
}
