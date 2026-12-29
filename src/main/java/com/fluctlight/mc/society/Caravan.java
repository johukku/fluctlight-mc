package com.fluctlight.mc.society;

import com.fluctlight.mc.core.FluctlightState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.npc.WanderingTrader;

import java.util.List;
import java.util.UUID;

/**
 * A wandering trader and its llamas have come a long way together. Only the bond is set here, once for each pair;
 * that a llama stands up for its trader, and what becomes of the bond, follows from it.
 */
final class Caravan {
    static final float BOND = 0.60f;
    private static final double NEAR = 10.0;
    private static final long GLIMPSE = 20L;

    private Caravan() {
    }

    static void lookAround(SocietyDirector director, WanderingTrader trader, List<LivingEntity> around, long now) {
        for (int i = 0; i < around.size(); i++) {
            if (around.get(i) instanceof TraderLlama llama && !llama.isTamed()
                    && (llama.getLeashHolder() == trader || llama.distanceToSqr(trader) <= NEAR * NEAR)
                    && (areStrangers(trader, llama) || areStrangers(llama, trader))) {
                director.glance(trader, llama, now + GLIMPSE, () -> {
                    bond(trader, llama);
                    bond(llama, trader);
                });
                return; // one look per step
            }
        }
    }

    /** A bond that was there once leaves its baseline behind, even if it broke since. */
    private static boolean areStrangers(Mob one, Mob other) {
        UUID id = other.getUUID();
        return SocietyDirector.heart(one).baselineTo(id.getMostSignificantBits(), id.getLeastSignificantBits()) < BOND - 0.01f;
    }

    private static void bond(Mob one, Mob other) {
        FluctlightState s = SocietyDirector.heart(one);
        UUID id = other.getUUID();
        if (areStrangers(one, other) && Math.abs(s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits())) < 0.30f) {
            s.forceSetLastingLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), BOND);
        }
    }
}
