package com.fluctlight.mc.core;

import com.fluctlight.mc.core.mind.DyadAct;
import com.fluctlight.mc.core.mind.DyadPercept;
import com.fluctlight.mc.core.mind.DyadPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Two minds, one pair of legs. */
class DyadPolicyTest {
    private final DyadPolicy policy = new DyadPolicy();
    private final DyadPercept in = new DyadPercept();

    private void feel(float mountToRider, float riderToMount) {
        in.mountToRider = mountToRider;
        in.riderToMount = riderToMount;
    }

    private void riderHates(float mountToFoe) {
        in.riderHasFoe = true;
        in.mountToRiderFoe = mountToFoe;
    }

    @Test
    void withoutAQuarrelOrAFoeVanillaRides() {
        assertEquals(DyadAct.LEAVE, policy.decide(in, 0));
        in.riderHasFoe = true;
        in.riderFoeIsVanilla = true;
        assertEquals(DyadAct.LEAVE, policy.decide(in, 1), "plain hostility needs no director");
    }

    @Test
    void friendsFightTogether() {
        feel(0.6f, 0.6f);
        riderHates(0.0f);
        assertEquals(DyadAct.FIGHT_FOR_RIDER, policy.decide(in, 0));
        assertTrue(DyadPolicy.inUnison(in));
    }

    @Test
    void theRiderCarriesTheMountsGrudgeOnlyIfItCares() {
        in.mountHasFoe = true;
        feel(0.0f, 0.3f);
        assertEquals(DyadAct.FIGHT_FOR_MOUNT, policy.decide(in, 0));
        feel(0.0f, -0.3f);
        assertEquals(DyadAct.LEAVE, policy.decide(in, 1));
    }

    @Test
    void theMountRefusesToCarryAWeaponAgainstSomeoneItLoves() {
        feel(0.6f, 0.6f);
        riderHates(0.7f);
        assertEquals(DyadAct.REFUSE, policy.decide(in, 0));
        in.riderFoeIsVanilla = true;
        assertEquals(DyadAct.REFUSE, policy.decide(in, 1), "whatever the reason for the shot");
        in.riderFoeHurtMount = true;
        in.riderFoeIsVanilla = false;
        assertEquals(DyadAct.FIGHT_FOR_RIDER, policy.decide(in, 2), "unless they just hurt it");
    }

    @Test
    void feelingsAreNeverAveraged() {
        // The mean of +1.0 and -0.7 is friendly. The mount hates its rider all the same
        feel(-0.7f, 1.0f);
        riderHates(0.0f);
        assertFalse(DyadPolicy.inUnison(in));
        assertEquals(DyadAct.REFUSE, policy.decide(in, 0));
        assertEquals(DyadAct.BUCK_OFF, policy.decide(in, DyadPolicy.HATRED_LASTS + DyadPolicy.WARNING));

        DyadPolicy other = new DyadPolicy();
        feel(1.0f, 0.1f);
        other.decide(in, 0);
        assertFalse(DyadPolicy.inUnison(in), "one heart is not enough for unison");
    }

    @Test
    void hatredHasToLastAndIsAnnouncedBeforeItThrowsAnyone() {
        feel(-0.7f, 0.0f);
        assertEquals(DyadAct.REFUSE, policy.decide(in, 100));
        assertEquals(DyadAct.REFUSE, policy.decide(in, 139));
        assertEquals(DyadAct.WARN, policy.decide(in, 140));
        assertEquals(DyadAct.WARN, policy.decide(in, 159));
        assertEquals(DyadAct.BUCK_OFF, policy.decide(in, 160));
    }

    @Test
    void aFlickerOfHatredStartsOverAfterReconciling() {
        feel(-0.7f, 0.0f);
        policy.decide(in, 100);
        feel(-0.55f, 0.0f);
        assertEquals(DyadAct.REFUSE, policy.decide(in, 120), "not yet reconciled");
        feel(-0.4f, 0.0f);
        assertEquals(DyadAct.LEAVE, policy.decide(in, 130));
        feel(-0.7f, 0.0f);
        assertEquals(DyadAct.REFUSE, policy.decide(in, 170), "counted anew");
    }

    @Test
    void afterPartingTheyDoNotRideAgainAtOnce() {
        feel(-0.7f, 0.0f);
        policy.decide(in, 0);
        assertEquals(DyadAct.BUCK_OFF, policy.decide(in, 60));
        policy.reportBuckOff(true, 60);
        assertFalse(policy.mayRide(61));
        assertFalse(policy.mayRide(60 + DyadPolicy.PARTED - 1));
        assertTrue(policy.mayRide(60 + DyadPolicy.PARTED));
    }

    @Test
    void withoutSafeGroundItWaitsAndTriesLater() {
        feel(-0.7f, 0.0f);
        policy.decide(in, 0);
        policy.decide(in, 60);
        policy.reportBuckOff(false, 60);
        assertTrue(policy.mayRide(61));
        assertEquals(DyadAct.REFUSE, policy.decide(in, 61));
        assertEquals(DyadAct.BUCK_OFF, policy.decide(in, 60 + DyadPolicy.RETRY));
    }

    @Test
    void nobodyQuarrelsInAFire() {
        feel(-0.7f, 0.0f);
        policy.decide(in, 0);
        in.outOfControl = true;
        assertEquals(DyadAct.LEAVE, policy.decide(in, 60));
        in.outOfControl = false;
        assertEquals(DyadAct.REFUSE, policy.decide(in, 61));
    }

    @Test
    void nobodyShootsTheBackTheySitOn() {
        in.riderHasFoe = true;
        in.riderTargetsMount = true;
        feel(0.0f, -0.4f);
        assertEquals(DyadAct.REFUSE, policy.decide(in, 0));
    }
}
