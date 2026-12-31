package com.fluctlight.mc.world.valley;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * The valley between the two gates: a stone bridge over a shallow river, the white gate of Candelis to the west and the
 * black one of Ordvarg to the east. What stands where is told in {@link ValleyLayout}; this puts it into a world.
 */
public final class TwinGateValley {
    /** Where the two armies are drawn up: the middle of each, feet on the ground, before its own gate. */
    public record Site(Vec3 whiteLine, Vec3 blackLine) {
    }

    private TwinGateValley() {
    }

    /**
     * Builds the valley at once, whatever stood there before. The chunks it needs are loaded for that.
     *
     * @param at the middle of the bridge; its height is where someone stands who stands on the ground there now
     */
    public static Site place(ServerLevel level, BlockPos at) {
        BlockPos origin = at;
        if (level.getBlockState(at).isCollisionShapeFullBlock(level, at)) {
            origin = at.above(); // meant the ground itself
        }
        BoundingBox all = ValleyPiece.boxAt(origin);
        for (int cx = SectionPos.blockToSectionCoord(all.minX()); cx <= SectionPos.blockToSectionCoord(all.maxX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(all.minZ()); cz <= SectionPos.blockToSectionCoord(all.maxZ()); cz++) {
                level.getChunk(cx, cz);
            }
        }
        ValleyPiece.build(level, origin, all);
        return new Site(line(origin, -ValleyLayout.LINE), line(origin, ValleyLayout.LINE));
    }

    private static Vec3 line(BlockPos origin, int x) {
        return new Vec3(origin.getX() + x + 0.5, origin.getY() + ValleyLayout.HEIGHT, origin.getZ() + 0.5);
    }
}
