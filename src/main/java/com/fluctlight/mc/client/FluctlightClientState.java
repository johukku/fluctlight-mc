package com.fluctlight.mc.client;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.SoulArchetype;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.network.RewriteEffectPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Client-side cache of synced Fluctlight states, active rewrite VFX, banner toast, and Vision toggle.
 */
public final class FluctlightClientState {
    public static final double REWRITE_EFFECT_RANGE_SQ = 32.0 * 32.0;
    public static final int REWRITE_VFX_DURATION_TICKS = 30;
    public static final int BANNER_DURATION_TICKS = 70;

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
            List<FluctlightSyncPayload.LinkEntry> links,
            long lastUpdateMs
    ) {
        public SoulArchetype archetype() {
            return SoulArchetype.fromId(archetypeId);
        }

        public IntentCommand command() {
            return IntentCommand.fromId(commandId);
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

    private static final Map<Integer, SyncedMobView> VIEWS = new ConcurrentHashMap<>();
    private static final List<ActiveRewriteVfx> ACTIVE_VFX = new CopyOnWriteArrayList<>();
    private static volatile ActiveBanner activeBanner = null;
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

    public static Map<Integer, SyncedMobView> views() {
        return VIEWS;
    }

    public static List<ActiveRewriteVfx> activeVfx() {
        return ACTIVE_VFX;
    }

    public static ActiveBanner activeBanner() {
        return activeBanner;
    }

    public static void clear() {
        VIEWS.clear();
        ACTIVE_VFX.clear();
        activeBanner = null;
    }

    public static void applySync(FluctlightSyncPayload p) {
        VIEWS.put(p.entityId(), new SyncedMobView(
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
                p.links(),
                System.currentTimeMillis()
        ));
    }

    public static void handleRewriteEffect(RewriteEffectPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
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
                    ? Component.translatable("hud.fluctlight.banner.crystallize",
                            p.stigmaLevel(), sourceName, targetName, oldL, newL)
                    : Component.translatable("hud.fluctlight.banner.fracture",
                            sourceName, targetName, oldL, newL);

            activeBanner = new ActiveBanner(bannerMsg, p.crystallized(), gameTime);

            if (mc.player != null) {
                Component logLine = Component.literal("[Fluctlight] ")
                        .withStyle(p.crystallized() ? ChatFormatting.GOLD : ChatFormatting.DARK_RED)
                        .append(bannerMsg.copy().withStyle(p.crystallized() ? ChatFormatting.YELLOW : ChatFormatting.RED));
                mc.player.displayClientMessage(logLine, false);
            }
        }
    }
}
