package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.ai.body.RidingDirector;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.core.mind.Backline;
import com.fluctlight.mc.core.mind.DyadAct;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.society.SocialLife;
import com.fluctlight.mc.society.SocietyDirector;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Villages and those who raid them. Whoever draws blood is mostly a husk that only stands there: neither illagers nor
 * llamas have anything against one, so whatever they do to it comes from what they saw.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageAndIllagersGameTests {
    private static final double MIDDLE = 10.5;

    private VillageAndIllagersGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    private static Allegiance allegiance(Mob mob) {
        return Arena.heart(mob).allegiance;
    }

    private static boolean follows(Mob follower, LivingEntity leader) {
        UUID id = leader.getUUID();
        Allegiance a = allegiance(follower);
        return a.isCommander(id.getMostSignificantBits(), id.getLeastSignificantBits()) && !a.commanderLost;
    }

    /** Everyone is in the squad of this leader and knows them. */
    private static boolean isSquad(Mob leader, Mob... others) {
        Allegiance lead = allegiance(leader);
        if (!lead.belongs() || lead.role != CollectiveRole.LEADER) {
            return false;
        }
        for (Mob m : others) {
            if (!allegiance(m).sharesGroupWith(lead) || !follows(m, leader)) {
                return false;
            }
        }
        return true;
    }

    private static Pillager armed(Pillager pillager) {
        pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        return pillager;
    }

    private static Vindicator armed(Vindicator vindicator) {
        vindicator.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        return vindicator;
    }

    private static void put(Arena a, Mob mob, double x, double y, double z) {
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.moveTo(a.at(x, y, z));
    }

    private static String describe(Arena a, Entity... all) {
        StringBuilder out = new StringBuilder("tick " + a.test.getTick());
        for (Entity e : all) {
            if (!(e instanceof Mob m)) {
                continue;
            }
            Vec3 p = a.test.relativeVec(m.position());
            FluctlightState s = Arena.heart(m);
            Allegiance g = s.allegiance;
            var d = Cortex.of(m).decision();
            out.append(String.format("; %s (%.1f %.1f %.1f) hp %.1f x %.2f %s %s/%s%s mind %s/%s target %s%s", m.getType().toShortString(),
                    p.x, p.y, p.z, m.getHealth(), s.x, s.command(), g.belongs() ? "group " + (g.groupMost & 0xFFFFL) : "alone",
                    g.role, "/" + g.stance, d.intent, d.reason,
                    m.getTarget() == null ? "none" : m.getTarget().getType().toShortString(), m.isAlive() ? "" : " dead"));
        }
        return out.toString();
    }

    // ---- Illager squads -------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "illager_mixed_squad", timeoutTicks = 400)
    public static void mixedIllagerSquadFormsUnderEvokerAndAssignsRoles(GameTestHelper test) {
        Arena a = new Arena(test);
        Evoker evoker = a.mob(EntityType.EVOKER, MIDDLE, MIDDLE);
        Vindicator vindicator = armed(a.mob(EntityType.VINDICATOR, 7.5, 8.5));
        Pillager pillager = armed(a.mob(EntityType.PILLAGER, 13.5, 8.5));
        Witch witch = a.mob(EntityType.WITCH, 10.5, 14.5);
        a.doneWhen(() -> {
            if (!isSquad(evoker, vindicator, pillager, witch)) {
                return false;
            }
            Collective group = SocietyDirector.of(a.level).groupOf(Arena.heart(evoker));
            test.assertTrue(group != null && group.kind == CollectiveKind.SQUAD, "no squad: " + describe(a, evoker));
            test.assertValueEqual(group.size(), 4, "members");
            test.assertValueEqual(allegiance(vindicator).role, CollectiveRole.VANGUARD, "role of the vindicator");
            test.assertValueEqual(allegiance(pillager).role, CollectiveRole.SKIRMISHER, "role of the pillager");
            test.assertValueEqual(allegiance(witch).role, CollectiveRole.SKIRMISHER, "role of the witch");
            test.assertFalse(evoker.isPatrolLeader(), "an officer needs no banner and gets none");
            return true;
        }, () -> describe(a, evoker, vindicator, pillager, witch));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "illager_banner_first", timeoutTicks = 400)
    public static void patrolBannerOutranksTheEvoker(GameTestHelper test) {
        Arena a = new Arena(test);
        Evoker evoker = a.mob(EntityType.EVOKER, MIDDLE, MIDDLE);
        Pillager captain = armed(a.mob(EntityType.PILLAGER, 7.5, 8.5));
        captain.setPatrolLeader(true);
        Ravager ravager = a.mob(EntityType.RAVAGER, 13.5, 12.5);
        a.doneWhen(() -> {
            test.assertFalse(allegiance(evoker).role == CollectiveRole.LEADER, "led although someone carries the banner");
            if (!isSquad(captain, evoker, ravager)) {
                return false;
            }
            test.assertValueEqual(allegiance(evoker).role, CollectiveRole.SKIRMISHER, "role of the evoker");
            test.assertValueEqual(allegiance(ravager).role, CollectiveRole.VANGUARD, "role of the ravager");
            return true;
        }, () -> describe(a, captain, evoker, ravager));
    }

    /**
     * All of a kind, and they saw the same thing: what the fallen one meant to them makes the difference. Two love it,
     * because one alone breaks over the loss instead of swearing in one or two of a hundred cases.
     */
    @GameTest(template = Arena.TEMPLATE, batch = "illager_morale", timeoutTicks = 600)
    public static void vindicatorAvengesBelovedLeaderAndRoutsForOrdinary(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        Evoker evoker = a.dummy(EntityType.EVOKER, 5.5, MIDDLE);
        List<Vindicator> loyal = List.of(armed(a.mob(EntityType.VINDICATOR, 9.5, 8.5)), armed(a.mob(EntityType.VINDICATOR, 9.5, 10.5)));
        Vindicator ordinary = armed(a.mob(EntityType.VINDICATOR, 9.5, 12.5));
        Mob killer = a.dummy(EntityType.HUSK, 3.5, MIDDLE);
        long[] fellAt = {-1L};
        double[] from = new double[1];
        boolean[] seen = new boolean[3]; // swore, routed, fell back
        a.doneWhen(() -> {
            if (fellAt[0] < 0L) {
                test.assertFalse(Arena.isHurt(killer), "attacked a husk for no reason");
                if (isSquad(evoker, loyal.get(0), loyal.get(1), ordinary)) {
                    fellAt[0] = test.getTick();
                    for (Vindicator v : loyal) {
                        put(a, v, 9.5, Arena.GROUND, 8.5 + 2.0 * loyal.indexOf(v));
                        Arena.heart(v).integrity = 0.95f;
                        Arena.inject(v, evoker, 0.85f);
                    }
                    put(a, ordinary, 9.5, Arena.GROUND, 12.5);
                    Arena.inject(ordinary, evoker, 0.20f);
                    from[0] = ordinary.distanceTo(killer);
                    Arena.strike(evoker, killer, 1000.0f);
                }
                return false;
            }
            seen[0] |= loyal.stream().anyMatch(v -> allegiance(v).stance == MoraleStance.AVENGING);
            seen[1] |= allegiance(ordinary).stance == MoraleStance.ROUTED;
            seen[2] |= seen[1] && ordinary.distanceTo(killer) >= from[0] + 4.0;
            test.assertFalse(allegiance(ordinary).stance == MoraleStance.AVENGING, "avenged someone who meant little to it");
            test.assertFalse(loyal.stream().anyMatch(v -> allegiance(v).stance == MoraleStance.ROUTED), "ran from the killer of one it loved");
            return seen[0] && seen[1] && seen[2] && killer.getLastHurtByMob() instanceof Vindicator v && loyal.contains(v);
        }, () -> "fell at " + fellAt[0] + ", swore " + seen[0] + ", routed " + seen[1] + ", fell back " + seen[2] + ", killer hp "
                + killer.getHealth() + ", " + describe(a, loyal.get(0), loyal.get(1), ordinary));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "illager_witch", timeoutTicks = 700)
    public static void witchInSquadAvoidsSplashingComrade(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        Evoker evoker = a.dummy(EntityType.EVOKER, 3.5, 3.5);
        Witch witch = a.mob(EntityType.WITCH, 5.5, MIDDLE);
        Vindicator comrade = a.dummy(EntityType.VINDICATOR, 9.5, MIDDLE);
        Mob[] enemy = new Mob[1];
        long[] clearAt = {-1L};
        boolean[] held = new boolean[1];
        Set<Integer> thrown = new HashSet<>();
        a.doneWhen(() -> {
            if (enemy[0] == null) {
                if (isSquad(evoker, witch, comrade)) {
                    put(a, witch, 5.5, Arena.GROUND, MIDDLE);
                    enemy[0] = a.dummy(EntityType.IRON_GOLEM, 12.0, MIDDLE);
                    // Face to face with the enemy: from no side is there a throw that would not reach both
                    put(a, comrade, 10.0, Arena.GROUND, MIDDLE);
                    witch.setTarget(enemy[0]);
                    clearAt[0] = test.getTick() + 200L;
                }
                return false;
            }
            for (Projectile p : a.shotsOf(witch)) {
                thrown.add(p.getId());
            }
            held[0] |= Arena.combat(witch).isHoldingFire();
            test.assertFalse(Arena.isHurt(comrade) || comrade.getLastHurtByMob() == witch, "splashed its own comrade");
            if (test.getTick() < clearAt[0]) {
                test.assertTrue(thrown.isEmpty(), "threw at someone beside its comrade: " + describe(a, witch, comrade));
                return false;
            }
            if (test.getTick() == clearAt[0]) {
                test.assertTrue(held[0], "never even wanted to throw: " + describe(a, witch));
                put(a, comrade, 17.5, Arena.GROUND, 3.5);
            }
            return !thrown.isEmpty() && enemy[0].getLastHurtByMob() == witch;
        }, () -> "held " + held[0] + ", thrown " + thrown.size() + ", " + describe(a, witch, comrade, enemy[0]));
    }

    /** Vanilla casts, the mod only keeps the distance: neither may get in the way of the other. */
    @GameTest(template = Arena.TEMPLATE, batch = "illager_evoker_backline", timeoutTicks = 600)
    public static void evokerStepsBackAndCastsInPeace(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        Evoker evoker = a.mob(EntityType.EVOKER, 8.5, MIDDLE);
        Vindicator mate = a.dummy(EntityType.VINDICATOR, 8.5, 5.5);
        Mob[] enemy = new Mob[1];
        boolean[] seen = new boolean[2]; // cast, stood far enough away
        a.doneWhen(() -> {
            if (enemy[0] == null) {
                if (isSquad(evoker, mate)) {
                    put(a, evoker, 8.5, Arena.GROUND, MIDDLE);
                    enemy[0] = a.dummy(EntityType.IRON_GOLEM, 5.5, MIDDLE);
                    evoker.setTarget(enemy[0]);
                }
                return false;
            }
            seen[0] |= evoker.isCastingSpell();
            seen[1] |= evoker.distanceTo(enemy[0]) >= Backline.NEAR;
            return seen[0] && seen[1] && Arena.isHurt(enemy[0]) && evoker.getTarget() == enemy[0];
        }, () -> "cast " + seen[0] + ", in its place " + seen[1] + ", " + describe(a, evoker, enemy[0]));
    }

    // ---- On the back of a ravager ---------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "illager_ravager", timeoutTicks = 800)
    public static void ravagerAndPillagerCoordinateUnderRidingDirector(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 800L;
        Ravager mount = a.mob(EntityType.RAVAGER, 4.5, MIDDLE);
        Pillager rider = armed(a.mob(EntityType.PILLAGER, 4.5, MIDDLE));
        test.assertTrue(rider.startRiding(mount), "could not mount");
        test.assertTrue(mount.getControllingPassenger() == rider && RidingDirector.mountOf(rider) == mount, "not a pair");
        Arena.inject(mount, rider, 0.70f);
        Arena.inject(rider, mount, 0.70f);
        Mob foe = a.dummy(EntityType.HUSK, 14.5, MIDDLE);
        Arena.inject(rider, foe, -0.85f);
        long[] hatedAt = {-1L};
        long[] partedAt = {-1L};
        boolean[] seen = new boolean[3]; // fought as one, shot, warned
        float[] hp = new float[1];
        a.doneWhen(() -> {
            DyadAct act = Cortex.of(rider).riding().act();
            boolean together = rider.getVehicle() == mount;
            if (hatedAt[0] < 0L) {
                test.assertTrue(together, "friends parted: " + describe(a, rider, mount));
                seen[0] |= act == DyadAct.FIGHT_FOR_RIDER;
                seen[1] |= !a.shotsOf(rider).isEmpty();
                if (seen[0] && seen[1] && Arena.isHurt(foe)) {
                    hatedAt[0] = test.getTick();
                    foe.discard();
                    put(a, mount, MIDDLE, Arena.GROUND, MIDDLE);
                    Arena.inject(mount, rider, -0.85f);
                    hp[0] = rider.getHealth();
                }
                return false;
            }
            seen[2] |= act == DyadAct.WARN;
            if (partedAt[0] < 0L) {
                if (!together) {
                    partedAt[0] = test.getTick();
                    test.assertTrue(seen[2], "thrown off without a warning");
                }
                return false;
            }
            if (test.getTick() < partedAt[0] + 20L) {
                return false;
            }
            test.assertTrue(rider.getHealth() >= hp[0], "the fall or the ravager hurt the rider");
            test.assertFalse(rider.startRiding(mount), "back on at once");
            return true;
        }, () -> "fought " + seen[0] + ", shot " + seen[1] + ", foe hp " + foe.getHealth() + ", hated at " + hatedAt[0] + ", warned "
                + seen[2] + ", parted at " + partedAt[0] + ", act " + Cortex.of(rider).riding().act() + ", " + describe(a, rider, mount));
    }

    // ---- The village ----------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "village_iron_golem", timeoutTicks = 500)
    public static void ironGolemRespondsToVillagerAlarmAndEngagesAttacker(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Villager villager = a.dummy(EntityType.VILLAGER, 5.5, MIDDLE);
        IronGolem golem = a.mob(EntityType.IRON_GOLEM, 15.5, MIDDLE);
        // Vanilla golems find monsters by themselves; this one only has what it hears and sees
        golem.targetSelector.removeAllGoals(g -> true);
        Mob attacker = a.dummy(EntityType.HUSK, 3.5, MIDDLE);
        var player = a.level.players().get(0);
        boolean[] heard = new boolean[1];
        a.doneWhen(() -> {
            if (test.getTick() == 40L) {
                Arena.strike(villager, attacker, 2.0f);
            }
            test.assertFalse(golem.getTarget() == player, "turned on a bystander");
            heard[0] |= SocialLife.of(golem).isAlarmed(a.level.getGameTime());
            return heard[0] && SocialLife.of(golem).isGuardingAgainst(attacker) && attacker.getLastHurtByMob() == golem
                    && Arena.isHurt(attacker);
        }, () -> "heard " + heard[0] + ", knows " + SocialLife.of(golem).isGuardingAgainst(attacker) + ", "
                + describe(a, golem, villager, attacker));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "village_snow_golem", timeoutTicks = 600)
    public static void snowGolemDefendsVillagerPastAlly(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        SnowGolem golem = a.mob(EntityType.SNOW_GOLEM, 5.5, MIDDLE);
        golem.targetSelector.removeAllGoals(g -> true);
        Villager villager = a.dummy(EntityType.VILLAGER, 9.0, MIDDLE);
        IronGolem ally = a.dummy(EntityType.IRON_GOLEM, 7.5, 17.5);
        Mob blaze = a.dummy(EntityType.BLAZE, 12.5, MIDDLE); // the only one whom snow hurts
        boolean[] held = new boolean[1];
        Set<Integer> thrown = new HashSet<>();
        a.doneWhen(() -> {
            if (test.getTick() == 40L) {
                put(a, golem, 5.5, Arena.GROUND, MIDDLE);
                Arena.strike(villager, blaze, 1.0f);
            }
            held[0] |= Arena.combat(golem).isHoldingFire();
            for (Projectile p : a.shotsOf(golem)) {
                thrown.add(p.getId());
            }
            // Snow does no harm to them, but it leaves its mark: they know who threw it
            test.assertFalse(villager.getLastHurtByMob() == golem || ally.getLastHurtByMob() == golem, "hit its own village: "
                    + describe(a, golem, villager, ally, blaze));
            test.assertTrue(held[0] || thrown.isEmpty(), "never saw the villager in the way: " + describe(a, golem));
            return held[0] && !thrown.isEmpty() && Arena.isHurt(blaze) && blaze.getLastHurtByMob() == golem;
        }, () -> "held " + held[0] + ", thrown " + thrown.size() + ", stepping aside " + Arena.combat(golem).isMakingRoom() + ", "
                + describe(a, golem, villager, blaze));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "village_refuge", timeoutTicks = 500)
    public static void villagerRunsBehindTheIronGolem(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Villager villager = a.mob(EntityType.VILLAGER, 8.5, MIDDLE);
        IronGolem golem = a.dummy(EntityType.IRON_GOLEM, 14.5, MIDDLE);
        Mob husk = a.dummy(EntityType.HUSK, 3.5, MIDDLE);
        boolean[] alarmed = new boolean[1];
        a.doneWhen(() -> {
            alarmed[0] |= SocialLife.of(villager).isAlarmed(a.level.getGameTime());
            return alarmed[0] && villager.distanceTo(golem) < 5.0 && villager.distanceTo(husk) > golem.distanceTo(husk);
        }, () -> "alarmed " + alarmed[0] + ", " + describe(a, villager, golem, husk));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "village_caravan", timeoutTicks = 700)
    public static void wanderingTraderBondsWithTraderLlama(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        WanderingTrader trader = a.mob(EntityType.WANDERING_TRADER, 8.5, MIDDLE);
        TraderLlama llama = a.mob(EntityType.TRADER_LLAMA, 12.5, MIDDLE);
        Mob[] robber = new Mob[1];
        long[] struckAt = new long[1];
        a.doneWhen(() -> {
            float there = Arena.lambda(trader, llama);
            float back = Arena.lambda(llama, trader);
            if (robber[0] == null) {
                if (there >= 0.55f && back >= 0.55f) {
                    test.assertTrue(there <= 0.65f && back <= 0.65f, "more than was agreed: " + there + ", " + back);
                    put(a, trader, 8.5, Arena.GROUND, MIDDLE);
                    put(a, llama, 12.5, Arena.GROUND, MIDDLE);
                    robber[0] = a.dummy(EntityType.HUSK, 6.5, MIDDLE);
                    struckAt[0] = test.getTick();
                    Arena.strike(trader, robber[0], 1.0f);
                }
                return false;
            }
            if (test.getTick() - struckAt[0] == 60L) {
                struckAt[0] = test.getTick(); // one spit may miss; a robber does not give up after one blow
                Arena.strike(trader, robber[0], 1.0f);
            }
            // Not on a lead, so this is the bond and not the vanilla goal
            return robber[0].getLastHurtByMob() == llama && Arena.isHurt(robber[0]);
        }, () -> "bonds " + Arena.lambda(trader, llama) + " and " + Arena.lambda(llama, trader) + ", " + describe(a, trader, llama, robber[0]));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "village_echo", timeoutTicks = 400)
    public static void zombieVillagerLingersAtTheSightOfAVillager(GameTestHelper test) {
        Arena a = new Arena(test);
        ZombieVillager zombie = a.mob(EntityType.ZOMBIE_VILLAGER, 6.5, MIDDLE);
        zombie.targetSelector.removeAllGoals(g -> true); // not hungry
        Villager villager = a.dummy(EntityType.VILLAGER, 12.5, MIDDLE);
        int[] ticks = new int[1];
        a.doneWhen(() -> {
            test.assertTrue(zombie.getTarget() == null, "a look is no attack");
            Vec3 to = villager.getEyePosition().subtract(zombie.getEyePosition()).normalize();
            boolean looks = Arena.heart(zombie).gesture() == GestureState.SHY_PEEK && zombie.getViewVector(1.0f).dot(to) > 0.95;
            ticks[0] = looks ? ticks[0] + 1 : 0;
            return ticks[0] >= 20;
        }, () -> "looked for " + ticks[0] + ", gesture " + Arena.heart(zombie).gesture() + ", " + describe(a, zombie, villager));
    }

    // ---- Those who were called ------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "illager_vex", timeoutTicks = 600)
    public static void vexReactsToOwnerEvokerDeath(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        Evoker evoker = a.dummy(EntityType.EVOKER, 8.5, MIDDLE);
        Mob killer = a.dummy(EntityType.HUSK, 6.5, MIDDLE);
        Vex loyal = a.mob(EntityType.VEX, 11.5, 8.5);
        Vex broken = a.mob(EntityType.VEX, 11.5, 12.5);
        for (Vex vex : new Vex[]{loyal, broken}) {
            vex.setOwner(evoker);
            vex.setBoundOrigin(vex.blockPosition());
        }
        long[] fellAt = {-1L};
        double[] farthest = new double[1];
        a.doneWhen(() -> {
            if (fellAt[0] < 0L) {
                test.assertFalse(Arena.isHurt(killer), "attacked a husk for no reason");
                if (Arena.lambda(loyal, evoker) >= 0.70f && Arena.lambda(broken, evoker) >= 0.70f) {
                    fellAt[0] = test.getTick();
                    put(a, loyal, 11.5, 3.0, 8.5);
                    put(a, broken, 11.5, 3.0, 12.5);
                    Arena.heart(loyal).integrity = 0.95f;
                    Arena.heart(broken).integrity = 0.40f;
                    Arena.heart(broken).fractureCount = 2;
                    Arena.strike(evoker, killer, 1000.0f);
                }
                return false;
            }
            test.assertFalse(broken.getTarget() == killer || killer.getLastHurtByMob() == broken, "fought although nothing held it");
            farthest[0] = Math.max(farthest[0], broken.position().distanceTo(evoker.position()));
            return killer.getLastHurtByMob() == loyal && loyal.getTarget() == killer && loyal.getOwner() == null && farthest[0] > 7.0;
        }, () -> "fell at " + fellAt[0] + ", bonds " + Arena.lambda(loyal, evoker) + " and " + Arena.lambda(broken, evoker)
                + ", the broken one got " + farthest[0] + " away, killer hp " + killer.getHealth() + ", " + describe(a, loyal, broken));
    }

    /** What a monster does to a village is the village's business; what people do stays with vanilla. */
    @GameTest(template = Arena.TEMPLATE, batch = "village_people", timeoutTicks = 200)
    public static void villageCriesOnlyAboutMonsters(GameTestHelper test) {
        Arena a = new Arena(test);
        Villager villager = a.dummy(EntityType.VILLAGER, 8.5, MIDDLE);
        IronGolem golem = a.mob(EntityType.IRON_GOLEM, 13.5, MIDDLE);
        golem.targetSelector.removeAllGoals(g -> true);
        SnowGolem snow = a.mob(EntityType.SNOW_GOLEM, 13.5, 13.5);
        Mob cow = a.dummy(EntityType.COW, 6.5, MIDDLE);
        var player = a.level.players().get(0);
        a.eachTick(() -> {
            if (test.getTick() == 40L) {
                villager.hurt(a.level.damageSources().playerAttack(player), 1.0f);
            }
            if (test.getTick() == 80L) {
                Arena.strike(villager, cow, 1.0f);
            }
            for (Mob guard : new Mob[]{golem, snow}) {
                test.assertFalse(SocialLife.of(guard).isAlarmed(a.level.getGameTime()) || SocialLife.of(guard).isGuardingAgainst(player)
                        || guard.getTarget() != null, "took up arms: " + describe(a, golem, snow));
            }
        });
        test.runAtTickTime(190L, () -> {
            test.assertTrue(Arena.isHurt(villager), "nobody was struck");
            a.done();
        });
    }
}
