package com.fluctlight.mc.entity.legion;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Walks where vanilla would, but a body as long as this one comes about in an arc and slows down for it. */
final class SteedMoveControl extends MoveControl {
    static final float TURN = 13.0f;
    /** Share of its pace that is left while it still looks the other way. */
    private static final double SLOWEST = 0.15;

    private final WarhorseEntity horse;

    SteedMoveControl(WarhorseEntity horse) {
        super(horse);
        this.horse = horse;
    }

    @Override
    public void tick() {
        if (horse.isLed()) {
            operation = Operation.WAIT;
            horse.setZza(0.0f);
            return;
        }
        boolean walks = operation == Operation.MOVE_TO;
        float before = horse.getYRot();
        super.tick();
        if (!walks) {
            return;
        }
        float wanted = horse.getYRot();
        float now = Mth.approachDegrees(before, wanted, TURN);
        horse.setYRot(now);
        double ahead = Math.cos(Math.toRadians(Mth.degreesDifference(now, wanted)));
        horse.setSpeed((float) (horse.getSpeed() * Math.max(SLOWEST, ahead)));
    }
}
