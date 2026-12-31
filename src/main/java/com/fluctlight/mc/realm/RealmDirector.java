package com.fluctlight.mc.realm;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.BannerChange;
import com.fluctlight.mc.core.realm.Dissenter;
import com.fluctlight.mc.core.realm.Incident;
import com.fluctlight.mc.core.realm.IncidentKind;
import com.fluctlight.mc.core.realm.IncidentLedger;
import com.fluctlight.mc.core.realm.Outlook;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.realm.RealmLedger;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.core.social.CivicBond;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.item.legion.FoldedBannerItem;
import com.fluctlight.mc.item.legion.ReliefWritItem;
import com.fluctlight.mc.network.VillagerLiveryPayload;
import com.fluctlight.mc.society.Dissent;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Brings the villages of a dimension together with what really happens there: finds them, lets their nights pass, puts
 * up the one mast that each of them has, and writes down who helped them and who hurt them. It only ever looks at
 * chunks that are there already, and it leaves every block where it is.
 */
public final class RealmDirector {
    private static final long LOOK = 20L;
    private static final long SEARCH = 60L;
    private static final long DISSENT = 10L;
    /** A march is awake as soon as somebody is within this distance of it. */
    private static final int MARCH_MARGIN = 160;
    private static final double SEARCH_RADIUS = 48.0;
    private static final int SEARCH_CHUNKS = 3;
    /** So many grown-ups who meet at the same place are a village, whatever was built there and by whom. */
    private static final int VILLAGERS = 3;
    /** After a cry for help the village holds its breath for two minutes. */
    private static final long THREAT = 2400L;
    private static final double LETTER_REACH = 7.0;
    private static final int LETTER_EVERY = 3;
    /** Whoever is this close has come. */
    private static final double ARRIVED = 48.0;
    private static final int SQUAD = 8;
    private static final int SHIRES_IN_SIGHT = 5;
    /** Villages this far apart are neighbours. */
    private static final double KIN = 1536.0;
    private static final float WELCOME = 0.30f;
    /** Second half of the home of a villager; the first one is the id of the village. */
    private static final long HOME = 1L;

    private static final Map<ResourceKey<Level>, Watch> WATCHES = new HashMap<>();

    /** What is only known as long as the server runs. */
    private static final class Watch {
        long nextLookAt;
        long nextSearchAt;
        final ArrayDeque<Long> toSurvey = new ArrayDeque<>();
        final Set<Long> awake = new HashSet<>();
        /** Longest tick spent on looking at marches, in nanoseconds. */
        long slowestSurvey;
    }

    private RealmDirector() {
    }

    public static void clearLevel(ResourceKey<Level> level) {
        WATCHES.remove(level);
    }

    public static void clearAll() {
        WATCHES.clear();
    }

    private static Watch watch(ServerLevel level) {
        return WATCHES.computeIfAbsent(level.dimension(), k -> new Watch());
    }

    // ---- The course of things -------------------------------------------------------------------------

    /** Nobody is in this dimension: all its marches stand still. */
    public static void rest(ServerLevel level) {
        Watch watch = WATCHES.get(level.dimension());
        if (watch != null && !watch.awake.isEmpty()) {
            RealmSavedData realm = RealmSavedData.of(level);
            watch.awake.forEach(m -> realm.march(m).clock.rest());
            watch.awake.clear();
        }
    }

    public static void tick(ServerLevel level, long now) {
        if (!level.dimensionType().natural()) {
            return;
        }
        Watch watch = watch(level);
        RealmSavedData realm = RealmSavedData.of(level);
        survey(level, watch, realm);
        if (now >= watch.nextSearchAt) {
            watch.nextSearchAt = now + SEARCH;
            search(level);
        }
        if (now >= watch.nextLookAt) {
            watch.nextLookAt = now + LOOK;
            wake(level, watch, realm, now);
        }
        SettlementSavedData book = SettlementSavedData.of(level);
        for (Settlement s : book.all()) {
            if (now >= s.nextLookAt) {
                s.nextLookAt = now + LOOK;
                if (level.isLoaded(s.center()) && watch.awake.contains(realm.marchAt(s.center()))) {
                    tend(level, realm, book, s);
                }
            }
            if (now >= s.nextDissentAt && !s.mind().dissenters().isEmpty()) {
                s.nextDissentAt = now + DISSENT;
                dissent(level, realm, book, s, now);
            }
        }
    }

    private static void survey(ServerLevel level, Watch watch, RealmSavedData realm) {
        Long next = watch.toSurvey.peek();
        if (next == null) {
            return;
        }
        long start = System.nanoTime();
        RealmSavedData.March march = realm.march(next);
        realm.survey(level, next, march);
        if (march.isSurveyed()) {
            watch.toSurvey.poll();
        }
        watch.slowestSurvey = Math.max(watch.slowestSurvey, System.nanoTime() - start);
    }

    /** For those who measure. */
    public static long slowestSurveyNanos(ServerLevel level) {
        return watch(level).slowestSurvey;
    }

    /** The marches around the players wake up, all others go to sleep; and where a new day has dawned, it is lived. */
    private static void wake(ServerLevel level, Watch watch, RealmSavedData realm, long now) {
        Set<Long> near = new HashSet<>();
        for (ServerPlayer p : level.players()) {
            BlockPos at = p.blockPosition();
            for (int dx = -MARCH_MARGIN; dx <= MARCH_MARGIN; dx += 2 * MARCH_MARGIN) {
                for (int dz = -MARCH_MARGIN; dz <= MARCH_MARGIN; dz += 2 * MARCH_MARGIN) {
                    near.add(realm.marchAt(at.offset(dx, 0, dz)));
                }
            }
        }
        for (Long gone : watch.awake) {
            if (!near.contains(gone)) {
                realm.march(gone).clock.rest();
            }
        }
        long day = level.getDayTime() / 24_000L;
        Set<Long> dawned = new HashSet<>();
        for (Long m : near) {
            RealmSavedData.March march = realm.march(m);
            if (!march.isSurveyed() && !watch.toSurvey.contains(m)) {
                watch.toSurvey.add(m);
            }
            if (march.clock.pass(day, now)) {
                realm.setDirty();
                dawned.add(m);
            }
        }
        watch.awake.clear();
        watch.awake.addAll(near);
        if (!dawned.isEmpty()) {
            SettlementSavedData book = SettlementSavedData.of(level);
            for (Settlement s : book.all()) {
                long march = realm.marchAt(s.center());
                if (dawned.contains(march)) {
                    dawn(level, realm, book, s, realm.march(march).clock.day());
                }
            }
        }
    }

    private static void dawn(ServerLevel level, RealmSavedData realm, SettlementSavedData book, Settlement s, int day) {
        List<BannerChange> changes = RealmLedger.dawnUntil(s.mind(), day, outlook(realm, book, s));
        book.setDirty();
        if (level.isLoaded(s.center())) {
            if (!changes.isEmpty()) {
                level.playSound(null, s.center(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 2.0f, 0.8f);
            }
            for (RetainerEntity soldier : soldiers(level, s, Settlement.RADIUS)) {
                if (soldier.getTarget() == null && s.mind().fear(soldier.nation()) < WELCOME) {
                    mend(soldier, s); // has slept under one of its roofs
                }
            }
        }
    }

    // ---- Coming across a village ----------------------------------------------------------------------

    private static void search(ServerLevel level) {
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (ServerPlayer p : level.players()) {
            Map<BlockPos, Integer> meetings = new HashMap<>();
            List<Villager> people = level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(SEARCH_RADIUS, 32.0, SEARCH_RADIUS), v -> !v.isBaby());
            for (Villager v : people) {
                v.getBrain().getMemory(MemoryModuleType.MEETING_POINT).filter(g -> g.dimension() == level.dimension())
                        .map(GlobalPos::pos).ifPresent(at -> meetings.merge(at, 1, Integer::sum));
            }
            SettlementSavedData book = SettlementSavedData.of(level);
            meetings.forEach((at, count) -> {
                if (count >= VILLAGERS) {
                    book.found(level, at);
                }
            });
            if (people.isEmpty()) {
                continue; // walls alone are no village
            }
            ChunkPos middle = p.chunkPosition();
            for (int x = -SEARCH_CHUNKS; x <= SEARCH_CHUNKS; x++) {
                for (int z = -SEARCH_CHUNKS; z <= SEARCH_CHUNKS; z++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(middle.x + x, middle.z + z);
                    if (chunk == null) {
                        continue;
                    }
                    for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                        Holder<Structure> kind = structures.wrapAsHolder(e.getKey());
                        if (e.getValue().isValid() && kind.is(StructureTags.VILLAGE) && !e.getValue().getPieces().isEmpty()) {
                            // The first piece is the square where they meet
                            book.found(level, e.getValue().getPieces().getFirst().getBoundingBox().getCenter());
                        }
                    }
                }
            }
        }
    }

    /** What this village sees around it. Asks the map and the book, and no chunk. */
    public static Outlook outlook(ServerLevel level, Settlement s) {
        return outlook(RealmSavedData.of(level), SettlementSavedData.of(level), s);
    }

    private static Outlook outlook(RealmSavedData realm, SettlementSavedData book, Settlement s) {
        Outlook out = new Outlook();
        long own = realm.atlas().shireAt(s.center().getX(), s.center().getZ());
        for (NationId n : NationId.values()) {
            long nearest = n == NationId.NONE ? 0L : nearestShire(realm, own, n);
            if (n != NationId.NONE && nearest != Long.MIN_VALUE) {
                int rings = Math.max(Math.abs(RealmAtlas.shireX(nearest) - RealmAtlas.shireX(own)), Math.abs(RealmAtlas.shireZ(nearest) - RealmAtlas.shireZ(own)));
                out.near(n, 1.0f - Math.max(0, rings - 1) / (float) SHIRES_IN_SIGHT);
            }
        }
        for (Settlement other : book.all()) {
            NationId banner = other.mind().sovereign();
            if (other != s && banner != NationId.NONE && other.distanceSq(Vec3.atCenterOf(s.center())) < KIN * KIN) {
                out.kin(banner, true);
            }
        }
        return out;
    }

    /** @return {@link Long#MIN_VALUE} if there is none in sight */
    private static long nearestShire(RealmSavedData realm, long from, NationId nation) {
        for (int ring = 0; ring <= SHIRES_IN_SIGHT; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
                        long shire = RealmAtlas.pack(RealmAtlas.shireX(from) + dx, RealmAtlas.shireZ(from) + dz);
                        if (realm.homelandOf(shire) == nation) {
                            return shire;
                        }
                    }
                }
            }
        }
        return Long.MIN_VALUE;
    }

    // ---- Looking after one that is there --------------------------------------------------------------

    private static void tend(ServerLevel level, RealmSavedData realm, SettlementSavedData book, Settlement s) {
        SettlementMind mind = s.mind();
        if (mind.rewardFreeze() > 0) {
            RealmLedger.thaw(mind, (int) LOOK);
            book.setDirty();
        }
        BannerStandEntity stand = stand(level, book, s);
        if (stand != null) {
            stand.show(mind);
            if (mind.folded() != null && mind.folded().due()) {
                ItemEntity cloth = new ItemEntity(level, stand.getX(), stand.getY() + 0.6, stand.getZ(), FoldedBannerItem.of(mind, mind.folded()));
                cloth.setUnlimitedLifetime(); // it lies there until somebody takes it home
                if (level.addFreshEntity(cloth)) {
                    RealmLedger.handOut(mind);
                    book.setDirty();
                }
            }
        }
        List<Villager> people = level.getEntitiesOfClass(Villager.class, box(s, Settlement.RADIUS), v -> s.contains(v.position()));
        if (mind.isDissentDue() && !people.isEmpty()) {
            RealmLedger.divide(mind, Dissent.askAround(people, mind.former(), mind.formerLambda()));
            s.livery = null;
            book.setDirty();
        }
        boolean changed = s.livery != mind.sovereign();
        s.livery = mind.sovereign();
        for (Villager v : people) {
            if (settle(v, s) || changed) {
                PacketDistributor.sendToPlayersTrackingEntity(v, livery(v, s));
            }
        }
        if (mind.call() != null && mind.call().isPromised()) {
            for (RetainerEntity soldier : soldiers(level, s, ARRIVED)) {
                if (soldier.nation() == mind.call().heard() && relieve(book, s, soldier)) {
                    break;
                }
            }
        }
        offerLetter(level, realm, book, s, people);
    }

    /** It lives here now, unless it has a home somewhere else. @return whether that is news */
    private static boolean settle(Villager v, Settlement s) {
        CivicBond civic = v.getData(FluctlightAttachments.FLUCTLIGHT).civic;
        if (civic.hasHome() || hasLeft(v, s)) {
            return false;
        }
        civic.setHome(s.id(), HOME);
        return true;
    }

    private static boolean hasLeft(Villager v, Settlement s) {
        Dissenter d = dissenterOf(v, s.mind());
        return d != null && d.departed();
    }

    private static Dissenter dissenterOf(Villager v, SettlementMind mind) {
        UUID id = v.getUUID();
        for (Dissenter d : mind.dissenters()) {
            if (d.most() == id.getMostSignificantBits() && d.least() == id.getLeastSignificantBits()) {
                return d;
            }
        }
        return null;
    }

    /** The village this one belongs to, wherever it is right now, or null. */
    public static Settlement homeOf(Villager v) {
        CivicBond civic = v.getData(FluctlightAttachments.FLUCTLIGHT).civic;
        return civic.homeSiteLeast == HOME && v.level() instanceof ServerLevel level ? SettlementSavedData.of(level).get(civic.homeSiteMost) : null;
    }

    /** Whose ribbon it wears: that of its village, and none at all if it does not agree with it. */
    private static VillagerLiveryPayload livery(Villager v, Settlement s) {
        NationId nation = s == null || dissenterOf(v, s.mind()) != null ? NationId.NONE : s.mind().sovereign();
        return new VillagerLiveryPayload(v.getId(), nation.id());
    }

    /** A player has come close enough to see this one. */
    public static void onSeen(Villager v, ServerPlayer player) {
        Settlement s = homeOf(v);
        if (s != null) {
            PacketDistributor.sendToPlayer(player, livery(v, s));
        }
    }

    private static AABB box(Settlement s, double radius) {
        return AABB.ofSize(Vec3.atCenterOf(s.center()), 2.0 * radius, 2.0 * Settlement.HEIGHT, 2.0 * radius);
    }

    private static List<RetainerEntity> soldiers(ServerLevel level, Settlement s, double radius) {
        return level.getEntitiesOfClass(RetainerEntity.class, box(s, radius), e -> e.isAlive() && s.distanceSq(e.position()) <= radius * radius);
    }

    /** The mast of this village, put up if there is none. Null while it cannot be known, or if there is no room. */
    private static BannerStandEntity stand(ServerLevel level, SettlementSavedData book, Settlement s) {
        if (s.stand != null) {
            if (level.getEntity(s.stand) instanceof BannerStandEntity known && !known.isRemoved()) {
                return known;
            }
            if (s.standAt != null && !level.areEntitiesLoaded(ChunkPos.asLong(s.standAt))) {
                return null; // it may well stand there; nobody has looked yet
            }
        }
        BlockPos at = StandSite.find(level, s.center());
        return at == null ? null : BannerStandEntity.raise(level, s.mind(), at, (stand) -> book.enlist(s, stand, at));
    }

    private static void dissent(ServerLevel level, RealmSavedData realm, SettlementSavedData book, Settlement s, long now) {
        SettlementMind mind = s.mind();
        for (Dissenter d : mind.dissenters()) {
            if (d.departed() || !(level.getEntity(new UUID(d.most(), d.least())) instanceof Villager v) || !v.isAlive()) {
                continue;
            }
            Vec3 middle = Vec3.atBottomCenterOf(s.center());
            long shire = nearestShire(realm, realm.atlas().shireAt(s.center().getX(), s.center().getZ()), mind.former());
            Vec3 old = shire == Long.MIN_VALUE ? middle.add(Math.cos(d.least()) * 256.0, 0.0, Math.sin(d.least()) * 256.0)
                    : new Vec3(realm.atlas().centerX(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)), middle.y,
                    realm.atlas().centerZ(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)));
            if (Dissent.live(level, v, mind.former(), mind.sovereign(), middle, old, now)) {
                RealmLedger.depart(mind, d.most(), d.least());
                v.getData(FluctlightAttachments.FLUCTLIGHT).civic.setHome(0L, 0L);
                book.setDirty();
            }
        }
    }

    // ---- Who helps and who hurts ----------------------------------------------------------------------

    private static boolean isOfVillage(Entity e) {
        return e instanceof Villager || e instanceof IronGolem;
    }

    private static long ticksAt(ServerLevel level, Settlement s) {
        RealmSavedData realm = RealmSavedData.of(level);
        return realm.march(realm.marchAt(s.center())).clock.ticks();
    }

    public static boolean isThreatened(ServerLevel level, Settlement s) {
        return ticksAt(level, s) < s.threatenedUntil;
    }

    public static void onHurt(ServerLevel level, LivingEntity victim, LivingEntity attacker) {
        if (!isOfVillage(victim) || !(attacker instanceof Enemy || attacker instanceof RetainerEntity)) {
            return;
        }
        SettlementSavedData book = SettlementSavedData.of(level);
        Settlement s = book.at(victim.position());
        if (s == null) {
            return;
        }
        s.threatenedUntil = ticksAt(level, s) + THREAT;
        if (attacker instanceof RetainerEntity soldier && soldier.nation() != NationId.NONE) {
            witness(book, s, IncidentKind.HARM, soldier.nation(), soldier, eventOf(victim) ^ eventOf(attacker));
        }
    }

    public static void onDeath(ServerLevel level, LivingEntity dead, LivingEntity killer) {
        if (killer == null || killer == dead || !(dead instanceof Enemy || dead instanceof RetainerEntity)) {
            return;
        }
        SettlementSavedData book = SettlementSavedData.of(level);
        Settlement s = book.at(dead.position());
        if (s == null || !isThreatened(level, s)) {
            return;
        }
        if (killer instanceof RetainerEntity soldier && (dead instanceof Enemy || RealmTreaties.isOpposed(soldier, dead))) {
            if (!relieve(book, s, soldier)) {
                witness(book, s, IncidentKind.AID, soldier.nation(), soldier, eventOf(dead));
            }
            mend(soldier, s);
        } else if (killer instanceof Player player) {
            UUID id = player.getUUID();
            RealmLedger.relieved(s.mind(), NationId.NONE, id.getMostSignificantBits(), id.getLeastSignificantBits());
            witness(book, s, IncidentKind.AID, NationId.NONE, player, eventOf(dead));
        }
    }

    private static long eventOf(Entity e) {
        return e.getUUID().getMostSignificantBits() ^ e.getUUID().getLeastSignificantBits();
    }

    private static boolean relieve(SettlementSavedData book, Settlement s, RetainerEntity soldier) {
        UUID id = soldier.getUUID();
        if (soldier.nation() == NationId.NONE || !RealmLedger.relieved(s.mind(), soldier.nation(), id.getMostSignificantBits(), id.getLeastSignificantBits())) {
            return false;
        }
        book.setDirty();
        return true;
    }

    /** Something has happened to this village, and here is who did it. */
    public static IncidentLedger.Verdict witness(SettlementSavedData book, Settlement s, IncidentKind kind, NationId nation, Entity who, long event) {
        long most = who == null ? 0L : who.getUUID().getMostSignificantBits();
        long least = who == null ? event : who.getUUID().getLeastSignificantBits();
        IncidentLedger.Verdict verdict = RealmLedger.cause(s.mind(), new Incident(event, kind, nation, most, least, s.mind().day()));
        if (verdict == IncidentLedger.Verdict.NEW) {
            book.setDirty();
        }
        return verdict;
    }

    // ---- One stitch at the hem ------------------------------------------------------------------------

    /** Somebody of a village has looked after this soldier. */
    public static void cared(Villager giver, RetainerEntity soldier) {
        Settlement s = homeOf(giver);
        if (s == null && giver.level() instanceof ServerLevel level) {
            s = SettlementSavedData.of(level).at(giver.position());
        }
        if (s != null) {
            mend(soldier, s);
        }
    }

    private static void mend(RetainerEntity soldier, Settlement s) {
        soldier.mendHem(s.id());
    }

    // ---- Letters and folded cloth ---------------------------------------------------------------------

    /** While the village is in need, one of its people hands a letter to whoever stands close enough. */
    private static void offerLetter(ServerLevel level, RealmSavedData realm, SettlementSavedData book, Settlement s, List<Villager> people) {
        if (s.mind().call() != null || s.mind().day() < s.nextLetterDay
                || realm.march(realm.marchAt(s.center())).clock.ticks() >= s.threatenedUntil) {
            return;
        }
        for (Villager v : people) {
            if (v.isBaby() || v.isSleeping()) {
                continue;
            }
            Player reader = level.getNearestPlayer(v, LETTER_REACH);
            if (reader != null && v.hasLineOfSight(reader)) {
                ItemEntity letter = new ItemEntity(level, v.getX(), v.getEyeY() - 0.3, v.getZ(), writeLetter(book, s));
                letter.setTarget(reader.getUUID());
                letter.setDeltaMovement(reader.position().subtract(v.position()).scale(0.1).add(0.0, 0.2, 0.0));
                letter.setDefaultPickUpDelay();
                level.addFreshEntity(letter);
                return;
            }
        }
    }

    /** A letter in which this village asks for help. The one before it is worth nothing any more. */
    public static ItemStack writeLetter(SettlementSavedData book, Settlement s) {
        s.nextLetterDay = s.mind().day() + LETTER_EVERY;
        ItemStack letter = ReliefWritItem.of(s.mind(), RealmLedger.write(s.mind()));
        book.setDirty();
        return letter;
    }

    /** A soldier has read the letter. @return whether it was still worth something */
    public static boolean deliverLetter(ServerLevel level, long settlement, long letter, Player bearer, RetainerEntity reader) {
        SettlementSavedData book = SettlementSavedData.of(level);
        Settlement s = book.get(settlement);
        UUID by = reader.getUUID();
        if (s == null || !RealmLedger.hear(s.mind(), letter, reader.nation(), by.getMostSignificantBits(), by.getLeastSignificantBits())) {
            return false;
        }
        book.setDirty();
        UUID id = bearer.getUUID();
        reader.getData(FluctlightAttachments.FLUCTLIGHT).addDirectCredit(id.getMostSignificantBits(), id.getLeastSignificantBits(), 0.0f, 0.2f);
        if (s.distanceSq(reader.position()) <= ARRIVED * ARRIVED) {
            relieve(book, s, reader); // is there already
        } else {
            // A squad goes, and not the whole army
            level.getEntitiesOfClass(RetainerEntity.class, reader.getBoundingBox().inflate(24.0), e -> e.isAlive() && e.nation() == reader.nation()).stream()
                    .sorted(Comparator.comparingDouble(reader::distanceToSqr)).limit(SQUAD).forEach(mate -> mate.answerCall(s.center()));
        }
        return true;
    }

    /** The old banner is back with those it belonged to. @return false if it is not theirs, or was brought back before */
    public static boolean deliverBanner(ServerLevel level, long settlement, long serial, Player bearer, RetainerEntity keeper) {
        SettlementSavedData book = SettlementSavedData.of(level);
        Settlement s = book.get(settlement);
        UUID id = bearer.getUUID();
        if (s == null || !RealmLedger.bringHome(s.mind(), serial, keeper.nation(), id.getMostSignificantBits(), id.getLeastSignificantBits())) {
            return false;
        }
        book.setDirty();
        for (Mob mate : level.getEntitiesOfClass(RetainerEntity.class, keeper.getBoundingBox().inflate(16.0), e -> e.nation() == keeper.nation())) {
            mate.getData(FluctlightAttachments.FLUCTLIGHT).addDirectCredit(id.getMostSignificantBits(), id.getLeastSignificantBits(), 0.0f, 0.25f);
        }
        return true;
    }

    /** All villages that fly this banner. */
    public static List<Settlement> under(ServerLevel level, NationId nation) {
        List<Settlement> out = new ArrayList<>();
        for (Settlement s : SettlementSavedData.of(level).all()) {
            if (s.mind().sovereign() == nation) {
                out.add(s);
            }
        }
        return out;
    }
}
