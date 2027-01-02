package com.fluctlight.mc.core.arch;

import java.util.List;

/**
 * Everything there is to know about a building before the first stone is laid: the parts it is made of, the land it
 * stands on, and what it promises. The promises are what {@link ArchAudit} holds it to.
 *
 * @param parts  in the order of work
 * @param routes ways through it
 * @param vows   what has to be true of it once it stands
 * @param fixtures what is set up inside once the stone is there
 */
public record ArchBlueprint(String name, ArchStyle style, Box bounds, Site site, List<Part> parts, RouteGraph routes, Vows vows, List<Fixture> fixtures) {
    /** Looking from the outside in: a south side is seen by somebody who stands in the south. */
    public enum Side {
        NORTH, EAST, SOUTH, WEST
    }

    /** A road on which an army rides: every block between the two corners is free up to that height, on a level floor. */
    public record Lane(String name, int x0, int z0, int x1, int z1, int y, int height) {
    }

    /** A door on the ground floor, from the step before it to the first step inside. */
    public record Door(String name, int x0, int y0, int z0, int x1, int y1, int z1) {
    }

    /**
     * A line an enemy must not be able to walk around: between the two ends something has to stand wherever there is no
     * gate.
     *
     * @param alongX   whether the line runs from west to east
     * @param at       where it is on the other axis, and how far to either side the wall may stand
     * @param openFrom the gate itself
     */
    public record Front(boolean alongX, int at, int within, int from, int to, int y, int height, int openFrom, int openTo) {
    }

    /** Somebody at eye level, 200 blocks from the middle of the building on the road that leads to it. */
    public record Approach(double x, double y, double z, double lookX, double lookZ) {
    }

    /**
     * @param face     the side that is shown to the world
     * @param faceArea part of that side that counts, in blocks: from and to along it, and from and to in height
     * @param entries  where people come in
     */
    public record Vows(Side face, int[] faceArea, Approach approach, List<Lane> lanes, List<Door> doors, List<Front> fronts, List<int[]> entries) {
    }
}
