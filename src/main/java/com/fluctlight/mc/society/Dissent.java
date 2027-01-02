package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.Dissenter;
import com.fluctlight.mc.core.realm.PolityLinkTable;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Those of a village who do not go along when the banner changes. They do not fight. They turn their backs to the new
 * soldiers, they leave bread for the old ones when nobody is looking, and the boldest of them are gone one morning.
 */
public final class Dissent {
    private static final double TURNS_AT = 9.0;
    private static final double UNSEEN = 14.0;
    private static final double SEES = 10.0;
    /** Bold enough to walk away in the dark. The others stay, and keep their opinion. */
    private static final float LEAVES_AT = 0.60f;
    private static final long DUSK = 13_500L;
    private static final long DAWN = 23_000L;
    private static final double STEP = 14.0;
    /** A villager jumps down this far without thinking about it. */
    private static final double DROP = 3.0;
    /** Fewer blocks than this are no stretch. */
    private static final int WORTH_IT = 3;
    /** This far from the square it is no longer in the village. */
    private static final double GONE = 72.0;
    private static final float STRIDE = 0.6f;

    private Dissent() {
    }

    /**
     * What the old nation means to each of these people. Whoever has a bond to it goes by that. Whoever never had
     * anything to do with it thinks what the village thought, the warm-hearted a little better of it. Nothing of this is
     * written into anybody's heart.
     */
    public static List<Dissenter> askAround(List<Villager> people, NationId old, float villageLambda) {
        List<Dissenter> out = new ArrayList<>();
        long most = PolityLinkTable.nationMost();
        long least = PolityLinkTable.nationLeast(old);
        for (Villager v : people) {
            if (v.isBaby() || old == NationId.NONE) {
                continue;
            }
            FluctlightState heart = SocietyDirector.heart(v);
            boolean knows = heart.findSlot(most, least) >= 0 || heart.findArchiveSlot(most, least) >= 0;
            float lambda = knows ? heart.getLambda(most, least) : villageLambda + 0.30f * (heart.warmth - 0.5f);
            out.add(new Dissenter(v.getUUID().getMostSignificantBits(), v.getUUID().getLeastSignificantBits(), v.getName().getString(),
                    lambda, heart.willTrait));
        }
        return out;
    }

    /**
     * A moment in the life of one of them.
     *
     * @param middle of the village
     * @param toward where the old country is
     * @return whether it has just left the village behind for good
     */
    public static boolean live(ServerLevel level, Villager self, NationId old, NationId present, Vec3 middle, Vec3 toward, long now) {
        List<LivingEntity> around = SocietyDirector.of(level).around(self, UNSEEN);
        RetainerEntity stranger = null;
        RetainerEntity friend = null;
        for (LivingEntity e : around) {
            if (e instanceof RetainerEntity soldier && soldier.isAlive()) {
                if (soldier.nation() == old) {
                    friend = friend == null && soldier.getHealth() < soldier.getMaxHealth() && soldier.distanceTo(self) <= SEES ? soldier : friend;
                } else if (soldier.nation() == present && (stranger == null || soldier.distanceToSqr(self) < stranger.distanceToSqr(self))) {
                    stranger = soldier;
                }
            }
        }
        if (friend != null && stranger == null) {
            VillageToss.smuggle(level, self, friend, now);
        }
        if (SocietyDirector.heart(self).boldness >= LEAVES_AT && isNight(level)) {
            return leave(level, self, middle, toward);
        }
        if (stranger != null && stranger.distanceToSqr(self) < TURNS_AT * TURNS_AT && !self.isSleeping()) {
            turnAway(self, stranger);
        }
        return false;
    }

    private static boolean isNight(ServerLevel level) {
        long hour = Math.floorMod(level.getDayTime(), 24_000L);
        return hour >= DUSK && hour < DAWN;
    }

    /** Looks at anything but the one who has just come around the corner. */
    private static void turnAway(Villager self, LivingEntity from) {
        Vec3 away = self.position().subtract(from.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, from.getYRot()) : away.normalize();
        BlockPos at = BlockPos.containing(self.getEyePosition().add(away.scale(4.0)));
        self.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at));
        self.getLookControl().setLookAt(at.getX() + 0.5, self.getEyeY(), at.getZ() + 0.5);
        if (self.getNavigation().isDone()) {
            float yaw = (float) Math.toDegrees(Math.atan2(away.z, away.x)) - 90.0f;
            self.setYRot(yaw);
            self.setYBodyRot(yaw);
        }
    }

    private static boolean leave(ServerLevel level, Villager self, Vec3 middle, Vec3 toward) {
        if (self.isSleeping()) {
            self.stopSleeping();
        }
        for (MemoryModuleType<net.minecraft.core.GlobalPos> tie : List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE, MemoryModuleType.MEETING_POINT)) {
            if (self.getBrain().hasMemoryValue(tie)) {
                self.releasePoi(tie); // somebody else may have the bed
                self.getBrain().eraseMemory(tie);
            }
        }
        Vec3 way = toward.subtract(self.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0 ? self.position().subtract(middle).multiply(1.0, 0.0, 1.0) : way;
        if (way.lengthSqr() > 1.0e-4) {
            BlockPos at = ahead(level, self, way.normalize());
            if (at != null) {
                self.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, STRIDE, 2));
            }
        }
        double dx = self.getX() - middle.x;
        double dz = self.getZ() - middle.z;
        return dx * dx + dz * dz > GONE * GONE;
    }

    /**
     * Where the next stretch ends. One goes by the ground, a block at a time, as feet would: so a road under a bridge
     * stays under the bridge, and a house is something to stop at and not a roof to stand on.
     *
     * @return null if nobody knows yet what is there
     */
    private static BlockPos ahead(ServerLevel level, Villager self, Vec3 way) {
        Vec3 at = self.position();
        int far = 0;
        while (far < STEP) {
            Vec3 next = at.add(way);
            double floor = level.isLoaded(BlockPos.containing(next)) ? SafeGround.floorAt(level, self, self, next.x, at.y, next.z, DROP) : Double.NaN;
            if (Double.isNaN(floor)) {
                break;
            }
            at = new Vec3(next.x, floor, next.z);
            far++;
        }
        if (far >= WORTH_IT) {
            return BlockPos.containing(at);
        }
        // Something stands right in front: a place behind it, on about the same height, and the way there is for the legs to find
        Vec3 behind = self.position().add(way.scale(STEP));
        if (!level.isLoaded(BlockPos.containing(behind))) {
            return null;
        }
        double floor = SafeGround.floorNear(level, self, self, behind.x, behind.y, behind.z, SafeGround.headroom(level, self, (int) STEP), (int) STEP);
        return BlockPos.containing(behind.x, Double.isNaN(floor) ? behind.y : floor, behind.z);
    }
}
