package com.fluctlight.mc.realm;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.BannerChange;
import com.fluctlight.mc.core.realm.Dissenter;
import com.fluctlight.mc.core.realm.FoldedBanner;
import com.fluctlight.mc.core.realm.Incident;
import com.fluctlight.mc.core.realm.IncidentKind;
import com.fluctlight.mc.core.realm.IncidentLedger;
import com.fluctlight.mc.core.realm.Outlook;
import com.fluctlight.mc.core.realm.PolityLinkTable;
import com.fluctlight.mc.core.realm.ReliefCall;
import com.fluctlight.mc.core.realm.SettlementMind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** How a village is written down. Nations go by their keys, so that a later version may sort them differently. */
final class SettlementNbt {
    private SettlementNbt() {
    }

    // ---- Writing --------------------------------------------------------------------------------------

    static CompoundTag write(Settlement s, HolderLookup.Provider provider) {
        CompoundTag tag = write(s.mind().memo(), provider);
        tag.putLong("Center", s.center().asLong());
        if (s.stand != null) {
            tag.putUUID("Stand", s.stand);
        }
        tag.putInt("StandCount", s.standCount);
        if (s.standAt != null) {
            tag.putLong("StandAt", s.standAt.asLong());
        }
        tag.putInt("NextLetterDay", s.nextLetterDay);
        return tag;
    }

    private static CompoundTag write(SettlementMind.Memo m, HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Id", m.id());
        tag.putString("Culture", m.culture().key());
        tag.putString("Controller", m.controller().key());
        tag.putInt("Day", m.day());
        tag.put("Heart", FluctlightAttachments.writeHeart(m.heart(), provider));

        ListTag links = new ListTag();
        for (int i = PolityLinkTable.SOVEREIGN; i < PolityLinkTable.PROTECTOR; i++) {
            if (m.links().nationAt(i) != NationId.NONE) {
                CompoundTag link = new CompoundTag();
                link.putInt("Slot", i);
                link.putString("Nation", m.links().nationAt(i).key());
                link.putFloat("Lambda", m.links().lambdaAt(i));
                links.add(link);
            }
        }
        tag.put("Links", links);
        if (m.links().hasProtector()) {
            tag.putLong("ProtectorMost", m.links().protectorMost());
            tag.putLong("ProtectorLeast", m.links().protectorLeast());
            tag.putFloat("ProtectorLambda", m.links().protectorLambda());
        }

        ListTag incidents = new ListTag();
        for (IncidentLedger.Entry e : m.ledger().entries()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Id", e.incident().id());
            entry.putByte("Kind", e.incident().kind().id());
            entry.putString("Nation", e.incident().nation().key());
            entry.putLong("Most", e.incident().most());
            entry.putLong("Least", e.incident().least());
            entry.putInt("Day", e.incident().day());
            entry.putBoolean("Weighed", e.weighed());
            incidents.add(entry);
        }
        tag.put("Incidents", incidents);

        ListTag views = new ListTag();
        for (NationId n : NationId.values()) {
            float fear = m.fear()[n.ordinal()];
            if (n != NationId.NONE && (fear > 0.0f || m.outlook().near(n) > 0.0f || m.outlook().kin(n) || m.outlook().hardship(n) > 0.0f)) {
                CompoundTag view = new CompoundTag();
                view.putString("Nation", n.key());
                view.putFloat("Fear", fear);
                view.putFloat("Near", m.outlook().near(n));
                view.putBoolean("Kin", m.outlook().kin(n));
                view.putFloat("Hardship", m.outlook().hardship(n));
                views.add(view);
            }
        }
        tag.put("Views", views);

        ListTag history = new ListTag();
        for (BannerChange c : m.history()) {
            CompoundTag line = new CompoundTag();
            line.putInt("Day", c.day());
            line.putString("From", c.from().key());
            line.putString("To", c.to().key());
            line.putByte("How", c.how().id());
            history.add(line);
        }
        tag.put("History", history);

        ListTag dissenters = new ListTag();
        for (Dissenter d : m.dissenters()) {
            CompoundTag one = new CompoundTag();
            one.putLong("Most", d.most());
            one.putLong("Least", d.least());
            one.putString("Name", d.name());
            one.putFloat("Lambda", d.lambda());
            one.putFloat("Will", d.will());
            one.putBoolean("Departed", d.departed());
            dissenters.add(one);
        }
        tag.put("Dissenters", dissenters);

        tag.putString("PreparedFor", m.preparedFor().key());
        tag.putInt("PreparedDays", m.preparedDays());
        if (m.call() != null) {
            CompoundTag call = new CompoundTag();
            call.putLong("Id", m.call().id());
            call.putString("Issuer", m.call().issuer().key());
            call.putInt("Day", m.call().day());
            call.putString("Heard", m.call().heard().key());
            call.putInt("Due", m.call().due());
            tag.put("Call", call);
        }
        if (m.folded() != null) {
            CompoundTag folded = new CompoundTag();
            folded.putLong("Serial", m.folded().serial());
            folded.putString("Nation", m.folded().nation().key());
            folded.putBoolean("Due", m.folded().due());
            tag.put("Folded", folded);
        }
        tag.putString("Former", m.former().key());
        tag.putFloat("FormerLambda", m.formerLambda());
        tag.putBoolean("DissentDue", m.dissentDue());
        tag.putInt("Serials", m.serials());
        return tag;
    }

    // ---- Reading --------------------------------------------------------------------------------------

    /** @return null if this is no village */
    static Settlement read(CompoundTag tag, HolderLookup.Provider provider) {
        if (!tag.contains("Id", Tag.TAG_LONG) || !tag.contains("Center", Tag.TAG_LONG) || !tag.contains("Heart", Tag.TAG_COMPOUND)) {
            return null;
        }
        Settlement s = new Settlement(BlockPos.of(tag.getLong("Center")), SettlementMind.of(memo(tag, provider)));
        s.stand = tag.hasUUID("Stand") ? tag.getUUID("Stand") : null;
        s.standCount = tag.getInt("StandCount");
        s.standAt = tag.contains("StandAt", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("StandAt")) : null;
        s.nextLetterDay = tag.getInt("NextLetterDay");
        return s;
    }

    private static SettlementMind.Memo memo(CompoundTag tag, HolderLookup.Provider provider) {
        PolityLinkTable links = new PolityLinkTable();
        for (CompoundTag link : compounds(tag, "Links")) {
            links.restore(link.getInt("Slot"), nation(link, "Nation"), link.getFloat("Lambda"));
        }
        links.restoreProtector(tag.getLong("ProtectorMost"), tag.getLong("ProtectorLeast"), tag.getFloat("ProtectorLambda"));

        IncidentLedger ledger = new IncidentLedger();
        for (CompoundTag e : compounds(tag, "Incidents")) {
            IncidentKind kind = IncidentKind.fromId(e.getByte("Kind"));
            if (kind != null) {
                ledger.restore(new Incident(e.getLong("Id"), kind, nation(e, "Nation"), e.getLong("Most"), e.getLong("Least"), e.getInt("Day")),
                        e.getBoolean("Weighed"));
            }
        }

        Outlook outlook = new Outlook();
        float[] fear = new float[NationId.values().length];
        for (CompoundTag view : compounds(tag, "Views")) {
            NationId n = nation(view, "Nation");
            if (n != NationId.NONE) {
                fear[n.ordinal()] = Math.max(0.0f, Math.min(1.0f, view.getFloat("Fear")));
                outlook.near(n, view.getFloat("Near")).kin(n, view.getBoolean("Kin")).hardship(n, view.getFloat("Hardship"));
            }
        }

        List<BannerChange> history = new ArrayList<>();
        for (CompoundTag line : compounds(tag, "History")) {
            history.add(new BannerChange(line.getInt("Day"), nation(line, "From"), nation(line, "To"), BannerChange.Turn.fromId(line.getByte("How"))));
        }
        List<Dissenter> dissenters = new ArrayList<>();
        for (CompoundTag d : compounds(tag, "Dissenters")) {
            if (dissenters.size() < SettlementMind.MAX_DISSENTERS) {
                dissenters.add(new Dissenter(d.getLong("Most"), d.getLong("Least"), d.getString("Name"), d.getFloat("Lambda"), d.getFloat("Will"), d.getBoolean("Departed")));
            }
        }
        ReliefCall call = null;
        if (tag.contains("Call", Tag.TAG_COMPOUND)) {
            CompoundTag c = tag.getCompound("Call");
            call = new ReliefCall(c.getLong("Id"), nation(c, "Issuer"), c.getInt("Day"), nation(c, "Heard"), c.getInt("Due"));
        }
        FoldedBanner folded = null;
        if (tag.contains("Folded", Tag.TAG_COMPOUND)) {
            CompoundTag f = tag.getCompound("Folded");
            folded = new FoldedBanner(f.getLong("Serial"), nation(f, "Nation"), f.getBoolean("Due"));
        }
        return new SettlementMind.Memo(tag.getLong("Id"), nation(tag, "Culture"), nation(tag, "Controller"), tag.getInt("Day"),
                FluctlightAttachments.readHeart(tag.getCompound("Heart"), provider), links, ledger, outlook, fear, history, dissenters,
                nation(tag, "PreparedFor"), tag.getInt("PreparedDays"), call, folded, nation(tag, "Former"), tag.getFloat("FormerLambda"),
                tag.getBoolean("DissentDue"), tag.getInt("Serials"));
    }

    private static NationId nation(CompoundTag tag, String key) {
        return NationId.fromKey(tag.getString(key));
    }

    private static List<CompoundTag> compounds(CompoundTag tag, String key) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            out.add((CompoundTag) t);
        }
        return out;
    }
}
