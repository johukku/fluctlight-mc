package com.fluctlight.mc.tool;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shows the item models of the arms: on their own, in the hands of a grey figure that holds them exactly as a player
 * would, through that player's own eyes, and as they appear in the inventory.
 */
public final class ArmsPreview {
    private static final String MODELS = "src/main/resources/assets/flickermark/models/item/";
    private static final String[] WEAPONS = {"lampbearer_lance", "lampbearer_longsword", "vigil_shield", "obsidian_shield",
            "irongate_halberd", "obsidian_cleaver", "silent_crossbow", "candelis_great_banner", "ordvarg_great_banner"};
    private static final float IDLE = (float) (-Math.PI / 10);

    private ArmsPreview() {
    }

    /** How an arm is held, in radians, as HumanoidModel would. */
    private record Arm(float xRot, float yRot) {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Subject> out = new ArrayList<>();
        Arm item = new Arm(IDLE, 0.0f);
        Arm block = new Arm(-0.9424778f, (float) (-Math.PI / 6));
        Arm aim = new Arm((float) (-Math.PI / 2 + 0.1), -0.3f);
        out.add(new ModelPreview.Subject("arms_white", 1.4f, 4.2f, List.of(
                shot("lance", false, stage -> soldier(stage, item, "lampbearer_lance", null, null)),
                shot("lance, in the saddle", true, stage -> soldier(stage, item, "lampbearer_lance_couched", null, null, 1.0f)),
                shot("sword and shield", false, stage -> soldier(stage, item, "lampbearer_longsword", item, "vigil_shield")),
                shot("shield raised", false, stage -> soldier(stage, block, "vigil_shield_blocking", null, null)))));
        out.add(new ModelPreview.Subject("arms_black", 1.4f, 4.2f, List.of(
                shot("halberd", false, stage -> soldier(stage, item, "irongate_halberd", null, null)),
                shot("cleaver", true, stage -> soldier(stage, item, "obsidian_cleaver", item, "obsidian_shield")),
                shot("crossbow", false, stage -> soldier(stage, aim, "silent_crossbow_arrow", null, null)),
                shot("shield raised", true, stage -> soldier(stage, block, "obsidian_shield_blocking", null, null)))));
        out.add(new ModelPreview.Subject("arms_banner", 2.4f, 5.6f, List.of(
                shot("white", false, stage -> soldier(stage, item, "candelis_great_banner", null, null)),
                shot("black", false, stage -> soldier(stage, item, "ordvarg_great_banner", null, null)))));
        // Close looks at single arms, for whoever paints them: -Dpreview.zoom=vigil_shield,silent_crossbow
        List<String> zoomed = List.of(System.getProperty("preview.zoom", "").split(","));
        for (String weapon : WEAPONS) {
            if (!zoomed.contains(weapon)) {
                continue;
            }
            boolean shield = weapon.endsWith("shield");
            boolean bow = weapon.equals("silent_crossbow");
            float span = shield || bow ? 2.0f : 1.6f;
            List<ModelPreview.Shot> shots = new ArrayList<>();
            if (bow) {
                for (String variant : new String[]{"", "_pulling_0", "_pulling_2", "_arrow"}) {
                    shots.add(shot(variant, false, stage -> alone(stage, weapon + variant, 1.0f, 0.0f, -65.0f)));
                }
            } else {
                shots.add(shot("upper half", false, stage -> alone(stage, weapon, 1.0f, shield ? 0.0f : -0.75f, 0.0f)));
                shots.add(shot("lower half", false, stage -> alone(stage, weapon, 1.0f, shield ? 0.0f : 0.75f, 0.0f)));
                shots.add(shot("night", true, stage -> alone(stage, weapon, 1.0f, shield ? 0.0f : -0.75f, 0.0f)));
            }
            out.add(new ModelPreview.Subject("arms_zoom_" + weapon, 0.0f, span, shots));
        }
        return out;
    }

    private static ModelPreview.Shot shot(String label, boolean night, Consumer<PreviewStage> draw) {
        return new ModelPreview.Shot(label, night, draw);
    }

    /**
     * The inventory; on request also item frames and the view through one's own eyes.
     *
     * @param args the folder to write to, then {@code frame} or {@code first_person}
     */
    public static void main(String[] args) throws IOException {
        File out = new File(args.length > 0 ? args[0] : "build/preview");
        out.mkdirs();
        ImageIO.write(inventory(), "png", new File(out, "arms_gui.png"));
        List<String> wanted = List.of(args);
        if (wanted.contains("frame")) {
            ImageIO.write(frames(), "png", new File(out, "arms_frame.png"));
        }
        if (wanted.contains("first_person")) {
            ImageIO.write(ownEyes(), "png", new File(out, "arms_first_person.png"));
        }
    }

    // ---- Pictures -------------------------------------------------------------------------------------

    private static BufferedImage inventory() {
        List<String> names = new ArrayList<>(List.of(WEAPONS));
        for (String variant : new String[]{"_pulling_0", "_pulling_1", "_pulling_2", "_arrow", "_firework"}) {
            names.add("silent_crossbow" + variant);
        }
        int[] scales = {32, 48, 128};
        int cell = 136;
        int row = 192;
        BufferedImage sheet = new BufferedImage(cell * 6, (names.size() + 5) / 6 * row, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(new Color(0xC6C6C6));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int n = 0; n < names.size(); n++) {
            int x = n % 6 * cell + 4;
            int y = n / 6 * row + 4;
            BufferedImage sprite = ModelPreview.texture("item/" + names.get(n) + ".png");
            for (int s : scales) {
                g.setColor(new Color(0x8B8B8B));
                int sx = s == 48 ? x + 40 : x;
                int sy = s == 128 ? y + 56 : y;
                g.fillRect(sx, sy, s, s);
                if (sprite != null) {
                    g.drawImage(sprite, sx, sy, s, s, null);
                }
            }
            g.setColor(new Color(0x1E1E1E));
            g.fillRect(x + 92, y, 32, 32);
            g.drawImage(sprite, x + 92, y, 32, 32, null);
        }
        g.dispose();
        return sheet;
    }

    /** In an item frame above, thrown on the ground below. */
    private static BufferedImage frames() {
        int cell = 170;
        BufferedImage sheet = new BufferedImage(cell * WEAPONS.length, cell * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        for (int n = 0; n < WEAPONS.length; n++) {
            String weapon = WEAPONS[n];
            PreviewStage frame = new PreviewStage(cell, cell, 0.0f, 0.0f, 0.0f, 1.3f, false);
            render(frame, weapon, "fixed", false, poses -> poses.scale(0.5f, 0.5f, 0.5f));
            g.drawImage(frame.develop(), n * cell, 0, null);
            g.setColor(Color.WHITE);
            g.drawRect(n * cell + 36, 36, 98, 98);
            PreviewStage ground = new PreviewStage(cell, cell, 30.0f, 20.0f, 0.3f, 1.8f, false);
            render(ground, weapon, "ground", false, poses -> poses.translate(0.0f, 0.25f, 0.0f));
            g.drawImage(ground.develop(), n * cell, cell, null);
        }
        g.dispose();
        return sheet;
    }

    private static BufferedImage ownEyes() {
        String[] models = {"lampbearer_lance", "lampbearer_lance_couched", "lampbearer_longsword", "irongate_halberd", "obsidian_cleaver", "silent_crossbow",
                "silent_crossbow_arrow", "vigil_shield", "vigil_shield_blocking", "obsidian_shield", "obsidian_shield_blocking", "silent_crossbow_pulling_2",
                "candelis_great_banner", "ordvarg_great_banner"};
        int w = 400;
        int h = 240;
        BufferedImage sheet = new BufferedImage(w * 3, h * ((models.length + 2) / 3), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        for (int n = 0; n < models.length; n++) {
            PreviewStage stage = new PreviewStage(w, h, 180.0f, 0.0f, 0.0f, 2.0f, false);
            String model = models[n];
            boolean charged = model.endsWith("_arrow");
            boolean charging = model.contains("pulling");
            render(stage, model, "firstperson_righthand", true, poses -> {
                poses.translate(0.56f, -0.52f, -0.72f);
                if (charged) {
                    poses.translate(-0.641864f, 0.0f, 0.0f);
                    poses.mulPose(Axis.YP.rotationDegrees(10.0f));
                } else if (charging) {
                    poses.translate(-0.4785682f, -0.094387f, 0.05731531f);
                    poses.mulPose(Axis.XP.rotationDegrees(-11.935f));
                    poses.mulPose(Axis.YP.rotationDegrees(65.3f));
                    poses.mulPose(Axis.ZP.rotationDegrees(-9.785f));
                    poses.scale(1.0f, 1.0f, 1.2f);
                    poses.mulPose(Axis.YN.rotationDegrees(45.0f));
                }
            });
            g.drawImage(stage.develop(), n % 3 * w, n / 3 * h, null);
            g.setColor(Color.WHITE);
            g.drawString(model, n % 3 * w + 8, n / 3 * h + 16);
            g.drawLine(n % 3 * w + w / 2 - 4, n / 3 * h + h / 2, n % 3 * w + w / 2 + 4, n / 3 * h + h / 2);
            g.drawLine(n % 3 * w + w / 2, n / 3 * h + h / 2 - 4, n % 3 * w + w / 2, n / 3 * h + h / 2 + 4);
        }
        g.dispose();
        return sheet;
    }

    /** The model by itself, its middle at height 0 and its front toward the viewer. */
    private static void alone(PreviewStage stage, String model, float scale, float lift, float tilt) {
        render(stage, model, null, false, poses -> {
            poses.translate(0.0f, lift, 0.0f);
            poses.scale(scale, scale, scale);
            poses.mulPose(Axis.XP.rotationDegrees(tilt));
        });
    }

    private static void soldier(PreviewStage stage, Arm right, String inRight, Arm left, String inLeft) {
        soldier(stage, right, inRight, left, inLeft, 0.0f);
    }

    /** @param back blocks to step back, so that a long arm stays in the picture */
    private static void soldier(PreviewStage stage, Arm right, String inRight, Arm left, String inLeft, float back) {
        ModelPart body = LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0f), 64, 32).bakeRoot();
        ModelPart armRight = body.getChild("right_arm");
        ModelPart armLeft = body.getChild("left_arm");
        armRight.xRot = right.xRot();
        armRight.yRot = right.yRot();
        if (left != null) {
            armLeft.xRot = left.xRot();
            armLeft.yRot = -left.yRot();
        }
        body.getChild("hat").visible = false;
        stage.entity(null, 0.0, 0.0, back, false, (poses, quads) -> body.render(poses, quads, 0, 0));
        held(stage, armRight, inRight, false, back);
        if (inLeft != null) {
            held(stage, armLeft, inLeft, true, back);
        }
    }

    /** ItemInHandLayer, 1.21.1. */
    private static void held(PreviewStage stage, ModelPart arm, String model, boolean left, float back) {
        render(stage, model, left ? "thirdperson_lefthand" : "thirdperson_righthand", false, poses -> {
            poses.translate(0.0f, 0.0f, back);
            poses.scale(-1.0f, -1.0f, 1.0f);
            poses.translate(0.0f, -1.501f, 0.0f);
            arm.translateAndRotate(poses);
            poses.mulPose(Axis.XP.rotationDegrees(-90.0f));
            poses.mulPose(Axis.YP.rotationDegrees(180.0f));
            poses.translate((left ? -1 : 1) / 16.0f, 0.125f, -0.625f);
        });
    }

    // ---- The model file -------------------------------------------------------------------------------

    private static JsonObject read(String model) {
        try {
            return JsonParser.parseString(Files.readString(new File(MODELS + model + ".json").toPath())).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(model, e);
        }
    }

    private static void render(PreviewStage stage, String name, String context, boolean ownEyes, Consumer<PoseStack> place) {
        JsonObject base = read(name).getAsJsonObject("base");
        String solid = base.get("parent").getAsString().replace("flickermark:item/", "");
        JsonObject model = read(solid);
        JsonObject display = model.getAsJsonObject("display");
        if (base.has("display")) {
            for (var e : base.getAsJsonObject("display").entrySet()) {
                display.add(e.getKey(), e.getValue());
            }
        }
        BufferedImage skin = ModelPreview.texture(model.getAsJsonObject("textures").get("skin").getAsString().replace("flickermark:", "") + ".png");
        for (boolean glow : new boolean[]{false, true}) {
            stage.world(skin, glow, (poses, quads) -> {
                place.accept(poses);
                if (context != null) {
                    display(poses, display, context);
                }
                poses.translate(-0.5f, -0.5f, -0.5f);
                for (JsonElement e : model.getAsJsonArray("elements")) {
                    if (e.getAsJsonObject().has("neoforge_data") == glow) {
                        element(poses, quads, e.getAsJsonObject(), ownEyes);
                    }
                }
            });
        }
    }

    /** ItemTransform.apply, 1.21.1: a left hand without words of its own mirrors the right one. */
    private static void display(PoseStack poses, JsonObject display, String context) {
        boolean left = context.endsWith("lefthand");
        String key = display.has(context) ? context : context.replace("lefthand", "righthand");
        JsonObject at = display.getAsJsonObject(key);
        float[] r = floats(at.getAsJsonArray("rotation"));
        float[] t = floats(at.getAsJsonArray("translation"));
        float[] s = floats(at.getAsJsonArray("scale"));
        int side = left ? -1 : 1;
        poses.translate(side * t[0] / 16.0f, t[1] / 16.0f, t[2] / 16.0f);
        poses.mulPose(new Quaternionf().rotationXYZ((float) Math.toRadians(r[0]), side * (float) Math.toRadians(r[1]), side * (float) Math.toRadians(r[2])));
        poses.scale(s[0], s[1], s[2]);
    }

    private static float[] floats(JsonArray a) {
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    /** Corners of each side as FaceInfo has them: upper left, lower left, lower right, upper right, seen from outside. 0 is from, 1 is to. */
    private static final int[][][] CORNERS = {
            {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}},
            {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}},
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}},
            {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}}
    };
    private static final String[] SIDES = {"west", "east", "down", "up", "north", "south"};

    private static void element(PoseStack poses, VertexConsumer quads, JsonObject e, boolean ownEyes) {
        float[][] box = {floats(e.getAsJsonArray("from")), floats(e.getAsJsonArray("to"))};
        JsonObject faces = e.getAsJsonObject("faces");
        for (int side = 0; side < 6; side++) {
            if (!faces.has(SIDES[side])) {
                continue;
            }
            JsonArray uv = faces.getAsJsonObject(SIDES[side]).getAsJsonArray("uv");
            float u0 = uv.get(0).getAsFloat() / 16.0f;
            float v0 = uv.get(1).getAsFloat() / 16.0f;
            float u1 = uv.get(2).getAsFloat() / 16.0f;
            float v1 = uv.get(3).getAsFloat() / 16.0f;
            Vector3f[] p = new Vector3f[4];
            for (int k = 0; k < 4; k++) {
                int[] c = CORNERS[side][k];
                p[k] = new Vector3f(box[c[0]][0], box[c[1]][1], box[c[2]][2]).div(16.0f);
                if (e.has("rotation")) {
                    turn(p[k], e.getAsJsonObject("rotation"));
                }
                poses.last().pose().transformPosition(p[k]);
            }
            Vector3f normal = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[2]).sub(p[0]));
            if (normal.lengthSquared() < 1e-14f) {
                continue;
            }
            normal.normalize();
            if (!ownEyes) {
                float[][] at = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
                for (int k = 0; k < 4; k++) {
                    quads.addVertex(p[k].x, p[k].y, p[k].z, -1, at[k][0], at[k][1], 0, 0, normal.x, normal.y, normal.z);
                }
                continue;
            }
            // Small pieces, because perspective bends what lies between the corners
            int n = 6;
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    float[][] at = {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}};
                    Vector3f[] q = new Vector3f[4];
                    boolean behind = false;
                    for (int k = 0; k < 4; k++) {
                        float a = at[k][0] / n;
                        float b = at[k][1] / n;
                        q[k] = new Vector3f(p[0]).lerp(p[3], a).lerp(new Vector3f(p[1]).lerp(p[2], a), b);
                        behind |= q[k].z > -0.05f;
                    }
                    if (behind) {
                        continue;
                    }
                    for (int k = 0; k < 4; k++) {
                        float reach = 1.428f / -q[k].z;
                        quads.addVertex(q[k].x * reach, q[k].y * reach, q[k].z, -1, u0 + (u1 - u0) * at[k][0] / n, v0 + (v1 - v0) * at[k][1] / n,
                                0, 0, normal.x, normal.y, normal.z);
                    }
                }
            }
        }
    }

    private static void turn(Vector3f p, JsonObject rotation) {
        float[] o = floats(rotation.getAsJsonArray("origin"));
        Vector3f origin = new Vector3f(o[0], o[1], o[2]).div(16.0f);
        float angle = (float) Math.toRadians(rotation.get("angle").getAsFloat());
        p.sub(origin);
        switch (rotation.get("axis").getAsString()) {
            case "x" -> p.rotateX(angle);
            case "y" -> p.rotateY(angle);
            default -> p.rotateZ(angle);
        }
        p.add(origin);
    }
}
