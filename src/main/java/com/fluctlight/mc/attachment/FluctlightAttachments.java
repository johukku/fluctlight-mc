package com.fluctlight.mc.attachment;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CivicBond;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.EscapeMemory;
import com.fluctlight.mc.core.social.MoraleStance;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class FluctlightAttachments {
    public static final int SCHEMA_VERSION = 4;

    private static final FluctlightStateSerializer SERIALIZER = new FluctlightStateSerializer();

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FluctlightMod.MOD_ID);

    public static final Supplier<AttachmentType<FluctlightState>> FLUCTLIGHT =
            ATTACHMENT_TYPES.register("fluctlight_state", () ->
                    AttachmentType.builder(FluctlightState::new)
                            .serialize(SERIALIZER)
                            .build()
            );

    private FluctlightAttachments() {
    }

    /** For a heart that no single body has, written the same way as all others. */
    public static CompoundTag writeHeart(FluctlightState heart, HolderLookup.Provider provider) {
        return SERIALIZER.write(heart, provider);
    }

    public static FluctlightState readHeart(CompoundTag tag, HolderLookup.Provider provider) {
        return SERIALIZER.read(null, tag, provider);
    }

    private static final class FluctlightStateSerializer implements IAttachmentSerializer<CompoundTag, FluctlightState> {
        @Override
        public FluctlightState read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
            FluctlightState s = new FluctlightState();
            int schemaVersion = tag.contains("schemaVersion") ? tag.getInt("schemaVersion") : 1;

            // v0.2 base fields
            s.x = tag.getFloat("x");
            s.c = tag.getFloat("c");
            s.xPrev = tag.getFloat("xPrev");
            s.cPrev = tag.getFloat("cPrev");
            s.rAvg = tag.getFloat("rAvg");
            s.integrity = tag.contains("integrity") ? tag.getFloat("integrity") : 0.55f;
            s.rewriteThreshold = tag.contains("rewriteThreshold") ? tag.getFloat("rewriteThreshold") : 1.10f;
            s.crisisAcc = tag.getFloat("crisisAcc");
            s.fractureCount = tag.getShort("fractureCount");
            s.stigmaLevel = tag.getByte("stigmaLevel");
            s.rewriteCooldown = tag.getShort("rewriteCooldown");
            s.rewardFreeze = tag.getByte("rewardFreeze");
            s.threatRaw = tag.getFloat("threatRaw");
            s.pendingCuriosity = tag.getFloat("pendingCuriosity");
            s.beaconDeficit = tag.getFloat("beaconDeficit");
            s.activeCmd = tag.getByte("activeCmd");
            s.cmdDwell = tag.getShort("cmdDwell");
            s.targetUuidMost = tag.getLong("targetUuidMost");
            s.targetUuidLeast = tag.getLong("targetUuidLeast");
            s.helpedCount = tag.getInt("helpedCount");
            s.harmedCount = tag.getInt("harmedCount");
            s.archetype = tag.getByte("archetype");
            s.initialized = tag.getBoolean("initialized");

            ListTag links = tag.getList("links", Tag.TAG_COMPOUND);
            int n = Math.min(links.size(), FluctlightState.MAX_LINKS);
            s.count = n;
            for (int i = 0; i < n; i++) {
                CompoundTag lt = links.getCompound(i);
                s.uuidMost[i] = lt.getLong("um");
                s.uuidLeast[i] = lt.getLong("ul");
                s.lambda[i] = lt.getFloat("l");
                s.lambdaEval[i] = lt.getFloat("le");
                s.baselineLambda[i] = lt.getFloat("lb");
                s.xOtherPrev[i] = lt.getFloat("xop");
                s.xOtherCurr[i] = lt.getFloat("xoc");
                s.eTrace[i] = lt.getFloat("e");
                s.harmTrace[i] = lt.contains("he") ? lt.getFloat("he") : 0.0f;
                s.lastSeenAge[i] = lt.getFloat("age");
                s.seenCount[i] = lt.getInt("sc");
            }

            if (schemaVersion >= 2) {
                s.trialDeficit = tag.getFloat("trialDeficit");
                s.cmdExpiryTick = tag.getLong("cmdExpiryTick");

                s.temperamentInitialized = tag.getBoolean("temperamentInitialized");
                s.boldness = tag.contains("boldness") ? tag.getFloat("boldness") : 0.50f;
                s.warmth = tag.contains("warmth") ? tag.getFloat("warmth") : 0.50f;
                s.curiosityTrait = tag.contains("curiosityTrait") ? tag.getFloat("curiosityTrait") : 0.50f;
                s.willTrait = tag.contains("willTrait") ? tag.getFloat("willTrait") : s.integrity;

                s.isCastMember = tag.getBoolean("isCastMember");
                s.gestureState = tag.getByte("gestureState");
                s.syncRevision = tag.getInt("syncRevision");

                s.partnerUuidMost = tag.getLong("partnerUuidMost");
                s.partnerUuidLeast = tag.getLong("partnerUuidLeast");
                s.todayBurden = tag.getFloat("todayBurden");
                s.todayGrace = tag.getFloat("todayGrace");
                s.rollingBurden = tag.getFloat("rollingBurden");
                s.rollingGrace = tag.getFloat("rollingGrace");
                s.unhealedRescueDamage = tag.getFloat("unhealedRescueDamage");
                s.partnerAbuseAcc = tag.getFloat("partnerAbuseAcc");
                s.nightOutcome = tag.getByte("nightOutcome");
                s.avertNights = tag.getShort("avertNights");
                s.temptedKeptNights = tag.getShort("temptedKeptNights");
                s.totalCompanionDays = tag.getShort("totalCompanionDays");
                s.lastEvaluatedDay = tag.contains("lastEvaluatedDay") ? tag.getLong("lastEvaluatedDay") : -1L;
                s.bondReleased = tag.getBoolean("bondReleased");
                s.pendingFarewell = tag.getBoolean("pendingFarewell");
                s.mementoDelivered = tag.getBoolean("mementoDelivered");
                if (tag.contains("homeX")) {
                    s.hasHome = true;
                    s.homeX = tag.getDouble("homeX");
                    s.homeY = tag.getDouble("homeY");
                    s.homeZ = tag.getDouble("homeZ");
                }

                ListTag archive = tag.getList("archive", Tag.TAG_COMPOUND);
                int an = Math.min(archive.size(), FluctlightState.MAX_ARCHIVE);
                s.archiveCount = an;
                for (int i = 0; i < an; i++) {
                    CompoundTag at = archive.getCompound(i);
                    s.archiveUuidMost[i] = at.getLong("um");
                    s.archiveUuidLeast[i] = at.getLong("ul");
                    s.archiveLambda[i] = at.getFloat("l");
                    s.archiveBaselineLambda[i] = at.getFloat("lb");
                    s.archiveSeenCount[i] = at.getInt("sc");
                }

                ListTag facts = tag.getList("facts", Tag.TAG_COMPOUND);
                int fn = Math.min(facts.size(), FluctlightState.MAX_FACTS);
                s.factCount = fn;
                for (int i = 0; i < fn; i++) {
                    CompoundTag ft = facts.getCompound(i);
                    s.factTypes[i] = ft.getByte("t");
                    s.factDays[i] = ft.getInt("d");
                    s.factSubjects[i] = ft.getString("s");
                }

                ListTag records = tag.getList("lifeRecords", Tag.TAG_COMPOUND);
                int rn = Math.min(records.size(), FluctlightState.MAX_LIFE_RECORDS);
                s.lifeRecordCount = rn;
                for (int i = 0; i < rn; i++) {
                    CompoundTag rt = records.getCompound(i);
                    s.lifeTypes[i] = rt.getByte("t");
                    s.lifeDays[i] = rt.getInt("d");
                    s.lifeSubjects[i] = rt.getString("s");
                }
            } else {
                // Backward-compatible upgrade from v0.2 (schemaVersion 1)
                s.willTrait = s.integrity;
                s.lastEvaluatedDay = -1L;
            }

            if (schemaVersion >= 3) {
                readSocial(s, tag.getCompound("social"));
            }
            if (schemaVersion >= 4) {
                readCivic(s.civic, tag.getCompound("civic"));
            }

            s.sanitize();
            return s;
        }

        /** v0.6: the ninth link, hunger and the ways out. Older saves simply belong to no group yet. */
        private static void readSocial(FluctlightState s, CompoundTag tag) {
            s.hunger = tag.contains("hunger") ? tag.getFloat("hunger") : s.hunger;
            Allegiance a = s.allegiance;
            a.grief = tag.getFloat("grief");
            CollectiveKind kind = CollectiveKind.fromId(tag.getByte("kind"));
            if (tag.contains("groupMost") && kind != null) {
                a.groupMost = tag.getLong("groupMost");
                a.groupLeast = tag.getLong("groupLeast");
                a.kind = kind;
                a.role = CollectiveRole.fromId(tag.getByte("role"));
                a.groupLambda = tag.getFloat("gl");
                a.groupLambdaEval = tag.getFloat("gle");
                a.baseline = tag.getFloat("glb");
                a.eTrace = tag.getFloat("e");
                a.harmTrace = tag.getFloat("he");
                a.directCredit = tag.getFloat("dc");
                a.groupXPrev = tag.getFloat("gxp");
                a.groupXCurr = tag.getFloat("gxc");
                a.groupCrisis = tag.getFloat("crisis");
                a.resolve = tag.getFloat("resolve");
                a.stance = MoraleStance.fromId(tag.getByte("stance"));
                a.losses = tag.getFloat("losses");
                a.commanderMost = tag.getLong("cm");
                a.commanderLeast = tag.getLong("cl");
                a.commanderLost = tag.getBoolean("clost");
                a.lostLambda = tag.getFloat("ll");
            }
            ListTag escapes = tag.getList("escapes", Tag.TAG_COMPOUND);
            for (int i = 0; i < escapes.size(); i++) {
                CompoundTag et = escapes.getCompound(i);
                EscapeMemory.Route r = new EscapeMemory.Route();
                r.world = et.getInt("w");
                r.gateX = et.getDouble("gx");
                r.gateY = et.getDouble("gy");
                r.gateZ = et.getDouble("gz");
                r.safeX = et.getDouble("sx");
                r.safeY = et.getDouble("sy");
                r.safeZ = et.getDouble("sz");
                r.learnedAt = et.getLong("at");
                r.trust = et.getFloat("t");
                r.blocked = et.getByte("b");
                s.escapes.restore(r);
            }
        }

        private static CompoundTag writeSocial(FluctlightState s) {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("hunger", s.hunger);
            Allegiance a = s.allegiance;
            tag.putFloat("grief", a.grief);
            if (a.belongs()) {
                tag.putLong("groupMost", a.groupMost);
                tag.putLong("groupLeast", a.groupLeast);
                tag.putByte("kind", a.kind.id());
                tag.putByte("role", a.role.id());
                tag.putFloat("gl", a.groupLambda);
                tag.putFloat("gle", a.groupLambdaEval);
                tag.putFloat("glb", a.baseline);
                tag.putFloat("e", a.eTrace);
                tag.putFloat("he", a.harmTrace);
                tag.putFloat("dc", a.directCredit);
                tag.putFloat("gxp", a.groupXPrev);
                tag.putFloat("gxc", a.groupXCurr);
                tag.putFloat("crisis", a.groupCrisis);
                tag.putFloat("resolve", a.resolve);
                tag.putByte("stance", a.stance.id());
                tag.putFloat("losses", a.losses);
                tag.putLong("cm", a.commanderMost);
                tag.putLong("cl", a.commanderLeast);
                tag.putBoolean("clost", a.commanderLost);
                tag.putFloat("ll", a.lostLambda);
            }
            ListTag escapes = new ListTag();
            for (int i = 0; i < s.escapes.count(); i++) {
                EscapeMemory.Route r = s.escapes.get(i);
                CompoundTag et = new CompoundTag();
                et.putInt("w", r.world);
                et.putDouble("gx", r.gateX);
                et.putDouble("gy", r.gateY);
                et.putDouble("gz", r.gateZ);
                et.putDouble("sx", r.safeX);
                et.putDouble("sy", r.safeY);
                et.putDouble("sz", r.safeZ);
                et.putLong("at", r.learnedAt);
                et.putFloat("t", r.trust);
                et.putByte("b", r.blocked);
                escapes.add(et);
            }
            tag.put("escapes", escapes);
            return tag;
        }

        /** v0.7: home, patron and commission. Whoever is from an older save has none of them yet. */
        private static void readCivic(CivicBond civic, CompoundTag tag) {
            civic.setHome(tag.getLong("homeMost"), tag.getLong("homeLeast"));
            civic.setPatron(tag.getString("patron"));
            civic.assignCommission(tag.getLong("commission"), tag.getLong("commissionExpiry"));
        }

        private static CompoundTag writeCivic(CivicBond civic) {
            CompoundTag tag = new CompoundTag();
            if (civic.hasHome()) {
                tag.putLong("homeMost", civic.homeSiteMost);
                tag.putLong("homeLeast", civic.homeSiteLeast);
            }
            if (civic.hasPatron()) {
                tag.putString("patron", civic.patronNation);
            }
            if (civic.commissionId != 0L) {
                tag.putLong("commission", civic.commissionId);
                tag.putLong("commissionExpiry", civic.commissionExpiry);
            }
            return tag;
        }

        @Override
        public CompoundTag write(FluctlightState s, HolderLookup.Provider provider) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("schemaVersion", SCHEMA_VERSION);

            // v0.2 base fields
            tag.putFloat("x", s.x);
            tag.putFloat("c", s.c);
            tag.putFloat("xPrev", s.xPrev);
            tag.putFloat("cPrev", s.cPrev);
            tag.putFloat("rAvg", s.rAvg);
            tag.putFloat("integrity", s.integrity);
            tag.putFloat("rewriteThreshold", s.rewriteThreshold);
            tag.putFloat("crisisAcc", s.crisisAcc);
            tag.putShort("fractureCount", s.fractureCount);
            tag.putByte("stigmaLevel", s.stigmaLevel);
            tag.putShort("rewriteCooldown", s.rewriteCooldown);
            tag.putByte("rewardFreeze", s.rewardFreeze);
            tag.putFloat("threatRaw", s.threatRaw);
            tag.putFloat("pendingCuriosity", s.pendingCuriosity);
            tag.putFloat("beaconDeficit", s.beaconDeficit);
            tag.putByte("activeCmd", s.activeCmd);
            tag.putShort("cmdDwell", s.cmdDwell);
            tag.putLong("targetUuidMost", s.targetUuidMost);
            tag.putLong("targetUuidLeast", s.targetUuidLeast);
            tag.putInt("helpedCount", s.helpedCount);
            tag.putInt("harmedCount", s.harmedCount);
            tag.putByte("archetype", s.archetype);
            tag.putBoolean("initialized", s.initialized);

            // v0.2.1 + v0.3 fields
            tag.putFloat("trialDeficit", s.trialDeficit);
            tag.putLong("cmdExpiryTick", s.cmdExpiryTick);

            tag.putBoolean("temperamentInitialized", s.temperamentInitialized);
            tag.putFloat("boldness", s.boldness);
            tag.putFloat("warmth", s.warmth);
            tag.putFloat("curiosityTrait", s.curiosityTrait);
            tag.putFloat("willTrait", s.willTrait);

            tag.putBoolean("isCastMember", s.isCastMember);
            tag.putByte("gestureState", s.gestureState);
            tag.putInt("syncRevision", s.syncRevision);

            tag.putLong("partnerUuidMost", s.partnerUuidMost);
            tag.putLong("partnerUuidLeast", s.partnerUuidLeast);
            tag.putFloat("todayBurden", s.todayBurden);
            tag.putFloat("todayGrace", s.todayGrace);
            tag.putFloat("rollingBurden", s.rollingBurden);
            tag.putFloat("rollingGrace", s.rollingGrace);
            tag.putFloat("unhealedRescueDamage", s.unhealedRescueDamage);
            tag.putFloat("partnerAbuseAcc", s.partnerAbuseAcc);
            tag.putByte("nightOutcome", s.nightOutcome);
            tag.putShort("avertNights", s.avertNights);
            tag.putShort("temptedKeptNights", s.temptedKeptNights);
            tag.putShort("totalCompanionDays", s.totalCompanionDays);
            tag.putLong("lastEvaluatedDay", s.lastEvaluatedDay);
            tag.putBoolean("bondReleased", s.bondReleased);
            tag.putBoolean("pendingFarewell", s.pendingFarewell);
            tag.putBoolean("mementoDelivered", s.mementoDelivered);
            if (s.hasHome) {
                tag.putDouble("homeX", s.homeX);
                tag.putDouble("homeY", s.homeY);
                tag.putDouble("homeZ", s.homeZ);
            }

            ListTag links = new ListTag();
            for (int i = 0; i < s.count; i++) {
                CompoundTag lt = new CompoundTag();
                lt.putLong("um", s.uuidMost[i]);
                lt.putLong("ul", s.uuidLeast[i]);
                lt.putFloat("l", s.lambda[i]);
                lt.putFloat("le", s.lambdaEval[i]);
                lt.putFloat("lb", s.baselineLambda[i]);
                lt.putFloat("xop", s.xOtherPrev[i]);
                lt.putFloat("xoc", s.xOtherCurr[i]);
                lt.putFloat("e", s.eTrace[i]);
                lt.putFloat("he", s.harmTrace[i]);
                lt.putFloat("age", s.lastSeenAge[i]);
                lt.putInt("sc", s.seenCount[i]);
                links.add(lt);
            }
            tag.put("links", links);

            ListTag archive = new ListTag();
            for (int i = 0; i < s.archiveCount; i++) {
                CompoundTag at = new CompoundTag();
                at.putLong("um", s.archiveUuidMost[i]);
                at.putLong("ul", s.archiveUuidLeast[i]);
                at.putFloat("l", s.archiveLambda[i]);
                at.putFloat("lb", s.archiveBaselineLambda[i]);
                at.putInt("sc", s.archiveSeenCount[i]);
                archive.add(at);
            }
            tag.put("archive", archive);

            ListTag facts = new ListTag();
            for (int i = 0; i < s.factCount; i++) {
                CompoundTag ft = new CompoundTag();
                ft.putByte("t", s.factTypes[i]);
                ft.putInt("d", s.factDays[i]);
                ft.putString("s", s.factSubjects[i] != null ? s.factSubjects[i] : "");
                facts.add(ft);
            }
            tag.put("facts", facts);

            ListTag records = new ListTag();
            for (int i = 0; i < s.lifeRecordCount; i++) {
                CompoundTag rt = new CompoundTag();
                rt.putByte("t", s.lifeTypes[i]);
                rt.putInt("d", s.lifeDays[i]);
                rt.putString("s", s.lifeSubjects[i] != null ? s.lifeSubjects[i] : "");
                records.add(rt);
            }
            tag.put("lifeRecords", records);
            tag.put("social", writeSocial(s));
            tag.put("civic", writeCivic(s.civic));

            return tag;
        }
    }
}
