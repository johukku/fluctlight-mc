package com.fluctlight.mc.tool;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Draws the models of the mod without the game, so that whoever builds them can look at them: every shot from the
 * front, at an angle, from the side and from behind, one sheet per subject. {@code gradlew modelPreview} writes to
 * {@code build/preview}; arguments choose subjects by the beginning of their name. Never part of the mod's jar.
 */
public final class ModelPreview {
    /** One pose of a subject. The draw call gets the stage of each view in turn. */
    record Shot(String label, boolean night, Consumer<PreviewStage> draw) {
    }

    /**
     * @param center height in blocks shown in the middle
     * @param span   blocks from the lower to the upper edge
     */
    record Subject(String name, float center, float span, List<Shot> shots) {
    }

    private static final float[] VIEWS = {0.0f, 40.0f, 90.0f, 180.0f};
    private static final int WIDTH = 340;
    private static final int HEIGHT = 400;

    private ModelPreview() {
    }

    public static void main(String[] args) throws IOException {
        List<Subject> subjects = new ArrayList<>();
        subjects.addAll(KnightPreview.subjects());
        subjects.addAll(LegionnairePreview.subjects());
        subjects.addAll(BannerPreview.subjects());
        subjects.addAll(SteedPreview.subjects());
        subjects.addAll(ArmsPreview.subjects());
        subjects.addAll(VillagePreview.subjects());
        File out = new File(System.getProperty("preview.out", "build/preview"));
        out.mkdirs();
        for (Subject s : subjects) {
            if (args.length == 0 || java.util.Arrays.stream(args).anyMatch(s.name()::startsWith)) {
                File file = new File(out, s.name() + ".png");
                ImageIO.write(sheet(s), "png", file);
                System.out.println(file);
            }
        }
    }

    static BufferedImage texture(String path) {
        File file = new File("src/main/resources/assets/flickermark/textures/" + path);
        try {
            return file.isFile() ? ImageIO.read(file) : null;
        } catch (IOException e) {
            throw new IllegalStateException(file.getPath(), e);
        }
    }

    private static BufferedImage sheet(Subject s) {
        BufferedImage sheet = new BufferedImage(WIDTH * VIEWS.length, HEIGHT * s.shots().size(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        for (int row = 0; row < s.shots().size(); row++) {
            Shot shot = s.shots().get(row);
            for (int col = 0; col < VIEWS.length; col++) {
                PreviewStage stage = new PreviewStage(WIDTH, HEIGHT, VIEWS[col], 8.0f, s.center(), s.span(), shot.night());
                shot.draw().accept(stage);
                g.drawImage(stage.develop(), col * WIDTH, row * HEIGHT, null);
            }
            g.setColor(Color.WHITE);
            g.drawString(s.name() + " / " + shot.label(), 8, row * HEIGHT + 16);
        }
        g.dispose();
        return sheet;
    }
}
