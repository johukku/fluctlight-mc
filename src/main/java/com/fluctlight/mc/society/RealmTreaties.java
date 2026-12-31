package com.fluctlight.mc.society;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.RelationPolicy;
import com.fluctlight.mc.core.legion.TreatyLedger;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/** Asks {@link RelationPolicy} about real bodies. One ledger for the whole server, forgotten when it stops. */
public final class RealmTreaties {
    private static final TreatyLedger LEDGER = new TreatyLedger();
    private static final int PROVOKED_FOR = 200;

    private RealmTreaties() {
    }

    public static TreatyLedger ledger() {
        return LEDGER;
    }

    public static NationId nationOf(LivingEntity e) {
        if (e instanceof RetainerEntity soldier) {
            return soldier.nation();
        }
        if (e instanceof WarhorseEntity horse) {
            return horse.nation();
        }
        return e instanceof Mob mob ? NationId.fromKey(mob.getData(FluctlightAttachments.FLUCTLIGHT).civic.patronNation) : NationId.NONE;
    }

    public static RelationPolicy.Relation relation(Mob soldier, LivingEntity other) {
        float lambda = soldier.getData(FluctlightAttachments.FLUCTLIGHT)
                .getLambda(other.getUUID().getMostSignificantBits(), other.getUUID().getLeastSignificantBits());
        boolean provoked = soldier.getLastHurtByMob() == other
                && soldier.tickCount - soldier.getLastHurtByMobTimestamp() < PROVOKED_FOR;
        return RelationPolicy.of(LEDGER, nationOf(soldier), nationOf(other), kindOf(other), lambda, provoked);
    }

    public static boolean isHostile(Mob soldier, LivingEntity other) {
        return relation(soldier, other) == RelationPolicy.Relation.HOSTILE;
    }

    /** Whether it would never hurt this one: its own side, an ally, or someone dear to it. */
    public static boolean isSpared(Mob soldier, LivingEntity other) {
        RelationPolicy.Relation relation = relation(soldier, other);
        return relation == RelationPolicy.Relation.FRIEND || relation == RelationPolicy.Relation.PROTECTED;
    }

    /** Whether their nations are at war with each other, whatever these two may think of that. */
    public static boolean isOpposed(Mob soldier, LivingEntity other) {
        return RelationPolicy.of(LEDGER, nationOf(soldier), nationOf(other), RelationPolicy.Kind.SOLDIER, 0.0f, false)
                == RelationPolicy.Relation.HOSTILE;
    }

    /** Whether these two can belong to one squad. Soldiers serve with their own nation only, and never with raiders. */
    public static boolean serveTogether(Mob one, Mob other) {
        if (one instanceof RetainerEntity a) {
            return other instanceof RetainerEntity b && a.nation() == b.nation();
        }
        return !(other instanceof RetainerEntity);
    }

    private static RelationPolicy.Kind kindOf(LivingEntity e) {
        if (e instanceof RetainerEntity || e instanceof WarhorseEntity) {
            return RelationPolicy.Kind.SOLDIER;
        }
        if (e instanceof Player) {
            return RelationPolicy.Kind.PLAYER;
        }
        if (e instanceof AbstractVillager || e instanceof IronGolem) {
            return RelationPolicy.Kind.CIVILIAN;
        }
        return e instanceof Enemy ? RelationPolicy.Kind.MONSTER : RelationPolicy.Kind.BEAST;
    }
}
