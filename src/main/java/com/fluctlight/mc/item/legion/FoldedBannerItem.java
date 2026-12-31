package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.FoldedBanner;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.realm.RealmDirector;
import com.fluctlight.mc.realm.RealmText;
import com.fluctlight.mc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/** The banner a village has taken down in peace. Those it belonged to will be glad to have it back, and not come for it. */
public class FoldedBannerItem extends Item {
    public FoldedBannerItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(SettlementMind village, FoldedBanner cloth) {
        CompoundTag tag = new CompoundTag();
        tag.putLong(ReliefWritItem.SETTLEMENT, village.id());
        tag.putLong(ReliefWritItem.SERIAL, cloth.serial());
        tag.putString(ReliefWritItem.NATION, cloth.nation().key());
        ItemStack stack = new ItemStack(ModItems.FOLDED_BANNER.get());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    /** Whose banner it was, NONE for one that no village has ever flown. */
    public static NationId nationOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? NationId.NONE : NationId.fromKey(data.copyTag().getString(ReliefWritItem.NATION));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof RetainerEntity soldier) || !soldier.isAlive() || soldier.nation() == NationId.NONE) {
            return InteractionResult.PASS;
        }
        if (player.level() instanceof ServerLevel level) {
            CompoundTag cloth = ReliefWritItem.dataOf(stack);
            if (!RealmDirector.deliverBanner(level, cloth.getLong(ReliefWritItem.SETTLEMENT), cloth.getLong(ReliefWritItem.SERIAL), player, soldier)) {
                player.displayClientMessage(Component.translatable("message.flickermark.folded_banner.not_theirs", soldier.getDisplayName()), true);
                return InteractionResult.FAIL;
            }
            player.getItemInHand(hand).shrink(1);
            level.playSound(null, soldier.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 1.0f, 0.8f);
            player.displayClientMessage(Component.translatable("message.flickermark.folded_banner.returned", soldier.getDisplayName(),
                    RealmText.village(cloth.getLong(ReliefWritItem.SETTLEMENT))), true);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag cloth = ReliefWritItem.dataOf(stack);
        if (cloth.contains(ReliefWritItem.SETTLEMENT)) {
            tooltip.add(Component.translatable("tooltip.flickermark.folded_banner.from", RealmText.village(cloth.getLong(ReliefWritItem.SETTLEMENT)),
                    RealmText.nation(NationId.fromKey(cloth.getString(ReliefWritItem.NATION)))).withStyle(ChatFormatting.GRAY));
        }
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
