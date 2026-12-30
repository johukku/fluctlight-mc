package com.fluctlight.mc.society;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightConfig.CortexMode;
import com.fluctlight.mc.FluctlightConfig.WarScale;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.HerdStyle;
import com.fluctlight.mc.core.social.PreyRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Who lives in which kind of group, who eats whom, and who belongs to people. Species come from entity type tags, so
 * a data pack can add its own.
 */
public final class Ecology {
    public static final TagKey<EntityType<?>> HERDING = tag("herding");
    public static final TagKey<EntityType<?>> PACK_HUNTERS = tag("pack_hunters");
    public static final TagKey<EntityType<?>> PACK_PREY = tag("pack_prey");
    /** Herds that run apart, and herds whose bold ones stand their ground. The others run together. */
    public static final TagKey<EntityType<?>> HERD_SCATTER = tag("herd_scatter");
    public static final TagKey<EntityType<?>> HERD_STALWART = tag("herd_stalwart");
    public static final TagKey<EntityType<?>> SMALL_HUNTERS = tag("small_hunters");
    public static final TagKey<EntityType<?>> SMALL_PREY = tag("small_prey");
    public static final TagKey<EntityType<?>> TERRITORIAL_HUNTERS = tag("territorial_hunters");
    public static final TagKey<EntityType<?>> POLAR_PREY = tag("polar_prey");
    public static final TagKey<EntityType<?>> SQUAD_MEMBERS = tag("squad_members");
    /** Those the others follow even without a banner, and those who go first. */
    public static final TagKey<EntityType<?>> SQUAD_OFFICERS = tag("squad_officers");
    public static final TagKey<EntityType<?>> SQUAD_VANGUARD = tag("squad_vanguard");
    /** Not a group: whoever of these is near answers a cry. */
    public static final TagKey<EntityType<?>> VILLAGE_FOLK = tag("village_folk");
    public static final TagKey<EntityType<?>> VILLAGE_GUARDIANS = tag("village_guardians");
    /** No groups either: whoever of these is near when one of them finds someone, see {@link MonsterConduct}. */
    public static final TagKey<EntityType<?>> HORDE_MEMBERS = tag("horde_members");
    public static final TagKey<EntityType<?>> ARCHER_SQUAD = tag("archer_squad");
    public static final TagKey<EntityType<?>> AMBUSH_HUNTERS = tag("ambush_hunters");
    /** Those who are led by wings and fins of their own, see {@link WildConduct}. */
    public static final TagKey<EntityType<?>> SKY_FLIERS = tag("sky_fliers");
    public static final TagKey<EntityType<?>> WATER_SCHOOL = tag("water_school");
    public static final TagKey<EntityType<?>> WATER_CEPHALOPODS = tag("water_cephalopods");
    public static final TagKey<EntityType<?>> WATER_GUARDIANS = tag("water_guardians");
    public static final TagKey<EntityType<?>> AQUATIC_HUNTERS = tag("aquatic_hunters");

    /** Larger than this, and it is a landscape, not a pasture. */
    private static final int PASTURE = 1024;
    /** A stable may have solid walls, as long as it has a door. */
    private static final int STABLE = 256;
    private static final int REACH = 40;
    private static final int SPAN = 2 * REACH + 1;
    private static final int[] QUEUE = new int[PASTURE + 4];
    private static final int[] HEIGHT = new int[PASTURE + 4];
    private static final int[] VISITED = new int[SPAN * SPAN];
    private static int visit;

    private Ecology() {
    }

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, name));
    }

    /** The kind of group this one could belong to now, or null. Pets belong to their people. */
    public static CollectiveKind kindOf(Mob mob) {
        EntityType<?> type = mob.getType();
        if (type.is(SQUAD_MEMBERS)) {
            return FluctlightConfig.warScale() == WarScale.OFF || (mob instanceof Raider r && r.hasActiveRaid())
                    ? null : CollectiveKind.SQUAD;
        }
        if (FluctlightConfig.cortexMode() != CortexMode.REPLACE) {
            return null;
        }
        if (type.is(HERDING)) {
            return CollectiveKind.HERD;
        }
        return isWildHunter(mob) ? CollectiveKind.PACK : null;
    }

    public static boolean isWildHunter(Entity e) {
        EntityType<?> type = e.getType();
        if (type.is(TERRITORIAL_HUNTERS)) {
            return e instanceof LivingEntity living && !living.isBaby();
        }
        // Foxes and ocelots may trust someone, but they are nobody's pets
        return (type.is(PACK_HUNTERS) || type.is(SMALL_HUNTERS)) && !(e instanceof TamableAnimal pet && pet.isTame());
    }

    public static boolean isPrey(Entity e) {
        EntityType<?> type = e.getType();
        return type.is(PACK_PREY) || type.is(SMALL_PREY) || type.is(POLAR_PREY);
    }

    /** Whether this one hunts animals of that kind when it is hungry. */
    public static boolean isPredatorOf(Entity hunter, Entity prey) {
        EntityType<?> h = hunter.getType();
        EntityType<?> p = prey.getType();
        return h != p && ((p.is(PACK_PREY) && h.is(PACK_HUNTERS)) || (p.is(SMALL_PREY) && h.is(SMALL_HUNTERS))
                || (p.is(POLAR_PREY) && h.is(TERRITORIAL_HUNTERS))) && isWildHunter(hunter);
    }

    /** How a herd of this kind meets danger. */
    public static HerdStyle herdStyleOf(Mob mob) {
        EntityType<?> type = mob.getType();
        return type.is(HERD_SCATTER) ? HerdStyle.SCATTER : (type.is(HERD_STALWART) ? HerdStyle.STALWART : HerdStyle.FLOCK);
    }

    public static boolean isMenaceToVillage(Mob mob) {
        return VillageLife.isMenace(mob);
    }

    public static boolean isOfVillage(Entity e) {
        return e.getType().is(VILLAGE_FOLK) || e.getType().is(VILLAGE_GUARDIANS);
    }

    /** Whether those two belong to the same village as far as the one who guards it is concerned. */
    public static boolean isWardOf(Entity guardian, Entity other) {
        return guardian.getType().is(VILLAGE_GUARDIANS) && isOfVillage(other);
    }

    /** Whether those two are of the same horde or the same line of archers. A skeleton owes nothing to a zombie. */
    public static boolean fightsBeside(Entity one, Entity other) {
        EntityType<?> a = one.getType();
        EntityType<?> b = other.getType();
        return (a.is(HORDE_MEMBERS) && b.is(HORDE_MEMBERS) || a.is(ARCHER_SQUAD) && b.is(ARCHER_SQUAD))
                && FluctlightConfig.warScale() != WarScale.OFF;
    }

    /** Whether those of this kind go for hatchlings of turtles. */
    static boolean isHatchlingHunter(Entity e) {
        EntityType<?> type = e.getType();
        return type == EntityType.ZOMBIE || type == EntityType.HUSK || type == EntityType.DROWNED
                || type == EntityType.FOX || type == EntityType.WOLF && !(e instanceof TamableAnimal pet && pet.isTame());
    }

    /** Whether this one is an enemy of all who live in the water. */
    static boolean isSeaMonster(Entity e) {
        return e.getType() == EntityType.DROWNED || e.getType().is(WATER_GUARDIANS);
    }

    static boolean isTerritorial(Mob mob) {
        return mob.getType().is(TERRITORIAL_HUNTERS);
    }

    /** Whether this one is of a kind, and an age, to stand up for its own against others. */
    public static boolean defendsKin(Entity e) {
        return e instanceof Mob mob && !mob.isBaby()
                && (isTerritorial(mob) || (mob.getType().is(HERDING) && herdStyleOf(mob) == HerdStyle.STALWART));
    }

    // ---- Who is no prey -------------------------------------------------------------------------------

    /**
     * What can be told about an animal without looking for its fence.
     *
     * @param around everyone near the hunter
     */
    static void describe(Mob hunter, LivingEntity animal, List<LivingEntity> around, PreyRules.Candidate out) {
        out.clear();
        out.named = animal.hasCustomName();
        out.leashed = animal instanceof Mob m && m.isLeashed();
        out.ridden = animal.isVehicle() || animal.isPassenger();
        out.tame = animal instanceof TamableAnimal pet && pet.isTame();
        out.breeding = animal instanceof Animal a && (a.isInLove() || a.getAge() > 0);
        out.young = animal.isBaby();
        out.hpShare = animal.getHealth() / Math.max(1.0f, animal.getMaxHealth());
        out.distance = hunter.distanceTo(animal);
        out.adultsAround = animal.isBaby() ? 0 : 1;
        double nearest = 16.0;
        for (int i = 0; i < around.size(); i++) {
            LivingEntity other = around.get(i);
            if (other != animal && other.getType() == animal.getType() && other.isAlive()) {
                nearest = Math.min(nearest, other.distanceTo(animal));
                out.adultsAround += other.isBaby() ? 0 : 1;
            }
        }
        out.isolation = nearest;
    }

    /**
     * Whether someone keeps this animal: the ground it can walk on is small and closed off by fences, walls and
     * gates, or is a small room with a door. Looks at up to {@link #PASTURE} blocks, so ask rarely.
     */
    static boolean isFencedIn(ServerLevel level, LivingEntity animal) {
        if (++visit == Integer.MAX_VALUE) {
            java.util.Arrays.fill(VISITED, 0);
            visit = 1;
        }
        BlockPos origin = animal.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int head = 0;
        int tail = 0;
        QUEUE[tail] = REACH * SPAN + REACH;
        HEIGHT[tail++] = origin.getY();
        VISITED[REACH * SPAN + REACH] = visit;
        int fence = 0;
        int boundary = 0;
        boolean gate = false;
        while (head < tail) {
            int cell = QUEUE[head];
            int y = HEIGHT[head++];
            int cx = cell % SPAN;
            int cz = cell / SPAN;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int nx = cx + dir.getStepX();
                int nz = cz + dir.getStepZ();
                if (nx < 0 || nz < 0 || nx >= SPAN || nz >= SPAN) {
                    return false;
                }
                int next = nz * SPAN + nx;
                if (VISITED[next] == visit) {
                    continue;
                }
                pos.set(origin.getX() + nx - REACH, y, origin.getZ() + nz - REACH);
                if (!level.hasChunkAt(pos)) {
                    return false;
                }
                int step = stepTo(level, pos, y);
                if (step == Integer.MIN_VALUE) {
                    // Not marked as visited: a wall seen from two sides is a long wall
                    boundary++;
                    boolean fenced = false;
                    // A fence may stand on a curb, and a carpet or snow lifts whoever stands on it
                    for (int h = y - 1; h <= y + 1; h++) {
                        BlockState barrier = level.getBlockState(pos.setY(h));
                        gate |= isGate(barrier);
                        fenced |= isGate(barrier) || isFence(barrier);
                    }
                    fence += fenced ? 1 : 0;
                    continue;
                }
                VISITED[next] = visit;
                if (tail >= PASTURE) {
                    return false;
                }
                QUEUE[tail] = next;
                HEIGHT[tail++] = step;
            }
        }
        return fence * 3 >= boundary && fence > 0 || (gate && tail <= STABLE);
    }

    /** Feet height after a step onto this column, or MIN_VALUE if there is no way: walls, fences, deep drops. */
    private static int stepTo(ServerLevel level, BlockPos.MutableBlockPos pos, int y) {
        BlockState here = level.getBlockState(pos.setY(y));
        if (isFence(here) || isGate(here)) {
            return Integer.MIN_VALUE;
        }
        if (isFree(level, pos.setY(y))) {
            for (int drop = 0; drop <= 3; drop++) {
                if (!isFree(level, pos.setY(y - drop - 1))) {
                    BlockState below = level.getBlockState(pos);
                    // The top of a fence is not a floor one steps down to
                    return isFence(below) || isGate(below) ? Integer.MIN_VALUE : y - drop;
                }
            }
            return Integer.MIN_VALUE;
        }
        return isFree(level, pos.setY(y + 1)) && isFree(level, pos.setY(y + 2)) ? y + 1 : Integer.MIN_VALUE;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static boolean isFence(BlockState state) {
        return state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.getBlock() instanceof IronBarsBlock;
    }

    /** Open or closed: whoever built it keeps something behind it. */
    private static boolean isGate(BlockState state) {
        return state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.DOORS);
    }

    // ---- The lie of the land --------------------------------------------------------------------------

    /** A place one can only pass in one direction: a gap in a wall, a doorway, a gate. */
    static boolean isGap(ServerLevel level, BlockPos at) {
        if (!isFree(level, at)) {
            return false;
        }
        boolean west = !isFree(level, at.west());
        boolean east = !isFree(level, at.east());
        boolean north = !isFree(level, at.north());
        boolean south = !isFree(level, at.south());
        return (west && east && !north && !south) || (north && south && !west && !east);
    }

    static int worldId(ServerLevel level) {
        return level.dimension().location().hashCode();
    }
}
