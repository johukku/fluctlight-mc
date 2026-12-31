package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.RelationPolicy;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.item.legion.GreatBannerItem;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import com.fluctlight.mc.society.WarBanners;
import com.fluctlight.mc.world.BannerLedger;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.EventHooks;

import java.util.UUID;

/**
 * A soldier of one of the realms: a body, its arms, and what others can see of it. Not an {@code Enemy}: whom it
 * fights follows from its nation and its heart. How it fights is up to {@code LegionConduct}.
 */
public class RetainerEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> NATION = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> VISOR_DOWN = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LANCE_SPENT = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BRACE_ACTIVE = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> CHARGE_STAGE = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> BEAT = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> BEAT_START = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> MUD = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> FILIGREE = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> SHIELD_RAISED = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> BANNER = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> BANNER_SINCE = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.LONG);
    /** The color of the yarn at the hem of its cloak, 0 for none. */
    private static final EntityDataAccessor<Integer> HEM_STITCH = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> HELD_AT = SynchedEntityData.defineId(RetainerEntity.class, EntityDataSerializers.LONG);

    /** Whoever is further away than this is no longer its business. */
    static final double GIVE_UP_SQ = 48.0 * 48.0;
    private static final double SEEN_FROM = 160.0;
    private static final long TARGET_CHECK = 10L;
    /** An axe on the shield, and the arm needs so long to come up again. */
    private static final long SHIELD_BEATEN = 60L;
    private static final float BOND_OF_THE_PAIR = 0.70f;
    /** The width for which {@link LegionClass#reach} is meant. */
    private static final double MAN_WIDE = 0.6;
    private static final float KNEELING = 0.74f;
    private static final byte EVENT_SHIELD_BEATEN = 30;

    private static final String TAG_NATION = "Nation";
    private static final String TAG_LANCE_SPENT = "LanceSpent";
    private static final String TAG_MUD = "Mud";
    private static final String TAG_OUTFITTED = "Outfitted";
    private static final String TAG_BANNER = "Banner";
    private static final String TAG_BANNER_COUNT = "BannerCount";
    private static final String TAG_BANNER_NATION = "BannerNation";
    private static final String TAG_STOWED = "Stowed";
    private static final String TAG_STOWED_OFF = "StowedOff";
    private static final String TAG_HEM_STITCH = "HemStitch";
    private static final String TAG_HEM_ORIGIN = "HemOrigin";
    private static final String TAG_CALLED_TO = "CalledTo";
    private static final String TAG_CALLED_UNTIL = "CalledUntil";
    /** As long as the village waits before it calls the promise broken: two days. */
    private static final long CALL_LASTS = 48_000L;

    private final LegionClass legionClass;
    private final NationId homeland;
    /** Ids of those the present blow has already met: one blow hurts nobody twice. */
    private final IntOpenHashSet struck = new IntOpenHashSet();
    private long struckBlow = Long.MIN_VALUE;
    private float blowDamage;
    private boolean shieldWanted;
    private long shieldBeatenUntil = Long.MIN_VALUE;
    /** Finer than what is synced. */
    private float mud;
    private boolean outfitted;
    private boolean settled;
    private long nextTargetCheckAt;
    private long nextWeatheringAt;
    private double weatheredX;
    private double weatheredZ;
    /** Which of all banners it has, see {@link BannerLedger}. Null if it has none. */
    private UUID banner;
    private int bannerCount;
    /** What was in its hands before they were needed for something else. Null if it has it in its hands. */
    private ItemStack stowed;
    private ItemStack stowedOff = ItemStack.EMPTY;
    /** The village that mended its cloak. Meaningless without a stitch. */
    private long hemOrigin;
    /** Where somebody waits for help, or null. */
    private BlockPos calledTo;
    /** Nobody looks for a village forever that cannot be reached. */
    private long calledUntil;

    /** @param homeland whose arms it wears. That does not change, even if it serves someone else one day */
    public RetainerEntity(EntityType<? extends RetainerEntity> type, Level level, LegionClass legionClass, NationId homeland) {
        super(type, level);
        this.legionClass = legionClass;
        this.homeland = homeland;
        entityData.set(NATION, homeland.id());
        entityData.set(VISOR_DOWN, legionClass.visored() && homeland == NationId.ORDVARG);
    }

    public static AttributeSupplier.Builder attributes(LegionClass c) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, LegionClass.HEALTH)
                .add(Attributes.ARMOR, LegionClass.ARMOR)
                .add(Attributes.MOVEMENT_SPEED, LegionClass.WALK)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** Only the legs and eyes of quiet hours, and whom to hate. The fight itself is led from priority 0. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new AnswerCallGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestFoeGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(NATION, NationId.NONE.id());
        builder.define(VISOR_DOWN, false);
        builder.define(LANCE_SPENT, false);
        builder.define(BRACE_ACTIVE, false);
        builder.define(CHARGE_STAGE, (byte) 0);
        builder.define(BEAT, (byte) 0);
        builder.define(BEAT_START, 0L);
        builder.define(MUD, (byte) 0);
        builder.define(FILIGREE, (byte) 0);
        builder.define(SHIELD_RAISED, false);
        builder.define(BANNER, NationId.NONE.id());
        builder.define(BANNER_SINCE, 0L);
        builder.define(HEM_STITCH, 0);
        builder.define(HELD_AT, 0L);
    }

    // ---- What others can see --------------------------------------------------------------------------

    /** Fixed by the entity type, and thereby known to every client. */
    public LegionClass legionClass() {
        return legionClass;
    }

    /** Whose arms it wears, white or black. Fixed by the entity type as well. */
    public NationId homeland() {
        return homeland;
    }

    public NationId nation() {
        return NationId.fromId(entityData.get(NATION));
    }

    /** It changes sides, and with it the one who vouches for it. */
    public void setNation(NationId nation) {
        entityData.set(NATION, nation.id());
        if (!level().isClientSide) {
            getData(FluctlightAttachments.FLUCTLIGHT).civic.setPatron(nation.key());
        }
    }

    public boolean isVisorDown() {
        return entityData.get(VISOR_DOWN);
    }

    public void setVisorDown(boolean down) {
        entityData.set(VISOR_DOWN, down);
    }

    public boolean isLanceSpent() {
        return entityData.get(LANCE_SPENT);
    }

    /** The lance is gone, or a new one was handed up. The hand goes to the sword, and back. */
    public void setLanceSpent(boolean spent) {
        entityData.set(LANCE_SPENT, spent);
        if (level().isClientSide || legionClass != LegionClass.LAMPBEARER_LANCER) {
            return;
        }
        // Whatever else somebody has put into its hand stays there
        if (spent && getMainHandItem().is(ModItems.LAMPBEARER_LANCE.get())) {
            arm(EquipmentSlot.MAINHAND, new ItemStack(ModItems.LAMPBEARER_LONGSWORD.get()));
        } else if (!spent && getMainHandItem().is(ModItems.LAMPBEARER_LONGSWORD.get())) {
            arm(EquipmentSlot.MAINHAND, new ItemStack(ModItems.LAMPBEARER_LANCE.get()));
        }
    }

    /** A halberd that stands against horses. */
    public boolean isBraceActive() {
        return entityData.get(BRACE_ACTIVE);
    }

    public void setBraceActive(boolean active) {
        entityData.set(BRACE_ACTIVE, active);
    }

    public boolean isShieldRaised() {
        return entityData.get(SHIELD_RAISED);
    }

    /** A shield that was just beaten down comes up as soon as the arm allows it. */
    public void setShieldRaised(boolean raised) {
        shieldWanted = raised;
        entityData.set(SHIELD_RAISED, raised && !isShieldBeaten());
    }

    /** Someone has just knocked the shield aside with an axe. Known to the server only. */
    public boolean isShieldBeaten() {
        return level().getGameTime() < shieldBeatenUntil;
    }

    public CavalryCharge.Stage chargeStage() {
        return CavalryCharge.Stage.values()[entityData.get(CHARGE_STAGE)];
    }

    public void setChargeStage(CavalryCharge.Stage stage) {
        entityData.set(CHARGE_STAGE, (byte) stage.ordinal());
    }

    /** Begins a blow (or draws, braces, knocks); everyone who sees it counts from the same tick. */
    public void startBeat(WeaponBeat beat, long now) {
        entityData.set(BEAT_START, now);
        entityData.set(BEAT, beat.id());
    }

    public WeaponBeat weaponBeat() {
        return WeaponBeat.fromId(entityData.get(BEAT));
    }

    /** Ticks since the beat began. */
    public long beatAge(long now) {
        long held = entityData.get(HELD_AT);
        return (held != 0L ? held : now) - entityData.get(BEAT_START);
    }

    /** Whether it stands still in the middle of whatever it was doing, for a picture. See {@link Stillness}. */
    public boolean isHeldStill() {
        return entityData.get(HELD_AT) != 0L;
    }

    /** Whether no blow is under way. */
    public boolean isBeatOver(long now) {
        return weaponBeat() == WeaponBeat.NONE || weaponBeat().isOver(beatAge(now));
    }

    /** 0 clean to 1 covered in mud and ash. */
    public float mudLevel() {
        return entityData.get(MUD) / 100.0f;
    }

    public void setMudLevel(float level) {
        mud = Math.max(0.0f, Math.min(1.0f, level));
        entityData.set(MUD, (byte) Math.round(mud * 100.0f));
    }

    /** 0 to 3: seams of gold or copper where it was broken and mended. */
    public int stigmaFiligree() {
        return entityData.get(FILIGREE);
    }

    public void setStigmaFiligree(int level) {
        entityData.set(FILIGREE, (byte) Math.max(0, Math.min(3, level)));
    }

    // ---- One stitch at the hem ------------------------------------------------------------------------

    /** The color of the yarn a village has mended its cloak with, as RGB; 0 if none ever has. */
    public int hemStitchColor() {
        return entityData.get(HEM_STITCH);
    }

    /** Which village that was. Known to the server only, and 0 if there was none. */
    public long hemOrigin() {
        return hemStitchColor() == 0 ? 0L : hemOrigin;
    }

    /**
     * Somebody in this village has taken care of it, and of its cloak. The first stitch is the one that stays, whoever
     * it serves later and whatever flag that village flies by then.
     */
    public void mendHem(long settlement) {
        if (!level().isClientSide && settlement != 0L && hemStitchColor() == 0) {
            hemOrigin = settlement;
            entityData.set(HEM_STITCH, RealmAtlas.villageStitchColor(settlement));
            playSound(SoundEvents.WOOL_PLACE, 0.5f, 1.5f);
        }
    }

    /** It is asked to go there, or, for null, does not have to any more. */
    public void answerCall(BlockPos to) {
        calledTo = to;
        calledUntil = level().getGameTime() + CALL_LASTS;
    }

    BlockPos calledTo() {
        if (calledTo != null && level().getGameTime() >= calledUntil) {
            calledTo = null;
        }
        return calledTo;
    }

    // ---- The great banner -----------------------------------------------------------------------------

    /** It holds a great banner in both hands. */
    public boolean carriesBanner() {
        return entityData.get(BANNER) != NationId.NONE.id();
    }

    /** Whose colors these are. NONE if it carries no banner. */
    public NationId bannerNation() {
        return NationId.fromId(entityData.get(BANNER));
    }

    /** Ticks since it took hold of the banner. */
    public long bannerAge(long now) {
        long held = entityData.get(HELD_AT);
        return (held != 0L ? held : now) - entityData.get(BANNER_SINCE);
    }

    /** Known to the server only. */
    public UUID bannerId() {
        return banner;
    }

    /** Both hands are needed: the weapon goes to the back, the shield too. */
    public void stowArms() {
        if (stowed == null) {
            stowed = getMainHandItem().copy();
            stowedOff = getOffhandItem().copy();
            setShieldRaised(false);
            arm(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            arm(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    /** And back into the hands. */
    public void takeArms() {
        if (stowed != null && !carriesBanner()) {
            arm(EquipmentSlot.MAINHAND, stowed);
            arm(EquipmentSlot.OFFHAND, stowedOff);
            stowed = null;
            stowedOff = ItemStack.EMPTY;
        }
    }

    public boolean hasStowedArms() {
        return stowed != null;
    }

    /** Only for {@link BattleBannerEntity#giveTo} and for one that comes with its own: the book says so already. */
    void receiveBanner(UUID id, int count, NationId colors, long now) {
        stowArms();
        banner = id;
        bannerCount = count;
        entityData.set(BANNER_SINCE, now);
        entityData.set(BANNER, colors.id());
        arm(EquipmentSlot.MAINHAND, GreatBannerItem.of(colors));
        playSound(ModSounds.LEGION_BANNER_RAISE.get(), 1.5f, 1.0f);
    }

    /**
     * Lets go of the banner, dead or alive. It falls where they stand.
     *
     * @param yaw to which side
     * @return what falls, or null if it had none
     */
    public BattleBannerEntity dropBanner(float yaw) {
        if (banner == null || !(level() instanceof ServerLevel level)) {
            return null;
        }
        Allegiance a = getData(FluctlightAttachments.FLUCTLIGHT).allegiance;
        BattleBannerEntity fallen = BattleBannerEntity.slip(level, this, banner, bannerNation(),
                a.belongs() ? new UUID(a.groupMost, a.groupLeast) : null, yaw);
        forgetBanner();
        return fallen;
    }

    private void forgetBanner() {
        banner = null;
        entityData.set(BANNER, NationId.NONE.id());
        entityData.set(BANNER_SINCE, 0L);
        if (stowed == null) {
            arm(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        } else if (isAlive()) {
            takeArms();
        } else {
            arm(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // the dead reach for nothing
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && banner != null) {
            Vec3 from = source.getSourcePosition();
            float yaw = from == null || from.distanceToSqr(position()) < 1.0e-4 ? getYRot()
                    : (float) Math.toDegrees(Math.atan2(getZ() - from.z, getX() - from.x)) - 90.0f;
            dropBanner(yaw);
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        LegionConduct.report(this);
        if (level() instanceof ServerLevel level && banner != null && !BannerLedger.of(level).admit(banner, getUUID(), bannerCount)) {
            forgetBanner(); // somebody else has had it since this was written down
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && banner != null && level() instanceof ServerLevel level) {
            BannerLedger.of(level).retire(banner, getUUID()); // taken out of the world, and the banner with it
        }
        super.remove(reason);
    }

    // ---- For those who lead it ------------------------------------------------------------------------

    /** Hands it the arms of its class. Called when it is spawned; tests that skip the spawn rules call it themselves. */
    public void outfit() {
        outfitted = true;
        Item main = switch (legionClass) {
            case LAMPBEARER_LANCER -> isLanceSpent() ? ModItems.LAMPBEARER_LONGSWORD.get() : ModItems.LAMPBEARER_LANCE.get();
            case VIGIL_SHIELD -> ModItems.LAMPBEARER_LONGSWORD.get();
            case BELL_ARCHER -> Items.BOW;
            case OBSIDIAN_VANGUARD -> Items.IRON_SWORD;
            case IRONGATE_HALBERDIER -> ModItems.IRONGATE_HALBERD.get();
            case OBSIDIAN_CLEAVER -> ModItems.OBSIDIAN_CLEAVER.get();
            case SILENT_VOLLEY -> ModItems.SILENT_CROSSBOW.get();
            case STANDARD_BEARER -> homeland == NationId.ORDVARG ? Items.IRON_SWORD : ModItems.LAMPBEARER_LONGSWORD.get();
        };
        Item off = switch (legionClass) {
            case VIGIL_SHIELD -> ModItems.VIGIL_SHIELD.get();
            case OBSIDIAN_VANGUARD -> ModItems.OBSIDIAN_SHIELD.get();
            default -> Items.AIR;
        };
        if (stowed != null) {
            return; // has had its arms before, and they are on its back
        }
        arm(EquipmentSlot.MAINHAND, new ItemStack(main));
        arm(EquipmentSlot.OFFHAND, new ItemStack(off));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0f); // these arms are given, never looted
        }
        if (legionClass == LegionClass.STANDARD_BEARER && level() instanceof ServerLevel level) {
            UUID id = UUID.randomUUID();
            receiveBanner(id, BannerLedger.of(level).found(id, getUUID()), homeland, level.getGameTime() - BannerDuty.LIFT_TICKS);
        }
    }

    private void arm(EquipmentSlot slot, ItemStack stack) {
        setItemSlot(slot, stack);
        setDropChance(slot, 0.0f);
    }

    /** Puts a mounted soldier on a horse of its own, spawned right here. Null if it is none, or has one. */
    public WarhorseEntity summonSteed(ServerLevel level) {
        if (!legionClass.mounted() || isPassenger()) {
            return null;
        }
        WarhorseEntity horse = ModEntities.WHITE_WARHORSE.get().create(level);
        if (horse == null) {
            return null;
        }
        horse.moveTo(getX(), getY(), getZ(), getYRot(), 0.0f);
        horse.setYBodyRot(getYRot());
        horse.setYHeadRot(getYRot());
        horse.setNation(nation());
        EventHooks.finalizeMobSpawn(horse, level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.JOCKEY, null);
        if (!level.addFreshEntity(horse)) {
            return null;
        }
        // They have known each other for years, and time alone does not change that
        befriend(this, horse);
        befriend(horse, this);
        if (!startRiding(horse, true)) {
            horse.discard();
            return null;
        }
        return horse;
    }

    private static void befriend(Mob one, Mob other) {
        UUID id = other.getUUID();
        one.getData(FluctlightAttachments.FLUCTLIGHT)
                .forceSetLastingLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), BOND_OF_THE_PAIR);
    }

    public WarhorseEntity steed() {
        return getVehicle() instanceof WarhorseEntity horse ? horse : null;
    }

    /**
     * What the next blows do before armor, in half hearts, whatever the weapon says. 0, less than that or NaN means
     * the ordinary damage of the weapon again. Stays until it is set anew.
     */
    public void setBlowDamage(float damage) {
        blowDamage = damage > 0.0f ? damage : 0.0f;
    }

    /** Distance between the centers of two men at which its blow arrives with what it holds right now. */
    public double reach() {
        if (weaponBeat().isSweep() && isPassenger() && !isBeatOver(level().getGameTime())) {
            return CavalryCharge.SWEEP_REACH;
        }
        if (legionClass == LegionClass.LAMPBEARER_LANCER && isLanceSpent()) {
            return isPassenger() ? CavalryCharge.SWORD_REACH : LegionClass.VIGIL_SHIELD.reach();
        }
        return legionClass.reach();
    }

    // ---- Spawning and saving --------------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData group) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group);
        setLeftHanded(false); // a line of lances and shields has no room for a left-hander
        setNation(nation());
        outfit();
        if (level instanceof ServerLevel server) {
            summonSteed(server);
        }
        return result;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString(TAG_NATION, nation().key());
        tag.putBoolean(TAG_LANCE_SPENT, isLanceSpent());
        tag.putFloat(TAG_MUD, mud);
        tag.putBoolean(TAG_OUTFITTED, outfitted);
        if (banner != null) {
            tag.putUUID(TAG_BANNER, banner);
            tag.putInt(TAG_BANNER_COUNT, bannerCount);
            tag.putString(TAG_BANNER_NATION, bannerNation().key());
        }
        if (hemStitchColor() != 0) {
            tag.putInt(TAG_HEM_STITCH, hemStitchColor());
            tag.putLong(TAG_HEM_ORIGIN, hemOrigin);
        }
        if (calledTo != null) {
            tag.putLong(TAG_CALLED_TO, calledTo.asLong());
            tag.putLong(TAG_CALLED_UNTIL, calledUntil);
        }
        if (stowed != null) {
            tag.put(TAG_STOWED, stowed.saveOptional(registryAccess()));
            tag.put(TAG_STOWED_OFF, stowedOff.saveOptional(registryAccess()));
        }
    }

    /** Blows, braces and charges are not saved: it wakes up standing. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_NATION, Tag.TAG_STRING)) {
            entityData.set(NATION, NationId.fromKey(tag.getString(TAG_NATION)).id());
        }
        entityData.set(LANCE_SPENT, tag.getBoolean(TAG_LANCE_SPENT));
        setMudLevel(tag.getFloat(TAG_MUD));
        outfitted = tag.getBoolean(TAG_OUTFITTED);
        banner = tag.hasUUID(TAG_BANNER) ? tag.getUUID(TAG_BANNER) : null;
        bannerCount = tag.getInt(TAG_BANNER_COUNT);
        entityData.set(BANNER, (banner == null ? NationId.NONE : NationId.fromKey(tag.getString(TAG_BANNER_NATION))).id());
        entityData.set(HEM_STITCH, tag.getInt(TAG_HEM_STITCH) & 0xFFFFFF);
        hemOrigin = tag.getLong(TAG_HEM_ORIGIN);
        calledTo = tag.contains(TAG_CALLED_TO, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(TAG_CALLED_TO)) : null;
        calledUntil = tag.getLong(TAG_CALLED_UNTIL);
        if (tag.contains(TAG_STOWED, Tag.TAG_COMPOUND)) {
            stowed = ItemStack.parseOptional(registryAccess(), tag.getCompound(TAG_STOWED));
            stowedOff = ItemStack.parseOptional(registryAccess(), tag.getCompound(TAG_STOWED_OFF));
        } else {
            stowed = null;
            stowedOff = ItemStack.EMPTY;
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    @Override
    public void tick() {
        long held = entityData.get(HELD_AT);
        if (level().isClientSide) {
            if (held != 0L && isAlive()) {
                Stillness.holdPose(this);
                return;
            }
        } else if (Stillness.holds(this)) {
            if (held == 0L) {
                entityData.set(HELD_AT, level().getGameTime());
            }
            if (carriesBanner()) {
                WarBanners.report(this);
            }
            return;
        } else if (held != 0L) {
            long pause = level().getGameTime() - held;
            entityData.set(HELD_AT, 0L);
            entityData.set(BEAT_START, entityData.get(BEAT_START) + pause);
            entityData.set(BANNER_SINCE, entityData.get(BANNER_SINCE) + pause);
            LegionConduct conduct = LegionConduct.of(this);
            if (conduct != null) {
                conduct.postpone(pause);
            }
        }
        super.tick();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || Stillness.holds(this) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        long now = level().getGameTime();
        if (carriesBanner()) {
            WarBanners.report(this);
        }
        if (!settled) {
            settle(now);
        }
        if (shieldWanted != isShieldRaised()) {
            entityData.set(SHIELD_RAISED, shieldWanted && !isShieldBeaten());
        }
        if (now >= nextTargetCheckAt) {
            nextTargetCheckAt = now + TARGET_CHECK;
            reconsiderTarget();
        }
        if (now >= nextWeatheringAt) {
            nextWeatheringAt = now + Weathering.INTERVAL;
            double moved = Math.hypot(getX() - weatheredX, getZ() - weatheredZ);
            weatheredX = getX();
            weatheredZ = getZ();
            setMudLevel(Weathering.step(this, mud, moved, getTarget() != null));
            setStigmaFiligree(getData(FluctlightAttachments.FLUCTLIGHT).stigmaLevel);
        }
    }

    /** The first tick in a world. One that was summoned without the spawn rules gets its arms and papers now. */
    private void settle(long now) {
        settled = true;
        weatheredX = getX();
        weatheredZ = getZ();
        nextWeatheringAt = now + Math.floorMod(getId(), (int) Weathering.INTERVAL);
        nextTargetCheckAt = now + Math.floorMod(getId(), (int) TARGET_CHECK);
        setNation(nation());
        setStigmaFiligree(getData(FluctlightAttachments.FLUCTLIGHT).stigmaLevel);
        if (!outfitted && stowed == null && getMainHandItem().isEmpty() && getOffhandItem().isEmpty()) {
            outfit();
        }
        outfitted = true;
    }

    /** Peace is made, a friend is recognized, someone is long gone, or an offence was a while ago: it lets them be. */
    private void reconsiderTarget() {
        LivingEntity target = getTarget();
        if (target == null) {
            return;
        }
        RelationPolicy.Relation relation = RealmTreaties.relation(this, target);
        FluctlightState s = getData(FluctlightAttachments.FLUCTLIGHT);
        boolean forgiven = relation == RelationPolicy.Relation.NEUTRAL && s.command() == IntentCommand.VANILLA_DEFAULT
                && s.allegiance.stance != MoraleStance.AVENGING;
        if (!target.isAlive() || relation == RelationPolicy.Relation.FRIEND || relation == RelationPolicy.Relation.PROTECTED
                || forgiven || distanceToSqr(target) > GIVE_UP_SQ && !LegionConduct.isHeard(this, target)) {
            setTarget(null);
        }
    }

    /** The rider sits the way the horse goes; only the head is its own. */
    @Override
    public void rideTick() {
        super.rideTick();
        WarhorseEntity horse = steed();
        if (horse != null) {
            yBodyRot = horse.yBodyRot;
            if (!level().isClientSide) {
                setYRot(horse.getYRot());
            }
        }
    }

    // ---- Friend and foe -------------------------------------------------------------------------------

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target == this || !super.canAttack(target) || Comrades.onSameSide(nation(), target)) {
            return false;
        }
        RelationPolicy.Relation relation = RealmTreaties.relation(this, target);
        return relation != RelationPolicy.Relation.FRIEND && relation != RelationPolicy.Relation.PROTECTED;
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return Comrades.onSameSide(nation(), other) || super.isAlliedTo(other);
    }

    @Override
    protected void doPush(Entity other) {
        if (level().isClientSide || !Comrades.makeRoom(this, nation(), other)) {
            super.doPush(other);
        }
    }

    // ---- Blows ----------------------------------------------------------------------------------------

    /** From center to center, as the drill counts. From the saddle a blow also reaches down to the ground beside the horse. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double wide = target.getVehicle() == null ? target.getBbWidth() : Math.max(target.getBbWidth(), target.getVehicle().getBbWidth());
        double reach = reach() + Math.max(0.0, (wide - MAN_WIDE) * 0.5);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        if (dx * dx + dz * dz > reach * reach) {
            return false;
        }
        AABB them = target.getHitbox();
        return them.maxY >= getRootVehicle().getY() - 0.6 && them.minY <= getY() + getBbHeight() + 0.6;
    }

    /** Never called directly, see {@code FluctlightOverrideGoal.safeAttack}. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living && !canAttack(living)) {
            return false;
        }
        if (!isBeatOver(level().getGameTime())) {
            long blow = entityData.get(BEAT_START);
            if (blow != struckBlow) {
                struckBlow = blow;
                struck.clear();
            }
            if (!struck.add(target.getId())) {
                return false;
            }
        }
        return blowDamage > 0.0f ? strikeWith(target, blowDamage) : super.doHurtTarget(target);
    }

    /** As vanilla does it, only that the drill says how hard. */
    private boolean strikeWith(Entity target, float damage) {
        DamageSource source = damageSources().mobAttack(this);
        if (!(level() instanceof ServerLevel level)
                || !target.hurt(source, EnchantmentHelper.modifyDamage(level, getWeaponItem(), target, source, damage))) {
            return false;
        }
        float push = getKnockback(target, source);
        if (push > 0.0f && target instanceof LivingEntity living) {
            double yaw = Math.toRadians(getYRot());
            living.knockback(push * 0.5, Math.sin(yaw), -Math.cos(yaw));
        }
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        setLastHurtMob(target);
        playAttackSound();
        return true;
    }

    // ---- Guard ----------------------------------------------------------------------------------------

    /** Vanilla does the rest: whatever comes from the front hits the shield, and everyone hears it. */
    @Override
    public boolean isBlocking() {
        return super.isBlocking() || (isShieldRaised() && legionClass.carriesShield() && isAlive()
                && getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK));
    }

    @Override
    protected void blockUsingShield(LivingEntity attacker) {
        super.blockUsingShield(attacker);
        // Among soldiers the drill says what a broken guard means
        if (!(attacker instanceof RetainerEntity) && attacker.canDisableShield()) {
            shieldBeatenUntil = level().getGameTime() + SHIELD_BEATEN;
            entityData.set(SHIELD_RAISED, false);
            level().broadcastEntityEvent(this, EVENT_SHIELD_BEATEN);
        }
    }

    /** The butt of a braced halberd stands in the ground: nothing that comes from ahead moves it. */
    @Override
    public void knockback(double strength, double x, double z) {
        double yaw = Math.toRadians(yBodyRot);
        if (!CavalryCharge.isBracedAgainst(isBraceActive(), -Math.sin(yaw), Math.cos(yaw), x, z)) {
            super.knockback(strength, x, z);
        }
    }

    /** On one knee, for the front row of a volley: the second row shoots over it. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return pose == Pose.CROUCHING ? standing.scale(1.0f, KNEELING).withEyeHeight(standing.eyeHeight() * KNEELING) : standing;
    }

    // ---- Seen and heard -------------------------------------------------------------------------------

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = SEEN_FROM * Math.min(1.0, getViewScale());
        return distance < far * far;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    /** Plate armor, but on a man and not on a golem. */
    @Override
    public float getVoicePitch() {
        return 1.35f + (random.nextFloat() - random.nextFloat()) * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.12f, 1.2f + random.nextFloat() * 0.2f);
    }
}
