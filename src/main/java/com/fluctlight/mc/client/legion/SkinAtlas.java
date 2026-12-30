package com.fluctlight.mc.client.legion;

import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;

/**
 * Shares out the texture among the boxes of a model, in the order in which they are added: the same calls always give
 * the same places, so the painter and the game agree without a single number written by hand. Boxes have whole sizes;
 * whatever should be finer is grown or shrunk, which leaves the texture alone.
 */
public final class SkinAtlas {
    private final int width;
    private final int height;
    /** How far down each column of the texture is taken. */
    private final int[] taken;
    private int lastU;
    private int lastV;

    public SkinAtlas(int width, int height) {
        this.width = width;
        this.height = height;
        this.taken = new int[width];
    }

    /** A box with a place of its own on the texture. */
    public CubeListBuilder box(CubeListBuilder to, float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ) {
        place(2 * (w + d), h + d);
        return again(to, x, y, z, w, h, d, growX, growY, growZ, false);
    }

    public CubeListBuilder box(CubeListBuilder to, float x, float y, float z, int w, int h, int d, float grow) {
        return box(to, x, y, z, w, h, d, grow, grow, grow);
    }

    /** One more box with the same picture as the last one, for example its mirror image on the other side. */
    public CubeListBuilder again(CubeListBuilder to, float x, float y, float z, int w, int h, int d,
                                 float growX, float growY, float growZ, boolean mirror) {
        return to.texOffs(lastU, lastV).mirror(mirror).addBox(x, y, z, w, h, d, new CubeDeformation(growX, growY, growZ)).mirror(false);
    }

    /** Where the last box went, to come back to it with {@link #reuse}. */
    public int mark() {
        return lastV * width + lastU;
    }

    /** The next {@link #again} takes the picture of an earlier box. */
    public SkinAtlas reuse(int mark) {
        lastU = mark % width;
        lastV = mark / width;
        return this;
    }

    /** The highest free place, and among those the leftmost: small boxes slip in beside the large ones. */
    private void place(int w, int h) {
        int bestX = -1;
        int bestY = Integer.MAX_VALUE;
        for (int x = 0; x + w <= width; x++) {
            int y = 0;
            for (int i = x; i < x + w; i++) {
                y = Math.max(y, taken[i]);
            }
            if (y < bestY) {
                bestY = y;
                bestX = x;
            }
        }
        if (bestX < 0 || bestY + h > height) {
            throw new IllegalStateException("no room for " + w + " x " + h + " on a texture of " + width + " x " + height);
        }
        java.util.Arrays.fill(taken, bestX, bestX + w, bestY + h);
        lastU = bestX;
        lastV = bestY;
    }

    /** How much of the height is taken, for whoever wants to know how much room is left. */
    public int used() {
        int most = 0;
        for (int t : taken) {
            most = Math.max(most, t);
        }
        return most;
    }
}
