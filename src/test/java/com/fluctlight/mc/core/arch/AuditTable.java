package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import com.fluctlight.mc.core.village.SpoolVillage;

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
        if (SpoolVillage.NAME.startsWith(only)) {
            ArchBlueprint village = SpoolVillage.draw();
            ArchGrid grid = ArchGrid.build(village);
            System.out.println(ArchAudit.auditHouses(village, grid, SpoolVillage.houses()));
            System.out.println(FixtureAudit.audit(village, grid));
        }
    }
}
