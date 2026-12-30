package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.FluctlightMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;

/** A blade or a pole of the realms, with a reach of its own. */
public class RealmBladeItem extends SwordItem {
    private static final ResourceLocation REACH = ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "weapon_reach");

    private final boolean sweeps;

    /**
     * @param damage on top of a bare hand and the smithy's own share
     * @param speed  added to the four blows a second of a bare hand
     * @param reach  blocks added to the arm
     * @param sweeps whether it can be swung through a crowd; a point cannot
     */
    RealmBladeItem(Tier tier, float damage, float speed, double reach, boolean sweeps, Properties properties) {
        super(tier, properties.attributes(attributes(tier, damage, speed, reach)));
        this.sweeps = sweeps;
    }

    private static ItemAttributeModifiers attributes(Tier tier, float damage, float speed, double reach) {
        return createAttributes(tier, damage, speed).withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE,
                new AttributeModifier(REACH, reach, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }

    /** The sword of the lamp knights. Quick enough to be drawn at a gallop. */
    public static RealmBladeItem longsword(Properties properties) {
        return new RealmBladeItem(RealmArms.LAMP_STEEL, 4.0f, -2.4f, 0.25, true, properties);
    }

    /** A point, an axe and a long shaft: keeps others away, and is slow to come back. */
    public static RealmBladeItem halberd(Properties properties) {
        return new RealmBladeItem(RealmArms.BLACK_IRON, 4.0f, -3.0f, 1.25, false, properties);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return (sweeps || ability != ItemAbilities.SWORD_SWEEP) && super.canPerformAction(stack, ability);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
