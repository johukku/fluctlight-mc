package com.fluctlight.mc.core.mind;

/**
 * What the two minds of a riding pair feel right now. Both directions are kept apart: a rider that loves its
 * mount does not make up for a mount that hates its rider.
 */
public final class DyadPercept {
    public float mountToRider;
    public float riderToMount;
    /** Fire, lava, a leash...: something neither of them decides. */
    public boolean outOfControl;

    /** The rider wants to fight someone (its own drive, or plain vanilla hostility). */
    public boolean riderHasFoe;
    /** The rider's fight is not a matter of the heart: vanilla can lead it alone. */
    public boolean riderFoeIsVanilla;
    public boolean riderTargetsMount;
    public float mountToRiderFoe;
    /** The rider's foe hurt the mount moments ago: affection is no reason to spare them then. */
    public boolean riderFoeHurtMount;

    public boolean mountHasFoe;
    public boolean mountTargetsRider;
    public float riderToMountFoe;
    public boolean sameFoe;

    public void clear() {
        mountToRider = 0.0f;
        riderToMount = 0.0f;
        outOfControl = false;
        riderHasFoe = false;
        riderFoeIsVanilla = false;
        riderTargetsMount = false;
        mountToRiderFoe = 0.0f;
        riderFoeHurtMount = false;
        mountHasFoe = false;
        mountTargetsRider = false;
        riderToMountFoe = 0.0f;
        sameFoe = false;
    }
}
