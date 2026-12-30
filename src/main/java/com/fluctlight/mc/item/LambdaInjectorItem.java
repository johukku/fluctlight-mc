package com.fluctlight.mc.item;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.server.FluctlightServerHandler;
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
 * Mental interference scalpel (λ-Injector).
 * - Shift+Right-click air: cycle mode (EMPATHY / MALICE / SEVER / INSPECT)
 * - Right-click Mob A: select Subject A
 * - Right-click Mob B (or Shift+Right-click Mob A to bind with Player): apply mode to A -> B
 *
 * Per-player mode and Subject A selection are stored server-side by player UUID so
 * Creative Mode ItemStack copy/revert cannot wipe the selection.
 * Mob clicks are intercepted via PlayerInteractEvent.EntityInteract so Villager trades
 * and Wolf sitting never swallow the interaction.
 */
public class LambdaInjectorItem extends Item {
    private static final Map<UUID, Mode> PLAYER_MODES = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> SELECTED_SUBJECT = new ConcurrentHashMap<>();

    public enum Mode {
        EMPATHY("EMPATHY +0.85", 0.85f),
        MALICE("MALICE -0.85", -0.85f),
        SEVER("SEVER 0.00", 0.00f),
        INSPECT("INSPECT", Float.NaN);

        public final String label;
        public final float value;

        Mode(String label, float value) {
            this.label = label;
            this.value = value;
        }

        public static Mode fromOrdinal(int ord) {
            Mode[] vals = values();
            return vals[Math.floorMod(ord, vals.length)];
        }
    }

    public LambdaInjectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                UUID pid = player.getUUID();
                Mode current = PLAYER_MODES.getOrDefault(pid, Mode.EMPATHY);
                Mode next = Mode.fromOrdinal(current.ordinal() + 1);
                PLAYER_MODES.put(pid, next);
                SELECTED_SUBJECT.remove(pid);
                player.displayClientMessage(Component.translatable("message.flickermark.injector_mode", next.label), true);
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                        SoundSource.PLAYERS, 0.5f, 1.4f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.flickermark.injector.desc").withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("tooltip.flickermark.injector.use").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        // Handled in FluctlightServerHandler#onEntityInteract so mob interactions cannot hijack the click.
        return InteractionResult.PASS;
    }

    public static void handleEntityInteract(ServerPlayer player, Mob mob, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        UUID pid = player.getUUID();
        Mode mode = PLAYER_MODES.getOrDefault(pid, Mode.EMPATHY);
        FluctlightState state = mob.getData(FluctlightAttachments.FLUCTLIGHT);

        if (mode == Mode.INSPECT) {
            String msg = String.format("[%s] x=%.2f c=%.2f W=%.2f A=%.2f/%2.2f frac=%d stig=%d cmd=%s λ=%.2f",
                    state.soulArchetype().tag(),
                    state.x, state.c, state.integrity,
                    state.crisisAcc, state.rewriteThreshold,
                    state.fractureCount, state.stigmaLevel,
                    state.command().name(),
                    state.strongestAbsLambda());
            player.displayClientMessage(Component.literal(msg), false);
            return;
        }

        if (player.isShiftKeyDown()) {
            float applied = applyDirectedLink(state, mob, player, mode.value);
            FluctlightServerHandler.sendSync(level, mob, state);
            player.displayClientMessage(Component.literal(String.format("%s -> You: λ = %+.2f",
                    mob.getName().getString(), applied)), true);
            level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                    SoundSource.PLAYERS, 0.8f, mode == Mode.MALICE ? 0.6f : 1.3f);
            return;
        }

        UUID selId = SELECTED_SUBJECT.get(pid);
        if (selId == null) {
            SELECTED_SUBJECT.put(pid, mob.getUUID());
            player.displayClientMessage(Component.translatable("message.flickermark.injector_selected", mob.getName().getString()), true);
            level.playSound(null, mob.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 0.5f, 1.4f);
            return;
        }

        SELECTED_SUBJECT.remove(pid);
        Entity first = level.getEntity(selId);
        if (!(first instanceof Mob firstMob) || firstMob == mob) {
            player.displayClientMessage(Component.translatable("message.flickermark.injector_cleared"), true);
            return;
        }

        FluctlightState firstState = firstMob.getData(FluctlightAttachments.FLUCTLIGHT);
        float applied = applyDirectedLink(firstState, firstMob, mob, mode.value);
        applyDirectedLink(state, mob, firstMob, mode.value);
        FluctlightServerHandler.sendSync(level, firstMob, firstState);
        FluctlightServerHandler.sendSync(level, mob, state);

        player.displayClientMessage(Component.literal(String.format("%s <-> %s: λ = %+.2f",
                firstMob.getName().getString(), mob.getName().getString(), applied)), true);
        level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                SoundSource.PLAYERS, 0.9f, mode == Mode.MALICE ? 0.6f : 1.3f);
    }

    private static float applyDirectedLink(FluctlightState state, Mob self, LivingEntity target, float value) {
        UUID tid = target.getUUID();
        float base = FluctlightServerHandler.baselineLambda(self, target);
        float applied = state.forceSetLambda(tid.getMostSignificantBits(), tid.getLeastSignificantBits(), base, value);
        int slot = state.findSlot(tid.getMostSignificantBits(), tid.getLeastSignificantBits());
        if (slot >= 0) {
            state.entityIdHint[slot] = target.getId();
            state.seenFlags |= (1 << slot);
        }
        return applied;
    }
}
