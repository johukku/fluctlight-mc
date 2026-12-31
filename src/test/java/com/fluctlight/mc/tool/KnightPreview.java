package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.LegionModel;
import com.fluctlight.mc.client.legion.LegionPose;
import com.fluctlight.mc.client.legion.LegionRig;
import com.fluctlight.mc.client.legion.SteedPose;
import com.fluctlight.mc.client.legion.WarhorseModel;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CloakChain;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.WarhorseEntity.Gait;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The white lamps, in the poses in which players will meet them. */
final class KnightPreview {
    private static final Map<String, LegionModel> MODELS = new HashMap<>();
    /** High over the shoulder, down past the neck closely looked at, the end of it, and the way back. */
    private static final float[] SWEEP = {2.1f, 3.0f, 3.3f, 3.6f, 4.0f, 5.0f, 8.4f, 9.2f, 10.1f, 11.0f, 11.5f};

    private KnightPreview() {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Subject> all = new ArrayList<>();
        LegionClass lancer = LegionClass.LAMPBEARER_LANCER;
        all.add(new ModelPreview.Subject("lampbearer_lancer", 1.6f, 4.8f, List.of(
                shot("at ease, visor up", false, pose(lancer, p -> p.visor = 0.0f)),
                shot("walking, visor down, couched", false, pose(lancer, p -> {
                    walk(p, 0.6f, 2.2f);
                    p.couch = 1.0f;
                    p.cloak = blown(0.12, 0.3);
                })),
                shot("in the saddle at a gallop", false, pose(lancer, p -> {
                    p.riding = true;
                    p.couch = 1.0f;
                    p.haste = 1.0f;
                    p.bounce = 0.6f;
                    p.stage = CavalryCharge.Stage.GALLOP;
                    p.cloak = blown(CavalryCharge.TOP_SPEED, 0.4);
                    p.individual = person(1, 1, 1, 2);
                })),
                shot("sword after the lance broke", false, pose(lancer, p -> {
                    p.lanceSpent = true;
                    p.visor = 0.0f;
                    p.individual = person(2, 2, 2, 3);
                })),
                shot("mud, and three times mended", false, pose(lancer, p -> {
                    p.mud = 1.0f;
                    p.filigree = 3;
                    p.lanceSpent = true;
                })),
                shot("night", true, pose(lancer, p -> p.visor = 0.0f)))));
        all.add(new ModelPreview.Subject("mounted_lancer", 1.95f, 5.8f, List.of(
                mounted("waiting", false, SteedPreview.stand(), pose(lancer, p -> p.visor = 0.0f)),
                mounted("trot, the lance still upright", false, SteedPreview.moving(Gait.TROT, 0.40f, 0.30f), pose(lancer, p -> p.cloak = blown(0.24, 0.3))),
                mounted("gallop", false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.15f), pose(lancer, KnightPreview::charge)),
                mounted("gallop, half a stride later", false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.65f), pose(lancer, KnightPreview::charge)),
                mounted("the sword, through the line", false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.40f), pose(lancer, p -> {
                    charge(p);
                    p.couch = 0.0f;
                    p.lanceSpent = true;
                    p.beat = WeaponBeat.LONGSWORD_SLASH;
                    p.beatAge = p.beat.firstHit();
                })),
                mounted("night", true, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.85f), pose(lancer, KnightPreview::charge)))));
        all.add(new ModelPreview.Subject("lancer_charge", 1.95f, 5.8f, List.of(
                mounted("gallop", false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.55f), pose(lancer, KnightPreview::charge)),
                mounted("rearing", false, SteedPreview.rear(), pose(lancer, p -> {
                    p.visor = 0.0f;
                    p.cloak = blown(0.10, 0.5);
                })))));
        all.add(new ModelPreview.Subject("lancer_line", 1.6f, 7.4f, List.of(
                new ModelPreview.Shot("knee to knee", false, stage -> line(stage)),
                new ModelPreview.Shot("knee to knee, at night", true, stage -> line(stage)))));
        all.add(new ModelPreview.Subject("saddle_close", 1.5f, 1.9f, List.of(
                mounted("in the saddle", false, SteedPreview.stand(), pose(lancer, p -> p.visor = 0.0f)),
                mounted("at a gallop", false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.15f), pose(lancer, KnightPreview::charge)))));
        all.add(new ModelPreview.Subject("lancer_close", 1.55f, 1.35f, List.of(
                shot("visor up", false, pose(lancer, p -> p.visor = 0.0f)),
                shot("visor down", false, pose(lancer, p -> p.visor = 1.0f)),
                shot("three times mended", false, pose(lancer, p -> p.filigree = 3)))));
        all.add(foot("vigil_shield", LegionClass.VIGIL_SHIELD, p -> p.shield = 1.0f));
        all.add(foot("bell_archer", LegionClass.BELL_ARCHER, p -> {
            p.beat = WeaponBeat.BOW_SHOT;
            p.beatAge = WeaponBeat.BOW_SHOT.firstHit() - 0.5f;
        }));
        all.add(beats("beat_impact", lancer, true, new float[]{0.5f, 1.5f, 5.0f}, WeaponBeat.LANCE_IMPACT));
        all.add(passing("pass_thrust", new float[]{0.0f, 1.1f, 2.0f, 4.0f}, WeaponBeat.LANCE_THRUST));
        all.add(passing("pass_sweep_right", SWEEP, WeaponBeat.LANCE_SWEEP_RIGHT));
        all.add(passing("pass_sweep_left", SWEEP, WeaponBeat.LANCE_SWEEP_LEFT));
        all.add(beats("beat_draw", lancer, true, new float[]{1.2f, 2.5f, 3.5f, 4.8f}, WeaponBeat.SWORD_DRAW));
        all.add(beats("beat_slash_saddle", lancer, true, new float[]{3.4f, 5.0f, 6.0f, 7.0f, 9.0f}, WeaponBeat.LONGSWORD_SLASH));
        all.add(beats("beat_slash", LegionClass.VIGIL_SHIELD, false, new float[]{3.4f, 5.0f, 6.0f, 7.0f, 9.0f, 15.0f}, WeaponBeat.LONGSWORD_SLASH));
        all.add(beats("beat_bow", LegionClass.BELL_ARCHER, false, new float[]{3.0f, 7.0f, 12.0f, 20.0f, 21.0f, 24.0f}, WeaponBeat.BOW_SHOT));
        return all;
    }

    private static void charge(LegionPose p) {
        p.couch = 1.0f;
        p.haste = 1.0f;
        p.stage = CavalryCharge.Stage.GALLOP;
        p.cloak = blown(CavalryCharge.TOP_SPEED, 0.3);
    }

    /** A little behind the middle, because the lance reaches further forward than the tail reaches back. */
    private static ModelPreview.Shot mounted(String label, boolean night, SteedPose steed, LegionPose p) {
        return new ModelPreview.Shot(label, night, stage -> ride(stage, steed, p, 0.0, 0.28));
    }

    /** Three of a charging line, every horse at another moment of its stride. */
    private static void line(PreviewStage stage) {
        for (int i = -1; i <= 1; i++) {
            LegionPose p = pose(LegionClass.LAMPBEARER_LANCER, KnightPreview::charge);
            ride(stage, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.15f + 0.3f * (i + 1)), p, i * 1.7, 0.1 + Math.abs(i) * 0.5);
        }
    }

    /** Hips on the saddle and moving with it, as the renderer does it. */
    private static void ride(PreviewStage stage, SteedPose steed, LegionPose p, double x, double z) {
        p.riding = true;
        p.bounce = WarhorseModel.seatLift(steed);
        p.seatBack = WarhorseModel.seatShift(steed);
        p.seatPitch = WarhorseModel.seatPitch(steed);
        SteedPreview.horse(stage, x, 0.0, z, steed, false);
        draw(stage, p, x, 1.42 + 0.10 - (24.0 - LegionRig.HIPS) / 16.0, z + 0.12);
    }

    private static ModelPreview.Subject foot(String name, LegionClass c, Consumer<LegionPose> ready) {
        return new ModelPreview.Subject(name, 1.2f, 3.0f, List.of(
                shot("at ease", false, pose(c, p -> {
                })),
                shot("walking", false, pose(c, p -> {
                    walk(p, 0.55f, 4.4f);
                    p.cloak = blown(0.1, 0.3);
                    p.individual = person(1, 1, 1, 2);
                })),
                shot("ready", false, pose(c, ready.andThen(p -> p.individual = person(2, 2, 2, 6)))),
                shot("mud, and twice mended", false, pose(c, p -> {
                    p.mud = 0.9f;
                    p.filigree = 2;
                    p.individual = person(3, 3, 4, 7);
                })),
                shot("night", true, pose(c, ready))));
    }

    /** Beats from tick to tick: one row for every moment that counts. */
    private static ModelPreview.Subject beats(String name, LegionClass c, boolean riding, float[] ages, WeaponBeat beat) {
        List<ModelPreview.Shot> shots = new ArrayList<>();
        for (float age : ages) {
            shots.add(shot(beat + " " + age, false, pose(c, p -> {
                p.beat = beat;
                p.beatAge = age;
                p.riding = riding;
                p.lanceSpent = c == LegionClass.LAMPBEARER_LANCER;
            })));
        }
        return new ModelPreview.Subject(name, 1.5f, 4.2f, shots);
    }

    /** What the lance does at a full gallop. */
    private static ModelPreview.Subject passing(String name, float[] ages, WeaponBeat beat) {
        List<ModelPreview.Shot> shots = new ArrayList<>();
        for (float age : ages) {
            shots.add(mounted(beat + " " + age, false, SteedPreview.moving(Gait.GALLOP, 1.0f, 0.15f), pose(LegionClass.LAMPBEARER_LANCER, p -> {
                charge(p);
                p.beat = beat;
                p.beatAge = age;
            })));
        }
        return new ModelPreview.Subject(name, 1.6f, 6.4f, shots);
    }

    /** With the lance couched a little behind the middle, so that its point stays in the picture. */
    static ModelPreview.Shot shot(String label, boolean night, LegionPose p) {
        return new ModelPreview.Shot(label, night, stage -> draw(stage, p, 0.0, 0.0, p.couch > 0.0f ? 0.8 : 0.0));
    }

    static LegionPose pose(LegionClass c, Consumer<LegionPose> set) {
        LegionPose p = new LegionPose();
        p.legionClass = c;
        p.homeland = c.nation() == NationId.NONE ? NationId.CANDELIS : c.nation();
        p.visor = c.visored() ? 1.0f : 0.0f;
        p.ageInTicks = 40.0f;
        set.accept(p);
        return p;
    }

    /** One of many: face, hair, and the colors of skin and hair. */
    private static int person(int face, int hair, int skin, int color) {
        return color << 9 | skin << 6 | hair << 3 | face;
    }

    private static void walk(LegionPose p, float amount, float at) {
        p.limbSwing = at;
        p.limbSwingAmount = amount;
    }

    /** A cloak after three seconds at this speed. */
    static CloakChain blown(double speed, double wind) {
        CloakChain chain = new CloakChain();
        for (int i = 0; i < 60; i++) {
            chain.step(speed, 0.0, 0.0, 0.0, wind);
        }
        return chain;
    }

    /** The soldier with everything the renderer lays over it. */
    static void draw(PreviewStage stage, LegionPose p, double x, double y, double z) {
        LegionModel model = MODELS.computeIfAbsent(p.legionClass.key(p.homeland), c -> new LegionModel(LegionModel.createBodyLayer(p.legionClass, p.homeland).bakeRoot()));
        String path = "entity/legion/" + p.legionClass.key(p.homeland);
        layer(stage, model, p, path + ".png", x, y, z, false, -1);
        if (p.filigree > 0) {
            layer(stage, model, p, seams(ModelPreview.texture(path + "_filigree.png"), p.filigree), x, y, z, false, -1);
        }
        if (p.hemStitch != 0) {
            stage.entity(null, x, y, z, false, (poses, quads) -> {
                model.pose(p);
                model.renderHem(poses, quads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, p.hemStitch);
            });
        }
        if (p.mud > 0.0f) {
            layer(stage, model, p, path + "_mud.png", x, y, z, false, Math.round(p.mud * 255.0f) << 24 | 0xFFFFFF);
        }
        layer(stage, model, p, path + "_glow.png", x, y, z, true, -1);
        if (p.banner != NationId.NONE) {
            BannerPreview.carried(stage, model, p, x, y, z);
        }
    }

    /** The seams up to this level, as the game divides them when it loads the picture. */
    private static BufferedImage seams(BufferedImage all, int level) {
        BufferedImage some = new BufferedImage(all.getWidth(), all.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < all.getHeight(); y++) {
            for (int x = 0; x < all.getWidth(); x++) {
                int color = all.getRGB(x, y);
                some.setRGB(x, y, color >>> 24 >= 255 - 85 * (level - 1) ? color | 0xFF000000 : 0);
            }
        }
        return some;
    }

    private static void layer(PreviewStage stage, LegionModel model, LegionPose p, String path, double x, double y, double z, boolean glowing, int color) {
        layer(stage, model, p, ModelPreview.texture(path), x, y, z, glowing, color);
    }

    private static void layer(PreviewStage stage, LegionModel model, LegionPose p, BufferedImage texture, double x, double y, double z, boolean glowing, int color) {
        if (texture == null) {
            return;
        }
        stage.entity(texture, x, y, z, glowing, (poses, quads) -> {
            model.pose(p);
            model.renderToBuffer(poses, quads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        });
    }
}
