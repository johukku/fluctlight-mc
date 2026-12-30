package com.fluctlight.mc.item.legion;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;

import java.util.List;

/** What the arms of the realms have in common: two smithies, and a line about where they come from. */
final class RealmArms {
    /** The white steel of Candelis: better than iron, and easy on an enchanter's hand. */
    static final Tier LAMP_STEEL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 900, 6.0f, 2.0f, 16,
            () -> Ingredient.of(Items.IRON_INGOT));
    /** Iron edged with obsidian, from Ordvarg: hard, heavy, and it does not take kindly to magic. */
    static final Tier BLACK_IRON = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 1200, 6.0f, 3.0f, 8,
            () -> Ingredient.of(Items.OBSIDIAN));

    private RealmArms() {
    }

    static void tellOrigin(Item item, List<Component> tooltip) {
        tooltip.add(Component.translatable(item.getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
