package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CortexHost;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.ThrowLane;
import com.fluctlight.mc.core.social.AidPolicy;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;
import com.fluctlight.mc.entity.TossedItem;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.realm.RealmDirector;
import com.fluctlight.mc.realm.Settlement;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A proposal is made while perceiving. Only an accepted decision can show or spend an item. */
public final class VillageToss {
    public enum Step { ESCAPE, PEEK, TOSS }

    private static final String GIFT = "fluctlight_gift";
    private static final String CARE_DAY = "fluctlight_care_day";
    private static final String CARES = "fluctlight_cares";
    private final Villager self;
    private Step step = Step.ESCAPE;
    private long releaseAt;
    private long readyAt;
    private long lastHurt = Long.MIN_VALUE / 2;
    private long refillAt;
    private int pocket = AidPolicy.POCKET;
    private long helpedAt = Long.MIN_VALUE / 2;
    private int recentAllies;
    private LivingEntity patient;
    private LivingEntity target;
    private Mob threat;
    private Item item;
    private ItemStack preview;
    private float oldChance;
    private boolean hesitate;
    private boolean offered;
    private boolean reconsidered;
    private long unsafeUntil;

    VillageToss(Villager self) {
        this.self = self;
    }

    public Step step() {
        return step;
    }

    void observe(List<LivingEntity> around, long now) {
        patient = null;
        recentAllies = 0;
        for (int i = 0; i < around.size(); i++) {
            LivingEntity other = around.get(i);
            if (other == self || !other.isAlive()) {
                continue;
            }
            if (other instanceof Mob hunter && hunter.getTarget() == self && VillageLife.isMenace(hunter)) {
                unsafeUntil = now + 10L;
            }
            if (other instanceof Villager v && now - SocialLife.of(v).toss().helpedAt < 100L) {
                recentAllies++;
            }
            if (patient == null && needsCare(self, other)) {
                patient = other;
            }
        }
    }

    public void hurt(long now) {
        lastHurt = now;
        interrupt();
    }

    private static float bond(Villager giver, LivingEntity other) {
        return SocietyDirector.heart(giver).getLambda(other.getUUID().getMostSignificantBits(),
                other.getUUID().getLeastSignificantBits());
    }

    private static boolean friend(LivingEntity e) {
        return e != null && e.isAlive() && !e.isSpectator()
                && (Ecology.isOfVillage(e) || e instanceof Player || e instanceof TamableAnimal pet && pet.isTame());
    }

    private boolean safe(ServerLevel level, Mob foe, boolean cover, long now) {
        boolean busy = self.isSleeping() || self.isTrading() || !self.isAlive() || self.isBaby();
        float hp = SocietyDirector.share(self);
        if (foe == null) {
            return !busy && hp >= 0.6f && now - lastHurt >= AidPolicy.SAFE_SINCE_HURT;
        }
        if (!TossedItem.isTarget(foe) || foe.level() != level || !AidPolicy.isSafeToPeek(!self.isBaby(), busy, hp,
                now - lastHurt, foe.getTarget() == self, self.distanceTo(foe), cover, true, friend(foe.getTarget()))) {
            return false;
        }
        double dx = self.getX() - foe.getX();
        double dz = self.getZ() - foe.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        return distance > 0.1 && ServerTickBudgets.tryConsumeFloorChecks(2)
                && !Double.isNaN(SafeGround.stepTo(level, self, self.getX() + dx / distance, self.getZ() + dz / distance));
    }

    boolean suggest(ServerLevel level, SocialCue cue, Mob foe, boolean cover, IntentCommand drive, long now) {
        if (drive == IntentCommand.FLEE || now < unsafeUntil || now < readyAt || (foe == null && patient == null && step == Step.ESCAPE)) {
            return false;
        }
        if (step == Step.PEEK) {
            if ((!self.getMainHandItem().isEmpty() && self.getMainHandItem() != preview) || foe != threat || !safe(level, foe, cover, now)
                    || target != foe && !needsCare(self, target)) {
                return false;
            }
        } else {
            if (!self.getMainHandItem().isEmpty() || !safe(level, foe, cover, now)) {
                return false;
            }
            VillagerProfession job = self.getVillagerData().getProfession();
            if (now >= refillAt) {
                pocket = AidPolicy.POCKET;
            }
            boolean care = patient != null && needsCare(self, patient) && (foe == null || job == VillagerProfession.CLERIC
                    || drive == IntentCommand.PROTECT_ALLY || pocket == 0);
            if (!care && foe == null) {
                return false;
            }
            if (care || job == VillagerProfession.FARMER) {
                int slot = spareSlot(self, !care, null);
                if (slot < 0) {
                    return false;
                }
                item = self.getInventory().getItem(slot).getItem();
            } else {
                if (pocket == 0 || !TossedItem.hasRoom(level, self)) {
                    return false;
                }
                item = pocketItem(job);
            }
            threat = foe;
            target = care ? patient : foe;
            LivingEntity ward = care ? patient : foe.getTarget();
            FluctlightState heart = SocietyDirector.heart(self);
            float pluck = AidPolicy.pluck(heart.boldness, heart.warmth, bond(self, ward), cover, recentAllies,
                    SocietyDirector.share(self)) + (drive == IntentCommand.PROTECT_ALLY ? 0.1f : 0.0f);
            if (pluck < AidPolicy.THINK_AT) {
                readyAt = now + 10L;
                return false;
            }
            boolean bookish = item == Items.PAPER && !reconsidered;
            hesitate = bookish || AidPolicy.decide(pluck, clearLane(level, self, target)) == AidPolicy.Verdict.THINK_BETTER_OF_IT;
        }
        offered = true;
        cue.suggest(hesitate ? SocialAct.THINK_BETTER_OF_IT : SocialAct.LEND_A_HAND)
                .lookAt(target.getX(), target.getEyeY(), target.getZ());
        return true;
    }

    void act(ServerLevel level, boolean holds, long now) {
        // Even if the next Brain pass yields to a trade or panic, TOSS lasts only one tick.
        if (step == Step.TOSS) {
            step = Step.ESCAPE;
        }
        if (!offered || !holds) {
            if (step == Step.PEEK || offered) {
                interrupt();
                readyAt = now + 5L;
            }
            return;
        }
        offered = false;
        if (step == Step.ESCAPE) {
            step = Step.PEEK;
            releaseAt = now + AidPolicy.PEEK;
            preview = new ItemStack(item);
            oldChance = ((CortexHost) self).fluctlight$handDropChance();
            Vec3 lean = target.position().subtract(self.position()).normalize().scale(0.06);
            BodyController.of(self).nudge(lean.x, 0, lean.z);
        } else if (now >= releaseAt) {
            clearHand();
            boolean care = target != threat;
            boolean thrown = !hesitate && (care ? feed(level, self, target, item, now) : distract(level, now));
            reconsidered = hesitate;
            readyAt = now + (thrown ? (care ? AidPolicy.CARE_COOLDOWN : AidPolicy.PERSONAL_COOLDOWN) : 40L);
            step = thrown ? Step.TOSS : Step.ESCAPE;
            target = null;
            threat = null;
        }
        // ShowTradesToPlayer clears an empty offer every Brain tick. Reassert only in an empty hand.
        if (step == Step.PEEK && self.getMainHandItem().isEmpty()) {
            self.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            self.setItemSlot(EquipmentSlot.MAINHAND, preview);
        }
    }

    void interrupt() {
        clearHand();
        step = Step.ESCAPE;
        offered = false;
        target = null;
        threat = null;
    }

    private void clearHand() {
        if (preview != null) {
            if (self.getMainHandItem() == preview) {
                self.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            if (self.getMainHandItem().isEmpty()) {
                self.setDropChance(EquipmentSlot.MAINHAND, oldChance);
            }
            preview = null;
        }
    }

    void omitPreview(CompoundTag tag) {
        if (preview != null && self.getMainHandItem() == preview) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, new CompoundTag());
            tag.getList("HandDropChances", Tag.TAG_FLOAT).set(0, FloatTag.valueOf(oldChance));
        }
    }

    private static boolean clearLane(ServerLevel level, Villager giver, LivingEntity to) {
        if (ServerTickBudgets.hasLineOfSightBudgeted(giver, to, false) != Sight.VISIBLE) {
            return false;
        }
        // Check the immediate surroundings again at release, even if the next grid update is not due.
        for (Mob other : level.getEntitiesOfClass(Mob.class, giver.getBoundingBox().inflate(AidPolicy.NEAR),
                m -> m != to && VillageLife.isMenace(m))) {
            if (other.getTarget() == giver || giver.distanceTo(other) < AidPolicy.NEAR) {
                return false;
            }
        }
        AABB lane = giver.getBoundingBox().minmax(to.getBoundingBox()).inflate(1.0);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, lane, VillageToss::friend)) {
            if (other != giver && other != to && ThrowLane.isBlockedBy(giver.getX(), giver.getEyeY(), giver.getZ(),
                    to.getX(), to.getY(0.6), to.getZ(), other.getX(), other.getY(), other.getY(1.0), other.getZ(),
                    FireLane.halfWidth(giver.distanceTo(to), 0, other.getBbWidth(), false))) {
                return false;
            }
        }
        return true;
    }

    private boolean distract(ServerLevel level, long now) {
        VillagerProfession job = self.getVillagerData().getProfession();
        boolean farmer = job == VillagerProfession.FARMER;
        int slot = farmer ? spareSlot(self, true, item) : -1;
        if ((farmer ? slot < 0 : pocket == 0 || item != pocketItem(job)) || !clearLane(level, self, threat)) {
            return false;
        }
        ItemStack missile = farmer ? self.getInventory().removeItem(slot, 1) : new ItemStack(item);
        if (TossedItem.toss(level, self, threat, missile) == null) {
            if (farmer) {
                self.getInventory().addItem(missile);
            }
            return false;
        }
        if (!farmer) {
            pocket--;
            refillAt = now + AidPolicy.POCKET_REFILL;
        }
        return true;
    }

    private static Item pocketItem(VillagerProfession job) {
        if (job == VillagerProfession.FISHERMAN) return Items.COD;
        if (job == VillagerProfession.BUTCHER) return Items.BONE;
        if (job == VillagerProfession.SHEPHERD) return Items.WHITE_WOOL;
        if (job == VillagerProfession.LIBRARIAN || job == VillagerProfession.CARTOGRAPHER) return Items.PAPER;
        if (job == VillagerProfession.MASON) return Items.CLAY_BALL;
        if (job == VillagerProfession.ARMORER || job == VillagerProfession.TOOLSMITH
                || job == VillagerProfession.WEAPONSMITH) return Items.CHARCOAL;
        if (job == VillagerProfession.FLETCHER) return Items.FEATHER;
        if (job == VillagerProfession.CLERIC) return Items.GLASS_BOTTLE;
        if (job == VillagerProfession.LEATHERWORKER) return Items.LEATHER;
        return Items.STICK;
    }

    public static void onHelped(Mob helper, Mob foe, long now) {
        if (helper instanceof Villager v && friend(foe.getTarget()) && foe.getTarget() != v) {
            record(v, foe.getTarget(), now);
        }
    }

    private static void record(Villager giver, LivingEntity ward, long now) {
        FluctlightState heart = SocietyDirector.heart(giver);
        heart.helpedCount++;
        SocietyDirector.remember((ServerLevel) giver.level(), heart, FactType.LENT_A_HAND, ward.getName().getString());
        SocialLife.of(giver).toss().helpedAt = now;
    }

    // ---- Actual food ---------------------------------------------------------------------------------

    public static int foodPoints(Villager v) {
        int points = 0;
        for (int i = 0; i < v.getInventory().getContainerSize(); i++) {
            ItemStack stack = v.getInventory().getItem(i);
            points += stack.getCount() * Villager.FOOD_POINTS.getOrDefault(stack.getItem(), 0);
        }
        return points;
    }

    private static int spareSlot(Villager v, boolean cropsOnly, Item required) {
        int total = foodPoints(v);
        boolean farmer = v.getVillagerData().getProfession() == VillagerProfession.FARMER;
        for (int i = 0; i < v.getInventory().getContainerSize(); i++) {
            ItemStack stack = v.getInventory().getItem(i);
            Item food = stack.getItem();
            if (stack.isEmpty() || required != null && food != required || cropsOnly && food == Items.BREAD) {
                continue;
            }
            int cost = Villager.FOOD_POINTS.getOrDefault(food, 0);
            if (AidPolicy.sparesFood(total - (farmer ? 1 : 0), cost)
                    && (!farmer || food == Items.BREAD || v.getInventory().countItem(food) > 1)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean needsCare(Villager giver, LivingEntity other) {
        if (other == null || !other.isAlive() || other.level() != giver.level() || other == giver
                || !AidPolicy.inCareRange(giver.distanceTo(other))) {
            return false;
        }
        float hp = SocietyDirector.share(other);
        if (other instanceof Player player && !player.isSpectator() && !player.isCreative()) {
            return AidPolicy.playerNeedsCare(player.getFoodData().getFoodLevel(), hp, bond(giver, other));
        }
        if (other instanceof RetainerEntity soldier) {
            return hp < AidPolicy.SOLDIER_HURT && (bond(giver, other) >= AidPolicy.SOLDIER_LAMBDA || isWelcome(giver, soldier));
        }
        return other instanceof Villager && AidPolicy.villagerNeedsCare(hp, bond(giver, other));
    }

    /** Wounded, and under the banner of the village. A soldier of the others has to be known to somebody. */
    private static boolean isWelcome(Villager giver, RetainerEntity soldier) {
        Settlement home = RealmDirector.homeOf(giver);
        return home != null && soldier.nation() != NationId.NONE && soldier.nation() == home.mind().sovereign();
    }

    /**
     * Bread for someone it should not be seen with. It gives what it would need itself, if it has nothing else, and it
     * does so only while its hands are empty and nobody it has to fear is in the way.
     */
    static boolean smuggle(ServerLevel level, Villager giver, RetainerEntity soldier, long now) {
        VillageToss own = SocialLife.of(giver).toss();
        if (now < own.readyAt || own.step != Step.ESCAPE || giver.isSleeping() || giver.isTrading() || !AidPolicy.inCareRange(giver.distanceTo(soldier))
                || !clearLane(level, giver, soldier)) {
            return false;
        }
        for (int i = 0; i < giver.getInventory().getContainerSize(); i++) {
            if (Villager.FOOD_POINTS.containsKey(giver.getInventory().getItem(i).getItem())) {
                own.readyAt = now + AidPolicy.CARE_COOLDOWN;
                return serve(level, giver, soldier, giver.getInventory().removeItem(i, 1));
            }
        }
        return false;
    }

    /** Whoever is no player eats it at once. @return whether it did any good; if not, the giver keeps it */
    private static boolean serve(ServerLevel level, Villager giver, LivingEntity other, ItemStack meal) {
        float before = other.getHealth();
        other.heal(2.0f);
        if (other.getHealth() <= before) {
            giver.getInventory().addItem(meal);
            return false;
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getEyeY(), other.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
        creditCare(level, giver, other);
        if (other instanceof RetainerEntity soldier) {
            RealmDirector.cared(giver, soldier);
        }
        return true;
    }

    public static boolean feed(ServerLevel level, Villager giver, LivingEntity other, long now) {
        return feed(level, giver, other, null, now);
    }

    private static boolean feed(ServerLevel level, Villager giver, LivingEntity other, Item required, long now) {
        if (!needsCare(giver, other) || !clearLane(level, giver, other)) {
            return false;
        }
        int slot = spareSlot(giver, false, required);
        if (slot < 0) {
            return false;
        }
        ItemStack meal = giver.getInventory().removeItem(slot, 1);
        if (other instanceof Player player) {
            ItemEntity gift = new ItemEntity(level, giver.getX(), giver.getEyeY() - 0.2, giver.getZ(), meal);
            gift.setTarget(player.getUUID());
            gift.setDefaultPickUpDelay(); // Otherwise the giver can collect it in the very same AI step.
            gift.setDeltaMovement(player.position().subtract(gift.position()).scale(0.1).add(0, 0.23, 0));
            CompoundTag receipt = new CompoundTag();
            receipt.putUUID("giver", giver.getUUID());
            receipt.putLong("until", now + AidPolicy.CREDIT_WITHIN);
            gift.getPersistentData().put(GIFT, receipt);
            if (level.addFreshEntity(gift)) {
                return true;
            }
        } else {
            return serve(level, giver, other, meal);
        }
        giver.getInventory().addItem(meal);
        return false;
    }

    // Keep the receipt off stack components, so gifts still stack with ordinary food.
    public static void pickedUp(ServerPlayer player, ItemEntity gift, ItemStack original) {
        if (player.getUUID().equals(gift.getTarget()) && gift.getPersistentData().contains(GIFT)) {
            CompoundTag receipt = gift.getPersistentData().getCompound(GIFT).copy();
            receipt.putString("food", BuiltInRegistries.ITEM.getKey(original.getItem()).toString());
            player.getPersistentData().put(GIFT, receipt);
            gift.getPersistentData().remove(GIFT);
        }
    }

    public static void ate(ServerPlayer player, ItemStack meal) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(GIFT)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        CompoundTag receipt = data.getCompound(GIFT);
        if (level.getGameTime() > receipt.getLong("until")) {
            data.remove(GIFT);
        } else if (receipt.getString("food").equals(BuiltInRegistries.ITEM.getKey(meal.getItem()).toString())) {
            data.remove(GIFT);
            if (level.getEntity(receipt.getUUID("giver")) instanceof Villager giver) {
                creditCare(level, giver, player);
            }
        }
    }

    private static void creditCare(ServerLevel level, Villager giver, LivingEntity other) {
        CompoundTag data = giver.getPersistentData();
        int day = SocietyDirector.day(level);
        int count = data.getInt(CARE_DAY) == day ? data.getInt(CARES) : 0;
        if (count < AidPolicy.CARES_PER_DAY) {
            data.putInt(CARE_DAY, day);
            data.putInt(CARES, count + 1);
            record(giver, other, level.getGameTime());
        }
    }
}
