package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.society.SocietyDirector;
import com.fluctlight.mc.society.SquadConduct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pillagers and their captain. The one who kills the captain is a husk: pillagers never attack one by themselves, so
 * whatever they do to it comes from what they saw.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SquadGameTests {
    private static final double KILLER_X = 3.5;
    private static final double CAPTAIN_X = 5.5;
    private static final double MIDDLE = 10.5;

    private SquadGameTests() {
    }

    // ---- The cast -------------------------------------------------------------------------------------

    private record Squad(Arena a, Mob captain, List<Pillager> followers) {
        /** Everyone knows the captain as theirs. */
        boolean isFormed() {
            Allegiance lead = allegiance(captain);
            return lead.belongs() && lead.role == CollectiveRole.LEADER && followers.stream().allMatch(f ->
                    allegiance(f).sharesGroupWith(lead) && follows(f, captain));
        }

        String describe() {
            StringBuilder out = new StringBuilder("tick " + a.test.getTick() + "; captain " + tell(a, captain));
            followers.forEach(f -> out.append("; ").append(tell(a, f)));
            return out.toString();
        }

        /** Side by side in front of the captain, with the captain and the killer in view. */
        void lineUp(double x, double gap) {
            for (int i = 0; i < followers.size(); i++) {
                put(a, followers.get(i), x, MIDDLE + gap * (i - (followers.size() - 1) / 2.0));
            }
        }
    }

    private static Pillager armed(Pillager pillager) {
        pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        return pillager;
    }

    private static Squad squad(Arena a, Pillager captain, Pillager... followers) {
        armed(captain).setPatrolLeader(true);
        for (Pillager f : followers) {
            armed(f);
        }
        return new Squad(a, captain, Arrays.asList(followers));
    }

    /** The captain only stands there, so that it can be found where it is needed; the others live. */
    private static Squad squad(Arena a, int count) {
        Pillager[] followers = new Pillager[count];
        for (int i = 0; i < count; i++) {
            followers[i] = a.mob(EntityType.PILLAGER, 9.5, 6.5 + 2.5 * i);
        }
        return squad(a, a.dummy(EntityType.PILLAGER, CAPTAIN_X, MIDDLE), followers);
    }

    private static void put(Arena a, Mob mob, double x, double z) {
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.moveTo(a.at(x, Arena.GROUND, z));
    }

    private static Allegiance allegiance(Mob mob) {
        return Arena.heart(mob).allegiance;
    }

    private static SquadConduct conduct(Mob mob) {
        return Cortex.of(mob).society().squad();
    }

    private static boolean follows(Mob follower, LivingEntity leader) {
        UUID id = leader.getUUID();
        Allegiance a = allegiance(follower);
        return a.isCommander(id.getMostSignificantBits(), id.getLeastSignificantBits()) && !a.commanderLost;
    }

    private static String tell(Arena a, Mob mob) {
        FluctlightState s = Arena.heart(mob);
        Allegiance g = s.allegiance;
        Vec3 p = a.test.relativeVec(mob.position());
        return String.format("(%.1f %.1f %.1f) hp %.1f %s %s%s resolve %.2f grief %.2f crisis %.2f x %.2f losses %.1f "
                        + "fractures %d stigma %d command %s%s%s%s", p.x, p.y, p.z, mob.getHealth(),
                g.belongs() ? "group " + (g.groupMost & 0xFFFFL) : "alone", g.role, "/" + g.stance, g.resolve, g.grief,
                g.groupCrisis, s.x, g.losses, s.fractureCount, s.stigmaLevel, s.command(),
                g.commanderLost ? ", knows its captain is dead" : "", conduct(mob).isAtRally() ? ", at the rally" : "",
                mob.isAlive() ? "" : ", dead");
    }

    // ---- Forming --------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "squad_forms", timeoutTicks = 300)
    public static void squadFormsAroundItsCaptain(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Squad squad = squad(a, a.mob(EntityType.PILLAGER, 10.5, 10.5), a.mob(EntityType.PILLAGER, 7.5, 8.5),
                a.mob(EntityType.PILLAGER, 13.5, 8.5), a.mob(EntityType.PILLAGER, 10.5, 14.5));
        a.doneWhen(() -> {
            if (!squad.isFormed()) {
                return false;
            }
            Collective group = SocietyDirector.of(a.level).groupOf(Arena.heart(squad.captain));
            UUID id = squad.captain.getUUID();
            test.assertTrue(group != null && group.kind == CollectiveKind.SQUAD, "no squad: " + squad.describe());
            test.assertTrue(group.isLeader(id.getMostSignificantBits(), id.getLeastSignificantBits()), "led by someone else");
            test.assertValueEqual(group.size(), 4, "members");
            for (Pillager f : squad.followers) {
                test.assertValueEqual(allegiance(f).role, CollectiveRole.SKIRMISHER, "role of a follower");
                test.assertValueEqual(allegiance(f).stance, MoraleStance.HOLDING, "stance of a follower");
            }
            return true;
        }, squad::describe);
    }

    // ---- The captain falls ----------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "squad_vengeance", timeoutTicks = 500)
    public static void belovedCaptainIsAvenged(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Squad squad = squad(a, 3);
        Mob killer = a.dummy(EntityType.HUSK, KILLER_X, MIDDLE);
        long[] fellAt = {-1L};
        boolean[] mourned = new boolean[1];
        boolean[] swore = new boolean[1];
        a.doneWhen(() -> {
            if (fellAt[0] < 0L) {
                test.assertFalse(Arena.isHurt(killer), "attacked a husk for no reason: " + squad.describe());
                if (squad.isFormed()) {
                    fellAt[0] = test.getTick();
                    squad.lineUp(9.5, 2.0);
                    for (Pillager f : squad.followers) {
                        Arena.heart(f).integrity = 0.95f; // breaks in one of a hundred cases
                        Arena.inject(f, squad.captain, 0.85f);
                    }
                    Arena.strike(squad.captain, killer, 1000.0f);
                }
                return false;
            }
            for (Pillager f : squad.followers) {
                mourned[0] |= allegiance(f).grief > 0.3f;
                swore[0] |= allegiance(f).stance == MoraleStance.AVENGING;
            }
            if (!Arena.isHurt(killer)) {
                return false;
            }
            test.assertTrue(mourned[0] && swore[0], "shot the killer without mourning (" + mourned[0] + ") or swearing ("
                    + swore[0] + "): " + squad.describe());
            return squad.followers.contains(killer.getLastHurtByMob());
        }, () -> "fell at " + fellAt[0] + ", mourned " + mourned[0] + ", swore " + swore[0] + ", killer hp "
                + killer.getHealth() + ", " + squad.describe());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "squad_rout", timeoutTicks = 700)
    public static void ordinaryCaptainsSquadRoutsAndRallies(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        Squad squad = squad(a, 4);
        Mob killer = a.dummy(EntityType.HUSK, KILLER_X, MIDDLE);
        int n = squad.followers.size();
        long[] fellAt = {-1L};
        double[] from = new double[n];
        boolean[] routed = new boolean[n];
        boolean[] fellBack = new boolean[n];
        Mob[] leader = new Mob[1];
        a.doneWhen(() -> {
            if (fellAt[0] < 0L) {
                if (squad.isFormed()) {
                    fellAt[0] = test.getTick();
                    squad.lineUp(8.5, 2.0);
                    for (int i = 0; i < n; i++) {
                        Pillager f = squad.followers.get(i);
                        Arena.inject(f, squad.captain, 0.20f);
                        from[i] = f.distanceTo(killer);
                    }
                    Arena.strike(squad.captain, killer, 1000.0f);
                }
                return false;
            }
            int ran = 0;
            int away = 0;
            boolean calm = true;
            leader[0] = null;
            for (int i = 0; i < n; i++) {
                Pillager f = squad.followers.get(i);
                Allegiance g = allegiance(f);
                routed[i] |= g.stance == MoraleStance.ROUTED;
                fellBack[i] |= routed[i] && f.distanceTo(killer) >= from[i] + 4.0;
                ran += routed[i] ? 1 : 0;
                away += fellBack[i] ? 1 : 0;
                calm &= g.stance == MoraleStance.HOLDING && g.belongs();
                if (g.role == CollectiveRole.LEADER) {
                    leader[0] = f;
                }
            }
            Mob chosen = leader[0];
            return ran * 2 > n && away * 2 > n && calm && chosen != null
                    && squad.followers.stream().allMatch(f -> follows(f, chosen));
        }, () -> "fell at " + fellAt[0] + ", routed " + Arrays.toString(routed) + ", fell back " + Arrays.toString(fellBack)
                + ", new leader " + (leader[0] == null ? "none" : tell(a, leader[0])) + ", " + squad.describe());
    }

    /** Whoever comes after a hard captain is no better: only fear holds this squad together, before and after. */
    private static void dread(Arena a, Pillager follower) {
        Allegiance g = allegiance(follower);
        if (g.belongs() && g.hasCommander() && !g.commanderLost
                && a.level.getEntity(new UUID(g.commanderMost, g.commanderLeast)) instanceof LivingEntity leader
                && leader != follower && Arena.lambda(follower, leader) > -0.30f) {
            Arena.inject(follower, leader, -0.35f);
        }
    }

    @GameTest(template = Arena.TEMPLATE, batch = "squad_fear", timeoutTicks = 600)
    public static void fearedCaptainsSquadHoldsUntilItIsLosing(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        Squad squad = squad(a, 4);
        squad.followers.forEach(f -> Arena.heart(f).initTemperament(1.0f, 0.0f, 0.2f, 0.3f));
        Mob killer = a.dummy(EntityType.HUSK, KILLER_X, MIDDLE);
        Pillager second = squad.followers.get(3);
        List<Pillager> others = squad.followers.subList(0, 3);
        long[] fellAt = {-1L};
        long[] losingAt = {-1L};
        Set<Mob> knew = new HashSet<>();
        a.doneWhen(() -> {
            long tick = test.getTick();
            if (fellAt[0] < 0L) {
                if (squad.isFormed()) {
                    fellAt[0] = tick;
                    squad.lineUp(8.5, 2.0);
                    squad.followers.forEach(f -> Arena.inject(f, squad.captain, -0.35f));
                    Arena.strike(squad.captain, killer, 1000.0f);
                }
                return false;
            }
            squad.followers.forEach(f -> dread(a, f));
            if (losingAt[0] < 0L) {
                for (Pillager f : squad.followers) {
                    test.assertTrue(allegiance(f).belongs() && allegiance(f).stance == MoraleStance.HOLDING,
                            "did not hold after the captain fell at " + fellAt[0] + ": " + squad.describe());
                    if (allegiance(f).commanderLost) {
                        knew.add(f);
                    }
                }
                if (tick >= fellAt[0] + 100L) {
                    test.assertValueEqual(knew.size(), 4, "followers who saw their captain fall");
                    losingAt[0] = tick;
                    Arena.strike(second, killer, 1000.0f);
                    for (Pillager f : others) {
                        f.setHealth(5.5f);
                        Arena.strike(f, killer, 0.5f);
                    }
                }
                return false;
            }
            for (Pillager f : others) {
                if (Arena.heart(f).fractureCount > 0 && !allegiance(f).belongs()) {
                    test.assertTrue(conduct(f).hasWalkedAway(a.level.getGameTime()), "left, but stays: " + squad.describe());
                    return true;
                }
            }
            if ((tick - losingAt[0]) % 11L == 0L) {
                others.forEach(f -> Arena.strike(f, killer, 0.1f)); // pinned down
            }
            return false;
        }, () -> "fell at " + fellAt[0] + ", losing since " + losingAt[0] + ", nobody left: " + squad.describe());
    }

    // ---- What nobody saw ------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "squad_wall", timeoutTicks = 400)
    public static void captainKilledBehindAWallIsNotKnown(GameTestHelper test) {
        Arena a = new Arena(test);
        Squad squad = squad(a, 3);
        // On the captain's side of the wall, to show that there was something to see
        Pillager witness = armed(a.dummy(EntityType.PILLAGER, 7.5, 14.5));
        Mob killer = a.dummy(EntityType.HUSK, KILLER_X, MIDDLE);
        long[] fellAt = {-1L};
        a.doneWhen(() -> {
            if (fellAt[0] < 0L) {
                if (squad.isFormed() && follows(witness, squad.captain)) {
                    fellAt[0] = test.getTick();
                    squad.lineUp(14.5, 3.0);
                    for (int z = 0; z < 21; z++) {
                        for (int y = Arena.GROUND; y < Arena.GROUND + 3; y++) {
                            test.setBlock(new BlockPos(10, y, z), Blocks.STONE);
                        }
                    }
                    for (Pillager f : squad.followers) {
                        test.assertTrue(f.distanceTo(squad.captain) < 15.0, "too far away to prove anything");
                    }
                    Arena.strike(squad.captain, killer, 1000.0f);
                }
                return false;
            }
            for (Pillager f : squad.followers) {
                Allegiance g = allegiance(f);
                test.assertTrue(g.grief == 0.0f && follows(f, squad.captain) && g.stance == MoraleStance.HOLDING,
                        "knows what it did not see: " + squad.describe());
            }
            if (test.getTick() < fellAt[0] + 100L) {
                return false;
            }
            test.assertTrue(allegiance(witness).commanderLost && allegiance(witness).grief > 0.0f,
                    "not even the witness knows: " + tell(a, witness));
            return true;
        }, () -> "fell at " + fellAt[0] + ", witness " + tell(a, witness) + ", " + squad.describe());
    }

    // ---- Shoulder to shoulder -------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "squad_lane", timeoutTicks = 600)
    public static void squadShootsPastItsOwn(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        Pillager shooter = a.mob(EntityType.PILLAGER, 5.5, MIDDLE);
        Pillager comrade = a.dummy(EntityType.PILLAGER, 9.5, MIDDLE);
        Squad squad = squad(a, a.dummy(EntityType.PILLAGER, 5.5, 3.5), shooter, comrade);
        // Comes once they are a squad: before that, pillagers fight each for themselves
        Mob[] enemy = new Mob[1];
        boolean[] held = new boolean[1];
        Set<Integer> shots = new HashSet<>();
        a.doneWhen(() -> {
            if (enemy[0] == null) {
                if (squad.isFormed()) {
                    put(a, shooter, 5.5, MIDDLE);
                    enemy[0] = a.dummy(EntityType.IRON_GOLEM, 12.5, MIDDLE);
                    shooter.setTarget(enemy[0]);
                }
                return false;
            }
            held[0] |= Arena.combat(shooter).isHoldingFire();
            for (Projectile p : a.shotsOf(shooter)) {
                shots.add(p.getId());
            }
            test.assertFalse(Arena.isHurt(comrade), "shot its own comrade: " + squad.describe());
            test.assertTrue(held[0] || shots.isEmpty(), "never saw the comrade in the lane: " + squad.describe());
            return held[0] && shots.size() >= 2 && Arena.isHurt(enemy[0]) && enemy[0].getLastHurtByMob() == shooter;
        }, () -> "held " + held[0] + ", shots " + shots.size() + ", aiming " + Arena.combat(shooter).isAiming()
                + ", stepping aside " + Arena.combat(shooter).isMakingRoom() + ", target " + shooter.getTarget()
                + ", enemy hp " + (enemy[0] == null ? "-" : enemy[0].getHealth()) + ", " + squad.describe());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "squad_war_scale", timeoutTicks = 100)
    public static void warScaleIsSkirmishByDefault(GameTestHelper test) {
        Arena a = new Arena(test);
        test.assertValueEqual(FluctlightConfig.warScale(), FluctlightConfig.WarScale.SKIRMISH, "warScale");
        a.done();
    }
}
