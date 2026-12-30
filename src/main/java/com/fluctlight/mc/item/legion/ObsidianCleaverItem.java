package com.fluctlight.mc.item.legion;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** As long as the one who carries it. It takes its time, and then it takes the whole row, shields first. */
public class ObsidianCleaverItem extends RealmBladeItem {
    public ObsidianCleaverItem(Properties properties) {
        super(RealmArms.BLACK_IRON, 7.0f, -3.3f, 0.75, true, properties);
    }

    @Override
    public AABB getSweepHitBox(ItemStack stack, Player player, Entity target) {
        return target.getBoundingBox().inflate(2.0, 0.4, 2.0);
    }

    @Override
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return true;
    }
}
