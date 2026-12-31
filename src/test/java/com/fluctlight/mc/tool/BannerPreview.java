package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.BannerPose;
import com.fluctlight.mc.client.legion.BattleBannerRenderer;
import com.fluctlight.mc.client.legion.GreatBannerModel;
import com.fluctlight.mc.client.legion.LegionModel;
import com.fluctlight.mc.client.legion.LegionPose;
import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.WeaponBeat;
import net.minecraft.client.renderer.LightTexture;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The standard-bearers and what they carry: in their hands, on the way to the ground, and on it. */
final class BannerPreview {
    private static GreatBannerModel model;

    private BannerPreview() {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Subject> out = new ArrayList<>();
        for (NationId nation : new NationId[]{NationId.CANDELIS, NationId.ORDVARG}) {
            String key = nation.key();
            out.add(new ModelPreview.Subject(LegionClass.STANDARD_BEARER.key(nation), 1.05f, 2.6f, List.of(
                    bearer(nation, "sidearm", false, p -> {
                    }),
                    bearer(nation, "a blow", false, p -> {
                        p.beat = WeaponBeat.LONGSWORD_SLASH;
                        p.beatAge = p.beat.firstHit();
                    }),
                    bearer(nation, "mud, three times mended", false, p -> {
                        p.mud = 1.0f;
                        p.filigree = 3;
                    }),
                    bearer(nation, "night", true, p -> {
                    }))));
            out.add(new ModelPreview.Subject(key + "_banner_carried", 2.45f, 5.6f, List.of(
                    bearer(nation, "carried", false, p -> p.banner = nation),
                    bearer(nation, "on the march", false, p -> {
                        p.banner = nation;
                        p.limbSwing = 2.2f;
                        p.limbSwingAmount = 0.6f;
                        p.cloak = KnightPreview.blown(0.2, 0.3);
                        p.windTime = 60.0f;
                    }),
                    bearer(nation, "night", true, p -> p.banner = nation))));
            List<ModelPreview.Shot> lift = new ArrayList<>();
            lift.add(bearer(nation, "on one knee", false, p -> {
                p.kneel = 1.0f;
                p.unarmed = true;
            }));
            for (float age : new float[]{0.0f, 4.0f, 7.0f}) {
                lift.add(bearer(nation, "raising " + age, false, p -> {
                    p.banner = nation;
                    p.bannerLift = (float) BannerDuty.liftTilt(age);
                }));
            }
            out.add(new ModelPreview.Subject(key + "_banner_raised", 1.9f, 5.6f, lift));
            List<ModelPreview.Shot> fall = new ArrayList<>();
            for (float age : new float[]{0.0f, 8.0f, 12.0f, 16.0f, 30.0f}) {
                fall.add(new ModelPreview.Shot("falling " + age, false, stage -> fallen(stage, nation, age)));
            }
            out.add(new ModelPreview.Subject(key + "_banner_falling", 1.5f, 6.4f, fall));
            LegionClass[] others = nation == NationId.CANDELIS ? new LegionClass[]{LegionClass.LAMPBEARER_LANCER, LegionClass.VIGIL_SHIELD, LegionClass.BELL_ARCHER}
                    : new LegionClass[]{LegionClass.OBSIDIAN_VANGUARD, LegionClass.OBSIDIAN_CLEAVER, LegionClass.SILENT_VOLLEY};
            List<ModelPreview.Shot> hands = new ArrayList<>();
            for (LegionClass c : others) {
                hands.add(KnightPreview.shot(c.key(), false, KnightPreview.pose(c, p -> {
                    p.banner = nation;
                    p.visor = c.nation() == NationId.CANDELIS ? 0.0f : 1.0f;
                })));
            }
            out.add(new ModelPreview.Subject(key + "_banner_others", 2.45f, 5.6f, hands));
        }
        return out;
    }

    private static ModelPreview.Shot bearer(NationId homeland, String label, boolean night, Consumer<LegionPose> set) {
        LegionPose p = KnightPreview.pose(LegionClass.STANDARD_BEARER, q -> {
        });
        p.homeland = homeland;
        set.accept(p);
        return KnightPreview.shot(label, night, p);
    }

    private static GreatBannerModel banner() {
        if (model == null) {
            model = new GreatBannerModel(GreatBannerModel.createBodyLayer().bakeRoot());
        }
        return model;
    }

    /** In the hands of the soldier that has just been posed. */
    static void carried(PreviewStage stage, LegionModel soldier, LegionPose p, double x, double y, double z) {
        for (int layer = 0; layer < 2; layer++) {
            var texture = ModelPreview.texture("entity/legion/" + p.banner.key() + "_great_banner" + (layer == 0 ? "" : "_glow") + ".png");
            if (texture != null) {
                stage.entity(texture, x, y, z, layer > 0, (poses, quads) -> {
                    soldier.toBanner(poses);
                    banner().pose(soldier.bannerPose(p));
                    banner().render(poses, quads, LightTexture.FULL_BRIGHT, -1);
                });
            }
        }
    }

    /** Without hands, falling away from the viewer of the front. */
    private static void fallen(PreviewStage stage, NationId nation, float age) {
        float tilt = (float) BannerDuty.tilt(age);
        BannerPose b = new BannerPose();
        BattleBannerRenderer.fill(b, tilt, age);
        b.nation = nation;
        b.time = 40.0f + age;
        var texture = ModelPreview.texture("entity/legion/" + nation.key() + "_great_banner.png");
        stage.world(null, false, (poses, quads) -> ground(quads));
        stage.world(texture, false, (poses, quads) -> {
            poses.translate(0.0f, 0.0f, -1.2f);
            poses.scale(-1.0f, -1.0f, 1.0f);
            BattleBannerRenderer.tip(poses, tilt);
            banner().pose(b);
            banner().render(poses, quads, LightTexture.FULL_BRIGHT, -1);
        });
    }

    /** Whatever goes through the ground is not seen here either. */
    private static void ground(com.mojang.blaze3d.vertex.VertexConsumer quads) {
        float[][] corners = {{-2.5f, 3.4f}, {2.5f, 3.4f}, {2.5f, -2.0f}, {-2.5f, -2.0f}};
        for (float[] c : corners) {
            quads.addVertex(c[0], 0.0f, c[1], 0xFF6F7A58, 0.0f, 0.0f, 0, 0, 0.0f, 1.0f, 0.0f);
        }
    }
}
