package com.fluctlight.mc.ai;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.PathLane;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Villager-specific emergent behaviors:
 * - Daytime mimicry with nighttime/isolated door sabotage (STALK_AND_BETRAY)
 * - Safe passage through a wooden door while fleeing. VillageToss owns all aid.
 *
 * Step 0 fix: door scans and attacks use absolute gameTime deadlines (no modulo tick throttling).
 */
public final class VillagerEmergenceHooks {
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
            BodyController.of(villager).lookAt(at.x, at.y + target.getEyeHeight(), at.z, 28.0f, 28.0f);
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

    /** Called only after crossing the threshold. Leave powered doors and other people's passage alone. */
    public static void closeBehind(ServerLevel level, Villager villager, BlockPos doorPos, double dangerX, double dangerZ) {
        if (!FluctlightConfig.allowWorldTactics() || !level.hasChunkAt(doorPos)
                || level.canSeeSky(villager.blockPosition().above())) {
            return;
        }
        BlockState state = level.getBlockState(doorPos);
        if (!state.is(BlockTags.WOODEN_DOORS) || !(state.getBlock() instanceof DoorBlock door)
                || !state.getValue(DoorBlock.OPEN) || state.getValue(DoorBlock.POWERED)) {
            return;
        }
        Vec3 center = Vec3.atCenterOf(doorPos);
        var normal = state.getValue(DoorBlock.FACING);
        double side = (villager.getX() - center.x) * normal.getStepX() + (villager.getZ() - center.z) * normal.getStepZ();
        double danger = (dangerX - center.x) * normal.getStepX() + (dangerZ - center.z) * normal.getStepZ();
        if (side * danger >= 0.0 || Math.abs(side) < 0.85 || villager.distanceToSqr(center) > 6.25) {
            return;
        }
        AABB passage = new AABB(doorPos).expandTowards(0.0, 1.0, 0.0).inflate(0.2, 0.0, 0.2);
        if (level.getEntitiesOfClass(LivingEntity.class, passage, LivingEntity::isAlive).isEmpty()) {
            door.setOpen(villager, level, state, doorPos, false);
        }
    }

    private static void sabotageDoors(
            ServerLevel level,
            Villager villager,
            LivingEntity victim,
            Monster nearestMonster,
            float victimDeficit
    ) {
        if (!FluctlightConfig.allowWorldTactics()) {
            return;
        }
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
