package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.ReliefCall;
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

/**
 * A letter in which a village asks for help. Whoever carries it decides who gets to read it: those whose banner the
 * village flies, or those on the other side of the border. It is answered once; a copy of it is only paper.
 */
public class ReliefWritItem extends Item {
    static final String SETTLEMENT = "Settlement";
    static final String SERIAL = "Serial";
    static final String NATION = "Nation";
    private static final String DAY = "Day";

    public ReliefWritItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(SettlementMind village, ReliefCall call) {
        CompoundTag tag = new CompoundTag();
        tag.putLong(SETTLEMENT, village.id());
        tag.putLong(SERIAL, call.id());
        tag.putString(NATION, call.issuer().key());
        tag.putInt(DAY, call.day());
        ItemStack stack = new ItemStack(ModItems.RELIEF_WRIT.get());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    static CompoundTag dataOf(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof RetainerEntity soldier) || !soldier.isAlive() || soldier.nation() == NationId.NONE) {
            return InteractionResult.PASS;
        }
        if (player.level() instanceof ServerLevel level) {
            CompoundTag letter = dataOf(stack);
            if (!RealmDirector.deliverLetter(level, letter.getLong(SETTLEMENT), letter.getLong(SERIAL), player, soldier)) {
                player.displayClientMessage(Component.translatable("message.flickermark.relief_writ.stale"), true);
                return InteractionResult.FAIL;
            }
            // Handed over: gone for good, even from hands that never run out of things
            player.getItemInHand(hand).shrink(1);
            level.playSound(null, soldier.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1.0f, 0.9f);
            boolean own = NationId.fromKey(letter.getString(NATION)) == soldier.nation();
            player.displayClientMessage(Component.translatable("message.flickermark.relief_writ." + (own ? "homeland" : "rival"),
                    soldier.getDisplayName(), RealmText.village(letter.getLong(SETTLEMENT))), true);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag letter = dataOf(stack);
        if (letter.contains(SETTLEMENT)) {
            tooltip.add(Component.translatable("tooltip.flickermark.relief_writ.from", RealmText.village(letter.getLong(SETTLEMENT)),
                    RealmText.nation(NationId.fromKey(letter.getString(NATION)))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.flickermark.relief_writ.day", letter.getInt(DAY)).withStyle(ChatFormatting.DARK_GRAY));
        }
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
