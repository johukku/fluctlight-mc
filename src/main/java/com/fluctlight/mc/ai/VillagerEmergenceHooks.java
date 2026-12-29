package com.fluctlight.mc.ai;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.PathLane;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Villager-specific emergent behaviors:
 * - Daytime mimicry with nighttime/isolated door sabotage (STALK_AND_BETRAY)
 * - Saintly door barricading and periodic bread healing (PROTECT_ALLY)
 *
 * Step 0 fix: door scans and attacks use absolute gameTime deadlines (no modulo tick throttling).
 */
public final class VillagerEmergenceHooks {
    private static final String NBT_VILLAGER_HEAL_CD = "fluctlight_villager_heal_cd";
    private static final String NBT_VILLAGER_DOOR_CD = "fluctlight_villager_door_cd";

    private VillagerEmergenceHooks() {
    }

    /**
     * @param at where the villager believes the target to be
     */
    public static void tickVillager(
            ServerLevel level,
            Villager villager,
            FluctlightState s,
            IntentCommand cmd,
            LivingEntity target,
            Vec3 at
    ) {
        if (target == null || !target.isAlive()) {
            return;
        }
        if (cmd == IntentCommand.STALK_AND_BETRAY) {
            tickHiddenPsychopath(level, villager, s, target, at);
        } else if (cmd == IntentCommand.PROTECT_ALLY) {
            tickSaintVillager(level, villager, s, target, at);
        }
    }

    private static void tickHiddenPsychopath(
            ServerLevel level,
            Villager villager,
            FluctlightState s,
            LivingEntity victim,
            Vec3 at
    ) {
        long gameTime = level.getGameTime();
        CompoundTag data = villager.getPersistentData();
        boolean isDay = level.isDay();
        boolean witnessed = hasWitness(level, villager, victim);
        BodyController body = BodyController.of(villager);
        body.lookAt(at.x, at.y + victim.getEyeHeight(), at.z, 30.0f, 30.0f);

        if (isDay && witnessed) {
            // Perfect daytime mimicry: stay calm, keep trading open, just watch.
            if (villager.distanceToSqr(at) > 36.0) {
                body.walkTo(at.x, at.y, at.z, 0.7, 5.0, PathLane.AMBIENT, gameTime);
            }
            return;
        }

        // Throttled 5x3x5 wooden door sabotage via absolute deadline
        Monster nearestMonster = null;
        if (gameTime >= data.getLong(NBT_VILLAGER_DOOR_CD)) {
            data.putLong(NBT_VILLAGER_DOOR_CD, gameTime + 20L);
            nearestMonster = findNearestMonster(level, villager, 14.0);
            float victimDeficit = s.getOtherDeficit(
                    victim.getUUID().getMostSignificantBits(),
                    victim.getUUID().getLeastSignificantBits()
            );
            sabotageDoors(level, villager, victim, nearestMonster, victimDeficit);
        }

        // Direct strike only when isolated (no witnesses within 10 m) or at night, never through a wall
        body.walkTo(at.x, at.y, at.z, 0.9, 1.0, PathLane.COMPANION, gameTime);
        if (body.strike(victim, gameTime)) {
            s.harmedCount++;
            if (nearestMonster == null) {
                nearestMonster = findNearestMonster(level, villager, 14.0);
            }
            Vec3 pushDir = nearestMonster != null
                    ? nearestMonster.position().subtract(victim.position())
                    : victim.position().subtract(villager.position());
            if (pushDir.lengthSqr() > 1e-4) {
                Vec3 n = pushDir.normalize();
                victim.push(n.x * 0.55, 0.2, n.z * 0.55);
                victim.hurtMarked = true;
            }
        }
    }

    private static void tickSaintVillager(
            ServerLevel level,
            Villager villager,
            FluctlightState s,
            LivingEntity ally,
            Vec3 at
    ) {
        long gameTime = level.getGameTime();
        CompoundTag data = villager.getPersistentData();
        BodyController body = BodyController.of(villager);
        body.lookAt(at.x, at.y + ally.getEyeHeight(), at.z, 30.0f, 30.0f);
        body.walkTo(at.x, at.y, at.z, 1.0, 3.5, PathLane.COMPANION, gameTime);

        // Close nearby open wooden doors when a monster approaches (< 8 m)
        if (gameTime >= data.getLong(NBT_VILLAGER_DOOR_CD)) {
            data.putLong(NBT_VILLAGER_DOOR_CD, gameTime + 20L);
            Monster threat = findNearestMonster(level, villager, 8.0);
            if (threat != null) {
                setNearbyWoodenDoors(level, villager, false, null, 0.0);
            }
        }

        // Periodic healing gift every 100 ticks when ally HP < 70%
        if (gameTime >= data.getLong(NBT_VILLAGER_HEAL_CD)
                && villager.distanceToSqr(ally) <= 25.0
                && ally.getHealth() < ally.getMaxHealth() * 0.70f) {
            float hpBefore = ally.getHealth();
            ally.heal(2.0f);
            if (ally.getHealth() > hpBefore + 0.01f) {
                s.helpedCount++;
            }
            level.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    ally.getX(), ally.getY() + ally.getBbHeight() * 0.7, ally.getZ(),
                    6, 0.3, 0.3, 0.3, 0.02
            );
            level.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BREAD)),
                    ally.getX(), ally.getY() + ally.getBbHeight() * 0.6, ally.getZ(),
                    8, 0.25, 0.25, 0.25, 0.05
            );
            villager.playSound(SoundEvents.VILLAGER_YES, 0.9f, 1.0f);
            data.putLong(NBT_VILLAGER_HEAL_CD, gameTime + 100L);
        }
    }

    private static void sabotageDoors(
            ServerLevel level,
            Villager villager,
            LivingEntity victim,
            Monster nearestMonster,
            float victimDeficit
    ) {
        if (nearestMonster != null) {
            setNearbyWoodenDoors(level, villager, true, null, 0.0);
        } else if (victimDeficit > 0.45f) {
            setNearbyWoodenDoors(level, villager, false, victim, 16.0);
        }
    }

    private static void setNearbyWoodenDoors(
            ServerLevel level,
            Villager villager,
            boolean open,
            LivingEntity requireNear,
            double maxDistSq
    ) {
        BlockPos origin = villager.blockPosition();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof DoorBlock door) || !door.type().canOpenByHand()) {
                        continue;
                    }
                    if (state.getValue(DoorBlock.OPEN) == open) {
                        continue;
                    }
                    if (requireNear != null && requireNear.distanceToSqr(Vec3.atCenterOf(pos)) >= maxDistSq) {
                        continue;
                    }
                    door.setOpen(villager, level, state, pos, open);
                    return;
                }
            }
        }
    }

    private static boolean hasWitness(ServerLevel level, Villager villager, LivingEntity victim) {
        List<Mob> nearby = level.getEntitiesOfClass(
                Mob.class,
                villager.getBoundingBox().inflate(10.0),
                m -> m.isAlive() && m != villager && m != victim
                        && (m instanceof IronGolem || m instanceof Villager)
        );
        for (Mob m : nearby) {
            if (m instanceof IronGolem) {
                return true;
            }
            FluctlightState os = m.getData(FluctlightAttachments.FLUCTLIGHT);
            if (!os.initialized || os.command() != IntentCommand.STALK_AND_BETRAY) {
                return true;
            }
        }
        return false;
    }

    private static Monster findNearestMonster(ServerLevel level, Villager villager, double radius) {
        List<Monster> monsters = level.getEntitiesOfClass(
                Monster.class,
                villager.getBoundingBox().inflate(radius),
                LivingEntity::isAlive
        );
        Monster best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (Monster m : monsters) {
            double d2 = m.distanceToSqr(villager);
            if (d2 < bestDist) {
                bestDist = d2;
                best = m;
            }
        }
        return best;
    }
}
