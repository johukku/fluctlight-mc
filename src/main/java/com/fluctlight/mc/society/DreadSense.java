package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.social.SwarmDefense;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;

/**
 * What everyone feels who comes near a warden, and nobody could say why. The warden does nothing for it and knows
 * nothing of it. The timid go away from it, the others keep an eye on it.
 */
public final class DreadSense {
    private static final long LINGERS = 30L;
    private static final double STEP = 8.0;
    /** Even the bold do not stay closer than this share of the way, the timid not within any of it. */
    private static final double BERTH = 0.55;

    private final Mob mob;
    private Mob source;
    private long until;

    DreadSense(Mob mob) {
        this.mob = mob;
    }

    /** One look around of a warden, and this one was there. */
    void feel(Mob warden, long now) {
        if (mob instanceof Warden) {
            return;
        }
        FluctlightState s = SocietyDirector.heart(mob);
        float dread = SwarmDefense.dread(mob.distanceTo(warden), s.boldness);
        if (dread <= 0.0f) {
            return;
        }
        s.threatRaw = Math.max(s.threatRaw, dread);
        source = warden;
        until = now + LINGERS;
        if (Cortex.of(mob).governs()) {
            Cortex.of(mob).beware(warden, now); // the mind of its own takes it from there
        }
    }

    /** Whether it gets away from there now, whatever else it had in mind. */
    public boolean makesRoom(long now) {
        if (source == null) {
            return false;
        }
        if (now >= until || !source.isAlive() || source.level() != mob.level()) {
            source = null;
            return false;
        }
        float boldness = SocietyDirector.heart(mob).boldness;
        double d = mob.distanceTo(source);
        LivingEntity target = mob.getTarget();
        return target != source && source != mob.getLastHurtByMob() && d < SwarmDefense.DREAD * (1.0 - boldness * (1.0 - BERTH))
                && SwarmDefense.makesRoom(SwarmDefense.dread(d, boldness), boldness, target != null && target.isAlive());
    }

    /** One tick of that, on foot. Whoever flies or swims does it its own way. */
    public void step(long now) {
        if (isCarried()) {
            return;
        }
        Vec3 away = mob.position().subtract(source.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() > 1e-4 ? away.normalize().scale(STEP) : new Vec3(STEP, 0.0, 0.0);
        BodyController.of(mob).walkTo(mob.getX() + away.x, mob.getY(), mob.getZ() + away.z, 1.2, 1.5, PathLane.COMPANION, now);
    }

    private boolean isCarried() {
        return SocietyDirector.life(mob).conduct() instanceof WildConduct wild && wild.isWeightless();
    }

    /** The warden it feels, or null. */
    public Mob source() {
        return source;
    }
}
