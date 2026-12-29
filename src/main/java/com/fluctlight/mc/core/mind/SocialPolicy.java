package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;

/**
 * Turns what belonging to a group suggests into a decision of the individual. {@link MindPolicy} asks it at three
 * points: before its own fear (only one who stands for a young one), before its whims, and before everyday life.
 */
final class SocialPolicy {
    private static final float GUARDIAN_HP = 0.5f;
    private static final float FLIGHT_PACE = 1.35f;
    private static final float HUNT_PACE = 1.35f;

    private SocialPolicy() {
    }

    /** One who took it upon itself to shield a young one stays, unless it is hurt badly or attacked itself. */
    static boolean standsGuard(MindPercept in, MindMemory mem, long now, MindDecision out) {
        SocialCue cue = in.social;
        if (cue.act == SocialAct.STAND_GROUND) {
            return standsGround(in, mem, now, out);
        }
        if (cue.act != SocialAct.SHIELD_YOUNG || !cue.hasPlace || in.hp < GUARDIAN_HP || in.threatOnSelf
                || in.drive == IntentCommand.FLEE || now < mem.waitUntil) {
            return false;
        }
        out.begin(MindIntent.GUARD, MindReason.SHEPHERDING, now)
                .goTo(cue.x, cue.y, cue.z, cue.arrive, PathLane.COMPANION, FLIGHT_PACE);
        look(cue, MindGaze.DESTINATION, out);
        return true;
    }

    /** One bold enough to go for the danger itself does not give way when it is bitten for it. */
    private static boolean standsGround(MindPercept in, MindMemory mem, long now, MindDecision out) {
        SocialCue cue = in.social;
        if (!cue.hasPlace || in.drive == IntentCommand.FLEE || now < mem.waitUntil) {
            return false;
        }
        out.begin(MindIntent.GUARD, MindReason.STANDING_GROUND, now)
                .goTo(cue.x, cue.y, cue.z, cue.arrive, PathLane.COMPANION, FLIGHT_PACE);
        look(cue, MindGaze.THREAT, out);
        if (cue.quarryMost != 0L || cue.quarryLeast != 0L) {
            out.engaging(cue.quarryMost, cue.quarryLeast);
            out.gentle = cue.gentle;
        }
        out.warns = cue.warns;
        out.firm = true;
        return true;
    }

    static boolean answersCall(MindPercept in, FluctlightState self, long now, MindDecision out) {
        SocialCue cue = in.social;
        if (!cue.act.isUrgent() || in.drive == IntentCommand.STALK_AND_BETRAY
                || (in.drive == IntentCommand.PROTECT_ALLY && !cue.civilian)) {
            return false;
        }
        switch (cue.act) {
            case LOOK_UP -> {
                out.begin(MindIntent.WATCH, MindReason.HEARD_ALARM, now);
                look(cue, MindGaze.FREE, out);
            }
            case EVADE -> {
                if (!cue.hasPlace) {
                    return false;
                }
                out.begin(MindIntent.RETREAT, cue.sheltered ? MindReason.SHELTERING_BEHIND
                                : (cue.remembered ? MindReason.KNOWN_WAY_OUT : MindReason.HERD_ALARM), now)
                        .goTo(cue.x, cue.y, cue.z, cue.arrive, PathLane.COMPANION, FLIGHT_PACE * cue.haste)
                        .looking(MindGaze.DESTINATION);
            }
            case LEND_A_HAND, THINK_BETTER_OF_IT -> {
                out.begin(MindIntent.WATCH, cue.act == SocialAct.LEND_A_HAND
                        ? MindReason.LENDING_A_HAND : MindReason.THINKING_BETTER_OF_IT, now);
                look(cue, MindGaze.THREAT, out);
                out.holds = true;
            }
            case TRACK_PREY, DRIVE_PREY, CIRCLE_PREY, SEIZE_PREY -> {
                return hunt(cue, now, out);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean hunt(SocialCue cue, long now, MindDecision out) {
        MindReason reason = switch (cue.act) {
            case DRIVE_PREY -> MindReason.DRIVING_PREY;
            case CIRCLE_PREY -> MindReason.CIRCLING_PREY;
            default -> MindReason.PACK_HUNT;
        };
        out.begin(MindIntent.HUNT, reason, now);
        if (cue.hasPlace) {
            // Around the prey it creeps, only the last rush is fast
            boolean rush = cue.act == SocialAct.SEIZE_PREY;
            out.goTo(cue.x, cue.y, cue.z, rush ? 0.0 : cue.arrive, PathLane.COMPANION, rush ? HUNT_PACE : 1.0f);
        }
        look(cue, MindGaze.DESTINATION, out);
        if (cue.act == SocialAct.SEIZE_PREY && (cue.quarryMost != 0L || cue.quarryLeast != 0L)) {
            out.engaging(cue.quarryMost, cue.quarryLeast);
        }
        return true;
    }

    static boolean livesWithOthers(MindPercept in, MindMemory mem, long now, MindDecision out) {
        SocialCue cue = in.social;
        switch (cue.act) {
            case KEEP_WATCH -> {
                out.begin(MindIntent.WATCH, MindReason.KEEPING_WATCH, now);
                look(cue, MindGaze.FREE, out);
                return true;
            }
            case RELIEF -> {
                out.begin(MindIntent.WATCH, MindReason.ALL_CLEAR, now);
                look(cue, MindGaze.FREE, out);
                return true;
            }
            case REGROUP, PROWL, SHARE_KILL -> {
                if (cue.act != SocialAct.SHARE_KILL && cue.hasPlace && mem.waitingFor(cue.x, cue.y, cue.z, now)) {
                    return false;
                }
                if (!cue.hasPlace || in.distanceTo(cue.x, cue.y, cue.z) <= cue.arrive) {
                    if (cue.act != SocialAct.SHARE_KILL) {
                        return false;
                    }
                    out.begin(MindIntent.WATCH, MindReason.SHARING_KILL, now);
                    look(cue, MindGaze.FREE, out);
                    return true;
                }
                MindReason reason = switch (cue.act) {
                    case REGROUP -> MindReason.REGROUPING;
                    case PROWL -> MindReason.PROWLING;
                    default -> MindReason.SHARING_KILL;
                };
                out.begin(MindIntent.APPROACH, reason, now)
                        .goTo(cue.x, cue.y, cue.z, cue.arrive, PathLane.AMBIENT, 1.0f).looking(MindGaze.DESTINATION);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static void look(SocialCue cue, MindGaze otherwise, MindDecision out) {
        if (cue.hasLook) {
            out.lookingAt(cue.lookX, cue.lookY, cue.lookZ);
        } else {
            out.looking(otherwise);
        }
    }
}
