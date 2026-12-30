package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Counts the strides of one horse from the way it has really come, so that its hooves fit the ground at any speed.
 * Lives on the client only, and as long as the horse does.
 */
final class WarhorseStride {
    /** Blocks per tick at full gallop. */
    private static final float FULL_GALLOP = 0.62f;
    /** Farther than this in one tick is no riding. */
    private static final double LEAP = 3.0;

    private static final Map<WarhorseEntity, WarhorseStride> HORSES = new WeakHashMap<>();

    private int tick = Integer.MIN_VALUE;
    private double x;
    private double z;
    private float stride;
    private float strideBefore;
    private float speed;
    private float speedBefore;
    private float rear;
    private float rearBefore;
    private float guard;
    private float guardBefore;

    static WarhorseStride of(WarhorseEntity horse) {
        return HORSES.computeIfAbsent(horse, h -> new WarhorseStride());
    }

    SteedPose pose(WarhorseEntity horse, float partialTick) {
        follow(horse);
        SteedPose p = new SteedPose();
        p.gait = horse.gait();
        p.stride = Mth.lerp(partialTick, strideBefore, stride);
        p.speed = Mth.lerp(partialTick, speedBefore, speed);
        p.rear = WarhorseGait.smooth(Mth.lerp(partialTick, rearBefore, rear), 0.0f, 1.0f);
        p.guard = WarhorseGait.smooth(Mth.lerp(partialTick, guardBefore, guard), 0.0f, 1.0f);
        p.guarding = p.guard >= 1.0f;
        p.ridden = horse.isVehicle();
        p.mud = horse.mudLevel();
        // Horses of one line should not breathe as one
        p.ageInTicks = horse.getId() * 37 % 400 + horse.tickCount + partialTick;
        p.partialTick = partialTick;
        return p;
    }

    private void follow(WarhorseEntity horse) {
        if (horse.tickCount == tick) {
            return;
        }
        boolean first = tick == Integer.MIN_VALUE || horse.tickCount < tick;
        // Nobody asks while the horse is out of sight: catch up, and keep the last tick for the part between
        int ticks = first ? 1 : Math.min(20, horse.tickCount - tick);
        double dx = horse.getX() - x;
        double dz = horse.getZ() - z;
        double way = Math.sqrt(dx * dx + dz * dz) / ticks;
        tick = horse.tickCount;
        x = horse.getX();
        z = horse.getZ();
        if (first || way > LEAP) {
            // Every horse starts on a foot of its own
            strideBefore = stride = first ? (horse.getId() * 0.618f) % 1.0f : stride;
            speedBefore = speed;
            return;
        }
        float heading = horse.yBodyRot * Mth.DEG_TO_RAD;
        double ahead = -Mth.sin(heading) * dx + Mth.cos(heading) * dz;
        float signed = (float) (ahead < -0.5 * way * ticks ? -way : way);
        for (int i = 0; i < ticks; i++) {
            strideBefore = stride;
            speedBefore = speed;
            rearBefore = rear;
            guardBefore = guard;
            speed += (Math.min(1.0f, (float) way / FULL_GALLOP) - speed) * 0.28f;
            stride += signed / WarhorseModel.strideLength(speed);
            rear = toward(rear, horse.gait() == WarhorseEntity.Gait.REAR ? 1.0f : 0.0f, 0.14f);
            guard = toward(guard, horse.isGuarding() ? 1.0f : 0.0f, 0.08f);
        }
        // Whole strides mean nothing; without them the fraction stays exact on a long road
        float whole = (float) Math.floor(strideBefore);
        strideBefore -= whole;
        stride -= whole;
    }

    private static float toward(float from, float to, float step) {
        return from + Mth.clamp(to - from, -step, step);
    }
}
