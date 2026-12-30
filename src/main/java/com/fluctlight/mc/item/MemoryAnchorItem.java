package com.fluctlight.mc.item;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.server.FluctlightServerHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;

/**
 * Memory Anchor: reads soul chronicles, extracts/captures rewrite shards, and
 * transplants trauma or stigma onto another mob via forceSetLambda (preserving rewardFreeze).
 */
public class MemoryAnchorItem extends Item {
    public static final String NBT_CHRONICLE = "fluctlight_chronicle";

    public static final String KEY_HAS_SHARD = "hasShard";
    public static final String KEY_CRYSTALLIZED = "crystallized";
    public static final String KEY_SOURCE_NAME = "sourceName";
    public static final String KEY_TARGET_MOST = "targetMost";
    public static final String KEY_TARGET_LEAST = "targetLeast";
    public static final String KEY_TARGET_NAME = "targetName";
    public static final String KEY_STORED_LAMBDA = "storedLambda";
    public static final String KEY_INTEGRITY_DELTA = "integrityDelta";

    public MemoryAnchorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && hasShard(stack)) {
            if (!level.isClientSide()) {
                clearShard(stack);
                player.setItemInHand(hand, stack);
                player.inventoryMenu.broadcastChanges();
                player.displayClientMessage(Component.translatable("message.flickermark.anchor_cleared"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK,
                        SoundSource.PLAYERS, 0.6f, 1.3f);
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
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            handleTransplant(level, player, mob, stack, hand);
        } else {
            handleReadAndExtract(level, player, mob, stack, hand);
        }
    }

    private static void handleReadAndExtract(ServerLevel level, ServerPlayer player, Mob mob, ItemStack stack, InteractionHand hand) {
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        String mobName = mob.getName().getString();

        // Display Soul Chronicle header & current parameters
        player.displayClientMessage(
                Component.literal(String.format("§b=== %s [%s] === §7x=%.2f W=%.2f A=%.2f/%.2f frac=%d stig=%d",
                        mobName, s.soulArchetype().tag(), s.x, s.integrity,
                        s.crisisAcc, s.rewriteThreshold, s.fractureCount, s.stigmaLevel)),
                false
        );

        ListTag chronicle = mob.getPersistentData().getList(NBT_CHRONICLE, Tag.TAG_COMPOUND);
        if (chronicle.isEmpty()) {
            player.displayClientMessage(Component.literal("§8  (No rewrite events recorded yet)"), false);
        } else {
            for (int i = 0; i < chronicle.size(); i++) {
                CompoundTag entry = chronicle.getCompound(i);
                long tick = entry.getLong("tick");
                long day = tick / 24000L + 1L;
                boolean cryst = entry.getBoolean("cryst");
                float oldL = entry.getFloat("oldL");
                float newL = entry.getFloat("newL");
                String tName = entry.getString("targetName");
                if (tName.isEmpty()) {
                    tName = "Unknown";
                }
                String kind = cryst ? "§6✦ STIGMA" : "§c⚡ FRACTURE";
                player.displayClientMessage(
                        Component.literal(String.format("§7  Day %d | %s §fvs %s §7(%+.2f → %+.2f)",
                                day, kind, tName, oldL, newL)),
                        false
                );
            }
        }

        // Extract latest chronicle entry, or strongest |lambda| >= 0.35
        if (!chronicle.isEmpty()) {
            CompoundTag latest = chronicle.getCompound(chronicle.size() - 1);
            boolean cryst = latest.getBoolean("cryst");
            long tMost = latest.getLong("targetMost");
            long tLeast = latest.getLong("targetLeast");
            String tName = latest.getString("targetName");
            if (tName.isEmpty()) {
                tName = resolveName(level, tMost, tLeast);
            }
            float newL = latest.getFloat("newL");
            float integrityDelta = cryst ? 0.10f : -0.10f;

            imprintShard(stack, cryst, mobName, tMost, tLeast, tName, newL, integrityDelta);
            player.setItemInHand(hand, stack);
            player.inventoryMenu.broadcastChanges();
            String kindLabel = cryst ? "Stigma" : "Trauma";
            player.displayClientMessage(
                    Component.translatable("message.flickermark.anchor_extracted", mobName, kindLabel),
                    true
            );
            level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.8f, cryst ? 1.45f : 0.7f);
            return;
        }

        // Fallback: strongest |lambda| >= 0.35
        int bestSlot = -1;
        float bestAbs = 0.35f;
        for (int i = 0; i < s.count; i++) {
            float abs = Math.abs(s.lambda[i]);
            if (abs >= bestAbs && (s.uuidMost[i] != 0L || s.uuidLeast[i] != 0L)) {
                bestAbs = abs;
                bestSlot = i;
            }
        }
        if (bestSlot >= 0) {
            long tMost = s.uuidMost[bestSlot];
            long tLeast = s.uuidLeast[bestSlot];
            float storedL = s.lambda[bestSlot];
            boolean cryst = storedL >= 0.0f;
            String tName = resolveName(level, tMost, tLeast);
            float integrityDelta = cryst ? 0.10f : -0.10f;

            imprintShard(stack, cryst, mobName, tMost, tLeast, tName, storedL, integrityDelta);
            player.setItemInHand(hand, stack);
            player.inventoryMenu.broadcastChanges();
            String kindLabel = cryst ? "Stigma" : "Trauma";
            player.displayClientMessage(
                    Component.translatable("message.flickermark.anchor_extracted", mobName, kindLabel),
                    true
            );
            level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.75f, cryst ? 1.35f : 0.75f);
        }
    }

    private static void handleTransplant(ServerLevel level, ServerPlayer player, Mob mob, ItemStack stack, InteractionHand hand) {
        if (!hasShard(stack)) {
            return;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        long targetMost = tag.getLong(KEY_TARGET_MOST);
        long targetLeast = tag.getLong(KEY_TARGET_LEAST);
        if (targetMost == 0L && targetLeast == 0L) {
            return;
        }

        UUID targetUuid = new UUID(targetMost, targetLeast);
        if (mob.getUUID().equals(targetUuid)) {
            return;
        }

        boolean crystallized = tag.getBoolean(KEY_CRYSTALLIZED);
        float storedLambda = tag.getFloat(KEY_STORED_LAMBDA);
        String sourceName = tag.getString(KEY_SOURCE_NAME);
        if (sourceName.isEmpty()) {
            sourceName = "Unknown";
        }

        float desiredLambda = crystallized
                ? FluctlightMath.clamp(storedLambda, 0.50f, 1.0f)
                : FluctlightMath.clamp(storedLambda, -1.0f, -0.45f);

        FluctlightState state = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        Entity targetEntity = level.getEntity(targetUuid);
        float base = targetEntity instanceof LivingEntity livingTarget
                ? FluctlightServerHandler.baselineLambda(mob, livingTarget)
                : 0.0f;

        // Reward Hacking prevention: ALWAYS go through forceSetLambda (syncs lambdaEval & rewardFreeze = 20)
        float applied = state.forceSetLambda(targetMost, targetLeast, base, desiredLambda);

        int slot = state.findSlot(targetMost, targetLeast);
        if (slot >= 0 && targetEntity != null) {
            state.entityIdHint[slot] = targetEntity.getId();
            state.seenFlags |= (1 << slot);
        }

        if (crystallized) {
            state.integrity = FluctlightMath.clamp(state.integrity + 0.10f, 0.05f, 1.0f);
            if (state.stigmaLevel < 1) {
                state.stigmaLevel = 1;
            }
        } else {
            state.threatRaw = FluctlightMath.clamp(state.threatRaw + 0.65f, 0.0f, 2.0f);
            state.integrity = FluctlightMath.clamp(state.integrity - 0.10f, 0.05f, 1.0f);
        }

        FluctlightServerHandler.sendSync(level, mob, state);

        player.displayClientMessage(
                Component.translatable("message.flickermark.anchor_transplanted",
                        sourceName, mob.getName().getString(), String.format("%+.2f", applied)),
                true
        );
        level.playSound(null, mob.blockPosition(),
                crystallized ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.WARDEN_HEARTBEAT,
                SoundSource.PLAYERS, 0.85f, crystallized ? 1.4f : 0.6f);
    }

    public static boolean hasShard(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(KEY_HAS_SHARD);
    }

    public static void imprintShard(ItemStack stack, boolean crystallized, String sourceName,
                                    long targetMost, long targetLeast, String targetName,
                                    float storedLambda, float integrityDelta) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(KEY_HAS_SHARD, true);
        tag.putBoolean(KEY_CRYSTALLIZED, crystallized);
        tag.putString(KEY_SOURCE_NAME, sourceName);
        tag.putLong(KEY_TARGET_MOST, targetMost);
        tag.putLong(KEY_TARGET_LEAST, targetLeast);
        tag.putString(KEY_TARGET_NAME, targetName);
        tag.putFloat(KEY_STORED_LAMBDA, storedLambda);
        tag.putFloat(KEY_INTEGRITY_DELTA, integrityDelta);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void clearShard(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return;
        }
        CompoundTag tag = data.copyTag();
        tag.remove(KEY_HAS_SHARD);
        tag.remove(KEY_CRYSTALLIZED);
        tag.remove(KEY_SOURCE_NAME);
        tag.remove(KEY_TARGET_MOST);
        tag.remove(KEY_TARGET_LEAST);
        tag.remove(KEY_TARGET_NAME);
        tag.remove(KEY_STORED_LAMBDA);
        tag.remove(KEY_INTEGRITY_DELTA);
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    private static String resolveName(ServerLevel level, long most, long least) {
        if (most == 0L && least == 0L) {
            return "Unknown";
        }
        Entity e = level.getEntity(new UUID(most, least));
        return e != null ? e.getName().getString() : "Unknown";
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasShard(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.flickermark.anchor.desc").withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("tooltip.flickermark.anchor.use").withStyle(ChatFormatting.GRAY));
        if (hasShard(stack)) {
            CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            boolean cryst = tag.getBoolean(KEY_CRYSTALLIZED);
            String source = tag.getString(KEY_SOURCE_NAME);
            String target = tag.getString(KEY_TARGET_NAME);
            float storedL = tag.getFloat(KEY_STORED_LAMBDA);
            String stateText = cryst ? "★ STIGMA" : "⚡ TRAUMA";
            tooltipComponents.add(Component.translatable(
                    "tooltip.flickermark.anchor.imprinted",
                    source.isEmpty() ? "?" : source,
                    stateText + (target.isEmpty() ? "" : " vs " + target),
                    String.format("%+.2f", storedL)
            ).withStyle(cryst ? ChatFormatting.GOLD : ChatFormatting.RED));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.flickermark.anchor.empty").withStyle(ChatFormatting.DARK_GRAY));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
