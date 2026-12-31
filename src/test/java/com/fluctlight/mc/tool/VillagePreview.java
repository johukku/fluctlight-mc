package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.BannerPose;
import com.fluctlight.mc.client.legion.BannerStandModel;
import com.fluctlight.mc.client.legion.GreatBannerModel;
import com.fluctlight.mc.client.legion.LegionPose;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.realm.BannerStage;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** The mast in every stage, the ribbons, and one stitch at the hem of every kind of cloak. */
final class VillagePreview {
    private static BannerStandModel mast;
    private static GreatBannerModel cloth;

    private VillagePreview() {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Subject> out = new ArrayList<>();
        for (NationId nation : new NationId[]{NationId.CANDELIS, NationId.ORDVARG}) {
            NationId other = nation == NationId.CANDELIS ? NationId.ORDVARG : NationId.CANDELIS;
            out.add(new ModelPreview.Subject("village_mast_" + nation.key(), 3.2f, 7.4f, List.of(
                    mast("hold", nation, BannerStage.HOLD, null),
                    mast("hesitate", nation, BannerStage.HESITATE, null),
                    mast("avert", nation, BannerStage.AVERT, null),
                    mast("release", NationId.NONE, BannerStage.RELEASE, null),
                    mast("occupied by the other", nation, BannerStage.HOLD, other))));
            out.add(new ModelPreview.Subject("village_livery_" + nation.key(), 1.0f, 2.4f, List.of(
                    new ModelPreview.Shot("ribbon", false, stage -> villager(stage, nation)))));
        }
        List<ModelPreview.Shot> hems = new ArrayList<>();
        int n = 0;
        for (LegionClass c : LegionClass.values()) {
            for (NationId home : c.nation() == NationId.NONE ? new NationId[]{NationId.CANDELIS, NationId.ORDVARG} : new NationId[]{c.nation()}) {
                LegionPose p = KnightPreview.pose(c, q -> {
                });
                p.homeland = home;
                p.hemStitch = RealmAtlas.villageStitchColor(1000L + 77L * n++);
                hems.add(KnightPreview.shot(c.key(home), false, p));
            }
        }
        out.add(new ModelPreview.Subject("village_hem", 1.0f, 2.4f, hems));
        return out;
    }

    private static ModelPreview.Shot mast(String label, NationId nation, BannerStage stage, NationId controller) {
        return new ModelPreview.Shot(label, false, to -> {
            if (mast == null) {
                mast = new BannerStandModel(BannerStandModel.createBodyLayer().bakeRoot());
                cloth = new GreatBannerModel(GreatBannerModel.createBodyLayer().bakeRoot());
            }
            BufferedImage wood = ModelPreview.texture("entity/legion/banner_stand.png");
            to.world(wood, false, (poses, quads) -> {
                poses.scale(-1.0f, -1.0f, 1.0f);
                BannerStandModel.lean(poses, stage.lean());
                mast.renderMast(poses, quads, LightTexture.FULL_BRIGHT);
                mast.renderPennant(poses, quads, LightTexture.FULL_BRIGHT, RealmAtlas.villageStitchColor(4242L), 40.0f, 0.0f);
            });
            if (nation != NationId.NONE) {
                hang(to, controller != null ? controller : nation, false, stage);
            }
            if (controller != null) {
                hang(to, nation, true, stage);
            }
        });
    }

    private static void hang(PreviewStage to, NationId nation, boolean torn, BannerStage stage) {
        BannerPose b = new BannerPose();
        b.nation = nation;
        b.time = 40.0f;
        to.world(ModelPreview.texture("entity/legion/" + nation.key() + "_great_banner" + (torn ? "_torn" : "") + ".png"), false, (poses, quads) -> {
            poses.scale(-1.0f, -1.0f, 1.0f);
            BannerStandModel.lean(poses, stage.lean());
            if (torn) {
                BannerStandModel.toTorn(poses);
            } else {
                BannerStandModel.toCloth(poses, stage.height());
            }
            cloth.pose(b);
            cloth.renderCloth(poses, quads, LightTexture.FULL_BRIGHT, -1);
        });
    }

    /** The coat below the ribbon is only a brown one here; the real one belongs to the game. */
    private static void villager(PreviewStage to, NationId nation) {
        ModelPart body = VillagePainter.villager();
        BufferedImage coat = SkinPainter.paint(body, 64, 64, t -> t.part.contains("jacket") || t.part.contains("arms") ? 0xFF6B4A36 : t.part.contains("head") ? 0xFFB98A6E : 0xFF4E3A30);
        for (BufferedImage image : new BufferedImage[]{coat, ModelPreview.texture("entity/villager/livery_" + nation.key() + ".png")}) {
            to.entity(image, 0.0, 0.0, 0.0, false, (poses, quads) -> body.render(poses, quads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1));
        }
    }
}
