package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.HerdStyle;
import com.fluctlight.mc.core.social.SpeciesTemperament;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.fluctlight.mc.society.Ecology;
import com.fluctlight.mc.society.SocialLife;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The other animals of the Overworld: herds that scatter, herds that stand, small hunters and bears with cubs. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OverworldAnimalsGameTests {
    private static final long SETTLED = 60L;

    private static final List<EntityType<? extends Mob>> HERD_ANIMALS = List.of(EntityType.SHEEP, EntityType.COW,
            EntityType.MOOSHROOM, EntityType.PIG, EntityType.CHICKEN, EntityType.RABBIT, EntityType.HORSE, EntityType.DONKEY,
            EntityType.MULE, EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE, EntityType.LLAMA, EntityType.TRADER_LLAMA,
            EntityType.CAMEL, EntityType.GOAT, EntityType.PANDA, EntityType.SNIFFER, EntityType.ARMADILLO);
    private static final List<EntityType<? extends Mob>> HUNTERS = List.of(EntityType.WOLF, EntityType.FOX,
            EntityType.OCELOT, EntityType.CAT, EntityType.POLAR_BEAR);
    private static final Set<EntityType<?>> SCATTERING = Set.of(EntityType.CHICKEN, EntityType.RABBIT);
    private static final Set<EntityType<?>> FLOCKING = Set.of(EntityType.SHEEP, EntityType.PIG, EntityType.CAMEL,
            EntityType.SNIFFER, EntityType.ARMADILLO);
    private static final Set<EntityType<?>> LED_BY_A_BRAIN = Set.of(EntityType.CAMEL, EntityType.GOAT, EntityType.SNIFFER,
            EntityType.ARMADILLO);

    private OverworldAnimalsGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    private static MindDecision decision(Mob mob) {
        return Cortex.of(mob).decision();
    }

    private static boolean stands(Mob mob) {
        return decision(mob).reason == MindReason.STANDING_GROUND;
    }

    private static boolean isOneHerd(List<? extends Mob> herd) {
        var first = Arena.heart(herd.get(0)).allegiance;
        return first.belongs() && first.kind == CollectiveKind.HERD
                && herd.stream().allMatch(m -> Arena.heart(m).allegiance.sharesGroupWith(first));
    }

    private static String describe(Arena a, List<? extends Mob> all) {
        StringBuilder out = new StringBuilder("tick " + a.test.getTick());
        for (Mob m : all) {
            Vec3 p = a.test.relativeVec(m.position());
            FluctlightState s = Arena.heart(m);
            out.append(String.format("; %s%s (%.1f %.1f %.1f) hp %.1f hunger %.2f %s %s/%s%s", m.isBaby() ? "little " : "",
                    m.getType().toShortString(), p.x, p.y, p.z, m.getHealth(), s.hunger, s.allegiance.role,
                    decision(m).intent, decision(m).reason, m.isAlive() ? "" : " dead"));
        }
        return out.toString();
    }

    private static <T extends Mob> List<Mob> with(List<T> some, Mob... others) {
        List<Mob> all = new ArrayList<>(some);
        all.addAll(List.of(others));
        return all;
    }

    // ---- Who they are ---------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "land_animals", timeoutTicks = 100)
    public static void everyLandAnimalCanBeLed(GameTestHelper test) {
        Arena a = new Arena(test);
        List<EntityType<? extends Mob>> all = new ArrayList<>(HERD_ANIMALS);
        all.addAll(HUNTERS);
        for (EntityType<? extends Mob> type : all) {
            Mob mob = type.create(a.level);
            String name = type.toShortString();
            test.assertTrue(mob != null && Cortex.canLead(mob), name + " cannot be led");
            test.assertTrue(mob.getNavigation().getClass() == GroundPathNavigation.class, name + " finds its way differently");
            test.assertValueEqual(BodyController.of(mob).isBrainDriven(), LED_BY_A_BRAIN.contains(type), name + " led by a brain");
            boolean herding = HERD_ANIMALS.contains(type);
            test.assertValueEqual(Ecology.kindOf(mob), herding ? CollectiveKind.HERD : CollectiveKind.PACK, name + " kind");
            test.assertValueEqual(Ecology.isWildHunter(mob), !herding, name + " hunts");
            if (herding) {
                test.assertValueEqual(Ecology.herdStyleOf(mob), SCATTERING.contains(type) ? HerdStyle.SCATTER
                        : (FLOCKING.contains(type) ? HerdStyle.FLOCK : HerdStyle.STALWART), name + " style");
            }
            test.assertTrue(SpeciesTemperament.of(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath()) != null,
                    name + " has no character");
        }
        a.done();
    }

    @GameTest(template = Arena.TEMPLATE, batch = "land_who_eats_whom", timeoutTicks = 100)
    public static void everyHunterHasItsOwnPrey(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob wolf = EntityType.WOLF.create(a.level);
        Mob fox = EntityType.FOX.create(a.level);
        Mob ocelot = EntityType.OCELOT.create(a.level);
        var cat = EntityType.CAT.create(a.level);
        Mob bear = EntityType.POLAR_BEAR.create(a.level);
        for (EntityType<? extends Mob> type : HERD_ANIMALS) {
            Mob prey = type.create(a.level);
            boolean small = SCATTERING.contains(type);
            String name = type.toShortString();
            test.assertValueEqual(Ecology.isPredatorOf(wolf, prey), type == EntityType.SHEEP || type == EntityType.RABBIT, "wolf eats " + name);
            test.assertValueEqual(Ecology.isPredatorOf(fox, prey), small, "fox eats " + name);
            test.assertValueEqual(Ecology.isPredatorOf(ocelot, prey), small, "ocelot eats " + name);
            test.assertValueEqual(Ecology.isPredatorOf(cat, prey), small, "cat eats " + name);
            test.assertValueEqual(Ecology.isPredatorOf(bear, prey), type == EntityType.RABBIT, "bear eats " + name);
        }
        test.assertTrue(Ecology.isPredatorOf(wolf, fox) && Ecology.isPredatorOf(bear, fox), "nobody eats foxes");
        cat.setTame(true, false);
        bear.setBaby(true);
        test.assertFalse(Ecology.isWildHunter(cat), "a pet hunts");
        test.assertFalse(Ecology.isWildHunter(bear), "a cub hunts");
        a.done();
    }

    @GameTest(template = Arena.TEMPLATE, batch = "land_sync", timeoutTicks = 100)
    public static void socialReadoutSurvivesTheWire(GameTestHelper test) {
        Arena a = new Arena(test);
        for (byte[] social : new byte[][]{{-1, -1, -1, -1}, {0, 1, -1, -1}, {1, 4, -1, 62}, {2, 0, 2, -1}, {1, 6, -1, 100}}) {
            var sent = new FluctlightSyncPayload(7, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 3, (short) 2, (byte) 1, (byte) 0, (byte) 0,
                    (byte) 0, (byte) 0, true, List.of(new FluctlightSyncPayload.LinkEntry(4, 0.5f, 0.6f)),
                    List.of(new FluctlightSyncPayload.FactEntry((byte) 1, 9, "Dolly")), social[0], social[1], social[2], social[3]);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), a.level.registryAccess(), ConnectionType.NEOFORGE);
            FluctlightSyncPayload.STREAM_CODEC.encode(buf, sent);
            test.assertValueEqual(FluctlightSyncPayload.STREAM_CODEC.decode(buf), sent, "payload");
            test.assertValueEqual(buf.readableBytes(), 0, "bytes left over");
            buf.release();
        }
        var old = new FluctlightSyncPayload(7, 0f, 0f, 0f, 0f, 0f, -1, (short) 0, (byte) 0, (byte) 0, (byte) 0, List.of());
        test.assertTrue(old.groupKindId() == -1 && old.roleId() == -1 && old.stanceId() == -1 && old.hungerPct() == -1,
                "an old caller tells of a group");
        a.done();
    }

    // ---- Those that stand -----------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "land_cows", timeoutTicks = 700)
    public static void cowHerdFormsAndStalwartDefendsCalf(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        Cow bold = a.mob(EntityType.COW, 10.5, 10.5);
        Cow timid = a.mob(EntityType.COW, 12.5, 12.5);
        Arena.heart(timid).initTemperament(0.20f, 0.4f, 0.2f, 0.5f);
        Cow calf = a.mob(EntityType.COW, 11.5, 11.5);
        calf.setBaby(true);
        List<Cow> herd = List.of(bold, timid, calf);
        Wolf[] wolf = new Wolf[1];
        boolean[] stood = new boolean[1];
        boolean[] droveBack = new boolean[1];
        a.eachTick(() -> {
            if (wolf[0] == null) {
                if (test.getTick() >= SETTLED && isOneHerd(herd) && bold.distanceTo(calf) < 6.0f) {
                    Vec3 c = test.relativeVec(calf.position());
                    wolf[0] = a.mob(EntityType.WOLF, c.x > 10.0 ? c.x - 6.0 : c.x + 6.0, c.z);
                    Arena.heart(wolf[0]).hunger = 0.0f;
                    wolf[0].setTarget(calf);
                }
                test.assertFalse(stands(bold), "stands against nobody: " + describe(a, herd));
                return;
            }
            test.assertFalse(stands(timid), "a timid cow stands: " + describe(a, with(herd, wolf[0])));
            test.assertTrue(calf.isAlive(), "the calf died: " + describe(a, with(herd, wolf[0])));
            stood[0] |= stands(bold);
            droveBack[0] |= stood[0] && (wolf[0].getLastHurtByMob() == bold
                    || (stands(bold) && decision(bold).engage && bold.isWithinMeleeAttackRange(wolf[0]) && wolf[0].hurtMarked));
        });
        a.doneWhen(() -> stood[0] && droveBack[0], () -> "wolf " + (wolf[0] != null) + ", stood " + stood[0] + ", drove back "
                + droveBack[0] + ", " + describe(a, wolf[0] == null ? herd : with(herd, wolf[0])));
    }

    /** The people around are no enemies of a herd, not even one who strikes. */
    @GameTest(template = Arena.TEMPLATE, batch = "land_cows_people", timeoutTicks = 300)
    public static void cowsNeverTurnOnPeople(GameTestHelper test) {
        Arena a = new Arena(test);
        List<Cow> herd = List.of(a.mob(EntityType.COW, 10.5, 10.5), a.mob(EntityType.COW, 12.5, 12.5), a.mob(EntityType.COW, 10.5, 13.5));
        var player = a.level.players().get(0);
        boolean[] struck = new boolean[1];
        a.eachTick(() -> {
            if (!struck[0] && test.getTick() >= SETTLED && isOneHerd(herd)) {
                struck[0] = herd.get(0).hurt(a.level.damageSources().playerAttack(player), 1.0f);
            }
            for (Cow cow : herd) {
                test.assertTrue(!stands(cow) && !decision(cow).engage, "goes for a person: " + describe(a, herd));
            }
        });
        test.runAtTickTime(290L, () -> {
            test.assertTrue(struck[0], "nobody was struck: " + describe(a, herd));
            a.done();
        });
    }

    // ---- Those that scatter ---------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "land_chickens", timeoutTicks = 500)
    public static void chickenHerdScattersOnDanger(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        List<Chicken> herd = List.of(a.mob(EntityType.CHICKEN, 9.5, 9.5), a.mob(EntityType.CHICKEN, 11.5, 9.5),
                a.mob(EntityType.CHICKEN, 9.5, 11.5), a.mob(EntityType.CHICKEN, 11.5, 11.5));
        Mob[] fox = new Mob[1];
        double[] before = new double[herd.size()];
        boolean[] ran = new boolean[herd.size()];
        a.eachTick(() -> {
            if (fox[0] == null) {
                if (test.getTick() >= SETTLED && isOneHerd(herd)) {
                    Vec3 c = test.relativeVec(herd.get(0).position());
                    fox[0] = a.dummy(EntityType.FOX, c.x > 10.0 ? c.x - 2.5 : c.x + 2.5, c.z);
                    for (int i = 0; i < before.length; i++) {
                        before[i] = herd.get(i).distanceTo(fox[0]);
                    }
                }
                return;
            }
            for (int i = 0; i < before.length; i++) {
                Chicken hen = herd.get(i);
                test.assertFalse(decision(hen).reason == MindReason.SHEPHERDING || stands(hen), "a brave hen: " + describe(a, herd));
                ran[i] |= SocialLife.of(hen).isAlarmed(a.level.getGameTime()) && decision(hen).intent == MindIntent.RETREAT;
            }
        });
        a.doneWhen(() -> {
            if (fox[0] == null || !ran[0]) {
                return false;
            }
            int away = 0;
            for (int i = 0; i < before.length; i++) {
                double d = herd.get(i).distanceTo(fox[0]);
                away += d >= 7.0 && (ran[i] || before[i] >= 7.0) ? 1 : 0;
            }
            return away == before.length;
        }, () -> "fox " + (fox[0] != null) + ", ran " + java.util.Arrays.toString(ran) + ", "
                + describe(a, fox[0] == null ? herd : with(herd, fox[0])));
    }

    // ---- Small hunters --------------------------------------------------------------------------------

    /** Closed on all sides, without a gate. */
    private static void fence(GameTestHelper test, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean side = x == x0 || x == x1;
                boolean end = z == z0 || z == z1;
                if (side || end) {
                    test.setBlock(new BlockPos(x, Arena.GROUND, z), Blocks.OAK_FENCE.defaultBlockState()
                            .setValue(FenceBlock.WEST, end && x > x0).setValue(FenceBlock.EAST, end && x < x1)
                            .setValue(FenceBlock.NORTH, side && z > z0).setValue(FenceBlock.SOUTH, side && z < z1));
                }
            }
        }
    }

    @GameTest(template = Arena.TEMPLATE, batch = "land_fox", timeoutTicks = 1400)
    public static void hungryFoxHuntsWildChickenAndSparesProtected(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1400L;
        fence(test, 5, 14, 9, 18);
        Fox fox = a.mob(EntityType.FOX, 4.5, 8.5);
        Arena.heart(fox).hunger = 0.10f;
        Chicken named = a.mob(EntityType.CHICKEN, 8.5, 8.5);
        named.setCustomName(Component.literal("Henrietta"));
        List<Chicken> kept = List.of(named, a.mob(EntityType.CHICKEN, 6.8, 16.5), a.mob(EntityType.CHICKEN, 8.2, 16.5));
        List<Chicken> free = List.of(a.mob(EntityType.CHICKEN, 13.5, 7.5), a.mob(EntityType.CHICKEN, 15.5, 9.5),
                a.mob(EntityType.CHICKEN, 13.5, 11.5), a.mob(EntityType.CHICKEN, 16.5, 12.5));
        List<Mob> all = with(free, fox);
        all.addAll(kept);
        boolean[] hungry = new boolean[1];
        long[] killedAt = {-1L};
        a.doneWhen(() -> {
            for (Chicken hen : kept) {
                test.assertTrue(hen.isAlive() && !Arena.isHurt(hen), "a protected hen was hurt: " + describe(a, all));
            }
            long dead = free.stream().filter(c -> !c.isAlive()).count();
            test.assertTrue(dead <= 1L, dead + " hens died: " + describe(a, all));
            if (!hungry[0]) {
                test.assertTrue(dead == 0L && decision(fox).intent != MindIntent.HUNT, "hunts on a full stomach: " + describe(a, all));
                if (test.getTick() >= 100L) {
                    hungry[0] = true;
                    Arena.heart(fox).hunger = 0.80f;
                }
                return false;
            }
            if (dead == 0L) {
                return false;
            }
            if (killedAt[0] < 0L) {
                killedAt[0] = test.getTick();
            }
            test.assertTrue(Arena.heart(fox).hunger < 0.05f, "went away hungry: " + describe(a, all));
            test.assertFalse(decision(fox).intent == MindIntent.HUNT && test.getTick() > killedAt[0] + 20L, "hunts on: " + describe(a, all));
            return test.getTick() >= killedAt[0] + 200L;
        }, () -> "hungry " + hungry[0] + ", killed at " + killedAt[0] + ", " + describe(a, all));
    }

    // ---- Bears ----------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "land_bear", timeoutTicks = 500)
    public static void polarBearGuardsCub(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        PolarBear bear = a.mob(EntityType.POLAR_BEAR, 12.5, 10.5);
        PolarBear cub = a.mob(EntityType.POLAR_BEAR, 10.5, 10.5);
        cub.setBaby(true);
        Arena.heart(bear).hunger = 0.0f;
        Wolf[] wolf = new Wolf[1];
        boolean[] stood = new boolean[1];
        a.eachTick(() -> {
            if (wolf[0] == null) {
                if (test.getTick() >= SETTLED && bear.distanceTo(cub) < 6.0f) {
                    Vec3 c = test.relativeVec(cub.position());
                    wolf[0] = a.mob(EntityType.WOLF, c.x > 10.0 ? c.x - 6.0 : c.x + 6.0, c.z);
                    Arena.heart(wolf[0]).hunger = 0.0f;
                    wolf[0].setTarget(cub);
                }
                return;
            }
            stood[0] |= stands(bear);
            test.assertTrue(cub.isAlive(), "the cub died: " + describe(a, List.of(bear, cub, wolf[0])));
        });
        a.doneWhen(() -> wolf[0] != null && stood[0] && wolf[0].getLastHurtByMob() == bear, () -> "stood " + stood[0] + ", "
                + describe(a, wolf[0] == null ? List.of(bear, cub) : List.of(bear, cub, wolf[0])));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "land_bear_warns", timeoutTicks = 500)
    public static void polarBearWarnsBeforeItCharges(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        PolarBear cub = a.dummy(EntityType.POLAR_BEAR, 14.5, 10.5);
        cub.setBaby(true);
        PolarBear bear = a.mob(EntityType.POLAR_BEAR, 14.5, 12.5);
        Arena.heart(bear).hunger = 0.0f;
        Zombie zombie = a.dummy(EntityType.ZOMBIE, 7.0, 10.5); // 7.5 blocks from the cub
        long[] warnedAt = {-1L};
        boolean[] pushed = new boolean[1];
        a.eachTick(() -> {
            if (warnedAt[0] < 0L) {
                test.assertFalse(decision(bear).engage, "charges without a warning: " + describe(a, List.of(bear, cub, zombie)));
                if (decision(bear).warns && bear.isStanding()) {
                    warnedAt[0] = test.getTick();
                }
            } else if (test.getTick() == warnedAt[0] + 20L) {
                Vec3 near = a.at(11.0, Arena.GROUND, 10.5);
                zombie.moveTo(near.x, near.y, near.z);
            }
            pushed[0] |= warnedAt[0] >= 0L && stands(bear) && decision(bear).gentle && zombie.getDeltaMovement().horizontalDistance() > 0.3;
        });
        a.doneWhen(() -> pushed[0] && !bear.isStanding(), () -> "warned at " + warnedAt[0] + ", pushed " + pushed[0] + ", rears "
                + bear.isStanding() + ", " + describe(a, List.of(bear, cub, zombie)));
    }

    /** A wide body ends its way a bit short of its goal: it still has to get within reach of one who does not move. */
    @GameTest(template = Arena.TEMPLATE, batch = "land_bear_reach", timeoutTicks = 1000)
    public static void polarBearReachesOneThatHoldsStill(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1000L;
        double[][] spots = {{11.0, 10.5}, {11.5, 13.2}, {14.5, 14.0}, {17.3, 12.0}, {17.9, 9.0}, {14.2, 7.1}, {11.3, 8.4}, {10.0, 11.6}};
        PolarBear cub = a.dummy(EntityType.POLAR_BEAR, 14.5, 10.5);
        cub.setBaby(true);
        PolarBear bear = a.mob(EntityType.POLAR_BEAR, 14.5, 12.5);
        Arena.heart(bear).hunger = 0.0f;
        Zombie zombie = a.dummy(EntityType.ZOMBIE, spots[0][0], spots[0][1]);
        int[] reached = new int[1];
        long[] since = new long[1];
        a.eachTick(() -> {
            if (reached[0] >= spots.length) {
                return;
            }
            if (zombie.getDeltaMovement().horizontalDistance() > 0.3) {
                since[0] = test.getTick();
                if (++reached[0] < spots.length) {
                    Vec3 next = a.at(spots[reached[0]][0], Arena.GROUND, spots[reached[0]][1]);
                    zombie.moveTo(next.x, next.y, next.z);
                    zombie.setDeltaMovement(Vec3.ZERO);
                }
            }
            test.assertTrue(test.getTick() - since[0] <= 120L, "never reaches spot " + reached[0] + ": "
                    + describe(a, List.of(bear, cub, zombie)));
        });
        a.doneWhen(() -> reached[0] >= spots.length, () -> "reached " + reached[0] + ", " + describe(a, List.of(bear, cub, zombie)));
    }
}
