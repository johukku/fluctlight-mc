package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import com.fluctlight.mc.core.arch.survival.CompactBlackGatehouse;
import com.fluctlight.mc.core.arch.survival.CompactWhiteGatehouse;
import com.fluctlight.mc.core.arch.survival.DenseTownBlock;
import com.fluctlight.mc.core.arch.survival.SurvivalBorderSlice;
import com.fluctlight.mc.core.arch.survival.TwoTierStoneBridge;
import com.fluctlight.mc.core.arch.survival.Works;
import com.fluctlight.mc.core.village.SpoolVillage;

import java.util.List;

/** Prints what the audit measures, for whoever wants to read the numbers. Run by {@code gradlew archAudit}. */
public final class AuditTable {
    private AuditTable() {
    }

    public static void main(String[] args) {
        String only = args.length > 0 ? args[0] : "";
        if ("Legacy".startsWith(only)) {
            System.out.println(ValleyVoxels.audit());
        }
        for (ArchBlueprint plan : MonumentalKit.all()) {
            if (plan.name().startsWith(only)) {
                long t = System.nanoTime();
                ArchGrid grid = ArchGrid.build(plan);
                System.out.println(grid.count() + " blocks in " + (System.nanoTime() - t) / 1_000_000 + " ms");
                System.out.println(ArchAudit.audit(plan, grid));
                if (!plan.fixtures().isEmpty()) {
                    System.out.println(FixtureAudit.audit(plan, grid));
                }
            }
        }
        for (Works works : List.of(DenseTownBlock.draw(), TwoTierStoneBridge.draw(), CompactWhiteGatehouse.draw(), CompactBlackGatehouse.draw(), SurvivalBorderSlice.draw())) {
            if (works.plan().name().startsWith(only)) {
                System.out.println(works.audit(ArchGrid.build(works.plan())));
            }
        }
        if (SpoolVillage.NAME.startsWith(only)) {
            ArchBlueprint village = SpoolVillage.draw();
            ArchGrid grid = ArchGrid.build(village);
            System.out.println(ArchAudit.auditHouses(village, grid, SpoolVillage.houses()));
            System.out.println(FixtureAudit.audit(village, grid));
        }
    }
}
