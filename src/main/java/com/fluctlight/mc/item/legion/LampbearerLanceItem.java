package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModSounds;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * On foot a long and clumsy stick. From the back of something that runs, the speed strikes and not the arm: the same
 * rule as for the lamp knights, for whoever carries one.
 */
public class LampbearerLanceItem extends RealmBladeItem {
    /** A half-raised lance catches nobody. */
    private static final float COUCHED = 0.9f;
    /** What such a hit costs the shaft. */
    private static final int STRAIN = 12;

    public LampbearerLanceItem(Properties properties) {
        super(RealmArms.LAMP_STEEL, 2.0f, -3.1f, 1.75, false, properties);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        if (!(source.getDirectEntity() instanceof LivingEntity holder)
                || (holder instanceof Player player && player.getAttackStrengthScale(0.5f) <= COUCHED)) {
            return 0.0f;
        }
        return Math.max(0.0f, CavalryCharge.lanceDamage(speedOf(holder)) - damage);
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean ran = speedOf(attacker) >= CavalryCharge.PIERCING_SPEED;
        if (ran) {
            attacker.level().playSound(null, target.getX(), target.getY(0.5), target.getZ(),
                    ModSounds.LEGION_LANCE_SHATTER.get(), attacker.getSoundSource(), 0.7f, 1.1f);
        }
        stack.hurtAndBreak(ran ? STRAIN : 1, attacker, EquipmentSlot.MAINHAND);
    }

    /** Blocks per tick over the ground; 0 on foot, however fast the feet. */
    private static double speedOf(LivingEntity holder) {
        Entity mount = holder.getVehicle();
        if (mount == null) {
            return 0.0;
        }
        if (mount instanceof WarhorseEntity horse) {
            return horse.pace();
        }
        // Whoever steers its mount itself moves it from its own client; the server then only knows it from there
        return holder instanceof Player ? holder.getKnownMovement().horizontalDistance()
                : Math.hypot(mount.getX() - mount.xo, mount.getZ() - mount.zo);
    }
}
