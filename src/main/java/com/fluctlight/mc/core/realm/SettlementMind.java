package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.core.legion.NationId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The common heart of a village. It has no assembly and counts no votes: every dawn it weighs what the nation whose
 * banner it flies has laid on it against what that nation has done for it, in the very same way in which a wolf decides
 * whether to stay with the one it follows.
 *
 * <p>Whose the village is ({@link #sovereign}) and whose soldiers stand in it ({@link #controller}) are two things.
 * Force can change the second one in an hour. The first one is up to the village.
 *
 * <p>From outside it is changed through {@link RealmLedger} only.
 */
public final class SettlementMind {
    /** What draws a village without a banner to a nation. */
    private static final float BY_TRUST = 0.45f;
    private static final float BY_CULTURE = 0.25f;
    private static final float BY_NEARNESS = 0.20f;
    private static final float BY_FRIENDS = 0.10f;
    private static final float BY_FEAR = 0.40f;
    /** From here on it raises that banner. */
    public static final float DRAWN = 0.35f;
    /** Nobody goes back to whom they have just left unless something has happened since. */
    private static final float BACK_AT = 0.15f;
    private static final float OWN_WAYS = 0.80f;
    private static final float OTHER_WAYS = 0.40f;
    private static final float NOBODYS_WAYS = 0.60f;

    /** How much an act of kindness, by its weight, adds to what a village thinks of a nation. */
    private static final float WARMS = 0.20f;
    private static final float CHILLS = 0.10f;
    private static final float FRIGHTENS = 0.25f;
    private static final float FEAR_FADES = 0.85f;
    /** Those one has walked out on may come and ask why. */
    private static final float FEAR_OF_THE_LEFT = 0.50f;
    private static final float THANKS = 0.10f;

    public static final int MAX_DISSENTERS = 3;
    public static final float DISSENT_LAMBDA = 0.45f;
    public static final float DISSENT_WILL = 0.50f;
    public static final int MAX_HISTORY = 16;
    /** So many dawns somebody who promised to come has time to do so. */
    public static final int PROMISE_DAYS = 2;

    private final long id;
    private final NationId culture;
    private final PolityLinkTable links;
    private final IncidentLedger ledger;
    private final FluctlightState heart;
    private final Outlook outlook;
    private final float[] fear = new float[NationId.values().length];
    private final List<BannerChange> history = new ArrayList<>();
    private final List<Dissenter> dissenters = new ArrayList<>();
    private NationId controller = NationId.NONE;
    private int day;
    private NationId preparedFor = NationId.NONE;
    private int preparedDays;
    private ReliefCall call;
    private FoldedBanner folded;
    private NationId former = NationId.NONE;
    private float formerLambda;
    private boolean dissentDue;
    private int serials;

    /** Everything about a village, for whoever writes it down. */
    public record Memo(long id, NationId culture, NationId controller, int day, FluctlightState heart, PolityLinkTable links,
                       IncidentLedger ledger, Outlook outlook, float[] fear, List<BannerChange> history,
                       List<Dissenter> dissenters, NationId preparedFor, int preparedDays, ReliefCall call,
                       FoldedBanner folded, NationId former, float formerLambda, boolean dissentDue, int serials) {
    }

    /**
     * A village as it is found.
     *
     * @param culture whose land it has always been, NONE for a free one
     * @param lambda  what it thinks of them
     */
    public static SettlementMind found(long id, NationId culture, float lambda, float will, int day) {
        SettlementMind mind = new SettlementMind(id, culture, new PolityLinkTable(), new IncidentLedger(), new FluctlightState(), new Outlook());
        mind.day = day;
        mind.heart.initTemperament(0.5f, 0.5f, 0.5f, will);
        mind.heart.initialized = true;
        mind.heart.lastEvaluatedDay = day;
        mind.controller = culture;
        mind.links.set(culture, lambda);
        mind.links.enthrone(culture);
        mind.swear(culture);
        if (culture == NationId.NONE) {
            mind.heart.nightOutcome = NightChoiceOutcome.RELEASE.id();
        }
        mind.tell(new BannerChange(day, NationId.NONE, culture, BannerChange.Turn.FOUND));
        return mind;
    }

    public static SettlementMind of(Memo m) {
        SettlementMind mind = new SettlementMind(m.id, m.culture, m.links, m.ledger, m.heart, m.outlook);
        mind.controller = m.controller;
        mind.day = m.day;
        System.arraycopy(m.fear, 0, mind.fear, 0, Math.min(m.fear.length, mind.fear.length));
        mind.history.addAll(m.history);
        mind.dissenters.addAll(m.dissenters);
        mind.preparedFor = m.preparedFor;
        mind.preparedDays = m.preparedDays;
        mind.call = m.call;
        mind.folded = m.folded;
        mind.former = m.former;
        mind.formerLambda = m.formerLambda;
        mind.dissentDue = m.dissentDue;
        mind.serials = m.serials;
        return mind;
    }

    private SettlementMind(long id, NationId culture, PolityLinkTable links, IncidentLedger ledger, FluctlightState heart, Outlook outlook) {
        this.id = id;
        this.culture = culture;
        this.links = links;
        this.ledger = ledger;
        this.heart = heart;
        this.outlook = outlook;
    }

    /** A copy of all of it. Nothing that happens to one is ever felt by the other. */
    public Memo memo() {
        return new Memo(id, culture, controller, day, copyOf(heart), links.copy(), ledger.copy(), outlook.copy(), fear.clone(),
                List.copyOf(history), List.copyOf(dissenters), preparedFor, preparedDays, call, folded, former, formerLambda, dissentDue, serials);
    }

    public SettlementMind copy() {
        return of(memo());
    }

    /** All of a heart that a night can touch. */
    private static FluctlightState copyOf(FluctlightState s) {
        FluctlightState c = new FluctlightState();
        c.initTemperament(s.boldness, s.warmth, s.curiosityTrait, s.willTrait);
        c.initialized = s.initialized;
        c.integrity = s.integrity;
        c.rewardFreeze = s.rewardFreeze;
        c.partnerUuidMost = s.partnerUuidMost;
        c.partnerUuidLeast = s.partnerUuidLeast;
        c.todayBurden = s.todayBurden;
        c.todayGrace = s.todayGrace;
        c.rollingBurden = s.rollingBurden;
        c.rollingGrace = s.rollingGrace;
        c.unhealedRescueDamage = s.unhealedRescueDamage;
        c.nightOutcome = s.nightOutcome;
        c.avertNights = s.avertNights;
        c.temptedKeptNights = s.temptedKeptNights;
        c.totalCompanionDays = s.totalCompanionDays;
        c.lastEvaluatedDay = s.lastEvaluatedDay;
        c.bondReleased = s.bondReleased;
        c.pendingFarewell = s.pendingFarewell;
        c.mementoDelivered = s.mementoDelivered;
        c.syncRevision = s.syncRevision;
        c.factCount = s.factCount;
        System.arraycopy(s.factTypes, 0, c.factTypes, 0, FluctlightState.MAX_FACTS);
        System.arraycopy(s.factDays, 0, c.factDays, 0, FluctlightState.MAX_FACTS);
        System.arraycopy(s.factSubjects, 0, c.factSubjects, 0, FluctlightState.MAX_FACTS);
        c.lifeRecordCount = s.lifeRecordCount;
        System.arraycopy(s.lifeTypes, 0, c.lifeTypes, 0, FluctlightState.MAX_LIFE_RECORDS);
        System.arraycopy(s.lifeDays, 0, c.lifeDays, 0, FluctlightState.MAX_LIFE_RECORDS);
        System.arraycopy(s.lifeSubjects, 0, c.lifeSubjects, 0, FluctlightState.MAX_LIFE_RECORDS);
        c.count = s.count;
        System.arraycopy(s.uuidMost, 0, c.uuidMost, 0, FluctlightState.MAX_LINKS);
        System.arraycopy(s.uuidLeast, 0, c.uuidLeast, 0, FluctlightState.MAX_LINKS);
        System.arraycopy(s.entityIdHint, 0, c.entityIdHint, 0, FluctlightState.MAX_LINKS);
        System.arraycopy(s.lambda, 0, c.lambda, 0, FluctlightState.MAX_LINKS);
        System.arraycopy(s.lambdaEval, 0, c.lambdaEval, 0, FluctlightState.MAX_LINKS);
        System.arraycopy(s.baselineLambda, 0, c.baselineLambda, 0, FluctlightState.MAX_LINKS);
        return c;
    }

    // ---- What it is -----------------------------------------------------------------------------------

    public long id() {
        return id;
    }

    /** Whose ways it has, whatever flag it flies. */
    public NationId culture() {
        return culture;
    }

    public int stitchColor() {
        return RealmAtlas.villageStitchColor(id);
    }

    /** Whose banner it flies of its own will. NONE for a free village. */
    public NationId sovereign() {
        return links.sovereign();
    }

    /** Whose soldiers have the say there. */
    public NationId controller() {
        return controller;
    }

    /** Taken, but not won. */
    public boolean isOccupied() {
        return controller != NationId.NONE && controller != sovereign();
    }

    public BannerStage stage() {
        return sovereign() == NationId.NONE ? BannerStage.RELEASE : BannerStage.of(heart.nightChoiceOutcome());
    }

    public PolityLinkTable links() {
        return links;
    }

    public IncidentLedger ledger() {
        return ledger;
    }

    public float will() {
        return heart.willTrait;
    }

    public int avertNights() {
        return heart.avertNights;
    }

    /** What still weighs on it from the days before, 0 to 1. */
    public float burden() {
        return heart.rollingBurden;
    }

    public float grace() {
        return heart.rollingGrace;
    }

    public int rewardFreeze() {
        return heart.rewardFreeze;
    }

    /** How many facts of its own its heart holds. Nobody but a night adds any. */
    public int lifeRecords() {
        return heart.lifeRecordCount;
    }

    public float fear(NationId nation) {
        return fear[nation.ordinal()];
    }

    /** The day it has reached. */
    public int day() {
        return day;
    }

    public List<BannerChange> history() {
        return List.copyOf(history);
    }

    public List<Dissenter> dissenters() {
        return List.copyOf(dissenters);
    }

    /** Whose banner came down last. */
    public NationId former() {
        return former;
    }

    /** What it thought of them on the evening before. */
    public float formerLambda() {
        return formerLambda;
    }

    /** The banner has changed, and nobody has asked yet who does not agree. */
    public boolean isDissentDue() {
        return dissentDue;
    }

    /** The letter that is on its way, or null. */
    public ReliefCall call() {
        return call;
    }

    /** The last banner that was taken down in peace and has not come home yet, or null. */
    public FoldedBanner folded() {
        return folded;
    }

    public NationId preparedFor() {
        return preparedFor;
    }

    public int preparedDays() {
        return preparedDays;
    }

    /** How strongly this nation draws it, if it had no banner. */
    public float attraction(NationId nation) {
        float ways = culture == NationId.NONE ? NOBODYS_WAYS : culture == nation ? OWN_WAYS : OTHER_WAYS;
        // Whoever has given their word is close enough
        float near = call != null && call.heard() == nation ? 1.0f : outlook.near(nation);
        return BY_TRUST * links.lambda(nation) + BY_CULTURE * ways + BY_NEARNESS * near
                + (outlook.kin(nation) ? BY_FRIENDS : 0.0f) - BY_FEAR * fear(nation);
    }

    /** The one that draws it most, apart from the one it has. NONE if nobody does, not even a little. */
    public NationId favorite() {
        NationId best = NationId.NONE;
        for (NationId n : NationId.values()) {
            // Those it neither knows nor sees are only names
            boolean real = links.slotOf(n) >= 0 || outlook.near(n) > 0.0f;
            if (n != NationId.NONE && n != sovereign() && real && (n != former || links.lambda(n) >= BACK_AT)
                    && (best == NationId.NONE || attraction(n) > attraction(best))) {
                best = n;
            }
        }
        return best;
    }

    // ---- What happens to it, see RealmLedger ----------------------------------------------------------

    void look(Outlook now) {
        for (NationId n : NationId.values()) {
            outlook.near(n, now.near(n)).kin(n, now.kin(n)).hardship(n, now.hardship(n));
        }
    }

    IncidentLedger.Verdict learn(Incident incident) {
        IncidentLedger.Verdict verdict = ledger.record(incident);
        if (verdict != IncidentLedger.Verdict.NEW) {
            return verdict;
        }
        NationId nation = incident.nation();
        IncidentKind kind = incident.kind();
        if (nation == NationId.NONE) {
            if (kind.isKind()) {
                links.thank(incident.most(), incident.least(), THANKS * kind.grace());
            }
            return verdict;
        }
        // Right after somebody has reached into it, it learns nothing for a moment. The event itself still counts
        boolean learns = heart.rewardFreeze == 0;
        if (kind.isKind()) {
            if (learns) {
                links.add(nation, WARMS * kind.grace());
            }
        } else if (nation != sovereign()) {
            // What the own nation does is weighed at dawn, and not felt a second time here
            if (learns) {
                links.add(nation, -CHILLS * kind.burden());
            }
            frighten(nation, kind == IncidentKind.HARM ? FRIGHTENS : 0.0f);
        }
        if (kind == IncidentKind.BANNER_RETURNED) {
            fear[nation.ordinal()] = 0.0f;
        }
        return verdict;
    }

    private void frighten(NationId nation, float by) {
        fear[nation.ordinal()] = Math.min(1.0f, fear[nation.ordinal()] + by);
    }

    /**
     * One night passes.
     *
     * @return what changed about the banner, or null
     */
    BannerChange dawn() {
        int yesterday = day++;
        heart.rewardFreeze = 0; // a second is over long since
        prepareNight(yesterday);
        if (call != null && call.isPromised() && day >= call.due()) {
            learn(new Incident(call.id(), IncidentKind.NEGLECT, call.heard(), 0L, 0L, yesterday));
            call = null;
        }
        for (int i = 0; i < fear.length; i++) {
            fear[i] = fear[i] < 0.02f ? 0.0f : fear[i] * FEAR_FADES;
        }
        NationId crown = sovereign();
        BannerChange change = crown == NationId.NONE ? look() : weigh(crown);
        ledger.settle();
        return change;
    }

    /** The hand of a director who arranges circumstances, not results: hunger from here, and bread from there. */
    private void prepareNight(int yesterday) {
        if (preparedDays <= 0) {
            return;
        }
        if (sovereign() == preparedFor) {
            preparedDays = 0;
            preparedFor = NationId.NONE;
            return;
        }
        preparedDays--;
        if (sovereign() != NationId.NONE) {
            learn(new Incident(serial(), IncidentKind.NEGLECT, sovereign(), 0L, RealmLedger.DIRECTOR, yesterday));
        }
        learn(new Incident(serial(), IncidentKind.FOOD, preparedFor, 0L, RealmLedger.DIRECTOR, yesterday));
        if (preparedDays == 0) {
            preparedFor = NationId.NONE;
        }
    }

    private BannerChange weigh(NationId crown) {
        float before = links.lambda(crown);
        long most = PolityLinkTable.nationMost();
        long least = PolityLinkTable.nationLeast(crown);
        int slot = heart.findOrInsertSlot(most, least, before);
        heart.lambda[slot] = before;
        heart.lambdaEval[slot] = before;
        heart.todayBurden = ledger.burdenOf(crown);
        heart.todayGrace = ledger.graceOf(crown);
        NightChoiceOutcome outcome = FluctlightMath.evaluateNightChoice(heart, day, outlook.hardship(crown), crown.key());
        links.set(crown, heart.getLambda(most, least));
        if (outcome != NightChoiceOutcome.RELEASE) {
            return null;
        }
        former = crown;
        formerLambda = before;
        links.enthrone(NationId.NONE);
        if (controller == crown) {
            controller = NationId.NONE;
        }
        frighten(crown, FEAR_OF_THE_LEFT);
        folded = new FoldedBanner(serial(), crown, true);
        call = null;
        dissenters.clear();
        dissentDue = true;
        return tell(new BannerChange(day, crown, NationId.NONE, BannerChange.Turn.LET_GO));
    }

    /** A bare mast. It looks around, and if somebody draws it enough, there is a banner on it by sunrise. */
    private BannerChange look() {
        NationId next = favorite();
        if (next == NationId.NONE || attraction(next) < DRAWN) {
            return null;
        }
        links.enthrone(next);
        if (controller == NationId.NONE) {
            controller = next;
        }
        swear(next);
        return tell(new BannerChange(day, NationId.NONE, next, BannerChange.Turn.CHOSE));
    }

    /** A new bond begins at its beginning: nothing that was between the village and others is held against it. */
    private void swear(NationId nation) {
        heart.partnerUuidMost = nation == NationId.NONE ? 0L : PolityLinkTable.nationMost();
        heart.partnerUuidLeast = nation == NationId.NONE ? 0L : PolityLinkTable.nationLeast(nation);
        heart.bondReleased = false;
        heart.pendingFarewell = false;
        heart.avertNights = 0;
        heart.nightOutcome = NightChoiceOutcome.HOLD.id();
        heart.todayBurden = heart.todayGrace = 0.0f;
        heart.rollingBurden = heart.rollingGrace = 0.0f;
    }

    /** The public fact changes at once. What anybody in the village remembers does not. */
    BannerChange force(NationId nation) {
        NationId old = sovereign();
        if (old == nation && controller == nation) {
            return null;
        }
        if (old != nation) {
            former = old;
            formerLambda = links.lambda(old);
            dissenters.clear();
            dissentDue = old != NationId.NONE;
        }
        links.enthrone(nation);
        controller = nation;
        swear(nation);
        if (old != NationId.NONE && old != nation) {
            links.set(old, heart.forceSetLambda(PolityLinkTable.nationMost(), PolityLinkTable.nationLeast(old), 0.0f, 0.0f));
        }
        if (nation == NationId.NONE) {
            heart.nightOutcome = NightChoiceOutcome.RELEASE.id();
            heart.rewardFreeze = FluctlightMath.REWARD_FREEZE_TICKS;
        } else {
            float trust = Math.max(links.lambda(nation), RealmLedger.FORCED_TRUST);
            links.set(nation, heart.forceSetLambda(PolityLinkTable.nationMost(), PolityLinkTable.nationLeast(nation), trust, trust));
        }
        preparedDays = 0;
        preparedFor = NationId.NONE;
        call = null;
        return tell(new BannerChange(day, old, nation, BannerChange.Turn.FORCED));
    }

    BannerChange occupy(NationId nation) {
        if (controller == nation) {
            return null;
        }
        NationId before = controller;
        controller = nation;
        if (nation != sovereign()) {
            frighten(nation, FEAR_OF_THE_LEFT);
        }
        return tell(new BannerChange(day, before, nation, nation == sovereign() ? BannerChange.Turn.FREED : BannerChange.Turn.OCCUPIED));
    }

    void prepare(NationId nation, int days) {
        preparedFor = nation;
        preparedDays = days;
    }

    ReliefCall write() {
        call = new ReliefCall(serial(), sovereign(), day, NationId.NONE, 0);
        return call;
    }

    /** @return whether this letter was still worth something */
    boolean hear(long letter, NationId nation, long most, long least) {
        if (call == null || call.id() != letter || call.isPromised() || nation == NationId.NONE) {
            return false;
        }
        learn(new Incident(letter ^ 1L, IncidentKind.HEARD, nation, most, least, day));
        call = new ReliefCall(call.id(), call.issuer(), call.day(), nation, day + PROMISE_DAYS);
        return true;
    }

    /** Somebody has come. Whoever it is, nobody has to wait any longer. */
    boolean relieved(NationId nation, long most, long least) {
        if (call == null || nation != NationId.NONE && nation != call.heard()) {
            return false;
        }
        learn(new Incident(call.id() ^ 2L, IncidentKind.AID, nation, most, least, day));
        call = null;
        return true;
    }

    void handOut() {
        if (folded != null) {
            folded = new FoldedBanner(folded.serial(), folded.nation(), false);
        }
    }

    boolean bringHome(long serial, NationId nation, long most, long least) {
        if (folded == null || folded.due() || folded.serial() != serial || folded.nation() != nation) {
            return false;
        }
        learn(new Incident(serial, IncidentKind.BANNER_RETURNED, nation, most, least, day));
        folded = null;
        return true;
    }

    /** Of all these, those who mean it most: at most three, and only if they have a heart and a will of their own. */
    void divide(List<Dissenter> people) {
        dissenters.clear();
        dissentDue = false;
        people.stream().filter(p -> p.lambda() >= DISSENT_LAMBDA && p.will() >= DISSENT_WILL)
                .sorted(Comparator.comparingDouble((Dissenter p) -> -p.lambda() * p.will())
                        .thenComparingLong(Dissenter::most).thenComparingLong(Dissenter::least))
                .limit(MAX_DISSENTERS).forEach(dissenters::add);
    }

    void depart(long most, long least) {
        dissenters.replaceAll(d -> d.most() == most && d.least() == least ? d.gone() : d);
    }

    void thaw(int ticks) {
        heart.rewardFreeze = (byte) Math.max(0, heart.rewardFreeze - ticks);
    }

    /** Nights for which nobody was there to have them. */
    void skipTo(int day) {
        this.day = Math.max(this.day, day);
    }

    private BannerChange tell(BannerChange change) {
        if (history.size() >= MAX_HISTORY) {
            history.removeFirst();
        }
        history.add(change);
        return change;
    }

    private long serial() {
        long s = RealmAtlas.mix(id, ++serials, 0L, 61) & ~3L;
        return s == 0L ? 4L : s;
    }

    @Override
    public String toString() {
        FluctlightState h = heart;
        return "SettlementMind[" + Long.toHexString(id) + ' ' + culture + ' ' + sovereign() + '/' + controller + ' ' + stage() + " day " + day
                + " links " + links + " will " + h.willTrait + " integrity " + h.integrity + " burden " + h.todayBurden + '/' + h.rollingBurden
                + " grace " + h.todayGrace + '/' + h.rollingGrace + " averted " + h.avertNights + " kept " + h.temptedKeptNights
                + " freeze " + h.rewardFreeze + " released " + h.bondReleased + " facts " + h.factCount + " life " + h.lifeRecordCount
                + " evaluated " + h.lastEvaluatedDay + " partner " + h.partnerUuidLeast + " outlook " + outlook + " fear " + java.util.Arrays.toString(fear)
                + " prepared " + preparedFor + ' ' + preparedDays + " call " + call + " folded " + folded + " former " + former + ' ' + formerLambda
                + " due " + dissentDue + ' ' + dissenters + " serials " + serials + ' ' + history + ' ' + ledger + ']';
    }
}
