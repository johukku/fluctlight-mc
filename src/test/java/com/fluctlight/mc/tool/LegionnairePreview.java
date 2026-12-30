package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.LegionPose;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The black iron, one sheet per class and one with all of them in line. */
final class LegionnairePreview {
    private static final LegionClass[] LINE = {LegionClass.OBSIDIAN_VANGUARD, LegionClass.IRONGATE_HALBERDIER, LegionClass.OBSIDIAN_CLEAVER, LegionClass.SILENT_VOLLEY};

    private LegionnairePreview() {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Subject> out = new ArrayList<>();
        // Every weapon in its whole length, also when it is lifted or thrust forward
        standing(out, LegionClass.OBSIDIAN_VANGUARD, 1.0f, 2.5f);
        blows(out, LegionClass.OBSIDIAN_VANGUARD, 1.1f, 3.6f, WeaponBeat.GLADIUS_STAB, 3.6f, 6.0f, 8.0f);
        standing(out, LegionClass.IRONGATE_HALBERDIER, 1.45f, 3.3f);
        blows(out, LegionClass.IRONGATE_HALBERDIER, 1.5f, 5.4f, WeaponBeat.HALBERD_BRACE, 8.0f);
        blows(out, LegionClass.IRONGATE_HALBERDIER, 1.5f, 5.4f, WeaponBeat.HALBERD_THRUST, 4.8f, 8.0f, 11.0f);
        standing(out, LegionClass.OBSIDIAN_CLEAVER, 1.35f, 3.2f);
        blows(out, LegionClass.OBSIDIAN_CLEAVER, 1.6f, 5.2f, WeaponBeat.CLEAVE, 0.0f, 8.0f, 12.0f, 18.0f);
        standing(out, LegionClass.SILENT_VOLLEY, 1.0f, 2.5f);
        blows(out, LegionClass.SILENT_VOLLEY, 1.0f, 3.2f, WeaponBeat.CROSSBOW_SHOT, 3.0f, 5.0f);
        blows(out, LegionClass.SILENT_VOLLEY, 1.0f, 3.2f, WeaponBeat.GLADIUS_STAB, 6.0f);

        List<ModelPreview.Shot> heads = new ArrayList<>();
        for (LegionClass c : LINE) {
            heads.add(KnightPreview.shot(c.key(), false, KnightPreview.pose(c, p -> {
            })));
        }
        out.add(new ModelPreview.Subject("black_heads", 1.62f, 1.25f, heads));

        List<ModelPreview.Shot> line = new ArrayList<>();
        line.add(new ModelPreview.Shot("at ease", false, stage -> line(stage, p -> {
        })));
        line.add(new ModelPreview.Shot("night", true, stage -> line(stage, p -> {
        })));
        line.add(new ModelPreview.Shot("on the march, muddy, three marks", false, stage -> line(stage, p -> {
            p.limbSwing = 3.0f;
            p.limbSwingAmount = 0.6f;
            p.mud = 1.0f;
            p.filigree = 3;
        })));
        out.add(new ModelPreview.Subject("black_line", 1.7f, 6.6f, line));
        // Thirty pixels high: whoever cannot be told apart here cannot be told apart on the field
        out.add(new ModelPreview.Subject("black_far", 1.3f, 21.0f, line.subList(0, 2)));
        return out;
    }

    private static void standing(List<ModelPreview.Subject> out, LegionClass c, float center, float span) {
        List<ModelPreview.Shot> shots = new ArrayList<>();
        shots.add(KnightPreview.shot("at ease", false, KnightPreview.pose(c, p -> {
        })));
        shots.add(KnightPreview.shot("visor lifted", false, KnightPreview.pose(c, p -> p.visor = 0.0f)));
        if (c.carriesShield()) {
            shots.add(KnightPreview.shot("shield raised", false, KnightPreview.pose(c, p -> p.shield = 1.0f)));
        }
        shots.add(KnightPreview.shot("three marks, no mud", false, KnightPreview.pose(c, p -> p.filigree = 3)));
        shots.add(KnightPreview.shot("mud", false, KnightPreview.pose(c, p -> {
            p.mud = 1.0f;
            p.visor = 0.0f;
            p.individual = 1;
        })));
        shots.add(KnightPreview.shot("night", true, KnightPreview.pose(c, p -> {
        })));
        out.add(new ModelPreview.Subject(c.key(), center, span, shots));
    }

    /** One sheet per blow. The soldier stands farther back, so that there is room for what he strikes with. */
    private static void blows(List<ModelPreview.Subject> out, LegionClass c, float center, float span, WeaponBeat beat, float... ages) {
        List<ModelPreview.Shot> shots = new ArrayList<>();
        for (float age : ages) {
            LegionPose p = KnightPreview.pose(c, q -> {
                q.beat = beat;
                q.beatAge = age;
                q.brace = beat == WeaponBeat.HALBERD_BRACE ? 1.0f : 0.0f;
            });
            shots.add(new ModelPreview.Shot(beat + " " + age, false, stage -> KnightPreview.draw(stage, p, 0.0, 0.0, span * 0.17)));
        }
        out.add(new ModelPreview.Subject(c.key() + "_" + beat.name().toLowerCase(java.util.Locale.ROOT), center, span, shots));
    }

    private static void line(PreviewStage stage, Consumer<LegionPose> pose) {
        for (int i = 0; i < LINE.length; i++) {
            KnightPreview.draw(stage, KnightPreview.pose(LINE[i], pose), (1.5 - i) * 1.2, 0.0, 0.0);
        }
    }
}
