package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The voices of groups as sound events of our own. In this jar each one only points to a vanilla sound
 * ({@code assets/flickermark/sounds.json}); a separate audio pack replaces those entries and needs no code.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, FluctlightMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HERD_ALARM = voice("society.herd.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_ALARM = voice("society.village.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> PACK_CALL = voice("society.pack.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> PACK_FEAST = voice("society.pack.feast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_CHARGE = voice("society.squad.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_ROUT = voice("society.squad.rout");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_RALLY = voice("society.squad.rally");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_VENGEANCE = voice("society.squad.vengeance");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_DESERTION = voice("society.squad.desertion");
    public static final DeferredHolder<SoundEvent, SoundEvent> HORDE_GROAN = voice("society.horde.groan");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHER_RATTLE = voice("society.archers.rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIDER_SKITTER = voice("society.spider.skitter");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVERFISH_ALARM = voice("society.silverfish.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIVE_ALARM = voice("society.hive.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> PARROT_WARNING = voice("society.parrot.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALLAY_COMFORT = voice("society.allay.comfort");
    public static final DeferredHolder<SoundEvent, SoundEvent> POD_CALL = voice("society.pod.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROG_WARNING = voice("society.frog.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURTLE_WARNING = voice("society.turtle.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> GARRISON_VENGEANCE = voice("society.garrison.vengeance");
    public static final DeferredHolder<SoundEvent, SoundEvent> GARRISON_RALLY = voice("society.garrison.rally");

    // ---- The armies ----
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_HORN = voice("legion.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_VISOR_CLOSE = voice("legion.visor_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_VISOR_OPEN = voice("legion.visor_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_LANCE_SHATTER = voice("legion.lance_shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_SWORD_DRAW = voice("legion.sword_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_LANCE_COUCH = voice("legion.lance_couch");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_SHIELD_TAP = voice("legion.shield_tap");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_SHIELD_OPEN = voice("legion.shield_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_BRACE = voice("legion.brace");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_CLEAVE_WINDUP = voice("legion.cleave_windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_CLEAVE = voice("legion.cleave");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_VOLLEY = voice("legion.volley");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_CRANK = voice("legion.crank");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_BELL = voice("legion.bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_MARCH = voice("legion.march");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_HOOF = voice("legion.hoof");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_WARHORSE_SNORT = voice("legion.warhorse_snort");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_WARHORSE_REAR = voice("legion.warhorse_rear");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_KNEEL = voice("legion.kneel");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_BANNER_SLIP = voice("legion.banner_slip");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_BANNER_FALL = voice("legion.banner_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> LEGION_BANNER_RAISE = voice("legion.banner_raise");

    // ---- The gorge, from far away ----
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_BELL = voice("frontier.bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_BELL_TAIL = voice("frontier.bell_tail");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_HAMMER = voice("frontier.hammer");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_HAMMER_FALL = voice("frontier.hammer_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_SMITH = voice("frontier.smith");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_HOOF = voice("frontier.hoof");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_CHAIN = voice("frontier.chain");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRONTIER_DEPTHS = voice("frontier.depths");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, name)));
    }
}
