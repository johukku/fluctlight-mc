package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.social.Fealty;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * What a vex feels for the one who called it. It flies through walls and has no legs, so nothing here walks it
 * anywhere: this only chooses whom it goes for, and vanilla does the flying.
 */
public final class VexBond {
    private static final long VENGEANCE = 400L;
    private static final long SCATTERED = 160L;
    private static final long GLIMPSE = 40L;

    private final Vex vex;
    private UUID killer;
    private long vengeanceUntil;
    private long scatteredUntil;
    private double fromX;
    private double fromZ;

    VexBond(Vex vex) {
        this.vex = vex;
    }

    /** Together with the observation step. */
    void step(ServerLevel level, FluctlightState s, long now) {
        Mob owner = vex.getOwner();
        if (owner instanceof Evoker && owner.isAlive()) {
            UUID id = owner.getUUID();
            long most = id.getMostSignificantBits();
            long least = id.getLeastSignificantBits();
            if (s.baselineTo(most, least) < Fealty.BOND - 0.01f) {
                s.forceSetLastingLambda(most, least, Fealty.BOND);
            }
        }
        if (now < scatteredUntil) {
            flee();
        } else if (now < vengeanceUntil) {
            if (level.getEntity(killer) instanceof LivingEntity foe && foe.isAlive() && vex.canAttack(foe)) {
                goFor(foe);
            } else {
                vengeanceUntil = now;
            }
        } else {
            followHeart(level, s, now);
        }
    }

    /** Whom its own heart tells it to attack: the hated, or whoever it saw hurting the one it holds dear. */
    private void followHeart(ServerLevel level, FluctlightState s, long now) {
        IntentCommand cmd = s.isCommandExpired(now) ? IntentCommand.VANILLA_DEFAULT : s.command();
        if ((cmd != IntentCommand.STALK_AND_BETRAY && cmd != IntentCommand.PROTECT_ALLY)
                || !(level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast)) instanceof LivingEntity about) || !about.isAlive()) {
            return;
        }
        LivingEntity foe = cmd == IntentCommand.STALK_AND_BETRAY ? about : Cortex.of(vex).culprit(level, about, now);
        if (foe != null && foe.isAlive() && vex.canAttack(foe)) {
            BodyController.of(vex).engage(foe);
        }
    }

    /** It saw someone die that was dear to it. */
    void sawDeath(SocietyDirector director, FluctlightState s, LivingEntity dead, LivingEntity by, long now) {
        if (dead != vex.getOwner()) {
            return;
        }
        UUID id = dead.getUUID();
        float bond = s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits());
        // Vanilla would go on copying whom the dead one was after
        vex.setOwner(null);
        fromX = dead.getX();
        fromZ = dead.getZ();
        if (!Fealty.avenges(bond, s.integrity, s.fractureCount)) {
            scatteredUntil = now + SCATTERED;
            vengeanceUntil = 0L;
            vex.setTarget(null);
            flee();
        } else if (by != null && by != vex && by.isAlive() && !vex.isAlliedTo(by)) {
            director.glance(vex, by, now + GLIMPSE, () -> swear(by, vex.level().getGameTime()));
        }
    }

    private void swear(LivingEntity by, long now) {
        killer = by.getUUID();
        vengeanceUntil = now + VENGEANCE;
        goFor(by);
        vex.playSound(SoundEvents.VEX_CHARGE, 1.0f, 0.8f);
        if (vex.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, vex.getX(), vex.getEyeY() + 0.4, vex.getZ(), 4, 0.25, 0.15, 0.25, 0.02);
        }
    }

    private void goFor(LivingEntity foe) {
        BodyController.of(vex).engage(foe);
        if (!vex.isCharging()) {
            // Vanilla does not charge before it has drifted to where it was idly going, and that can take very long
            vex.getMoveControl().setWantedPosition(vex.getX(), vex.getY(), vex.getZ(), 1.0);
        }
    }

    private void flee() {
        Vec3 away = new Vec3(vex.getX() - fromX, 0.0, vex.getZ() - fromZ);
        Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
        vex.getMoveControl().setWantedPosition(vex.getX() + dir.x * 10.0, vex.getY() + 2.0, vex.getZ() + dir.z * 10.0, 1.0);
    }

    private boolean isScattered(long now) {
        return now < scatteredUntil;
    }

    /** Whether vanilla must not send it after anyone now: it is done fighting for the dead. */
    public static boolean refuses(Mob mob, long now) {
        VexBond bond = mob instanceof Vex ? SocietyDirector.life(mob).vex() : null;
        return bond != null && bond.isScattered(now);
    }
}
