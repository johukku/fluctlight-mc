package com.fluctlight.mc.core.legion;

/**
 * The arms of both armies. They differ in reach, weight and habits only: health, armor and pace are the same for
 * everyone who fights on foot, and nothing that a heart goes through ever changes these numbers.
 */
public enum LegionClass {
    LAMPBEARER_LANCER(0, "lampbearer_lancer", NationId.CANDELIS, true, true, true, 3.0),
    VIGIL_SHIELD(1, "vigil_shield", NationId.CANDELIS, false, false, false, 2.6),
    BELL_ARCHER(2, "bell_archer", NationId.CANDELIS, false, false, false, 2.2),
    OBSIDIAN_VANGUARD(3, "obsidian_vanguard", NationId.ORDVARG, false, true, true, 2.6),
    IRONGATE_HALBERDIER(4, "irongate_halberdier", NationId.ORDVARG, false, true, false, 3.8),
    OBSIDIAN_CLEAVER(5, "obsidian_cleaver", NationId.ORDVARG, false, true, false, 3.4),
    SILENT_VOLLEY(6, "silent_volley", NationId.ORDVARG, false, true, false, 2.2),
    /** Both armies have them: which one it serves is up to its entity type. The reach is that of its sidearm. */
    STANDARD_BEARER(7, "standard_bearer", NationId.NONE, false, true, false, 2.6);

    public static final double HEALTH = 24.0;
    public static final double ARMOR = 12.0;
    public static final double WALK = 0.30;

    private final byte id;
    private final String key;
    private final NationId nation;
    private final boolean mounted;
    private final boolean visored;
    private final boolean officer;
    private final double reach;

    LegionClass(int id, String key, NationId nation, boolean mounted, boolean visored, boolean officer, double reach) {
        this.id = (byte) id;
        this.key = key;
        this.nation = nation;
        this.mounted = mounted;
        this.visored = visored;
        this.officer = officer;
        this.reach = reach;
    }

    public byte id() {
        return id;
    }

    /** Registry path of its entity type, or the end of it if both armies have such soldiers. */
    public String key() {
        return key;
    }

    /** Registry path of the entity type that serves this nation. Its textures have the same name. */
    public String key(NationId homeland) {
        return nation == NationId.NONE ? homeland.key() + "_" + key : key;
    }

    /** NONE if both armies have them. */
    public NationId nation() {
        return nation;
    }

    public boolean mounted() {
        return mounted;
    }

    /** Whether the helmet has a visor at all. The vigil shields and bell archers show their faces. */
    public boolean visored() {
        return visored;
    }

    /** Whether the others gather around one of these when nobody carries a banner. */
    public boolean officer() {
        return officer;
    }

    /** Distance between the two bodies' centers at which its main blow still arrives. */
    public double reach() {
        return reach;
    }

    public boolean carriesShield() {
        return this == VIGIL_SHIELD || this == OBSIDIAN_VANGUARD;
    }

    public boolean shoots() {
        return this == BELL_ARCHER || this == SILENT_VOLLEY;
    }

    /** The beat of its ordinary blow. */
    public WeaponBeat blow() {
        return switch (this) {
            case LAMPBEARER_LANCER, VIGIL_SHIELD, BELL_ARCHER, STANDARD_BEARER -> WeaponBeat.LONGSWORD_SLASH;
            case OBSIDIAN_VANGUARD, SILENT_VOLLEY -> WeaponBeat.GLADIUS_STAB;
            case IRONGATE_HALBERDIER -> WeaponBeat.HALBERD_THRUST;
            case OBSIDIAN_CLEAVER -> WeaponBeat.CLEAVE;
        };
    }

    public static LegionClass fromId(int id) {
        for (LegionClass c : values()) {
            if (c.id == id) {
                return c;
            }
        }
        return LAMPBEARER_LANCER;
    }
}
