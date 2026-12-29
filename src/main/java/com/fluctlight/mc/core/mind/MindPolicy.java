package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.core.social.SocialAct;

/**
 * Species-independent decision maker: from what was perceived, the relationship and the temperament to one
 * intent. Deterministic. Reads {@link FluctlightState} and never writes it, so neither a failed path nor a
 * budget wait can turn into affection, blame or reward.
 *
 * Order of concerns: own body and the owner's orders (left to vanilla), a companion scene under way,
 * threats, the drives of the math core, the partner, everyday life.
 */
public final class MindPolicy {
    private static final long THREAT_MEMORY = 60L;
    private static final long FLEE_MEMORY = 100L;
    private static final long HEARING_MEMORY = 40L;
    private static final long LOST_GRACE = 20L;
    private static final long LOOK_AROUND = 24L;
    private static final long ROAM_COMMIT = 200L;
    private static final int LAST_SEARCH_PHASE = 3;
    private static final double RING_TOLERANCE = 1.2;
    private static final double RING_REACH = 14.0;
    private static final float GRUDGE_LAMBDA = -0.15f;
    /** Before a predator almost everyone runs, and earlier than from other dangers. */
    private static final float PREY_NERVE = 0.90f;
    public static final double PREY_RADIUS = 9.0;
    public static final double SHELTER_DISTANCE = 2.5;

    private MindPolicy() {
    }

    // ---- Temperament -> behavior ----------------------------------------------------------------------

    /** Distance at which a pet feels it is "with" its partner. */
    public static float comfortDistance(FluctlightState s) {
        float bond = Math.max(0.0f, s.partnerLambda());
        return FluctlightMath.clamp(2.0f + 2.2f * (1.0f - s.warmth) + 1.8f * (1.0f - bond), 2.0f, 6.0f);
    }

    /** How long a pet keeps looking for a partner it lost: 6 to 20 seconds, by will. */
    public static int searchPatienceTicks(FluctlightState s) {
        int ticks = 120 + Math.round(280.0f * s.willTrait);
        return s.nightChoiceOutcome() == NightChoiceOutcome.AVERT ? ticks / 2 : ticks;
    }

    /** Pause in front of a blocked way before the next try; a strong will tries again sooner. */
    public static int blockedWaitTicks(FluctlightState s, int attempts) {
        int base = 30 + Math.round(50.0f * (1.0f - s.willTrait));
        return base << Math.min(2, Math.max(0, attempts - 1));
    }

    /** A visible danger closer than this frightens the animal. */
    public static float dangerRadius(FluctlightState s) {
        return 3.0f + 6.0f * (1.0f - s.boldness);
    }

    /** Boldness of the moment: temperament, lifted by affection for the one in danger, sunk by wounds. */
    public static float courage(FluctlightState s, float hp, float lambda) {
        return s.boldness + 0.25f * Math.max(0.0f, lambda) - 0.5f * (1.0f - hp);
    }

    // ---- Decision -------------------------------------------------------------------------------------

    public static void decide(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        absorbResult(in.takeResult(), self, mem, now, out);

        if (in.inBodilyDanger()) {
            yieldBody(MindReason.BODY_DANGER, mem, now, out);
            return;
        }
        if (in.heldByOwner()) {
            yieldBody(MindReason.OWNER_HOLD, mem, now, out);
            return;
        }
        if (in.inLove) {
            yieldBody(MindReason.BREEDING, mem, now, out);
            return;
        }
        if (in.vanillaDuty) {
            yieldBody(MindReason.VANILLA_DUTY, mem, now, out);
            return;
        }
        if (in.scene != CompanionScene.NONE) {
            continueScene(in, mem, now, out);
            return;
        }
        if (in.vanillaCombat) {
            yieldBody(MindReason.VANILLA_COMBAT, mem, now, out);
            return;
        }
        if (in.social.civilian && in.social.act == SocialAct.EVADE
                && SocialPolicy.answersCall(in, self, now, out)) {
            return;
        }
        if (SocialPolicy.standsGuard(in, mem, now, out)
                || reactToThreat(in, self, mem, now, out)
                || reactToWeapon(in, now, out)
                || SocialPolicy.answersCall(in, self, now, out)
                || followDrive(in, self, mem, now, out)
                || SocialPolicy.livesWithOthers(in, mem, now, out)) {
            return;
        }
        if (self.bondReleased) {
            liveIndependently(in, self, mem, now, out);
        } else if (in.tame && in.partner.known()) {
            accompany(in, self, mem, now, out);
        } else {
            everyday(in, self, mem, now, out, in.x, in.y, in.z, 10.0, MindReason.AT_EASE);
        }
    }

    private static void yieldBody(MindReason reason, MindMemory mem, long now, MindDecision out) {
        mem.clearBlocked();
        out.begin(MindIntent.YIELD, reason, now);
    }

    /**
     * RUNNING, BUDGET_WAIT and CANCELLED change nothing: having to wait for the server is not a failure.
     */
    private static void absorbResult(MindActionResult result, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        if (result == MindActionResult.SUCCEEDED) {
            mem.clearBlocked();
            mem.retreatTurns = 0;
            if (out.roam) {
                rest(self, mem, now, out);
            } else if (out.intent == MindIntent.SEARCH_LAST_SEEN && out.hasDestination) {
                nextSearchPhase(mem, now);
            }
        } else if (result == MindActionResult.TARGET_LOST) {
            mem.clearBlocked();
        } else if (result == MindActionResult.BLOCKED) {
            if (out.roam) {
                rest(self, mem, now, out);
                return;
            }
            switch (out.intent) {
                case RETREAT -> {
                    if (++mem.retreatTurns >= 3) {
                        mem.retreatTurns = 0;
                        mem.corneredUntil = now + 40L;
                    }
                }
                case KEEP_DISTANCE -> mem.ringHoldUntil = now + 200L;
                case SEARCH_LAST_SEEN -> {
                    if (mem.searchPhase > 0 || mem.blockedAttempts >= 2) {
                        mem.clearBlocked();
                        nextSearchPhase(mem, now);
                    } else {
                        blocked(self, mem, now, out);
                    }
                }
                default -> blocked(self, mem, now, out);
            }
        }
    }

    private static void blocked(FluctlightState self, MindMemory mem, long now, MindDecision out) {
        if (out.intent == MindIntent.RESCUE) {
            // Every second counts: short, constant pauses
            mem.blockedAt = now;
            mem.rescueWaitUntil = now + 30L;
            return;
        }
        if (!out.hasDestination) {
            return;
        }
        out.commitUntil = now;
        mem.blockedAttempts++;
        mem.blockedAt = now;
        mem.waitUntil = now + blockedWaitTicks(self, mem.blockedAttempts);
        mem.blockedX = out.x;
        mem.blockedY = out.y;
        mem.blockedZ = out.z;
    }

    // ---- Scenes ---------------------------------------------------------------------------------------

    private static void continueScene(MindPercept in, MindMemory mem, long now, MindDecision out) {
        switch (in.scene) {
            case FAREWELL -> out.begin(MindIntent.FAREWELL, MindReason.FAREWELL_SCENE, now).about(in.partner);
            case LOOK_BACK -> out.begin(MindIntent.WATCH, MindReason.WAITING_FOR_LAGGARD, now).about(in.partner);
            case REFUSAL -> out.begin(MindIntent.WATCH, MindReason.REFUSING_CRISIS, now).about(in.partner)
                    .looking(MindGaze.PARTNER);
            default -> {
                if (now < mem.rescueWaitUntil) {
                    // Looks at the one it cannot reach, then for another way
                    boolean toPartner = ((now - mem.blockedAt) / 10L & 1L) == 0L;
                    out.begin(MindIntent.WAIT_BLOCKED, MindReason.NO_WAY_THROUGH, now).about(in.partner)
                            .looking(toPartner ? MindGaze.PARTNER : MindGaze.SCAN);
                } else {
                    out.begin(MindIntent.RESCUE, MindReason.PARTNER_CRISIS, now).about(in.partner);
                }
            }
        }
        out.firm = true;
    }

    // ---- Threats --------------------------------------------------------------------------------------

    private static boolean reactToThreat(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        boolean fleeing = in.drive == IntentCommand.FLEE || in.hp < 0.25f;
        Sighting threat = in.threat;
        // The people of a village run first and help from a safe place; only malice does not care about the alarm
        boolean runs = in.social.civilian && in.drive != IntentCommand.STALK_AND_BETRAY;
        if (!threat.knownWithin(now, fleeing ? FLEE_MEMORY : THREAT_MEMORY)) {
            if (fleeing && in.person.visible() && in.distanceTo(in.person) < 12.0
                    && self.getLambda(in.person.most, in.person.least) < 0.1f && !in.tame) {
                retreat(in, self, mem, now, out, in.person, MindReason.BADLY_HURT);
                return true;
            }
            return !runs && standByAlly(in, self, mem, now, out);
        }
        if (fleeing) {
            retreat(in, self, mem, now, out, threat, MindReason.BADLY_HURT);
            return true;
        }

        boolean protects = in.drive == IntentCommand.PROTECT_ALLY && in.focus().known();
        Sighting ward = protects ? in.focus() : in.partner;
        float wardLambda = self.getLambda(ward.most, ward.least);
        boolean estranged = ward == in.partner
                && (self.bondReleased || self.nightChoiceOutcome() == NightChoiceOutcome.AVERT);
        if (!runs && in.threatOnWard && ward.knownWithin(now, FLEE_MEMORY) && wardLambda >= WarpRules.BONDED_LAMBDA && !estranged) {
            guard(in, mem, now, out, ward, courage(self, in.hp, wardLambda) >= 0.5f, protects);
            return true;
        }

        float nerve = courage(self, in.hp, 0.0f);
        double d = in.distanceTo(threat);
        if (in.social.tolerates && !in.threatOnSelf) {
            return !runs && standByAlly(in, self, mem, now, out);
        }
        boolean prey = in.threatIsPredator;
        if (nerve < (prey ? PREY_NERVE : 0.45f) && threat.visible()
                && (d < (prey ? PREY_RADIUS : dangerRadius(self)) || (in.threatOnSelf && d < 12.0))) {
            retreat(in, self, mem, now, out, threat, MindReason.FEAR);
            if (!in.threatOnSelf && out.intent == MindIntent.RETREAT) {
                out.lane = PathLane.COMPANION; // uneasy, not in danger: rescues go first
            }
            return true;
        }
        return !runs && standByAlly(in, self, mem, now, out);
    }

    /** The core worries about someone, but no attacker is known: stay at their side. */
    private static boolean standByAlly(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        Sighting ally = in.focus();
        if (in.drive != IntentCommand.PROTECT_ALLY || !ally.knownWithin(now, FLEE_MEMORY)
                || (in.focusIsPartner && (self.bondReleased || self.nightChoiceOutcome() == NightChoiceOutcome.AVERT))) {
            return false;
        }
        pursue(MindIntent.GUARD, MindReason.STANDING_BY_ALLY, ally.x, ally.y, ally.z, 3.0, 1.15f, MindGaze.FOCUS, mem, now, out);
        out.about(ally);
        return true;
    }

    /** The bold stand between the ward and the danger; the timid keep the ward between them and it. */
    private static void guard(MindPercept in, MindMemory mem, long now, MindDecision out,
                              Sighting ward, boolean bold, boolean protects) {
        Sighting threat = in.threat;
        double dx = threat.x - ward.x;
        double dz = threat.z - ward.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        double ux = len > 1e-3 ? dx / len : 1.0;
        double uz = len > 1e-3 ? dz / len : 0.0;
        if (!bold) {
            pursue(MindIntent.GUARD, MindReason.SHELTERING_BEHIND, ward.x - ux * 2.5, ward.y, ward.z - uz * 2.5,
                    1.2, 1.25f, MindGaze.THREAT, mem, now, out);
            out.about(ward);
            return;
        }
        boolean engage = in.threatHarmedWard && (in.canFight || protects);
        if (engage) {
            pursue(MindIntent.GUARD, MindReason.SHIELDING, threat.x, threat.y, threat.z, 0.0, 1.25f, MindGaze.THREAT, mem, now, out);
            if (out.intent == MindIntent.GUARD) {
                out.engaging(threat);
                out.firm = true;
            }
        } else {
            double reach = Math.min(1.6, len * 0.5);
            pursue(MindIntent.GUARD, MindReason.SHIELDING, ward.x + ux * reach, ward.y, ward.z + uz * reach,
                    1.0, 1.25f, MindGaze.THREAT, mem, now, out);
        }
        out.about(ward);
    }

    private static void retreat(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out,
                                Sighting from, MindReason reason) {
        if (now < mem.corneredUntil) {
            out.begin(MindIntent.WATCH, MindReason.CORNERED, now).about(from).looking(MindGaze.THREAT);
            return;
        }
        double dx = in.x - from.x;
        double dz = in.z - from.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        double ux = len > 1e-3 ? dx / len : 1.0;
        double uz = len > 1e-3 ? dz / len : 0.0;
        // A way that proved blocked is left for one 60 degrees to the side, alternately
        double turn = mem.retreatTurns == 0 ? 0.0 : (mem.retreatTurns == 1 ? Math.PI / 3.0 : -Math.PI / 3.0);
        turn += in.social.fan;
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double rx = ux * cos - uz * sin;
        double rz = ux * sin + uz * cos;
        out.begin(MindIntent.RETREAT, reason, now)
                .goTo(in.x + rx * 8.0, in.y, in.z + rz * 8.0, 1.5, PathLane.URGENT, 1.3f * in.social.haste)
                .looking(MindGaze.DESTINATION)
                .about(from);
        if (in.tame && !self.bondReleased && in.partner.visible() && !in.partner.is(from.most, from.least)
                && self.partnerLambda() >= WarpRules.BONDED_LAMBDA) {
            double px = in.partner.x - from.x;
            double pz = in.partner.z - from.z;
            double pl = Math.max(1e-3, Math.sqrt(px * px + pz * pz));
            out.goTo(in.partner.x + px / pl * 2.5, in.partner.y, in.partner.z + pz / pl * 2.5, 1.2, PathLane.URGENT, 1.3f);
            out.reason = MindReason.SHELTERING_BEHIND;
        } else if (mem.retreatTurns == 0 && in.social.hasExit) {
            out.goTo(in.social.exitX, in.social.exitY, in.social.exitZ, 1.0, PathLane.URGENT, 1.35f);
            out.reason = in.social.sheltered ? MindReason.SHELTERING_BEHIND : MindReason.KNOWN_WAY_OUT;
        } else if (mem.retreatTurns == 0 && isRefuge(in, self, from, now)) {
            // Not just away: to the strongest friend it knows of, and behind them. If that way is blocked, away
            Sighting p = in.protector;
            TacticalMind.behind(p.x, p.z, from.x, from.z, SHELTER_DISTANCE, mem.waypoint);
            out.goTo(mem.waypoint.x, p.y, mem.waypoint.z, 1.2, PathLane.URGENT, 1.3f);
            out.reason = MindReason.SHELTERING_BEHIND;
        }
    }

    /** Whether the protector it knows of is worth running to from this danger. */
    public static boolean isRefuge(MindPercept in, FluctlightState self, Sighting from, long now) {
        Sighting p = in.protector;
        if (!TacticalMind.seeksProtection(self) || !p.knownWithin(now, FLEE_MEMORY) || p.is(from.most, from.least)
                || self.getLambda(p.most, p.least) <= TacticalMind.PROTECTOR_LAMBDA) {
            return false;
        }
        boolean averted = in.partner.is(p.most, p.least) && self.nightChoiceOutcome() == NightChoiceOutcome.AVERT;
        return !averted && TacticalMind.isWayOpen(in.x, in.z, p.x, p.z, from.x, from.z);
    }

    private static boolean reactToWeapon(MindPercept in, long now, MindDecision out) {
        if (in.startle == Startle.NONE || now >= in.startleUntil) {
            return false;
        }
        switch (in.startle) {
            case TIMID -> out.begin(MindIntent.WATCH, MindReason.WEAPON_TIMID, now).looking(MindGaze.LOWERED);
            case BOLD -> out.begin(MindIntent.WATCH, MindReason.WEAPON_BOLD, now).looking(MindGaze.PERSON);
            default -> out.begin(MindIntent.WATCH, MindReason.WEAPON_WARY, now).looking(MindGaze.PERSON);
        }
        out.about(in.person);
        return true;
    }

    // ---- Drives of the math core ----------------------------------------------------------------------

    private static boolean followDrive(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        Sighting focus = in.focus();
        switch (in.drive) {
            case STALK_AND_BETRAY -> {
                if (!focus.visible() || (in.focusIsPartner && self.bondReleased)) {
                    return false;
                }
                out.begin(MindIntent.STALK, MindReason.MALICE, now).about(focus).looking(MindGaze.FOCUS);
                out.lane = PathLane.COMPANION;
                return true;
            }
            case SHARE_OR_APPROACH -> {
                // A pet's owner is company anyway; someone who let go does not come back for affection
                if (!focus.visible() || in.focusIsPartner && (in.tame || self.bondReleased) || in.distanceTo(focus) <= 3.5) {
                    return false;
                }
                pursue(MindIntent.APPROACH, MindReason.AFFECTION, focus.x, focus.y, focus.z, 3.0, 1.0f, MindGaze.FOCUS, mem, now, out);
                out.about(focus);
                return true;
            }
            case INVESTIGATE_CURIOSITY -> {
                if (in.hasLure) {
                    pursue(MindIntent.INVESTIGATE, MindReason.CURIOSITY, in.lureX, in.lureY, in.lureZ,
                            3.0, 1.0f, MindGaze.DESTINATION, mem, now, out);
                    return true;
                }
                if (!in.person.visible() || in.tame || self.bondReleased || in.distanceTo(in.person) <= 4.5
                        || self.getLambda(in.person.most, in.person.least) < GRUDGE_LAMBDA) {
                    return false;
                }
                pursue(MindIntent.INVESTIGATE, MindReason.CURIOSITY, in.person.x, in.person.y, in.person.z,
                        4.0, 1.0f, MindGaze.PERSON, mem, now, out);
                out.about(in.person);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    // ---- Life with a partner --------------------------------------------------------------------------

    private static void accompany(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        Sighting p = in.partner;
        boolean heard = !p.visible() && p.knownWithin(now, HEARING_MEMORY) && p.knownAt > p.seenAt;
        double d = in.distanceTo(p);
        float comfort = comfortDistance(self);

        if (!p.visible() && !heard) {
            // Just stepped behind a pillar right here: no reason to worry yet
            boolean near = d <= comfort + 1.0 && p.knownWithin(now, LOST_GRACE);
            if (!near) {
                search(in, self, mem, now, out);
                return;
            }
        } else {
            mem.clearSearch();
        }

        NightChoiceOutcome night = self.nightChoiceOutcome();
        boolean averting = night == NightChoiceOutcome.AVERT;
        boolean vigil = in.night && night == NightChoiceOutcome.HESITATE;
        if (d <= RING_REACH && (vigil || (averting && (in.night || !in.partnerMoving)))) {
            keepDistance(in, self, mem, now, out, averting, averting ? MindReason.AVERTING_GAZE : MindReason.SLEEPLESS_NIGHT);
            return;
        }
        mem.reactAt = 0L;
        boolean grudge = self.partnerLambda() < GRUDGE_LAMBDA;
        if (averting || grudge) {
            comfort += 2.5f;
        }

        boolean following = out.intent == MindIntent.FOLLOW || out.intent == MindIntent.WAIT_BLOCKED;
        double start = following ? comfort + 0.5 : comfort + (in.partnerMoving ? 2.0 : 3.5);
        if (d > start) {
            pursue(MindIntent.FOLLOW, heard ? MindReason.PARTNER_HEARD : MindReason.PARTNER_AWAY,
                    p.x, p.y, p.z, comfort, d > 10.0 ? 1.35f : 1.0f, MindGaze.PARTNER, mem, now, out);
            out.about(p);
            return;
        }
        if (grudge && p.visible() && d < 5.0) {
            keepDistance(in, self, mem, now, out, false, MindReason.GRUDGE);
            return;
        }
        if (!in.partnerMoving && self.curiosityTrait > 0.55f && now >= mem.detourReadyAt && in.canStroll && !out.roam) {
            // The partner stands still: time to look at something nearby
            mem.detourReadyAt = now + 300L + Math.round(900.0f * (1.0f - self.curiosityTrait));
            out.begin(MindIntent.INVESTIGATE, MindReason.CURIOUS_DETOUR, now + ROAM_COMMIT).looking(MindGaze.DESTINATION);
            roam(out, p.x, p.y, p.z, 6.0);
            return;
        }
        everyday(in, self, mem, now, out, p.x, p.y, p.z, comfort + 2.0, MindReason.AT_EASE);
    }

    /**
     * Goes to where the partner was last perceived, then tries the way they were heading and both sides.
     * It may well be wrong: the mind has no other coordinates.
     */
    private static void search(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        Sighting p = in.partner;
        if (mem.searchStartedAt < 0L || mem.searchedFor != p.knownAt) {
            mem.clearSearch();
            mem.clearBlocked();
            mem.searchStartedAt = now;
            mem.searchedFor = p.knownAt;
        }
        if (now - mem.searchStartedAt > searchPatienceTicks(self) || mem.searchPhase > LAST_SEARCH_PHASE) {
            everyday(in, self, mem, now, out, p.x, p.y, p.z, 6.0, MindReason.SEARCH_GIVEN_UP);
            if (!out.roam) {
                out.looking(MindGaze.SCAN);
            }
            return;
        }
        if (now < mem.lookAroundUntil) {
            out.begin(MindIntent.SEARCH_LAST_SEEN, MindReason.LOOKING_AROUND, now).about(p).looking(MindGaze.SCAN);
            return;
        }
        double tx = p.x;
        double tz = p.z;
        if (mem.searchPhase > 0) {
            double hx = p.headingX;
            double hz = p.headingZ;
            double len = Math.sqrt(hx * hx + hz * hz);
            if (len < 0.02) {
                double a = mem.noise(p.knownAt) * Math.PI * 2.0;
                hx = Math.cos(a);
                hz = Math.sin(a);
                len = 1.0;
            }
            hx /= len;
            hz /= len;
            double side = mem.searchPhase == 1 ? 0.0 : (mem.searchPhase == 2 ? 1.0 : -1.0);
            double ahead = mem.searchPhase == 1 ? 7.0 : 2.0;
            tx += hx * ahead - hz * side * 6.0;
            tz += hz * ahead + hx * side * 6.0;
        }
        pursue(MindIntent.SEARCH_LAST_SEEN, MindReason.PARTNER_OUT_OF_SIGHT, tx, p.y, tz, 1.8, 1.2f,
                MindGaze.DESTINATION, mem, now, out);
        out.about(p);
    }

    private static void nextSearchPhase(MindMemory mem, long now) {
        mem.searchPhase++;
        mem.lookAroundUntil = now + LOOK_AROUND;
    }

    private static void keepDistance(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out,
                                     boolean averting, MindReason reason) {
        Sighting p = in.partner;
        double d = in.distanceTo(p);
        double ring = reason == MindReason.GRUDGE ? 6.0 : self.targetRestingDistance();
        MindGaze gaze = averting || self.bondReleased ? MindGaze.AVERT : MindGaze.PARTNER;
        if (Math.abs(d - ring) <= RING_TOLERANCE || now < mem.ringHoldUntil) {
            mem.reactAt = 0L;
            out.begin(MindIntent.KEEP_DISTANCE, reason, now).about(p).looking(gaze);
            out.lieDown = averting && in.tame;
            return;
        }
        if (averting) {
            // It answers late: 20-35 ticks, fixed per individual
            if (mem.reactAt == 0L) {
                mem.reactAt = now + 20L + Math.floorMod(mem.seed, 16);
            }
            if (now < mem.reactAt) {
                boolean lying = out.lieDown;
                out.begin(MindIntent.KEEP_DISTANCE, reason, now).about(p).looking(gaze);
                out.lieDown = lying;
                return;
            }
        }
        double dx = in.x - p.x;
        double dz = in.z - p.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        double ux = len > 1e-3 ? dx / len : 1.0;
        double uz = len > 1e-3 ? dz / len : 0.0;
        out.begin(MindIntent.KEEP_DISTANCE, reason, now).about(p).looking(gaze)
                .goTo(p.x + ux * ring, p.y, p.z + uz * ring, 1.0, PathLane.COMPANION, 0.95f);
    }

    /** The bond was let go: own territory, no following, no searching, no coming to the rescue. */
    private static void liveIndependently(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out) {
        mem.clearSearch();
        double near = out.intent == MindIntent.KEEP_DISTANCE ? 7.0 : 5.0;
        if (in.partner.visible() && in.distanceTo(in.partner) < near) {
            keepDistance(in, self, mem, now, out, false, MindReason.LET_GO);
            return;
        }
        double cx = in.hasHome ? in.homeX : in.x;
        double cy = in.hasHome ? in.homeY : in.y;
        double cz = in.hasHome ? in.homeZ : in.z;
        everyday(in, self, mem, now, out, cx, cy, cz, 12.0, MindReason.LET_GO);
    }

    // ---- Everyday life --------------------------------------------------------------------------------

    /**
     * Resting and strolling in turns around a center. Curious animals rest less and look at people more;
     * one that was hurt by the person nearby keeps away from them.
     */
    private static void everyday(MindPercept in, FluctlightState self, MindMemory mem, long now, MindDecision out,
                                 double cx, double cy, double cz, double radius, MindReason reason) {
        if (!self.bondReleased && !in.tame && in.person.visible() && in.canStroll) {
            float l = self.getLambda(in.person.most, in.person.least);
            double d = in.distanceTo(in.person);
            if (l < GRUDGE_LAMBDA && d < 5.0) {
                retreat(in, self, mem, now, out, in.person, MindReason.GRUDGE);
                out.lane = PathLane.COMPANION;
                return;
            }
            if (l >= 0.0f && self.curiosityTrait > 0.6f && self.boldness > 0.25f && d > 4.5 && now >= mem.visitReadyAt) {
                mem.visitReadyAt = now + 600L + Math.round(1200.0f * (1.0f - self.curiosityTrait));
                out.begin(MindIntent.INVESTIGATE, MindReason.CURIOSITY, now + 100L).about(in.person)
                        .goTo(in.person.x, in.person.y, in.person.z, 3.5, PathLane.AMBIENT, 1.0f).looking(MindGaze.PERSON);
                return;
            }
        }
        boolean visiting = out.intent == MindIntent.INVESTIGATE && out.hasDestination && now < out.commitUntil
                && in.distanceTo(out.x, out.y, out.z) > out.arrive;
        if ((out.roam || visiting) && now < out.commitUntil) {
            return; // on its way
        }
        MindIntent resting = reason == MindReason.LET_GO ? MindIntent.INDEPENDENT_LIFE : MindIntent.REST;
        MindIntent strolling = reason == MindReason.LET_GO ? MindIntent.INDEPENDENT_LIFE : MindIntent.WANDER;
        if (now >= mem.restUntil && in.canStroll && !in.unattended) {
            mem.restUntil = now + restTicks(self, mem);
            out.begin(strolling, reason == MindReason.AT_EASE ? MindReason.STROLL : reason, now + ROAM_COMMIT)
                    .looking(MindGaze.DESTINATION);
            roam(out, cx, cy, cz, radius);
            return;
        }
        out.begin(resting, reason, now);
        // One glance period lasts about 2.5 seconds; whether it goes to someone depends on curiosity
        boolean watches = mem.noise(now / 50L) < 0.20f + 0.55f * self.curiosityTrait;
        if (watches && reason != MindReason.LET_GO) {
            if (in.tame && in.partner.visible()) {
                out.looking(MindGaze.PARTNER);
            } else if (in.person.visible()) {
                out.looking(MindGaze.PERSON);
            }
        }
    }

    private static void rest(FluctlightState self, MindMemory mem, long now, MindDecision out) {
        out.roam = false;
        out.commitUntil = now;
        mem.restUntil = now + restTicks(self, mem);
    }

    private static int restTicks(FluctlightState self, MindMemory mem) {
        return 60 + Math.round(140.0f * (1.0f - self.curiosityTrait) + 80.0f * mem.roll());
    }

    private static void roam(MindDecision out, double x, double y, double z, double radius) {
        out.goTo(x, y, z, 1.5, PathLane.AMBIENT, 1.0f);
        out.hasDestination = false;
        out.roam = true;
        out.roamRadius = radius;
    }

    /** Goes there, unless the way there just proved blocked: then waits, watching, before the next try. */
    private static void pursue(MindIntent intent, MindReason reason, double x, double y, double z, double arrive,
                               float pace, MindGaze gaze, MindMemory mem, long now, MindDecision out) {
        if (mem.waitingFor(x, y, z, now)) {
            boolean look = ((now - mem.blockedAt) / 20L & 1L) == 0L;
            out.begin(MindIntent.WAIT_BLOCKED, MindReason.NO_WAY_THROUGH, now)
                    .looking(look && gaze != MindGaze.DESTINATION ? gaze : MindGaze.SCAN);
            out.lane = PathLane.COMPANION;
            return;
        }
        out.begin(intent, reason, now).goTo(x, y, z, arrive, PathLane.COMPANION, pace).looking(gaze);
    }
}
