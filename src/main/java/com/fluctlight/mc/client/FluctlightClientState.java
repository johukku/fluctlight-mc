package com.fluctlight.mc.client;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.core.SoulArchetype;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.network.LifeRecordPayload;
import com.fluctlight.mc.network.RewriteEffectPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Client-side cache of synced Fluctlight states, active lab rewrite VFX/banner,
 * Vision toggle, and quiet Life Record chronicle.
 */
public final class FluctlightClientState {
    public static final double REWRITE_EFFECT_RANGE_SQ = 32.0 * 32.0;
    public static final int REWRITE_VFX_DURATION_TICKS = 30;
    public static final int BANNER_DURATION_TICKS = 70;
    public static final int LIFE_RECORD_DURATION_TICKS = 260;

    private static final Set<String> LAB_DEVICE_PATHS = Set.of(
            "lambda_injector",
            "memory_anchor",
            "dilemma_tether",
            "deprivation_beacon",
            "anomaly_prism"
    );

    public record SyncedMobView(
            int entityId,
            float x,
            float c,
            float crisisAcc,
            float rewriteThreshold,
            float integrity,
            int intentTargetId,
            short fractureCount,
            byte stigmaLevel,
            byte archetypeId,
            byte commandId,
            byte gestureId,
            byte nightOutcomeId,
            boolean castMember,
            List<FluctlightSyncPayload.LinkEntry> links,
            List<FluctlightSyncPayload.FactEntry> recentFacts,
            byte groupKindId,
            byte roleId,
            byte stanceId,
            byte hungerPct,
            long lastUpdateMs
    ) {
        public SoulArchetype archetype() {
            return SoulArchetype.fromId(archetypeId);
        }

        public IntentCommand command() {
            return IntentCommand.fromId(commandId);
        }

        public GestureState gesture() {
            return GestureState.fromId(gestureId);
        }

        public NightChoiceOutcome nightOutcome() {
            return NightChoiceOutcome.fromId(nightOutcomeId);
        }

        public float crisisRatio() {
            if (!Float.isFinite(rewriteThreshold) || rewriteThreshold <= 1e-4f) {
                return 0.0f;
            }
            return FluctlightMath.clamp01(crisisAcc / rewriteThreshold);
        }

        public float estimatedEmpathyPain() {
            float posPainSum = 0.0f;
            for (FluctlightSyncPayload.LinkEntry link : links) {
                if (link.lambda() > 0.0f) {
                    posPainSum += link.lambda() * link.targetX();
                }
            }
            return (float) Math.tanh(FluctlightMath.GAMMA_P * posPainSum);
        }

        public float crystallizeProbability() {
            float z = FluctlightMath.K_W * (integrity
                    - FluctlightMath.BETA_X * x
                    - FluctlightMath.BETA_P * estimatedEmpathyPain()
                    + FluctlightMath.BETA_S * stigmaLevel
                    - FluctlightMath.BETA_F * fractureCount);
            return (float) (1.0 / (1.0 + Math.exp(-z)));
        }
    }

    public record ActiveRewriteVfx(
            int entityId,
            int targetEntityId,
            double x,
            double y,
            double z,
            boolean crystallized,
            short fractureCount,
            byte stigmaLevel,
            long startGameTime
    ) {
    }

    public record ActiveBanner(
            Component message,
            boolean crystallized,
            long startGameTime
    ) {
    }

    public record ActiveLifeRecord(
            LifeRecordPayload payload,
            long startGameTime
    ) {
    }

    private static final Map<Integer, SyncedMobView> VIEWS = new ConcurrentHashMap<>();
    private static final List<ActiveRewriteVfx> ACTIVE_VFX = new CopyOnWriteArrayList<>();
    private static volatile ActiveBanner activeBanner = null;
    private static volatile ActiveLifeRecord activeLifeRecord = null;
    private static volatile boolean visionEnabled = false;

    private FluctlightClientState() {
    }

    public static boolean isVisionEnabled() {
        return visionEnabled;
    }

    public static boolean toggleVision() {
        visionEnabled = !visionEnabled;
        return visionEnabled;
    }

    /**
     * Returns true when the player is in Laboratory Mode:
     * Fluctlight Vision (V key) is ON, OR holding one of the 5 creative lab devices.
     */
    public static boolean isLabMode(Minecraft mc) {
        return visionEnabled || isHoldingLabDevice(mc);
    }

    public static boolean isHoldingLabDevice(Minecraft mc) {
        if (mc == null || mc.player == null) {
            return false;
        }
        return isLabDeviceStack(mc.player.getMainHandItem())
                || isLabDeviceStack(mc.player.getOffhandItem());
    }

    /**
     * Returns true when the player is wearing or holding Fluctlight Goggles
     * (used for the spoiler-free Three Facts lens when Lab Mode is OFF).
     */
    public static boolean isUsingGoggles(Minecraft mc) {
        if (mc == null || mc.player == null) {
            return false;
        }
        return isGogglesStack(mc.player.getItemBySlot(EquipmentSlot.HEAD))
                || isGogglesStack(mc.player.getMainHandItem())
                || isGogglesStack(mc.player.getOffhandItem());
    }

    private static boolean isLabDeviceStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return FluctlightMod.MOD_ID.equals(id.getNamespace()) && LAB_DEVICE_PATHS.contains(id.getPath());
    }

    private static boolean isGogglesStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return FluctlightMod.MOD_ID.equals(id.getNamespace()) && "fluctlight_goggles".equals(id.getPath());
    }

    public static Map<Integer, SyncedMobView> views() {
        return VIEWS;
    }

    public static List<ActiveRewriteVfx> activeVfx() {
        return ACTIVE_VFX;
    }

    public static ActiveBanner activeBanner() {
        return activeBanner;
    }

    public static ActiveLifeRecord activeLifeRecord() {
        return activeLifeRecord;
    }

    public static void dismissLifeRecord() {
        activeLifeRecord = null;
    }

    public static void clear() {
        VIEWS.clear();
        ACTIVE_VFX.clear();
        activeBanner = null;
        activeLifeRecord = null;
    }

    public static Component formatFact(FluctlightSyncPayload.FactEntry entry) {
        FactType type = FactType.fromId(entry.factTypeId());
        if (type == FactType.NONE) {
            return Component.translatable(type.translationKey());
        }
        String subject = (entry.subject() == null || entry.subject().isEmpty()) ? "..." : entry.subject();
        return Component.translatable(type.translationKey(), entry.day(), subject);
    }

    public static void applySync(FluctlightSyncPayload p) {
        SyncedMobView prev = VIEWS.get(p.entityId());
        byte prevGestureId = prev != null ? prev.gestureId() : GestureState.CALM.id();

        SyncedMobView next = new SyncedMobView(
                p.entityId(),
                p.x(),
                p.c(),
                p.crisisAcc(),
                p.rewriteThreshold(),
                p.integrity(),
                p.intentTargetId(),
                p.fractureCount(),
                p.stigmaLevel(),
                p.archetypeId(),
                p.commandId(),
                p.gestureId(),
                p.nightOutcomeId(),
                p.castMember(),
                p.links() == null ? List.of() : p.links(),
                p.recentFacts() == null ? List.of() : p.recentFacts(),
                p.groupKindId(),
                p.roleId(),
                p.stanceId(),
                p.hungerPct(),
                System.currentTimeMillis()
        );
        VIEWS.put(p.entityId(), next);

        if (prevGestureId != p.gestureId()) {
            onGestureTransition(p.entityId(), GestureState.fromId(p.gestureId()));
        }
    }

    /**
     * Subtle, diegetic transition cues for v0.3 gestures (no spoilers, no HUD).
     */
    private static void onGestureTransition(int entityId, GestureState gesture) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        if (entity == null || !entity.isAlive() || mc.player.distanceToSqr(entity) > 20.0 * 20.0) {
            return;
        }
        switch (gesture) {
            case WEAPON_FLINCH -> {
                for (int i = 0; i < 2; i++) {
                    double ox = (level.random.nextDouble() - 0.5) * 0.35;
                    double oz = (level.random.nextDouble() - 0.5) * 0.35;
                    level.addParticle(ParticleTypes.POOF,
                            entity.getX() + ox, entity.getY() + 0.1, entity.getZ() + oz,
                            ox * 0.04, 0.02, oz * 0.04);
                }
            }
            case FAREWELL_GIFT -> {
                level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL,
                        0.35f, 0.85f, false);
                for (int i = 0; i < 4; i++) {
                    double ox = (level.random.nextDouble() - 0.5) * 0.5;
                    double oz = (level.random.nextDouble() - 0.5) * 0.5;
                    level.addParticle(ParticleTypes.END_ROD,
                            entity.getX() + ox, entity.getY() + entity.getBbHeight() * 0.6, entity.getZ() + oz,
                            0.0, 0.02, 0.0);
                }
            }
            case WAIT_LOOK_BACK -> {
                level.addParticle(ParticleTypes.WHITE_ASH,
                        entity.getX(), entity.getY() + entity.getBbHeight() + 0.15, entity.getZ(),
                        0.0, 0.01, 0.0);
            }
            default -> {
            }
        }
    }

    public static void handleRewriteEffect(RewriteEffectPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        // Normal survival is strictly spoiler-free: rewrite VFX, banners, and chat logs are Lab Mode only.
        if (!isLabMode(mc)) {
            return;
        }

        boolean withinRange = mc.player == null
                || mc.player.distanceToSqr(p.x(), p.y(), p.z()) <= REWRITE_EFFECT_RANGE_SQ;

        if (withinRange) {
            if (p.crystallized()) {
                level.playLocalSound(p.x(), p.y(), p.z(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.NEUTRAL, 1.2f, 1.35f, false);
                level.playLocalSound(p.x(), p.y(), p.z(), SoundEvents.TOTEM_USE,
                        SoundSource.NEUTRAL, 0.45f, 1.4f, false);
                for (int i = 0; i < 20; i++) {
                    double ox = (level.random.nextDouble() - 0.5) * 0.9;
                    double oy = (level.random.nextDouble() - 0.5) * 0.9;
                    double oz = (level.random.nextDouble() - 0.5) * 0.9;
                    level.addParticle(ParticleTypes.END_ROD, p.x() + ox, p.y() + oy, p.z() + oz,
                            ox * 0.12, 0.08, oz * 0.12);
                }
            } else {
                level.playLocalSound(p.x(), p.y(), p.z(), SoundEvents.WARDEN_HEARTBEAT,
                        SoundSource.NEUTRAL, 1.0f, 0.5f, false);
                level.playLocalSound(p.x(), p.y(), p.z(), SoundEvents.GLASS_BREAK,
                        SoundSource.NEUTRAL, 1.1f, 0.75f, false);
                for (int i = 0; i < 26; i++) {
                    double ox = (level.random.nextDouble() - 0.5) * 1.1;
                    double oy = (level.random.nextDouble() - 0.5) * 1.1;
                    double oz = (level.random.nextDouble() - 0.5) * 1.1;
                    level.addParticle(ParticleTypes.CRIMSON_SPORE, p.x() + ox, p.y() + oy, p.z() + oz,
                            ox * 0.15, 0.04, oz * 0.15);
                }
            }

            long gameTime = level.getGameTime();
            ACTIVE_VFX.add(new ActiveRewriteVfx(
                    p.entityId(),
                    p.targetEntityId(),
                    p.x(), p.y(), p.z(),
                    p.crystallized(),
                    p.fractureCount(),
                    p.stigmaLevel(),
                    gameTime
            ));

            Entity source = level.getEntity(p.entityId());
            Entity target = p.targetEntityId() >= 0 ? level.getEntity(p.targetEntityId()) : null;
            String sourceName = source != null ? source.getName().getString() : "Mob";
            String targetName = target != null ? target.getName().getString() : "Target";
            String oldL = String.format("%+.2f", p.oldLambda());
            String newL = String.format("%+.2f", p.newLambda());

            Component bannerMsg = p.crystallized()
                    ? Component.translatable("hud.flickermark.banner.crystallize",
                            p.stigmaLevel(), sourceName, targetName, oldL, newL)
                    : Component.translatable("hud.flickermark.banner.fracture",
                            sourceName, targetName, oldL, newL);

            activeBanner = new ActiveBanner(bannerMsg, p.crystallized(), gameTime);

            if (mc.player != null) {
                Component logLine = Component.literal("[Flickermark] ")
                        .withStyle(p.crystallized() ? ChatFormatting.GOLD : ChatFormatting.DARK_RED)
                        .append(bannerMsg.copy().withStyle(p.crystallized() ? ChatFormatting.YELLOW : ChatFormatting.RED));
                mc.player.displayClientMessage(logLine, false);
            }
        }
    }

    public static void handleLifeRecord(LifeRecordPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        activeLifeRecord = new ActiveLifeRecord(p, level.getGameTime());

        if (mc.player != null) {
            ChatFormatting accent = p.partedByRelease() ? ChatFormatting.GRAY : ChatFormatting.GOLD;
            mc.player.displayClientMessage(
                    Component.translatable("hud.flickermark.record_title", p.companionName(), p.totalDays())
                            .withStyle(accent),
                    false
            );
            if (p.epithetKey() != null && !p.epithetKey().isEmpty()) {
                mc.player.displayClientMessage(
                        Component.literal("  ")
                                .append(Component.translatable(p.epithetKey()).withStyle(ChatFormatting.ITALIC, ChatFormatting.WHITE)),
                        false
                );
            }
            if (p.entries() != null) {
                for (FluctlightSyncPayload.FactEntry entry : p.entries()) {
                    if (FactType.fromId(entry.factTypeId()) == FactType.NONE) {
                        continue;
                    }
                    mc.player.displayClientMessage(
                            Component.literal("  • ").withStyle(ChatFormatting.DARK_GRAY)
                                    .append(formatFact(entry).copy().withStyle(ChatFormatting.GRAY)),
                            false
                    );
                }
            }
            mc.player.displayClientMessage(
                    Component.translatable("hud.flickermark.record_summary", p.temptedNights(), p.keptNights())
                            .withStyle(ChatFormatting.DARK_GRAY),
                    false
            );
        }
    }
}
