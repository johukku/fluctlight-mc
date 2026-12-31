package com.fluctlight.mc.realm;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.SettlementMind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A village in the book: where it is, its common heart, and which mast is its own. It stays there when the chunks are
 * gone and when nobody lives there for a while. Of the village itself not one block is ever changed.
 */
public final class Settlement {
    /** Whoever is this close to its middle is in the village. */
    public static final double RADIUS = 64.0;
    static final double HEIGHT = 32.0;

    private final BlockPos center;
    private final SettlementMind mind;
    /** The one mast that belongs to it, and how many there have been. An older one that comes back is told to go. */
    UUID stand;
    int standCount;
    BlockPos standAt;
    int nextLetterDay;

    // Not written down: whoever comes back finds out again
    long threatenedUntil;
    long nextLookAt;
    long nextDissentAt;
    NationId livery;

    Settlement(BlockPos center, SettlementMind mind) {
        this.center = center.immutable();
        this.mind = mind;
    }

    public long id() {
        return mind.id();
    }

    public BlockPos center() {
        return center;
    }

    /** To look at. Whoever wants to change something goes through {@code RealmLedger}, and tells the book. */
    public SettlementMind mind() {
        return mind;
    }

    public UUID stand() {
        return stand;
    }

    public int standCount() {
        return standCount;
    }

    public boolean contains(Vec3 at) {
        double dx = at.x - center.getX() - 0.5;
        double dz = at.z - center.getZ() - 0.5;
        return dx * dx + dz * dz <= RADIUS * RADIUS && Math.abs(at.y - center.getY()) <= HEIGHT;
    }

    double distanceSq(Vec3 at) {
        double dx = at.x - center.getX() - 0.5;
        double dz = at.z - center.getZ() - 0.5;
        return dx * dx + dz * dz;
    }
}
