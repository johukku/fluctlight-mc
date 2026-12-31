package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

import java.util.ArrayList;
import java.util.List;

/**
 * The only way to reach into a village from outside, for the game and for whoever directs it alike.
 *
 * <p>A director has three doors. {@link #cause}: something really happens, and the village makes of it what it will.
 * {@link #prepare}: circumstances are arranged for some days, and the village still decides itself. {@link #force}: the
 * result is settled at once, the hand of the director stays visible in the chronicle, and nobody is made to remember
 * something that never was. {@link #preview} tells what each of them would lead to, and touches nothing.
 */
public final class RealmLedger {
    public enum Door {
        CAUSE("cause"), PREPARE("prepare"), FORCE("force");

        private final String key;

        Door(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }
    }

    /** Where a UUID is asked for and it was the director. */
    static final long DIRECTOR = 0x4449524543544F52L;
    /** What a village thinks of a nation it was simply given to, at least. Enough to begin with. */
    public static final float FORCED_TRUST = 0.35f;
    /** For so many days circumstances are arranged. Not even a stubborn village needs longer, unless it does not want to. */
    public static final int PREPARED_DAYS = 10;
    /** So far a preview looks ahead. */
    public static final int HORIZON = 16;
    /** After an absence no more nights than this are lived through one by one. */
    private static final int NIGHTS_AT_ONCE = 32;

    private RealmLedger() {
    }

    // ---- The three doors ------------------------------------------------------------------------------

    /** Something has happened. Told twice, it still has happened once. */
    public static IncidentLedger.Verdict cause(SettlementMind mind, Incident incident) {
        return mind.learn(incident);
    }

    /** For {@code defect}: the own nation leaves it in the lurch, today and for once. */
    public static IncidentLedger.Verdict abandon(SettlementMind mind) {
        return mind.learn(new Incident(RealmAtlas.mix(mind.id(), mind.day(), 0L, 62), IncidentKind.NEGLECT, mind.sovereign(), 0L, DIRECTOR, mind.day()));
    }

    /** From today on, hunger from its own nation and bread from this one. */
    public static void prepare(SettlementMind mind, NationId toward, int days) {
        mind.prepare(toward, Math.max(1, days));
    }

    /** @return null if it is so already */
    public static BannerChange force(SettlementMind mind, NationId nation) {
        return mind.force(nation);
    }

    /**
     * What this door would lead to, if nothing else happened. Lives through the coming nights in a copy, with the very
     * code that lives through the real ones.
     */
    public static Forecast preview(SettlementMind mind, Door door, NationId toward, Outlook outlook) {
        SettlementMind copy = mind.copy();
        float lambda = copy.links().lambda(copy.sovereign());
        float will = copy.will();
        List<Forecast.Step> steps = new ArrayList<>();
        int avertIn = -1;
        int releaseIn = -1;
        switch (door) {
            case CAUSE -> abandon(copy);
            case PREPARE -> prepare(copy, toward, PREPARED_DAYS);
            case FORCE -> {
                force(copy, toward);
                return new Forecast(steps, -1, -1, 0, toward, copy.attraction(toward), lambda, will);
            }
        }
        NationId before = copy.sovereign();
        for (int in = 1; in <= HORIZON; in++) {
            dawn(copy, outlook);
            BannerStage stage = copy.stage();
            steps.add(new Forecast.Step(in, stage, copy.sovereign()));
            avertIn = avertIn < 0 && stage == BannerStage.AVERT ? in : avertIn;
            if (copy.sovereign() == NationId.NONE) {
                releaseIn = releaseIn < 0 && before != NationId.NONE ? in : releaseIn;
            } else if (copy.sovereign() != before) {
                return new Forecast(steps, avertIn, releaseIn, in, copy.sovereign(), copy.attraction(copy.sovereign()), lambda, will);
            }
        }
        NationId drawn = copy.favorite();
        return new Forecast(steps, avertIn, releaseIn, -1, drawn, drawn == NationId.NONE ? 0.0f : copy.attraction(drawn), lambda, will);
    }

    // ---- The course of things -------------------------------------------------------------------------

    /** @return what changed about the banner, or null */
    public static BannerChange dawn(SettlementMind mind, Outlook outlook) {
        mind.look(outlook);
        return mind.dawn();
    }

    /** Every night up to this day, one after the other. @return what changed about the banner, oldest first */
    public static List<BannerChange> dawnUntil(SettlementMind mind, int day, Outlook outlook) {
        List<BannerChange> out = new ArrayList<>();
        mind.skipTo(day - NIGHTS_AT_ONCE);
        while (mind.day() < day) {
            BannerChange change = dawn(mind, outlook);
            if (change != null) {
                out.add(change);
            }
        }
        return out;
    }

    /** Soldiers have taken the place, or given it back. What the village thinks of it is another matter. */
    public static BannerChange occupy(SettlementMind mind, NationId controller) {
        return mind.occupy(controller);
    }

    /** What the last intervention has numbed wears off. */
    public static void thaw(SettlementMind mind, int ticks) {
        mind.thaw(ticks);
    }

    // ---- Letters and banners --------------------------------------------------------------------------

    /** Writes a letter that asks for help. An older one that nobody has answered is worth nothing from now on. */
    public static ReliefCall write(SettlementMind mind) {
        return mind.write();
    }

    /** A soldier of this nation reads the letter. @return false if it was answered before, or is a copy */
    public static boolean hear(SettlementMind mind, long letter, NationId nation, long most, long least) {
        return mind.hear(letter, nation, most, least);
    }

    /** Those who promised to come are there; or somebody who promised nothing, for NONE. */
    public static boolean relieved(SettlementMind mind, NationId nation, long most, long least) {
        return mind.relieved(nation, most, least);
    }

    /** The folded banner lies in somebody's hands from now on. */
    public static void handOut(SettlementMind mind) {
        mind.handOut();
    }

    /** It is back with those it belonged to. @return false if it is not this one, or not theirs */
    public static boolean bringHome(SettlementMind mind, long serial, NationId nation, long most, long least) {
        return mind.bringHome(serial, nation, most, least);
    }

    // ---- Those who do not agree -----------------------------------------------------------------------

    public static void divide(SettlementMind mind, List<Dissenter> people) {
        mind.divide(people);
    }

    public static void depart(SettlementMind mind, long most, long least) {
        mind.depart(most, least);
    }
}
