package com.fluctlight.mc.client;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.SoulArchetype;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 3-layer screen-space HUD overlay:
 * 1) Top-left 1-line 3-color Vision legend pill
 * 2) Top-center cinematic rewrite toast banner (3.5s)
 * 3) Crosshair gaze mini-HUD for mobs within 20m (when Vision ON or holding a fluctlight item)
 */
public final class FluctlightHudOverlay {
    private static final double GAZE_RANGE = 20.0;
    private static final int BG_COLOR = 0xC00B0F19;
    private static final int BAR_BG = 0x90202838;

    private FluctlightHudOverlay() {
    }

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        Font font = mc.font;
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        long gameTime = mc.level.getGameTime();

        // 1) Vision Legend Pill (top-left)
        if (FluctlightClientState.isVisionEnabled()) {
            renderLegendPill(g, font);
        }

        // 2) Cinematic Toast Banner (top-center, below boss bar)
        renderCinematicBanner(g, font, screenW, gameTime, partial);

        // 3) Crosshair Gaze Mini-HUD
        if (FluctlightClientState.isVisionEnabled() || isHoldingFluctlightItem(mc)) {
            Mob targetMob = raycastMob(mc, GAZE_RANGE, partial);
            if (targetMob != null) {
                FluctlightClientState.SyncedMobView view = FluctlightClientState.views().get(targetMob.getId());
                if (view != null) {
                    renderMiniHud(g, font, mc.level, targetMob, view, screenW, screenH, gameTime);
                }
            }
        }
    }

    private static void renderLegendPill(GuiGraphics g, Font font) {
        Component text = Component.translatable("hud.fluctlight.legend");
        int w = font.width(text) + 12;
        int h = 14;
        int x = 8;
        int y = 8;
        g.fill(x, y, x + w, y + h, BG_COLOR);
        g.fill(x, y, x + 2, y + h, 0xFF3BE8FF);
        g.drawString(font, text, x + 6, y + 3, 0xFFE6F2FF, false);
    }

    private static void renderCinematicBanner(GuiGraphics g, Font font, int screenW, long gameTime, float partial) {
        FluctlightClientState.ActiveBanner banner = FluctlightClientState.activeBanner();
        if (banner == null) {
            return;
        }
        float age = (gameTime - banner.startGameTime()) + partial;
        if (age < 0.0f) {
            age = 0.0f;
        }
        if (age >= FluctlightClientState.BANNER_DURATION_TICKS) {
            return;
        }

        float slide = Math.min(1.0f, age / 8.0f);
        float easeOut = 1.0f - (1.0f - slide) * (1.0f - slide);
        float fadeOut = age > (FluctlightClientState.BANNER_DURATION_TICKS - 14)
                ? Mth.clamp((FluctlightClientState.BANNER_DURATION_TICKS - age) / 14.0f, 0.0f, 1.0f)
                : 1.0f;

        int alpha = Mth.clamp((int) (fadeOut * 255), 0, 255);
        int bgAlpha = Mth.clamp((int) (fadeOut * 210), 0, 255);
        int borderColor = banner.crystallized()
                ? ((alpha << 24) | 0xFFD95A)
                : ((alpha << 24) | 0xFF2846);
        int textColor = banner.crystallized()
                ? ((alpha << 24) | 0xFFF2B2)
                : ((alpha << 24) | 0xFF8FA0);
        int bgColor = (bgAlpha << 24) | 0x0B0F19;

        int tw = font.width(banner.message());
        int bw = Math.min(screenW - 24, tw + 20);
        int bh = 20;
        int bx = (screenW - bw) / 2;
        int by = (int) (28 - (1.0f - easeOut) * 18.0f);

        g.fill(bx, by, bx + bw, by + bh, bgColor);
        // Border
        g.fill(bx, by, bx + bw, by + 1, borderColor);
        g.fill(bx, by + bh - 1, bx + bw, by + bh, borderColor);
        g.fill(bx, by, bx + 2, by + bh, borderColor);
        g.fill(bx + bw - 2, by, bx + bw, by + bh, borderColor);

        int tx = bx + (bw - tw) / 2;
        g.drawString(font, banner.message(), tx, by + 6, textColor, true);
    }

    private static void renderMiniHud(
            GuiGraphics g, Font font, ClientLevel level, Mob mob,
            FluctlightClientState.SyncedMobView view, int screenW, int screenH, long gameTime
    ) {
        SoulArchetype arch = view.archetype();
        int accent = arch.colorArgb();

        // Line 1: Header (Mob name + Archetype badge)
        String badge = buildBadge(view, arch);
        String header = mob.getName().getString() + " " + badge;

        // Line 2: Natural language action reason
        Component reason = buildReason(level, view);

        // Line 3 & 4: Pain x & Crisis A/τ gauges
        float pain = Mth.clamp(view.x(), 0.0f, 1.0f);
        float crisis = view.crisisRatio();
        String painLabel = Component.translatable("hud.fluctlight.pain").getString()
                + " " + Math.round(pain * 100.0f) + "%";
        String crisisLabel = Component.translatable("hud.fluctlight.crisis").getString()
                + " " + Math.round(crisis * 100.0f) + "%";

        boolean showOdds = crisis >= 0.30f;
        int crystPct = Math.round(view.crystallizeProbability() * 100.0f);
        int fracPct = 100 - crystPct;
        String oddsText = showOdds
                ? Component.translatable("hud.fluctlight.odds", crystPct, fracPct).getString()
                : "";

        // Line 5: Strongest bond
        String bondLine = buildBondLine(level, view);

        int panelW = 140;
        panelW = Math.max(panelW, font.width(header) + 14);
        panelW = Math.max(panelW, font.width(reason) + 14);
        panelW = Math.max(panelW, font.width(bondLine) + 14);
        if (showOdds) {
            panelW = Math.max(panelW, font.width(oddsText) + 14);
        }

        int panelH = showOdds ? 78 : 68;
        int x = screenW / 2 + 14;
        int y = screenH / 2 - 24;
        if (x + panelW > screenW - 4) {
            x = screenW / 2 - 14 - panelW;
        }
        if (y + panelH > screenH - 4) {
            y = screenH - 4 - panelH;
        }
        if (y < 4) {
            y = 4;
        }

        // Background & 2px left accent line
        g.fill(x, y, x + panelW, y + panelH, BG_COLOR);
        g.fill(x, y, x + 2, y + panelH, accent);

        int tx = x + 6;
        int ty = y + 4;
        g.drawString(font, header, tx, ty, accent, false);
        ty += 11;

        g.drawString(font, reason, tx, ty, 0xFFE2E8F0, false);
        ty += 12;

        // Pain bar (cyan -> yellow -> red)
        int barW = panelW - 12;
        int painColor = painColor(pain);
        g.drawString(font, painLabel, tx, ty, 0xFFCBD5E1, false);
        ty += 9;
        g.fill(tx, ty, tx + barW, ty + 3, BAR_BG);
        g.fill(tx, ty, tx + Math.round(barW * pain), ty + 3, painColor);
        ty += 6;

        // Crisis bar (blinks red above 75%)
        boolean critical = crisis > 0.75f;
        boolean blinkOn = (gameTime / 4) % 2 == 0;
        int crisisColor = critical ? (blinkOn ? 0xFFFF2442 : 0xFF7A1120) : 0xFFF59E0B;
        int crisisTextColor = critical && blinkOn ? 0xFFFF6B81 : 0xFFCBD5E1;
        g.drawString(font, crisisLabel, tx, ty, crisisTextColor, false);
        ty += 9;
        g.fill(tx, ty, tx + barW, ty + 3, BAR_BG);
        g.fill(tx, ty, tx + Math.round(barW * crisis), ty + 3, crisisColor);
        ty += 6;

        if (showOdds) {
            g.drawString(font, oddsText, tx, ty, 0xFFFDE68A, false);
            ty += 10;
        }

        int bondColor = bondLine.startsWith("♥") ? 0xFF3BE8FF
                : (bondLine.startsWith("✖") ? 0xFFFF4D6D : 0xFF94A3B8);
        g.drawString(font, bondLine, tx, ty, bondColor, false);
    }

    private static String buildBadge(FluctlightClientState.SyncedMobView view, SoulArchetype arch) {
        StringBuilder sb = new StringBuilder("[");
        sb.append(arch.tag());
        if (view.stigmaLevel() > 0) {
            sb.append(" ★Lv.").append(view.stigmaLevel());
        } else if (view.fractureCount() > 0) {
            sb.append(" ⚡×").append(view.fractureCount());
        }
        sb.append("]");
        return sb.toString();
    }

    private static Component buildReason(ClientLevel level, FluctlightClientState.SyncedMobView view) {
        IntentCommand cmd = view.command();
        String targetName = resolveName(level, view.intentTargetId());
        return switch (cmd) {
            case PROTECT_ALLY -> Component.translatable("hud.fluctlight.reason.protect", targetName);
            case STALK_AND_BETRAY -> Component.translatable("hud.fluctlight.reason.betray", targetName);
            case FLEE -> Component.translatable("hud.fluctlight.reason.flee");
            case SHARE_OR_APPROACH -> Component.translatable("hud.fluctlight.reason.approach", targetName);
            case INVESTIGATE_CURIOSITY -> Component.translatable("hud.fluctlight.reason.curiosity");
            case VANILLA_DEFAULT -> view.archetype() == SoulArchetype.LATENT_QUINELLA
                    ? Component.translatable("hud.fluctlight.reason.latent")
                    : Component.translatable("hud.fluctlight.reason.calm");
        };
    }

    private static String buildBondLine(ClientLevel level, FluctlightClientState.SyncedMobView view) {
        FluctlightSyncPayload.LinkEntry best = null;
        for (FluctlightSyncPayload.LinkEntry entry : view.links()) {
            if (best == null || Math.abs(entry.lambda()) > Math.abs(best.lambda())) {
                best = entry;
            }
        }
        if (best == null || Math.abs(best.lambda()) < 0.08f) {
            return "∅ λ ≈ 0";
        }
        String name = resolveName(level, best.targetEntityId());
        if (best.lambda() > 0.0f) {
            return String.format("♥ Bond -> %s (λ %+.2f)", name, best.lambda());
        }
        return String.format("✖ Hatred -> %s (λ %+.2f)", name, best.lambda());
    }

    private static String resolveName(ClientLevel level, int entityId) {
        if (entityId < 0) {
            return "?";
        }
        Entity e = level.getEntity(entityId);
        return e != null ? e.getName().getString() : "?";
    }

    private static int painColor(float pain) {
        if (pain < 0.5f) {
            float t = pain * 2.0f;
            int r = (int) Mth.lerp(t, 59, 250);
            int g = (int) Mth.lerp(t, 232, 204);
            int b = (int) Mth.lerp(t, 255, 21);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        float t = (pain - 0.5f) * 2.0f;
        int r = (int) Mth.lerp(t, 250, 255);
        int g = (int) Mth.lerp(t, 204, 46);
        int b = (int) Mth.lerp(t, 21, 76);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static boolean isHoldingFluctlightItem(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }
        return isFluctlightStack(mc.player.getMainHandItem())
                || isFluctlightStack(mc.player.getOffhandItem());
    }

    private static boolean isFluctlightStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return FluctlightMod.MOD_ID.equals(id.getNamespace());
    }

    private static Mob raycastMob(Minecraft mc, double range, float partial) {
        Entity camera = mc.getCameraEntity();
        if (camera == null || mc.level == null) {
            return null;
        }
        Vec3 eyePos = camera.getEyePosition(partial);
        Vec3 look = camera.getViewVector(partial);
        Vec3 endPos = eyePos.add(look.scale(range));

        BlockHitResult blockHit = mc.level.clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, camera));
        double maxDistSq = range * range;
        if (blockHit.getType() != HitResult.Type.MISS) {
            maxDistSq = blockHit.getLocation().distanceToSqr(eyePos);
            endPos = blockHit.getLocation();
        }

        AABB searchBox = camera.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                camera, eyePos, endPos, searchBox,
                e -> e instanceof Mob && e.isAlive() && !e.isSpectator(),
                maxDistSq
        );
        if (entityHit != null && entityHit.getEntity() instanceof Mob mob) {
            return mob;
        }
        return null;
    }
}
