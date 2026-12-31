package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.legion.BattlePlan;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws up the two lines of a battle, as somebody who directs one wants them: everyone in place, armed, mounted and
 * already part of a squad with an officer. What they do from the next tick on is their own affair.
 */
public final class BattleMuster {
    /** What soldiers think of an officer they have served under for a while. */
    private static final float REGARD = 0.35f;
    /** The ground may be this much higher or lower than the middle of the line. */
    private static final int UNEVEN = 8;

    /**
     * @param soldiers     those who stand there now, without their horses
     * @param withoutPlace those for whom there was no floor, or a wall in the way
     */
    public record Side(List<RetainerEntity> soldiers, int withoutPlace) {
    }

    private BattleMuster() {
    }

    /**
     * @param middle  of the front line
     * @param enemy   where the others stand; only the direction counts
     * @param abreast how many squads there is room for side by side
     */
    public static Side draw(ServerLevel level, NationId nation, int count, Vec3 middle, Vec3 enemy, int abreast) {
        double dx = enemy.x - middle.x;
        double dz = enemy.z - middle.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double fx = d < 1.0e-3 ? 1.0 : dx / d;
        double fz = d < 1.0e-3 ? 0.0 : dz / d;
        List<RetainerEntity> all = new ArrayList<>();
        int missing = 0;
        for (BattlePlan.Squad squad : BattlePlan.of(nation, count, abreast)) {
            List<RetainerEntity> mates = new ArrayList<>();
            for (BattlePlan.Post post : squad.posts()) {
                RetainerEntity soldier = post(level, nation, post, middle.y,
                        middle.x + fx * post.forward() - fz * post.side(), middle.z + fz * post.forward() + fx * post.side(),
                        LegionConduct.yawOf(fx, fz));
                if (soldier == null) {
                    missing++;
                } else {
                    mates.add(soldier);
                }
            }
            enroll(level, mates);
            all.addAll(mates);
        }
        return new Side(List.copyOf(all), missing);
    }

    private static RetainerEntity post(ServerLevel level, NationId nation, BattlePlan.Post post, double y, double x, double z, float yaw) {
        RetainerEntity soldier = ModEntities.typeOf(post.arm(), nation).create(level);
        if (soldier == null) {
            return null;
        }
        double floor = floorNear(level, soldier, x, y, z);
        if (Double.isNaN(floor)) {
            soldier.discard();
            return null;
        }
        soldier.moveTo(x, floor, z, yaw, 0.0f);
        soldier.setYBodyRot(yaw);
        soldier.setYHeadRot(yaw);
        // Arms, papers, the horse and the banner come with this, as out of an egg
        EventHooks.finalizeMobSpawn(soldier, level, level.getCurrentDifficultyAt(soldier.blockPosition()), MobSpawnType.COMMAND, null);
        if (!level.addFreshEntity(soldier)) {
            WarhorseEntity steed = soldier.steed();
            if (steed != null) {
                steed.discard();
            }
            soldier.discard();
            return null;
        }
        return soldier;
    }

    /** The floor nearest to that height, above or below. NaN if there is none to stand on. */
    private static double floorNear(ServerLevel level, RetainerEntity body, double x, double y, double z) {
        for (int off = 0; off <= UNEVEN; off++) {
            double floor = SafeGround.floorAt(level, body, null, x, y + off, z, 0.9);
            if (Double.isNaN(floor) && off > 0) {
                floor = SafeGround.floorAt(level, body, null, x, y - off, z, 0.9);
            }
            if (!Double.isNaN(floor)) {
                return floor;
            }
        }
        return Double.NaN;
    }

    /** One squad from the first tick on. If the officer found no place, the next one leads. */
    public static void enroll(ServerLevel level, List<RetainerEntity> mates) {
        if (mates.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        SocietyDirector director = SocietyDirector.of(level);
        RetainerEntity officer = mates.getFirst();
        director.found(officer, SocietyDirector.heart(officer), CollectiveKind.SQUAD, now);
        for (int i = 1; i < mates.size(); i++) {
            RetainerEntity mate = mates.get(i);
            director.enlist(mate, SocietyDirector.heart(mate), officer, REGARD, now);
        }
    }

    /** Everyone goes for whoever stands nearest on the other side. Each may still turn that down. */
    public static void meet(Side one, Side other) {
        one.soldiers.stream().findFirst().ifPresent(LegionConduct::report);
        aim(one.soldiers, other.soldiers);
        aim(other.soldiers, one.soldiers);
    }

    private static void aim(List<RetainerEntity> who, List<RetainerEntity> at) {
        for (RetainerEntity soldier : who) {
            RetainerEntity nearest = null;
            double least = Double.MAX_VALUE;
            for (RetainerEntity foe : at) {
                double d = foe.distanceToSqr(soldier);
                if (d < least && foe.isAlive()) {
                    least = d;
                    nearest = foe;
                }
            }
            if (nearest != null) {
                soldier.setTarget(nearest);
            }
        }
    }
}
