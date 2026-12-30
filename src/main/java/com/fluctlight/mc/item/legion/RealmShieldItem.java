package com.fluctlight.mc.item.legion;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** One of the two tall shields. They stop what any shield stops; they only last longer, and one can hide behind them. */
public class RealmShieldItem extends ShieldItem {
    private final Item mendedWith;

    public RealmShieldItem(Item mendedWith, Properties properties) {
        super(properties);
        this.mendedWith = mendedWith;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(mendedWith);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
