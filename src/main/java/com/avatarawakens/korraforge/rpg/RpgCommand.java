package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * /bending rpg ... : ported from ProjectKorraRPG's commands.
 * help, menu, level (moves / set / addxp / reset), worldevent (current / end / skip / noskip / start / list),
 * avatar (player / --list / --clear).
 */
public final class RpgCommand {
    private RpgCommand() {}

    private static final SuggestionProvider<CommandSourceStack> EVENTS = (c, b) ->
            SharedSuggestionProvider.suggest(WorldEvents.all().stream().map(e -> e.name), b);

    private static final SuggestionProvider<CommandSourceStack> HELP_TOPICS = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(Stream.of("avatar", "level", "menu", "worldevent"),
                    WorldEvents.all().stream().map(e -> e.name)), b);

    private static final SuggestionProvider<CommandSourceStack> AVATAR_TARGETS = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(Stream.of("--list", "--clear"),
                    c.getSource().getServer().getPlayerList().getPlayers().stream().map(p -> p.getName().getString())), b);

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        LiteralArgumentBuilder<CommandSourceStack> rpg = Commands.literal("rpg").executes(c -> summary(c.getSource()));
        rpg.then(Commands.literal("help").executes(c -> summary(c.getSource()))
                .then(Commands.argument("topic", StringArgumentType.word()).suggests(HELP_TOPICS)
                        .executes(c -> help(c.getSource(), StringArgumentType.getString(c, "topic")))));
        for (String n : List.of("menu", "gui")) {
            rpg.then(Commands.literal(n).executes(c -> {
                MenuService.open(c.getSource().getPlayerOrException());
                return 1;
            }));
        }
        for (String n : List.of("level", "lvl", "xp")) rpg.then(levelNode(n));
        for (String n : List.of("worldevent", "we", "event")) rpg.then(eventNode(n));
        for (String n : List.of("avatar", "av")) {
            rpg.then(Commands.literal(n).requires(s -> s.hasPermission(2))
                    .then(Commands.argument("target", StringArgumentType.word()).suggests(AVATAR_TARGETS)
                            .executes(c -> avatar(c.getSource(), StringArgumentType.getString(c, "target")))));
        }
        // Extra elements (2.3.0): how many elements a player may choose. Beating an Avatar spirit gives one; this is the admin's way.
        for (String n : List.of("picks", "elements")) {
            rpg.then(Commands.literal(n).requires(s -> s.hasPermission(2))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(c -> {
                                ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                BendingPlayer bp = BendingData.get(t);
                                say(c.getSource(), t.getName().getString() + " has " + bp.getElements().size() + " of " + bp.maxElements()
                                        + " elements chosen.", ChatFormatting.GOLD);
                                return 1;
                            })
                            .then(Commands.literal("add").executes(c -> {
                                ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                if (!com.avatarawakens.korraforge.core.BendingCommand.grantElementPick(t)) {
                                    say(c.getSource(), t.getName().getString() + " can already choose every element.", ChatFormatting.RED);
                                    return 0;
                                }
                                say(c.getSource(), t.getName().getString() + " may now choose " + BendingData.get(t).maxElements() + " elements.", ChatFormatting.GOLD);
                                return 1;
                            }))
                            .then(Commands.literal("set").then(Commands.argument("count", IntegerArgumentType.integer(1, Element.values().length))
                                    .executes(c -> {
                                        ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                        BendingPlayer bp = BendingData.get(t);
                                        bp.setBonusElements(IntegerArgumentType.getInteger(c, "count") - 1);
                                        bp.save(t);
                                        com.avatarawakens.korraforge.net.Network.syncWheel(t, false);
                                        say(c.getSource(), t.getName().getString() + " may now choose " + bp.maxElements()
                                                + " elements (has " + bp.getElements().size() + "). Elements they already have are kept.", ChatFormatting.GOLD);
                                        return 1;
                                    })))));
        }
        // Where the Spirit Realm's four mega dungeons are (admins; they are built when a player first comes near).
        rpg.then(Commands.literal("megas").requires(s -> s.hasPermission(2)).executes(c -> {
            ServerLevel realm = c.getSource().getServer().getLevel(com.avatarawakens.korraforge.spirit.SpiritRealm.DIMENSION);
            for (var site : com.avatarawakens.korraforge.spirit.MegaDungeons.SITES) {
                net.minecraft.core.BlockPos at = realm == null ? null : com.avatarawakens.korraforge.spirit.MegaDungeons.builtAt(realm, site.theme());
                say(c.getSource(), site.name() + ": x " + site.x() + ", z " + site.z() + (at == null ? " (not built yet)" : ", ground y " + at.getY()),
                        site.theme().element.color);
            }
            return 1;
        }));
        return rpg;
    }

    private static int summary(CommandSourceStack src) {
        String[][] lines = {
                {"/bending rpg menu", "Open the bending menu (or press " + RpgConfig.MENU_KEY_NAME.get() + ")."},
                {"/bending rpg level [player|moves]", "View your bending level and unlocked moves."},
                {"/bending rpg worldevent <current|list|start|end|skip|noskip> [event]", "World events."},
                {"/bending rpg help <command|worldevent>", "Display help."},
                {"/bending rpg avatar <player|--list|--clear>", "Create an Avatar (admins)."},
                {"/bending rpg picks <player> [add|set <1-5>]", "How many elements a player may choose (admins)."}};
        for (String[] l : lines) {
            src.sendSuccess(() -> Component.literal(l[0] + " ").withStyle(ChatFormatting.RED)
                    .append(Component.literal(l[1]).withStyle(ChatFormatting.YELLOW)), false);
        }
        return 1;
    }

    private static int help(CommandSourceStack src, String topic) {
        switch (topic.toLowerCase()) {
            case "avatar", "av" -> {
                say(src, "Proper use: /bending rpg avatar <player | --list | --clear>", ChatFormatting.GOLD);
                say(src, "Makes a player the avatar and gives them all the elements. --list shows past avatars, --clear forgets them.", ChatFormatting.YELLOW);
                say(src, "Avatar - The avatar is the only bender who can wield all four elements. He or she is the bridge between the spirit and physical world, keeping balance in the physical world. The avatar is the most powerful bender, and the cycle for which element is to be the next avatar goes Fire, Air, Water, Earth, starting with the first firebending avatar, Wan",
                        ChatFormatting.LIGHT_PURPLE);
                return 1;
            }
            case "level", "lvl", "xp" -> {
                say(src, "Proper use: /bending rpg level [player | moves | set <player> <level> | addxp <player> <amount> | reset <player>]", ChatFormatting.GOLD);
                say(src, "Shows your bending level and XP. 'moves' lists which moves you have unlocked. Admins can set levels, add XP, or reset a player.", ChatFormatting.YELLOW);
                return 1;
            }
            case "menu", "gui" -> {
                say(src, "Proper use: /bending rpg menu", ChatFormatting.GOLD);
                say(src, "Opens the bending menu: your level, your element, your moves, and bind/unbind buttons.", ChatFormatting.YELLOW);
                return 1;
            }
            case "worldevent", "we", "event" -> {
                say(src, "Proper use: /bending rpg worldevent <current/list/end/skip/noskip/start> [worldevent]", ChatFormatting.GOLD);
                say(src, "Main command for anything dealing with RPG world events.", ChatFormatting.YELLOW);
                return 1;
            }
            default -> {
                WorldEvent e = WorldEvents.get(topic);
                if (e == null) {
                    src.sendFailure(Component.literal("Unknown command or world event."));
                    return 0;
                }
                say(src, e.name, ChatFormatting.BOLD);
                say(src, e.description, e.textColor);
                say(src, "Affected Elements:", ChatFormatting.WHITE);
                for (Element el : e.elements) src.sendSuccess(() -> Component.literal("- ").append(Component.literal(el.displayName).withStyle(el.color)), false);
                for (var sub : e.subElements) src.sendSuccess(() -> Component.literal("- ").append(Component.literal(sub.displayName).withStyle(sub.color)), false);
                return 1;
            }
        }
    }

    // ---- level ----

    private static LiteralArgumentBuilder<CommandSourceStack> levelNode(String name) {
        return Commands.literal(name)
                .executes(c -> levelInfo(c.getSource(), c.getSource().getPlayerOrException()))
                .then(Commands.literal("moves").executes(c -> moves(c.getSource().getPlayerOrException())))
                .then(Commands.literal("list").executes(c -> moves(c.getSource().getPlayerOrException())))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("level", IntegerArgumentType.integer(1))
                                        .executes(c -> {
                                            ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                            BendingPlayer bp = BendingData.get(t);
                                            Leveling.setLevel(t, bp, IntegerArgumentType.getInteger(c, "level"));
                                            say(c.getSource(), t.getName().getString() + " is now bending level " + Leveling.level(bp) + ".", ChatFormatting.GOLD);
                                            return 1;
                                        }))))
                .then(Commands.literal("addxp").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg())
                                        .executes(c -> {
                                            ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                            BendingPlayer bp = BendingData.get(t);
                                            long amount = LongArgumentType.getLong(c, "amount");
                                            Leveling.addXp(t, bp, amount);
                                            say(c.getSource(), "Gave " + amount + " XP to " + t.getName().getString() + " (level " + Leveling.level(bp) + ").", ChatFormatting.GOLD);
                                            return 1;
                                        }))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> {
                                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                                    Leveling.reset(t, BendingData.get(t));
                                    say(c.getSource(), t.getName().getString() + "'s bending level has been reset.", ChatFormatting.GOLD);
                                    return 1;
                                })))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> levelInfo(c.getSource(), EntityArgument.getPlayer(c, "player"))));
    }

    private static int levelInfo(CommandSourceStack src, ServerPlayer target) {
        BendingPlayer bp = BendingData.get(target);
        int level = Leveling.level(bp);
        src.sendSuccess(() -> Component.literal(target.getName().getString()).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" - Bending Level ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(String.valueOf(level)).withStyle(ChatFormatting.WHITE)), false);
        if (level >= Leveling.maxLevel()) say(src, "Max level reached.", ChatFormatting.GRAY);
        else say(src, "XP: " + Leveling.xpIntoLevel(bp) + "/" + Leveling.xpToNext(level) + " to level " + (level + 1), ChatFormatting.GRAY);
        Element first = bp.primary();
        say(src, "Skill points: " + (first == null ? 0 : Skills.points(bp, first)) + " to spend (" + (first == null ? 0 : Skills.total(bp, first))
                + " total, 2 per level)", ChatFormatting.GRAY);
        // Every other element has its own level and points.
        for (Element e : Element.values()) {
            if (!bp.hasElement(e) || e == first) continue;
            int l = Leveling.level(bp, e);
            say(src, e.displayName + ": level " + l + " (" + Leveling.xpIntoLevel(bp, e) + "/" + Leveling.xpToNext(l) + " XP), "
                    + Skills.points(bp, e) + " skill points to spend", e.color);
        }
        int m = com.avatarawakens.korraforge.core.SkillTree.milestones(level);
        double dmg = com.avatarawakens.korraforge.core.SkillTree.milestoneFactor(level, "Damage");
        double cd = com.avatarawakens.korraforge.core.SkillTree.milestoneFactor(level, "Cooldown");
        say(src, "Milestones: " + m + " (all moves +" + com.avatarawakens.korraforge.core.SkillTree.trim((dmg - 1) * 100) + "% damage, -"
                + com.avatarawakens.korraforge.core.SkillTree.trim((1 - cd) * 100) + "% cooldown). Next at level "
                + com.avatarawakens.korraforge.core.SkillTree.nextMilestone(level) + ".", ChatFormatting.GRAY);
        if (!Leveling.enabled()) say(src, "(Leveling is turned off on this server.)", ChatFormatting.DARK_GRAY);
        return 1;
    }

    private static int moves(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        if (!Leveling.enabled() || Leveling.bypasses(bp)) {
            player.sendSystemMessage(Component.literal("You are not limited by level - every move is unlocked.").withStyle(ChatFormatting.LIGHT_PURPLE));
            return 1;
        }
        boolean any = false;
        for (Element group : Element.values()) {
            if (!bp.hasElement(group)) continue;
            any = true;
            player.sendSystemMessage(Component.literal(group.displayName).withStyle(group.color, ChatFormatting.BOLD)
                    .append(Component.literal(" (weakest to strongest)").withStyle(ChatFormatting.GRAY)));
            List<Ability> list = Leveling.available(bp, group);
            for (int i = 0; i < list.size(); i++) {
                Ability a = list.get(i);
                if (Leveling.isUnlockedAt(bp, list, i)) {
                    player.sendSystemMessage(Component.literal(" + ").withStyle(ChatFormatting.GREEN).append(Component.literal(a.name).withStyle(a.color())));
                } else {
                    int need = Leveling.unlockLevelAt(list, i);
                    player.sendSystemMessage(Component.literal(" - " + a.name + (need > 0 ? " (level " + need + ")" : com.avatarawakens.korraforge.core.SkillTree.forMove(a.name) != null ? " (unlock it on your skill tree)" : " (locked)")).withStyle(ChatFormatting.DARK_GRAY));
                }
            }
        }
        if (!any) player.sendSystemMessage(Component.literal("You have no element yet, so there are no moves to show.").withStyle(ChatFormatting.RED));
        return 1;
    }

    // ---- world events ----

    private static LiteralArgumentBuilder<CommandSourceStack> eventNode(String name) {
        return Commands.literal(name)
                .executes(c -> current(c, null))
                .then(Commands.literal("current").executes(c -> current(c, null))
                        .then(Commands.argument("event", StringArgumentType.word()).suggests(EVENTS)
                                .executes(c -> current(c, StringArgumentType.getString(c, "event")))))
                .then(Commands.literal("list").executes(RpgCommand::listEvents))
                .then(Commands.literal("end").requires(s -> s.hasPermission(2)).executes(c -> end(c, null))
                        .then(Commands.argument("event", StringArgumentType.word()).suggests(EVENTS)
                                .executes(c -> end(c, StringArgumentType.getString(c, "event")))))
                .then(Commands.literal("skip").requires(s -> s.hasPermission(2)).executes(c -> skip(c, null, true))
                        .then(Commands.argument("event", StringArgumentType.word()).suggests(EVENTS)
                                .executes(c -> skip(c, StringArgumentType.getString(c, "event"), true))))
                .then(Commands.literal("noskip").requires(s -> s.hasPermission(2)).executes(c -> skip(c, null, false))
                        .then(Commands.argument("event", StringArgumentType.word()).suggests(EVENTS)
                                .executes(c -> skip(c, StringArgumentType.getString(c, "event"), false))))
                .then(Commands.literal("start").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("event", StringArgumentType.word()).suggests(EVENTS)
                                .executes(c -> start(c, StringArgumentType.getString(c, "event")))));
    }

    private static ServerLevel level(CommandContext<CommandSourceStack> c) {
        return c.getSource().getLevel();
    }

    private static WorldEvent find(CommandContext<CommandSourceStack> c, String name) {
        WorldEvent e = WorldEvents.get(name);
        if (e == null) c.getSource().sendFailure(Component.literal("That is not a known WorldEvent!"));
        return e;
    }

    private static int current(CommandContext<CommandSourceStack> c, String name) {
        List<WorldEvent> now = WorldEvents.happening(level(c));
        if (now.isEmpty()) {
            c.getSource().sendFailure(Component.literal("There are no current WorldEvents happening in this world."));
            return 0;
        }
        if (name == null) {
            say(c.getSource(), "Current WorldEvents: ", ChatFormatting.YELLOW);
            for (WorldEvent e : now) say(c.getSource(), "- " + e.name, e.textColor);
            return 1;
        }
        WorldEvent e = find(c, name);
        if (e == null) return 0;
        if (WorldEvents.isHappening(level(c), e)) say(c.getSource(), "That event is currently happening in this world!", ChatFormatting.GOLD);
        else c.getSource().sendFailure(Component.literal("That event is currently not happening in this world!"));
        return 1;
    }

    private static int listEvents(CommandContext<CommandSourceStack> c) {
        say(c.getSource(), "World events:", ChatFormatting.YELLOW);
        for (WorldEvent e : WorldEvents.all()) {
            String when = switch (e.time) {
                case DAY -> "day";
                case NIGHT -> "night";
                case BOTH -> "full day";
            };
            c.getSource().sendSuccess(() -> Component.literal("- " + e.name).withStyle(e.textColor)
                    .append(Component.literal(" (every " + e.frequency + " days, " + when + ", " + (e.modifier <= 0 ? "stops bending" : "x" + e.modifier) + ")")
                            .withStyle(ChatFormatting.GRAY)), false);
        }
        return 1;
    }

    private static int end(CommandContext<CommandSourceStack> c, String name) {
        ServerLevel level = level(c);
        if (WorldEvents.happening(level).isEmpty()) {
            c.getSource().sendFailure(Component.literal("There is no WorldEvent to end at the moment."));
            return 0;
        }
        if (name == null) {
            WorldEvents.endAll(level);
            say(c.getSource(), "All WorldEvents have been ended!", ChatFormatting.GOLD);
            return 1;
        }
        WorldEvent e = find(c, name);
        if (e == null) return 0;
        if (!WorldEvents.end(level, e, false)) {
            c.getSource().sendFailure(Component.literal("That event is currently not happening in this world!"));
            return 0;
        }
        say(c.getSource(), "You have ended the " + e.name + " event!", ChatFormatting.GOLD);
        return 1;
    }

    private static int skip(CommandContext<CommandSourceStack> c, String name, boolean skip) {
        ServerLevel level = level(c);
        if (name == null) {
            for (WorldEvent e : WorldEvents.all()) WorldEvents.setSkipping(level, e, skip);
            say(c.getSource(), skip ? "All WorldEvents have been set to be skipped, if they weren't already!"
                    : "All WorldEvents have been set to not be skipped, if they already were!", ChatFormatting.GOLD);
            return 1;
        }
        WorldEvent e = find(c, name);
        if (e == null) return 0;
        if (WorldEvents.setSkipping(level, e, skip)) {
            say(c.getSource(), skip ? "You have set to skip the next " + e.name + " event!" : "You have set to not skip the next " + e.name + " event!", ChatFormatting.GOLD);
        } else {
            c.getSource().sendFailure(Component.literal(skip ? "Someone has already set to skip the next " + e.name + " event!"
                    : "The " + e.name + " event was not set to skip!"));
        }
        return 1;
    }

    private static int start(CommandContext<CommandSourceStack> c, String name) {
        ServerLevel level = level(c);
        if (!WorldEvents.eventsAllowed(level)) {
            c.getSource().sendFailure(Component.literal("Cannot start a WorldEvent in this world type!"));
            return 0;
        }
        WorldEvent e = find(c, name);
        if (e == null) return 0;
        if (WorldEvents.isHappening(level, e)) {
            c.getSource().sendFailure(Component.literal("That WorldEvent is already happening!"));
            return 0;
        }
        if (!WorldEvents.startByCommand(level, e)) {
            c.getSource().sendFailure(Component.literal("A running event is stopping " + e.name + " from starting."));
            return 0;
        }
        say(c.getSource(), "Successfully started the " + e.name + " event!", ChatFormatting.GOLD);
        return 1;
    }

    // ---- avatar ----

    private static int avatar(CommandSourceStack src, String target) throws CommandSyntaxException {
        if (!Avatar.enabled()) {
            src.sendFailure(Component.literal("The avatar system is disabled on this server. Turn on Avatar.Enabled in config/korraforge-rpg.toml."));
            return 0;
        }
        if (target.equalsIgnoreCase("--list")) {
            say(src, "Avatar Past Lives:", ChatFormatting.DARK_PURPLE);
            for (String n : Avatar.pastNames()) say(src, "- " + n, ChatFormatting.WHITE);
            return 1;
        }
        if (target.equalsIgnoreCase("--clear")) {
            Avatar.clearPast();
            say(src, "Successfully cleared all past avatars!", ChatFormatting.GREEN);
            return 1;
        }
        ServerPlayer player = src.getServer().getPlayerList().getPlayerByName(target);
        if (player == null) {
            src.sendFailure(Component.literal("Player not found!"));
            return 0;
        }
        if (Avatar.hasBeenAvatar(player.getUUID())) {
            src.sendFailure(Component.literal("Player has already been the avatar!"));
            return 0;
        }
        Avatar.set(src.getServer(), player);
        MutableComponent msg = Component.literal(player.getName().getString()).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" has been declared avatar!").withStyle(ChatFormatting.DARK_PURPLE));
        src.getServer().getPlayerList().broadcastSystemMessage(msg, false);
        return 1;
    }

    private static void say(CommandSourceStack src, String text, ChatFormatting color) {
        src.sendSuccess(() -> Component.literal(text).withStyle(color), false);
    }
}
