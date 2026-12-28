package com.fluctlight.mc.block;

import com.fluctlight.mc.registry.ModBlockEntities;
import com.fluctlight.mc.world.DeprivationBeaconTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class DeprivationBeaconBlockEntity extends BlockEntity {
    public DeprivationBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DEPRIVATION_BEACON.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            int power = this.getBlockState().getValue(DeprivationBeaconBlock.POWER_LEVEL);
            DeprivationBeaconTracker.update(serverLevel, this.worldPosition, DeprivationBeaconBlock.intensityFor(power));
        }
    }

    @Override
    public void setRemoved() {
        if (this.level instanceof ServerLevel serverLevel) {
            DeprivationBeaconTracker.remove(serverLevel, this.worldPosition);
        }
        super.setRemoved();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, DeprivationBeaconBlockEntity be) {
        int power = state.getValue(DeprivationBeaconBlock.POWER_LEVEL);
        if (power <= 0) {
            return;
        }
        if (level.isClientSide() && level.getGameTime() % (power == 2 ? 2 : 5) == 0) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.05;
            double cz = pos.getZ() + 0.5;
            int count = power == 2 ? 6 : 4;
            double baseAngle = (level.getGameTime() * 0.12) % (Math.PI * 2.0);
            double radius = power == 2 ? 0.9 : 0.65;
            for (int i = 0; i < count; i++) {
                double ang = baseAngle + (Math.PI * 2.0 * i) / count;
                double px = cx + Math.cos(ang) * radius;
                double pz = cz + Math.sin(ang) * radius;
                double vx = Math.cos(ang) * (power == 2 ? 0.16 : 0.08);
                double vz = Math.sin(ang) * (power == 2 ? 0.16 : 0.08);
                level.addParticle(power == 2 ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.SOUL_FIRE_FLAME,
                        px, cy, pz, vx, 0.03 * power, vz);
            }
            if (power == 2) {
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx, cy + 0.15, cz, 0.0, 0.08, 0.0);
            }
        }
    }
}
