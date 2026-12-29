package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.social.SocialCue;

/**
 * Everything the mind may base a decision on: its own body, what it saw or heard, and how its last action
 * went. One instance per animal, refilled in place.
 */
public final class MindPercept {
    // Own body
    public double x;
    public double y;
    public double z;
    public float hp = 1.0f;
    public boolean burning;
    public boolean inLava;
    public boolean suffocating;
    /** Hurt moments ago by the surroundings (magma, cactus, freezing...). */
    public boolean hurtBySurroundings;
    public boolean orderedToSit;
    public boolean leashed;
    public boolean riding;
    public boolean inLove;
    /** Trading, sleeping, or a Brain activity that keeps the village economy running. */
    public boolean vanillaDuty;
    /** A vanilla attack goal has a target to deal with. */
    public boolean vanillaCombat;
    public boolean tame;
    public boolean canStroll;
    public boolean canFight;
    /** Nobody has been around for a while: vanilla animals stop strolling then. */
    public boolean unattended;
    public boolean night;

    // Others
    public final Sighting partner = new Sighting();
    public boolean partnerMoving;
    public final Sighting focusOther = new Sighting();
    public boolean focusIsPartner;
    public final Sighting person = new Sighting();
    public final Sighting threat = new Sighting();
    public boolean threatOnSelf;
    /** The threat lives on animals like this one: no temperament makes that a matter of taste. */
    public boolean threatIsPredator;
    /** The threat is after one of its own kind that it would stand up for. */
    public boolean threatOnKin;
    /** The threat is after the partner (or the ally the core wants to protect). */
    public boolean threatOnWard;
    public boolean threatHarmedWard;
    /** The friend most worth running to when frightened. */
    public final Sighting protector = new Sighting();

    /** What its group suggests. */
    public final SocialCue social = new SocialCue();

    public Startle startle = Startle.NONE;
    public long startleUntil;

    /** An anomaly prism calls this animal to a place it can sense. */
    public boolean hasLure;
    public double lureX;
    public double lureY;
    public double lureZ;

    /** Territory of an animal that let its bond go. */
    public boolean hasHome;
    public double homeX;
    public double homeY;
    public double homeZ;

    // Drives chosen by the math core
    public IntentCommand drive = IntentCommand.VANILLA_DEFAULT;
    public CompanionScene scene = CompanionScene.NONE;

    private MindActionResult result = MindActionResult.RUNNING;

    public Sighting focus() {
        return focusIsPartner ? partner : focusOther;
    }

    public boolean inBodilyDanger() {
        return burning || inLava || suffocating || hurtBySurroundings;
    }

    public boolean heldByOwner() {
        return orderedToSit || leashed || riding;
    }

    /**
     * The body belongs to vanilla whatever the mind wants. Checked again right before every bodily command,
     * because all of this can change between two thoughts.
     */
    public boolean mustYield() {
        return inBodilyDanger() || heldByOwner() || inLove || vanillaDuty;
    }

    /** Feedback of the body. Only the latest one counts, and the mind reads it once. */
    public void reportResult(MindActionResult result) {
        this.result = result;
    }

    MindActionResult takeResult() {
        MindActionResult r = result;
        result = MindActionResult.RUNNING;
        return r;
    }

    double distanceTo(Sighting other) {
        return distanceTo(other.x, other.y, other.z);
    }

    double distanceTo(double ox, double oy, double oz) {
        double dx = ox - x;
        double dy = oy - y;
        double dz = oz - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
