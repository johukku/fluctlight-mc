package com.fluctlight.mc.command;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.BannerChange;
import com.fluctlight.mc.core.realm.BannerStage;
import com.fluctlight.mc.core.realm.Forecast;
import com.fluctlight.mc.core.realm.Incident;
import com.fluctlight.mc.core.realm.IncidentKind;
import com.fluctlight.mc.core.realm.IncidentLedger;
import com.fluctlight.mc.core.realm.RealmLedger;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.realm.RealmDirector;
import com.fluctlight.mc.realm.RealmText;
import com.fluctlight.mc.realm.Settlement;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * {@code /fmark nation} and {@code /fmark village}. Anyone may ask whose banner flies where and why; numbers are for those
 * who direct, and so are the three doors: something happens, circumstances are arranged, or it is simply so.
 */
final class RealmCommand {
    private static final String KEY = "commands.flickermark.fmark.";
    private static final double NEAREST = 256.0;
    private static final int EVIDENCE = 4;

    private static final SimpleCommandExceptionType NO_NATION = error("nation.unknown");
    private static final SimpleCommandExceptionType NO_VILLAGE = error("village.none");
    private static final SimpleCommandExceptionType NO_REASON = error("village.defect.already");
    private static final SimpleCommandExceptionType KNOWN = error("village.incident.known");
    private static final SimpleCommandExceptionType TOO_MUCH = error("village.incident.too_much");

    /** Those who have soldiers and a banner. The others are only names yet. */
    private static final List<NationId> NATIONS = List.of(NationId.CANDELIS, NationId.ORDVARG);
    private static final SuggestionProvider<CommandSourceStack> SUGGEST =
            (c, builder) -> SharedSuggestionProvider.suggest(NATIONS.stream().map(NationId::key), builder);

    private RealmCommand() {
    }

    private static SimpleCommandExceptionType error(String key) {
        return new SimpleCommandExceptionType(Component.translatable(KEY + key));
    }

    // ---- What can be said -----------------------------------------------------------------------------

    static LiteralArgumentBuilder<CommandSourceStack> nation() {
        return Commands.literal("nation")
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("info").then(which().executes(c -> tell(c.getSource(), nation(c)))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> village() {
        LiteralArgumentBuilder<CommandSourceStack> incident = Commands.literal("incident").requires(FmarkCommand::isDirector);
        for (IncidentKind kind : List.of(IncidentKind.AID, IncidentKind.FOOD, IncidentKind.NEGLECT, IncidentKind.REQUISITION, IncidentKind.HARM)) {
            incident.then(Commands.literal(kind.key()).then(which().executes(c -> happen(c.getSource(), kind, nation(c)))));
        }
        RequiredArgumentBuilder<CommandSourceStack, String> toward = which();
        for (RealmLedger.Door door : RealmLedger.Door.values()) {
            toward.then(Commands.literal(door.key()).executes(c -> defect(c.getSource(), nation(c), door))
                    .then(Commands.literal("preview").executes(c -> preview(c.getSource(), nation(c), door))));
        }
        return Commands.literal("village")
                .then(Commands.literal("info").executes(c -> tell(c.getSource())))
                .then(incident)
                .then(Commands.literal("defect").requires(FmarkCommand::isDirector).then(toward))
                .then(Commands.literal("writ").requires(FmarkCommand::isDirector).executes(c -> write(c.getSource())));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> which() {
        return Commands.argument("nation", StringArgumentType.word()).suggests(SUGGEST);
    }

    private static NationId nation(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String key = StringArgumentType.getString(c, "nation").toLowerCase(Locale.ROOT);
        for (NationId n : NATIONS) {
            if (n.key().equals(key)) {
                return n;
            }
        }
        throw NO_NATION.create();
    }

    private static Settlement here(CommandSourceStack source) throws CommandSyntaxException {
        Settlement s = SettlementSavedData.of(source.getLevel()).nearest(source.getPosition(), NEAREST);
        if (s == null) {
            throw NO_VILLAGE.create();
        }
        return s;
    }

    private static void say(CommandSourceStack source, String key, Object... with) {
        source.sendSuccess(() -> Component.translatable(KEY + key, with), false);
    }

    private static String number(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    // ---- Nations --------------------------------------------------------------------------------------

    /** @return how many nations there are */
    private static int list(CommandSourceStack source) {
        for (NationId n : NATIONS) {
            say(source, "nation.list", RealmText.nation(n), RealmDirector.under(source.getLevel(), n).size());
        }
        return NATIONS.size();
    }

    /** @return how many villages fly its banner */
    private static int tell(CommandSourceStack source, NationId nation) {
        List<Settlement> villages = RealmDirector.under(source.getLevel(), nation);
        say(source, "nation.list", RealmText.nation(nation), villages.size());
        for (Settlement s : villages) {
            say(source, "nation.village", RealmText.village(s.id()), s.center().getX(), s.center().getZ(), stage(s.mind()));
        }
        return villages.size();
    }

    // ---- The village that is nearest ------------------------------------------------------------------

    private static Component stage(SettlementMind mind) {
        return stage(mind.isOccupied() ? "occupied" : mind.sovereign() == NationId.NONE ? "free" : mind.stage().key());
    }

    private static Component stage(String key) {
        return Component.translatable("stage.flickermark." + key);
    }

    private static int tell(CommandSourceStack source) throws CommandSyntaxException {
        Settlement s = here(source);
        SettlementMind mind = s.mind();
        say(source, "village.info", RealmText.village(s.id()), s.center().getX(), s.center().getZ());
        say(source, "village.banner", RealmText.nation(mind.sovereign()), RealmText.nation(mind.controller()), stage(mind));
        if (FmarkCommand.isDirector(source)) {
            say(source, "village.weight", number(mind.burden()), number(mind.grace()), number(mind.links().lambda(mind.sovereign())), number(mind.will()));
        }
        List<Incident> evidence = mind.ledger().top(EVIDENCE);
        if (evidence.isEmpty()) {
            say(source, "village.quiet");
        }
        for (Incident i : evidence) {
            say(source, "village.evidence", Math.max(0, mind.day() - i.day()), incident(i.kind(), i.nation()));
        }
        return 1;
    }

    private static MutableComponent incident(IncidentKind kind, NationId nation) {
        return Component.translatable("incident.flickermark." + kind.key(), nation == NationId.NONE ? Component.translatable("incident.flickermark.somebody") : RealmText.nation(nation));
    }

    private static int happen(CommandSourceStack source, IncidentKind kind, NationId nation) throws CommandSyntaxException {
        Settlement s = here(source);
        ServerLevel level = source.getLevel();
        IncidentLedger.Verdict verdict = RealmDirector.witness(SettlementSavedData.of(level), s, kind, nation, source.getEntity(),
                level.getGameTime() ^ (long) kind.ordinal() << 56 ^ (long) nation.id() << 48);
        if (verdict == IncidentLedger.Verdict.TOO_MUCH) {
            throw TOO_MUCH.create();
        }
        if (verdict != IncidentLedger.Verdict.NEW) {
            throw KNOWN.create();
        }
        source.sendSuccess(() -> Component.translatable(KEY + "village.incident", RealmText.village(s.id()), incident(kind, nation)), true);
        return 1;
    }

    private static void refuseIfSo(Settlement s, NationId toward) throws CommandSyntaxException {
        if (s.mind().sovereign() == toward && !s.mind().isOccupied()) {
            throw NO_REASON.create();
        }
    }

    private static int defect(CommandSourceStack source, NationId toward, RealmLedger.Door door) throws CommandSyntaxException {
        Settlement s = here(source);
        refuseIfSo(s, toward);
        switch (door) {
            case CAUSE -> {
                if (RealmLedger.abandon(s.mind()) != IncidentLedger.Verdict.NEW) {
                    throw KNOWN.create();
                }
            }
            case PREPARE -> RealmLedger.prepare(s.mind(), toward, RealmLedger.PREPARED_DAYS);
            case FORCE -> {
                BannerChange change = RealmLedger.force(s.mind(), toward);
                if (change == null) {
                    throw NO_REASON.create();
                }
            }
        }
        SettlementSavedData.of(source.getLevel()).setDirty();
        source.sendSuccess(() -> Component.translatable(KEY + "village.defect." + door.key(), RealmText.village(s.id()), RealmText.nation(toward),
                RealmText.nation(s.mind().sovereign())), true);
        return 1;
    }

    /** Looks ahead and changes nothing. @return after how many dawns another banner is up, or 0 */
    private static int preview(CommandSourceStack source, NationId toward, RealmLedger.Door door) throws CommandSyntaxException {
        Settlement s = here(source);
        refuseIfSo(s, toward);
        Forecast f = RealmLedger.preview(s.mind(), door, toward, RealmDirector.outlook(source.getLevel(), s));
        say(source, "village.preview", RealmText.village(s.id()), number(f.lambda()), number(f.will()));
        if (door == RealmLedger.Door.FORCE) {
            say(source, "village.preview.at_once", RealmText.nation(toward));
            return 0;
        }
        MutableComponent course = Component.empty();
        BannerStage before = null;
        NationId banner = s.mind().sovereign();
        for (Forecast.Step step : f.steps()) {
            if (step.stage() != before || step.sovereign() != banner) {
                course.append(before == null ? "" : " → ").append(Component.translatable(KEY + "village.preview.step", step.in(), stage(step.stage().key())));
                before = step.stage();
                banner = step.sovereign();
            }
        }
        say(source, "village.preview.course", course);
        if (f.raiseIn() >= 0) {
            say(source, "village.preview.raised", f.avertIn(), f.releaseIn(), f.raiseIn(), RealmText.nation(f.banner()));
        } else if (f.releaseIn() >= 0) {
            say(source, "village.preview.released", f.avertIn(), f.releaseIn());
        } else if (f.avertIn() >= 0) {
            say(source, "village.preview.averted", f.avertIn(), RealmLedger.HORIZON);
        } else {
            say(source, "village.preview.stays", RealmLedger.HORIZON);
        }
        return Math.max(0, f.raiseIn());
    }

    /** Puts the letter into the hands of whoever asks, or, for a voice from nowhere, onto the ground. */
    private static int write(CommandSourceStack source) throws CommandSyntaxException {
        Settlement s = here(source);
        ItemStack letter = RealmDirector.writeLetter(SettlementSavedData.of(source.getLevel()), s);
        if (!(source.getEntity() instanceof ServerPlayer player) || !player.getInventory().add(letter)) {
            source.getLevel().addFreshEntity(new ItemEntity(source.getLevel(), source.getPosition().x, source.getPosition().y, source.getPosition().z, letter));
        }
        source.sendSuccess(() -> Component.translatable(KEY + "village.writ", RealmText.village(s.id())), true);
        return 1;
    }
}
