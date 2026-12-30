package com.fluctlight.mc.block;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.registry.ModBlockEntities;
import com.fluctlight.mc.server.FluctlightServerHandler;
import com.fluctlight.mc.world.AnomalyPrismTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AnomalyPrismBlockEntity extends BlockEntity {
    public static final String NBT_PRISM_X = "fluctlight_prism_x";
    public static final String NBT_PRISM_Y = "fluctlight_prism_y";
    public static final String NBT_PRISM_Z = "fluctlight_prism_z";
    public static final String NBT_PRISM_UNTIL = "fluctlight_prism_until";

    private long lastShockTick = -AnomalyPrismTracker.SHOCK_COOLDOWN_TICKS;

    public AnomalyPrismBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANOMALY_PRISM.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            int mode = this.getBlockState().getValue(AnomalyPrismBlock.MODE);
            AnomalyPrismTracker.update(serverLevel, this.worldPosition, mode);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level instanceof ServerLevel serverLevel) {
            AnomalyPrismTracker.remove(serverLevel, this.worldPosition);
        }
        super.setRemoved();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AnomalyPrismBlockEntity be) {
        int mode = state.getValue(AnomalyPrismBlock.MODE);
        if (mode <= 0) {
            return;
        }
        long gameTime = level.getGameTime();

        if (level.isClientSide()) {
            if (gameTime % (mode == 2 ? 3 : 6) == 0) {
                double cx = pos.getX() + 0.5;
                double cy = pos.getY() + 1.1;
                double cz = pos.getZ() + 0.5;
                int count = mode == 2 ? 5 : 3;
                double baseAngle = (gameTime * (mode == 2 ? 0.18 : 0.08)) % (Math.PI * 2.0);
                double radius = mode == 2 ? 0.75 : 0.55;
                for (int i = 0; i < count; i++) {
                    double ang = baseAngle + (Math.PI * 2.0 * i) / count;
                    double px = cx + Math.cos(ang) * radius;
                    double pz = cz + Math.sin(ang) * radius;
                    level.addParticle(
                            mode == 2 ? ParticleTypes.WITCH : ParticleTypes.END_ROD,
                            px, cy, pz,
                            0.0, mode == 2 ? 0.05 : 0.025, 0.0
                    );
                }
                level.addParticle(ParticleTypes.ENCHANT, cx, cy + 0.1, cz, 0.0, 0.25, 0.0);
            }
            return;
        }

        if (!(level instanceof ServerLevel serverLevel) || (gameTime + pos.hashCode()) % 20 != 0) {
            return;
        }

        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        double lureR = AnomalyPrismTracker.LURE_RADIUS;
        double shockRSq = AnomalyPrismTracker.SHOCK_RADIUS * AnomalyPrismTracker.SHOCK_RADIUS;

        AABB box = new AABB(pos).inflate(lureR);
        List<Mob> nearby = serverLevel.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && !m.isRemoved());
        if (nearby.isEmpty()) {
            return;
        }

        long until = gameTime + 40L;
        List<Mob> shockTargets = mode == 2 ? new ArrayList<>() : null;

        for (Mob mob : nearby) {
            double distSq = mob.distanceToSqr(cx, cy, cz);
            if (distSq > lureR * lureR) {
                continue;
            }
            FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
            s.pendingCuriosity = FluctlightMath.clamp01(s.pendingCuriosity + 0.55f);

            CompoundTag tag = mob.getPersistentData();
            tag.putInt(NBT_PRISM_X, pos.getX());
            tag.putInt(NBT_PRISM_Y, pos.getY());
            tag.putInt(NBT_PRISM_Z, pos.getZ());
            tag.putLong(NBT_PRISM_UNTIL, until);

            if (shockTargets != null && distSq <= shockRSq) {
                shockTargets.add(mob);
            }
        }

        // DISSONANCE shockwave when >= 2 mobs gather within 5.5m
        if (shockTargets != null && shockTargets.size() >= 2
                && gameTime - be.lastShockTick >= AnomalyPrismTracker.SHOCK_COOLDOWN_TICKS) {
            be.lastShockTick = gameTime;

            for (int i = 0; i < shockTargets.size(); i++) {
                Mob a = shockTargets.get(i);
                FluctlightState sa = a.getData(FluctlightAttachments.FLUCTLIGHT);
                sa.threatRaw = FluctlightMath.clamp(sa.threatRaw + 0.95f, 0.0f, 2.0f);
                sa.pendingCuriosity = 1.0f;

                for (int j = 0; j < shockTargets.size(); j++) {
                    if (i == j) {
                        continue;
                    }
                    Mob b = shockTargets.get(j);
                    UUID bid = b.getUUID();
                    float base = FluctlightServerHandler.baselineLambda(a, b);
                    // The shock is a harmful surprise: it must feed harmTrace, or its decay would read as kindness
                    sa.addHarmEligibility(bid.getMostSignificantBits(), bid.getLeastSignificantBits(), base, 0.85f);
                    int slot = sa.findSlot(bid.getMostSignificantBits(), bid.getLeastSignificantBits());
                    if (slot >= 0) {
                        sa.entityIdHint[slot] = b.getId();
                        sa.seenFlags |= (1 << slot);
                    }
                }
                FluctlightServerHandler.sendSync(serverLevel, a, sa);
            }

            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, cx, cy + 0.8, cz, 1, 0.0, 0.0, 0.0, 0.0);
            serverLevel.sendParticles(ParticleTypes.WITCH, cx, cy + 0.9, cz, 28, 1.8, 0.6, 1.8, 0.08);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy + 0.9, cz, 20, 1.6, 0.5, 1.6, 0.12);
            serverLevel.playSound(null, pos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 0.45f, 1.6f);
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f, 0.55f);

            Component msg = Component.translatable("message.flickermark.prism_shock", shockTargets.size());
            for (ServerPlayer sp : serverLevel.players()) {
                if (sp.distanceToSqr(cx, cy, cz) <= 24.0 * 24.0) {
                    sp.displayClientMessage(msg, false);
                }
            }
        }
    }
}
