package com.fluctlight.mc.item;

import com.fluctlight.mc.server.GimmickServerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dilemma Tether: binds two mobs in a 15-second (300 tick) Zero-Sum Temptation Trial.
 * Selection is stored server-side by player UUID so Creative Mode ItemStack copy/revert
 * never drops the selected Subject A.
 */
public class DilemmaTetherItem extends Item {
    private static final Map<UUID, UUID> SELECTED_SUBJECT = new ConcurrentHashMap<>();

    public DilemmaTetherItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                SELECTED_SUBJECT.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("message.flickermark.injector_cleared"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                        SoundSource.PLAYERS, 0.5f, 1.1f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        // Intercepted in GimmickServerEvents#onEntityInteract so Villager trade / Wolf sit do not swallow the click.
        return InteractionResult.PASS;
    }

    public static void handleEntityInteract(ServerPlayer player, Mob mob, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        UUID pid = player.getUUID();
        UUID selId = SELECTED_SUBJECT.get(pid);

        if (selId == null) {
            SELECTED_SUBJECT.put(pid, mob.getUUID());
            player.displayClientMessage(
                    Component.translatable("message.flickermark.dilemma_selected", mob.getName().getString()),
                    true
            );
            level.playSound(null, mob.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 0.6f, 1.35f);
            return;
        }

        SELECTED_SUBJECT.remove(pid);
        Entity first = level.getEntity(selId);
        if (!(first instanceof Mob firstMob) || firstMob == mob) {
            player.displayClientMessage(Component.translatable("message.flickermark.injector_cleared"), true);
            return;
        }

        GimmickServerEvents.startDilemmaTrial(level, firstMob, mob);
    }

    public static void clearPlayer(UUID playerId) {
        SELECTED_SUBJECT.remove(playerId);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.flickermark.dilemma.desc").withStyle(ChatFormatting.GOLD));
        tooltipComponents.add(Component.translatable("tooltip.flickermark.dilemma.use").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
