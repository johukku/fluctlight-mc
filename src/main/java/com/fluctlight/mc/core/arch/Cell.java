package com.fluctlight.mc.core.arch;

/** One block on paper, packed into a short: role, shape and style. Zero is a place the building has no opinion on. */
public final class Cell {
    public static final short NONE = 0;
    public static final short CLEAR = (short) BlockRole.CLEAR.ordinal();
    private static final int ROLE_BITS = 6;
    private static final int SHAPE_BITS = 5;
    private static final int STYLE_BITS = 2;
    /** One more than the largest cell. */
    public static final int COUNT = 1 << ROLE_BITS + SHAPE_BITS + STYLE_BITS;

    private Cell() {
    }

    public static short of(BlockRole role, BlockShape shape, ArchStyle style) {
        return role.isVoid() ? (short) role.ordinal()
                : (short) (role.ordinal() | shape.ordinal() << ROLE_BITS | style.ordinal() << ROLE_BITS + SHAPE_BITS);
    }

    public static short of(BlockRole role, ArchStyle style) {
        return of(role, BlockShape.FULL, style);
    }

    public static BlockRole role(int cell) {
        return BlockRole.of(cell & (1 << ROLE_BITS) - 1);
    }

    public static BlockShape shape(int cell) {
        return BlockShape.of(cell >> ROLE_BITS & (1 << SHAPE_BITS) - 1);
    }

    public static ArchStyle style(int cell) {
        return ArchStyle.of(cell >> ROLE_BITS + SHAPE_BITS & (1 << STYLE_BITS) - 1);
    }

    /** Nothing there, whether on purpose or not. */
    public static boolean isVoid(int cell) {
        return cell == NONE || cell == CLEAR;
    }

    /** Stone of any shape: what carries and is carried. */
    public static boolean isMass(int cell) {
        return !isVoid(cell) && role(cell) != BlockRole.WATER;
    }

    static short withRole(int cell, BlockRole role) {
        return of(role, shape(cell), style(cell));
    }
}
