package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.SteedPose;
import com.fluctlight.mc.client.legion.WarhorseModel;
import com.fluctlight.mc.entity.legion.WarhorseEntity.Gait;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The white warhorse at rest, on its way and in anger, always with the ground it stands on. */
final class SteedPreview {
    private static final String AT = "entity/legion/white_warhorse";
    private static final int WHITE = -1;

    private SteedPreview() {
    }

    static List<ModelPreview.Subject> subjects() {
        List<ModelPreview.Shot> poses = new ArrayList<>();
        poses.add(shot("stand", false, false, stand()));
        poses.add(shot("walk", false, false, moving(Gait.WALK, 0.15f, 0.10f)));
        poses.add(shot("rear", false, false, rear()));
        poses.add(shot("guarding", false, false, guarding()));
        poses.add(shot("night", true, false, moving(Gait.TROT, 0.40f, 0.10f)));
        poses.add(shot("muddy", false, true, stand()));
        List<ModelPreview.Shot> stride = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            stride.add(shot("gallop " + i + "/8", false, false, moving(Gait.GALLOP, 1.0f, i / 8.0f)));
        }
        return List.of(new ModelPreview.Subject("white_warhorse", 1.45f, 4.1f, poses), new ModelPreview.Subject("warhorse_gallop", 1.25f, 3.8f, stride));
    }

    static SteedPose stand() {
        SteedPose p = new SteedPose();
        p.ageInTicks = 100.0f;
        return p;
    }

    static SteedPose moving(Gait gait, float speed, float stride) {
        SteedPose p = new SteedPose();
        p.gait = gait;
        p.speed = speed;
        p.stride = stride;
        p.ageInTicks = stride * WarhorseModel.strideLength(speed) / (0.62f * speed);
        return p;
    }

    static SteedPose rear() {
        SteedPose p = new SteedPose();
        p.gait = Gait.REAR;
        p.rear = 1.0f;
        p.ageInTicks = 7.0f;
        return p;
    }

    static SteedPose guarding() {
        SteedPose p = new SteedPose();
        p.guarding = true;
        p.ageInTicks = 17.0f;
        return p;
    }

    private static ModelPreview.Shot shot(String label, boolean night, boolean muddy, SteedPose pose) {
        return new ModelPreview.Shot(label, night, draw(pose, night, muddy));
    }

    private static Consumer<PreviewStage> draw(SteedPose pose, boolean night, boolean muddy) {
        return stage -> {
            stage.world(null, false, SteedPreview::ground);
            horse(stage, 0.0, 0.0, 0.0, pose, muddy);
        };
    }

    /** For others who want this horse in their picture: feet at the given place in blocks, looking toward -z. */
    static void horse(PreviewStage stage, double x, double y, double z, SteedPose pose, boolean muddy) {
        WarhorseModel model = new WarhorseModel(WarhorseModel.createBodyLayer().bakeRoot());
        model.pose(pose);
        stage.entity(ModelPreview.texture(AT + ".png"), x, y, z, false, (poses, quads) -> model.root().render(poses, quads, 0, 0, WHITE));
        stage.entity(ModelPreview.texture(AT + "_barding.png"), x, y, z, false, (poses, quads) -> model.armor().render(poses, quads, 0, 0, WHITE));
        if (muddy) {
            stage.entity(ModelPreview.texture(AT + "_mud.png"), x, y, z, false, (poses, quads) -> model.root().render(poses, quads, 0, 0, WHITE));
            stage.entity(ModelPreview.texture(AT + "_barding_mud.png"), x, y, z, false, (poses, quads) -> model.armor().render(poses, quads, 0, 0, WHITE));
        }
        stage.entity(ModelPreview.texture(AT + "_barding_glow.png"), x, y, z, true, (poses, quads) -> model.armor().render(poses, quads, 0, 0, WHITE));
    }

    /** One block thick, its upper side at 0: a hoof that sinks in disappears. */
    private static void ground(PoseStack poses, VertexConsumer quads) {
        for (int x = -3; x < 3; x++) {
            for (int z = -3; z < 3; z++) {
                int color = (x + z & 1) == 0 ? 0xFF7C8A68 : 0xFF6F7D5E;
                corner(poses, quads, x / 2.0f, z / 2.0f, color);
                corner(poses, quads, x / 2.0f, z / 2.0f + 0.5f, color);
                corner(poses, quads, x / 2.0f + 0.5f, z / 2.0f + 0.5f, color);
                corner(poses, quads, x / 2.0f + 0.5f, z / 2.0f, color);
            }
        }
    }

    private static void corner(PoseStack poses, VertexConsumer quads, float x, float z, int color) {
        quads.addVertex(x, 0.0f, z, color, 0.0f, 0.0f, 0, 0, 0.0f, 1.0f, 0.0f);
    }

    /** A strip for a closer look. Arguments: file, what (stand, walk, trot, gallop, rear, guard), yaw, blocks of height, height of the middle, columns, count, age. */
    public static void main(String[] args) throws IOException {
        Map<String, Gait> gaits = Map.of("walk", Gait.WALK, "trot", Gait.TROT, "gallop", Gait.GALLOP);
        Map<String, Float> speeds = Map.of("walk", 0.16f, "trot", 0.41f, "gallop", 1.0f);
        float span = Float.parseFloat(args[3]);
        float middle = Float.parseFloat(args[4]);
        int columns = Integer.parseInt(args[5]);
        int count = Integer.parseInt(args[6]);
        int width = 1560 / columns;
        int height = columns == 1 ? 1000 : width * 6 / 7;
        String[] yaws = args[2].split(",");
        BufferedImage strip = new BufferedImage(width * columns, height * ((count + columns - 1) / columns), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = strip.createGraphics();
        for (int i = 0; i < count; i++) {
            SteedPose p = gaits.containsKey(args[1]) ? moving(gaits.get(args[1]), speeds.get(args[1]), (float) i / count)
                    : args[1].equals("rear") ? rear() : args[1].equals("guard") ? guarding() : stand();
            if (args.length > 7) {
                p.ageInTicks = Float.parseFloat(args[7]) + i * 6.0f;
            }
            PreviewStage stage = new PreviewStage(width, height, Float.parseFloat(yaws[i * yaws.length / count]), 8.0f, middle, span, false);
            draw(p, false, false).accept(stage);
            g.drawImage(stage.develop(), i % columns * width, i / columns * height, null);
            g.setColor(Color.WHITE);
            g.drawString(args[1] + " " + i + "/" + count + "  seat " + WarhorseModel.seatLift(p), i % columns * width + 6, i / columns * height + 14);
        }
        g.dispose();
        ImageIO.write(strip, "png", new File(args[0]));
    }
}
