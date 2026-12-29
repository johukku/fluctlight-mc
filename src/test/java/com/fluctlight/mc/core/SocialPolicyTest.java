package com.fluctlight.mc.core;

import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindGaze;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindMemory;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindPolicy;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.social.SocialAct;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** What a group suggests, weighed by the mind of the individual. */
class SocialPolicyTest {
    private static final long FOE = 9L;
    private static final long FRIEND = 6L;
    private static final long SHEEP = 5L;
    private static final long NOW = 100L;

    /** A wild animal at the origin. */
    private static final class Animal {
        final FluctlightState state = new FluctlightState();
        final MindPercept in = new MindPercept();
        final MindMemory memory = new MindMemory(1);
        final MindDecision out = new MindDecision();

        Animal(float boldness) {
            state.initTemperament(boldness, 0.5f, 0.3f, 0.5f);
            state.initialized = true;
            in.canStroll = true;
        }

        Animal told(SocialAct act) {
            in.social.suggest(act).goTo(10, 0, 0, 1.0).lookAt(-5, 1, 0).about(SHEEP, SHEEP);
            return this;
        }

        Animal seesThreat(double x, boolean predator) {
            in.threat.look(Sight.VISIBLE, FOE, FOE, x, 0, 0, 0, 0, NOW);
            in.threatIsPredator = predator;
            return this;
        }

        MindDecision think() {
            MindPolicy.decide(in, state, memory, NOW, out);
            return out;
        }
    }

    // ---- What comes first -----------------------------------------------------------------------------

    @Test
    void ownBodyOwnerAndLoveBeatEveryCue() {
        Map<MindReason, List<Consumer<MindPercept>>> first = Map.of(
                MindReason.BODY_DANGER, List.of(in -> in.burning = true, in -> in.inLava = true,
                        in -> in.suffocating = true, in -> in.hurtBySurroundings = true),
                MindReason.OWNER_HOLD, List.of(in -> in.leashed = true, in -> in.orderedToSit = true, in -> in.riding = true),
                MindReason.BREEDING, List.of(in -> in.inLove = true));
        for (SocialAct act : SocialAct.values()) {
            first.forEach((reason, causes) -> causes.forEach(cause -> {
                Animal a = new Animal(0.5f).told(act);
                a.in.social.exit(5, 0, 5);
                cause.accept(a.in);
                assertEquals(MindIntent.YIELD, a.think().intent, act + " " + reason);
                assertEquals(reason, a.out.reason);
                assertFalse(a.out.hasDestination);
            }));
        }
    }

    @Test
    void ownFearBeatsEveryCallButTheOnesForKin() {
        // Only the bold and healthy are ever asked to stand their ground, see KinDefense
        for (SocialAct act : SocialAct.values()) {
            MindDecision d = new Animal(0.1f).told(act).seesThreat(-4, true).think();
            boolean forKin = act == SocialAct.SHIELD_YOUNG || act == SocialAct.STAND_GROUND;
            assertEquals(forKin ? MindIntent.GUARD : MindIntent.RETREAT, d.intent, act.name());
        }
    }

    @Test
    void hatredAndTheNeedOfAFriendBeatACall() {
        for (SocialAct act : List.of(SocialAct.LOOK_UP, SocialAct.EVADE, SocialAct.SEIZE_PREY, SocialAct.CIRCLE_PREY)) {
            Animal hater = new Animal(0.6f).told(act);
            hater.in.focusOther.look(Sight.VISIBLE, FRIEND, FRIEND, 6, 0, 0, 0, 0, NOW);
            hater.in.drive = IntentCommand.STALK_AND_BETRAY;
            assertEquals(MindIntent.STALK, hater.think().intent, act.name());

            Animal friend = new Animal(0.6f).told(act);
            friend.in.focusOther.look(Sight.VISIBLE, FRIEND, FRIEND, 6, 0, 0, 0, 0, NOW);
            friend.in.drive = IntentCommand.PROTECT_ALLY;
            assertEquals(MindReason.STANDING_BY_ALLY, friend.think().reason, act.name());
        }
    }

    // ---- The herd -------------------------------------------------------------------------------------

    @Test
    void anAlarmHeardMakesItLookUpWithoutMoving() {
        MindDecision d = new Animal(0.5f).told(SocialAct.LOOK_UP).think();
        assertEquals(MindIntent.WATCH, d.intent);
        assertEquals(MindReason.HEARD_ALARM, d.reason);
        assertFalse(d.hasDestination);
        assertFalse(d.roam);
        assertEquals(MindGaze.POINT, d.gaze);
        assertEquals(-5.0, d.lookX);
    }

    @Test
    void evadesToThePlaceItWasGivenAndNowhereWithoutOne() {
        Animal a = new Animal(0.5f).told(SocialAct.EVADE);
        assertEquals(MindIntent.RETREAT, a.think().intent);
        assertEquals(MindReason.HERD_ALARM, a.out.reason);
        assertEquals(10.0, a.out.x);
        a.in.social.remembered = true;
        assertEquals(MindReason.KNOWN_WAY_OUT, a.think().reason);
        a.in.social.sheltered = true;
        assertEquals(MindReason.SHELTERING_BEHIND, a.think().reason, "behind the guardian of the village");
        a.in.social.hasPlace = false;
        assertNotEquals(MindIntent.RETREAT, a.think().intent);
        a.in.social.clear();
        assertFalse(a.in.social.sheltered);
    }

    @Test
    void theGuardianOfAYoungOneStaysUntilItIsItsOwnTurn() {
        Animal a = new Animal(0.1f).told(SocialAct.SHIELD_YOUNG).seesThreat(-4, true);
        assertEquals(MindIntent.GUARD, a.think().intent);
        assertEquals(MindReason.SHEPHERDING, a.out.reason);
        assertEquals(10.0, a.out.x);

        a.in.hp = 0.49f;
        assertEquals(MindIntent.RETREAT, a.think().intent, "badly hurt");
        a.in.hp = 1.0f;
        a.in.threatOnSelf = true;
        assertEquals(MindIntent.RETREAT, a.think().intent, "attacked itself");
        a.in.threatOnSelf = false;
        a.in.drive = IntentCommand.FLEE;
        assertEquals(MindIntent.RETREAT, a.think().intent, "overwhelmed");
    }

    @Test
    void aFlightUsesTheKnownWayOutUnlessItProvedBlocked() {
        Animal a = new Animal(0.1f).seesThreat(-4, true);
        assertEquals(MindReason.FEAR, a.think().reason);
        assertEquals(8.0, a.out.x, 1e-9);

        a.in.social.exit(3, 0, 7);
        assertEquals(MindReason.KNOWN_WAY_OUT, a.think().reason);
        assertEquals(3.0, a.out.x);
        assertEquals(7.0, a.out.z);
        a.in.social.sheltered = true;
        assertEquals(MindReason.SHELTERING_BEHIND, a.think().reason);
        assertEquals(3.0, a.out.x);

        a.in.reportResult(MindActionResult.BLOCKED);
        assertEquals(MindIntent.RETREAT, a.think().intent);
        assertNotEquals(MindReason.KNOWN_WAY_OUT, a.out.reason);
    }

    @Test
    void evenBoldPreyRunsFromAPredatorButNotFromOtherDangers() {
        double near = MindPolicy.PREY_RADIUS - 0.5;
        assertEquals(MindIntent.RETREAT, new Animal(0.7f).seesThreat(-near, true).think().intent);
        assertNotEquals(MindIntent.RETREAT, new Animal(0.7f).seesThreat(-near, false).think().intent);
        assertNotEquals(MindIntent.RETREAT, new Animal(0.7f).seesThreat(-3, false).think().intent);
        assertNotEquals(MindIntent.RETREAT,
                new Animal(0.7f).seesThreat(-MindPolicy.PREY_RADIUS - 0.5, true).think().intent);
    }

    @Test
    void theWatchAndTheWayBackToTheOthersAreForQuietTimes() {
        Animal a = new Animal(0.5f).told(SocialAct.KEEP_WATCH);
        assertEquals(MindReason.KEEPING_WATCH, a.think().reason);
        assertFalse(a.out.hasDestination);

        a = new Animal(0.5f).told(SocialAct.REGROUP);
        assertEquals(MindReason.REGROUPING, a.think().reason);
        assertEquals(10.0, a.out.x);
        a.in.social.goTo(1, 0, 0, 5.0);
        assertNotEquals(MindReason.REGROUPING, a.think().reason, "already among them");

        a = new Animal(0.5f).told(SocialAct.PROWL);
        assertEquals(MindReason.PROWLING, a.think().reason);
        assertFalse(a.out.engage, "it only looks for prey");
    }

    // ---- The pack -------------------------------------------------------------------------------------

    @Test
    void itBitesOnlyWhatItSeesItselfAndOnlyInTheLastRush() {
        for (SocialAct act : SocialAct.values()) {
            if (!act.isHunt()) {
                continue;
            }
            Animal a = new Animal(0.6f).told(act);
            assertEquals(MindIntent.HUNT, a.think().intent, act.name());
            assertEquals(act == SocialAct.SEIZE_PREY, a.out.engage, act.name());
        }
        Animal a = new Animal(0.6f).told(SocialAct.SEIZE_PREY);
        a.think();
        assertEquals(SHEEP, a.out.engageMost);
        assertEquals(SHEEP, a.out.engageLeast);

        a.in.social.about(0L, 0L);
        a.think();
        assertEquals(MindIntent.HUNT, a.out.intent);
        assertFalse(a.out.engage, "it runs there, but there is nobody to bite yet");
    }

    @Test
    void theKillIsShared() {
        Animal a = new Animal(0.6f).told(SocialAct.SHARE_KILL);
        assertEquals(MindIntent.APPROACH, a.think().intent);
        assertEquals(MindReason.SHARING_KILL, a.out.reason);
        a.in.x = 9.5;
        assertEquals(MindIntent.WATCH, a.think().intent);
        assertEquals(MindReason.SHARING_KILL, a.out.reason);
        assertFalse(a.out.engage);
    }

    // ---- Standing one's ground ------------------------------------------------------------------------

    @Test
    void oneThatStandsItsGroundDoesNotRunFromABite() {
        Animal a = new Animal(0.6f).told(SocialAct.STAND_GROUND).seesThreat(3, true);
        a.in.threatOnSelf = true;
        a.think();
        assertEquals(MindIntent.GUARD, a.out.intent);
        assertEquals(MindReason.STANDING_GROUND, a.out.reason);
        assertTrue(a.out.firm && a.out.engage && !a.out.gentle && !a.out.warns);
        assertEquals(SHEEP, a.out.engageMost);
    }

    @Test
    void pushingAndWarningArePassedOnToTheBodyAndForgottenAfterwards() {
        Animal a = new Animal(0.6f).told(SocialAct.STAND_GROUND);
        a.in.social.gentle = true;
        a.in.social.warns = true;
        a.think();
        assertTrue(a.out.engage && a.out.gentle && a.out.warns);
        a.in.social.clear();
        a.think();
        assertFalse(a.out.engage || a.out.gentle || a.out.warns || a.out.firm);
    }

    @Test
    void whoIsOverwhelmedDoesNotStand() {
        Animal a = new Animal(0.6f).told(SocialAct.STAND_GROUND).seesThreat(3, true);
        a.in.drive = IntentCommand.FLEE;
        assertEquals(MindIntent.RETREAT, a.think().intent);
    }

    @Test
    void oneThatScattersRunsFasterAndToTheSide() {
        Animal flock = new Animal(0.1f).seesThreat(-4, true);
        Animal scatter = new Animal(0.1f).seesThreat(-4, true);
        scatter.in.social.fan = 0.6;
        scatter.in.social.haste = 1.15f;
        flock.think();
        scatter.think();
        assertEquals(MindIntent.RETREAT, scatter.out.intent);
        assertEquals(0.0, flock.out.z, 1e-9);
        assertTrue(scatter.out.z > 3.0 && scatter.out.x > 3.0);
        assertTrue(scatter.out.pace > flock.out.pace);
    }

    // ---- The people of a village ----------------------------------------------------------------------

    /** Would give anything for the friend that the enemy is after. */
    private static Animal protector(float boldness) {
        Animal a = new Animal(boldness);
        a.in.drive = IntentCommand.PROTECT_ALLY;
        a.in.focusOther.look(Sight.VISIBLE, FRIEND, FRIEND, 6, 0, 0, 0, 0, NOW);
        a.state.forceSetLambda(FRIEND, FRIEND, 0.9f, 0.9f);
        return a;
    }

    @Test
    void duringAnAlarmPeopleRunWhomeverTheyWouldRatherProtect() {
        for (float boldness : new float[]{0.1f, 0.5f, 0.9f}) {
            for (boolean threatened : new boolean[]{false, true}) {
                Animal a = protector(boldness).told(SocialAct.EVADE);
                if (threatened) {
                    a.seesThreat(-11, false);
                    a.in.threatOnWard = true;
                    a.in.threatHarmedWard = true;
                }
                a.in.social.civilian = true;
                MindDecision d = a.think();
                assertEquals(MindIntent.RETREAT, d.intent, boldness + " " + threatened);
                assertFalse(d.engage);
                assertEquals(10.0, d.x);
            }
        }
    }

    @Test
    void onceTheAlarmIsOverTheyStandByTheirFriendAgain() {
        Animal a = protector(0.6f);
        a.in.social.civilian = true;
        assertNotEquals(MindIntent.GUARD, a.think().intent);
        a.in.social.clear();
        assertFalse(a.in.social.civilian);
        assertEquals(MindReason.STANDING_BY_ALLY, a.think().reason);

        Animal b = protector(0.6f).seesThreat(8, false);
        b.in.threatOnWard = true;
        assertEquals(MindReason.SHIELDING, b.think().reason);
    }

    @Test
    void maliceDoesNotCareAboutTheAlarm() {
        for (SocialAct act : List.of(SocialAct.EVADE, SocialAct.LEND_A_HAND, SocialAct.THINK_BETTER_OF_IT)) {
            Animal a = new Animal(0.6f).told(act);
            a.in.drive = IntentCommand.STALK_AND_BETRAY;
            a.in.focusOther.look(Sight.VISIBLE, FRIEND, FRIEND, 6, 0, 0, 0, 0, NOW);
            a.in.social.civilian = true;
            assertEquals(MindIntent.STALK, a.think().intent, act.name());
        }
    }

    @Test
    void whoeverHelpsStandsStillAndLooksAtTheEnemy() {
        for (boolean devoted : new boolean[]{false, true}) {
            Animal a = (devoted ? protector(0.6f) : new Animal(0.6f)).told(SocialAct.LEND_A_HAND);
            a.in.social.civilian = true;
            MindDecision d = a.think();
            assertEquals(MindIntent.WATCH, d.intent);
            assertEquals(MindReason.LENDING_A_HAND, d.reason);
            assertTrue(d.holds);
            assertFalse(d.hasDestination);
            assertEquals(MindGaze.POINT, d.gaze);
            a.in.social.act = SocialAct.THINK_BETTER_OF_IT;
            assertEquals(MindReason.THINKING_BETTER_OF_IT, a.think().reason);
            assertTrue(a.out.holds);
            a.in.social.act = SocialAct.EVADE;
            assertFalse(a.think().holds, "running again");
        }
    }

    @Test
    void fearAlwaysBeatsTheWishToHelp() {
        int afraid = 0;
        for (SocialAct act : List.of(SocialAct.LEND_A_HAND, SocialAct.THINK_BETTER_OF_IT)) {
            for (float boldness = 0.0f; boldness <= 1.0f; boldness += 0.05f) {
                for (float hp = 0.1f; hp <= 1.0f; hp += 0.1f) {
                    for (double x = 0.5; x < 14.0; x += 0.5) {
                        for (int flags = 0; flags < 8; flags++) {
                            Animal a = ((flags & 1) != 0 ? protector(boldness) : new Animal(boldness)).told(act)
                                    .seesThreat(-x, (flags & 2) != 0);
                            a.in.threatOnSelf = (flags & 4) != 0;
                            a.in.hp = hp;
                            a.in.social.civilian = true;
                            MindDecision d = a.think();
                            assertNotEquals(MindIntent.GUARD, d.intent);
                            float nerve = MindPolicy.courage(a.state, hp, 0.0f);
                            boolean near = x < MindPolicy.dangerRadius(a.state) || (a.in.threatOnSelf && x < 12.0);
                            if (hp < 0.25f || nerve < 0.45f && near) {
                                afraid++;
                                assertEquals(MindIntent.RETREAT, d.intent, boldness + " " + hp + " " + x);
                                assertFalse(d.holds);
                            }
                        }
                    }
                }
            }
        }
        assertTrue(afraid > 1000);
    }

    @Test
    void reliefWaitsUntilNothingElseIsUrgent() {
        MindDecision d = new Animal(0.5f).told(SocialAct.RELIEF).think();
        assertEquals(MindIntent.WATCH, d.intent);
        assertEquals(MindReason.ALL_CLEAR, d.reason);
        assertFalse(d.holds);
        assertFalse(SocialAct.RELIEF.isUrgent());
        assertTrue(SocialAct.LEND_A_HAND.isUrgent());
        assertTrue(SocialAct.THINK_BETTER_OF_IT.isUrgent());
        assertEquals(MindReason.STANDING_BY_ALLY, protector(0.6f).told(SocialAct.RELIEF).think().reason);
    }
}
