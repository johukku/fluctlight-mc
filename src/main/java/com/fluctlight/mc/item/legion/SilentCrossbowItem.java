package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Draws and shoots like any crossbow. Only that hardly anyone hears it. */
public class SilentCrossbowItem extends CrossbowItem {
    private static final float LOUDNESS = 0.25f;

    public SilentCrossbowItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy,
                                   float angle, LivingEntity target) {
        if (target != null) {
            super.shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target); // a mob takes aim as vanilla does
            return;
        }
        Vec3 up = shooter.getUpVector(1.0f);
        Vector3f way = shooter.getViewVector(1.0f).toVector3f()
                .rotate(new Quaternionf().setAngleAxis(Math.toRadians(angle), up.x, up.y, up.z));
        projectile.shoot(way.x(), way.y(), way.z(), velocity, inaccuracy);
        Level level = shooter.level();
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), ModSounds.LEGION_VOLLEY.get(),
                shooter.getSoundSource(), LOUDNESS, 1.1f);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return RealmArms.BLACK_IRON.getRepairIngredient().test(repair);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
