package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

import java.util.ArrayList;
import java.util.List;

/**
 * What a village knows for a fact. Only events come in here, never opinions, and each of them once: however many people
 * tell of it, nothing gets heavier by being told.
 */
public final class IncidentLedger {
    public static final int CAPACITY = 64;
    /** News older than this, counted from the latest, are history, and nobody can check them any more. */
    public static final int REMEMBERED_DAYS = 12;

    public enum Verdict {
        NEW,
        /** It is in the book already. */
        KNOWN,
        /** Too long ago to be news. */
        STALE,
        /** More than a village can take in between two dawns. */
        TOO_MUCH
    }

    /** An event, and whether a dawn has already weighed it. */
    public record Entry(Incident incident, boolean weighed) {
    }

    /** Oldest first. */
    private final List<Entry> entries = new ArrayList<>();
    private int latest = Integer.MIN_VALUE;

    public IncidentLedger copy() {
        IncidentLedger out = new IncidentLedger();
        out.entries.addAll(entries);
        out.latest = latest;
        return out;
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public int size() {
        return entries.size();
    }

    Verdict record(Incident incident) {
        if (latest != Integer.MIN_VALUE && incident.day() < latest - REMEMBERED_DAYS) {
            return Verdict.STALE;
        }
        for (Entry e : entries) {
            if (e.incident.isSameAs(incident)) {
                return Verdict.KNOWN;
            }
        }
        if (entries.size() >= CAPACITY && !makeRoom()) {
            return Verdict.TOO_MUCH;
        }
        entries.add(new Entry(incident, false));
        latest = Math.max(latest, incident.day());
        entries.removeIf(e -> e.weighed && e.incident.day() < latest - REMEMBERED_DAYS);
        return Verdict.NEW;
    }

    /** What was not weighed yet is never pushed out. The rest is from days for which nobody brings news any more. */
    private boolean makeRoom() {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).weighed) {
                entries.remove(i);
                return true;
            }
        }
        return false;
    }

    /** All that this nation has laid on the village since the last dawn. */
    float burdenOf(NationId nation) {
        float sum = 0.0f;
        for (Entry e : entries) {
            sum += !e.weighed && e.incident.nation() == nation ? e.incident.kind().burden() : 0.0f;
        }
        return sum;
    }

    float graceOf(NationId nation) {
        float sum = 0.0f;
        for (Entry e : entries) {
            sum += !e.weighed && e.incident.nation() == nation ? e.incident.kind().grace() : 0.0f;
        }
        return sum;
    }

    /** The night is over, and all of it has been slept on. */
    void settle() {
        entries.replaceAll(e -> e.weighed ? e : new Entry(e.incident, true));
    }

    /** What weighs most among the latest things, the newest first among equals. */
    public List<Incident> top(int count) {
        List<Incident> out = new ArrayList<>();
        for (int i = entries.size() - 1; i >= 0; i--) {
            out.add(entries.get(i).incident);
        }
        out.sort((a, b) -> a.day() != b.day() ? Integer.compare(b.day(), a.day())
                : Float.compare(b.kind().burden() + b.kind().grace(), a.kind().burden() + a.kind().grace()));
        return List.copyOf(out.subList(0, Math.min(count, out.size())));
    }

    /** Puts back what was written down. */
    public void restore(Incident incident, boolean weighed) {
        if (entries.size() < CAPACITY) {
            entries.add(new Entry(incident, weighed));
            latest = Math.max(latest, incident.day());
        }
    }

    @Override
    public String toString() {
        return entries.toString();
    }
}
