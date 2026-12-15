package com.avatarawakens.korraforge.core;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** /bending (alias /b): choose, add, remove, bind, unbind, clear, display, help, who. add/remove also take sub-elements. */
public final class BendingCommand {
    private BendingCommand() {}

    private static final SuggestionProvider<CommandSourceStack> ELEMENTS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Element.values())
                    .map(e -> e.name().toLowerCase(Locale.ROOT)), b);

    private static final SuggestionProvider<CommandSourceStack> ELEMENTS_AND_SUBS = (c, b) ->
            SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                    Arrays.stream(Element.values()).map(e -> e.name().toLowerCase(Locale.ROOT)),
                    Arrays.stream(SubElement.values()).map(s -> s.displayName.toLowerCase(Locale.ROOT))), b);

    private static final SuggestionProvider<CommandSourceStack> ABILITIES = (c, b) ->
            SharedSuggestionProvider.suggest(Abilities.all().stream().map(a -> a.name), b);

    private static final SuggestionProvider<CommandSourceStack> HELP_NAMES = (c, b) ->
            SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(Abilities.all().stream().map(a -> a.name),
                    com.avatarawakens.korraforge.combo.Combos.all().stream().map(a -> a.name)), b);

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralCommandNode<CommandSourceStack> root = d.register(Commands.literal("bending")
                .executes(c -> help(c.getSource()))
                .then(Commands.literal("choose")
                        .then(Commands.argument("element", StringArgumentType.word()).suggests(ELEMENTS)
                                .executes(c -> choose(c, c.getSource().getPlayerOrException(), false))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .requires(s -> s.hasPermission(2))
                                        .executes(c -> choose(c, EntityArgument.getPlayer(c, "player"), true)))))
                .then(Commands.literal("add").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("element", StringArgumentType.word()).suggests(ELEMENTS_AND_SUBS)
                                .executes(c -> add(c, c.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> add(c, EntityArgument.getPlayer(c, "player"))))))
                .then(Commands.literal("remove").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> remove(c, EntityArgument.getPlayer(c, "player"), null))
                                .then(Commands.argument("element", StringArgumentType.word()).suggests(ELEMENTS_AND_SUBS)
                                        .executes(c -> remove(c, EntityArgument.getPlayer(c, "player"),
                                                StringArgumentType.getString(c, "element"))))))
                .then(Commands.literal("bind")
                        .then(Commands.argument("ability", StringArgumentType.word()).suggests(ABILITIES)
                                .executes(BendingCommand::bind)))
                .then(Commands.literal("unbind")
                        .then(Commands.argument("ability", StringArgumentType.word()).suggests(ABILITIES)
                                .executes(BendingCommand::unbind)))
                .then(Commands.literal("clear").executes(BendingCommand::clear))
                .then(Commands.literal("board").executes(BendingCommand::toggleBoard))
                .then(Commands.literal("toggle").executes(c -> {
                    toggle(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(com.avatarawakens.korraforge.rpg.RpgCommand.node())
                .then(com.avatarawakens.korraforge.team.Teams.command())
                .then(Commands.literal("display")
                        .executes(c -> displayBinds(c.getSource()))
                        .then(Commands.argument("element", StringArgumentType.word()).suggests(ELEMENTS_AND_SUBS)
                                .executes(c -> displayElement(c.getSource(), StringArgumentType.getString(c, "element")))))
                .then(Commands.literal("help")
                        .executes(c -> help(c.getSource()))
                        .then(Commands.argument("ability", StringArgumentType.word()).suggests(HELP_NAMES)
                                .executes(c -> abilityHelp(c.getSource(), StringArgumentType.getString(c, "ability")))))
                .then(Commands.literal("who")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> who(c.getSource(), EntityArgument.getPlayer(c, "player"))))));

        d.register(Commands.literal("b").redirect(root).executes(c -> help(c.getSource())));
    }

    // ---- handlers ----

    private static Element element(CommandContext<CommandSourceStack> c) {
        Element e = Element.fromName(StringArgumentType.getString(c, "element"));
        if (e == null) c.getSource().sendFailure(Component.literal("Unknown element. Use air, water, earth, fire or chi."));
        return e;
    }

    private static int choose(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean forOther) {
        Element e = element(c);
        if (e == null) return 0;
        BendingPlayer bp = BendingData.get(target);
        if (!forOther && bp.hasAnyElement() && !c.getSource().hasPermission(2)) {
            c.getSource().sendFailure(Component.literal("You've already chosen an element. Ask an admin to change it."));
            return 0;
        }
        if (com.avatarawakens.korraforge.rpg.Avatar.isCurrent(target.getUUID())) {
            com.avatarawakens.korraforge.rpg.Avatar.revoke(target.getServer(), target.getUUID());
        }
        AbilityManager.removeAll(target);
        bp.setElement(e);
        bp.save(target);
        BendingItem.ensure(target, bp, true);
        target.sendSystemMessage(Component.literal("You are now " + benderName(e) + ".").withStyle(e.color));
        wheelHint(target);
        if (forOther) ok(c.getSource(), target.getName().getString() + " is now " + benderName(e) + ".");
        return 1;
    }

    /** "an Airbender", "a Chiblocker". */
    public static String benderName(Element e) {
        return e == Element.CHI ? "a Chiblocker" : (e == Element.AIR || e == Element.EARTH ? "an " : "a ") + e.displayName + "bender";
    }

    /**
     * Choosing an element from the bending menu: the first one, or another for a player who has earned the right to
     * more (see {@link #grantElementPick}). An extra element starts at level 1 with its own skill tree; nothing the
     * player already has is touched, and their wheel grows by 5.
     */
    public static void chooseFromMenu(ServerPlayer player, Element e) {
        BendingPlayer bp = BendingData.get(player);
        if (bp.hasElement(e) || !bp.canChooseMore()) {
            player.sendSystemMessage(Component.literal("You've already chosen an element. Ask an admin to change it.").withStyle(ChatFormatting.RED));
            return;
        }
        if (bp.hasAnyElement()) {
            bp.addElement(e);
            bp.save(player);
            player.sendSystemMessage(Component.literal("You can now bend " + e.displayName + " as well!").withStyle(e.color, ChatFormatting.BOLD));
            com.avatarawakens.korraforge.spirit.SpiritRealm.flightCheck(player);   // air, for someone who has seen the realm: Flight too
            player.sendSystemMessage(Component.literal("It starts at level 1 with its own skill tree: click its icon in the bending menu (Shift+F). "
                    + "Your wheel now holds " + bp.wheelSize() + " moves, from any of your elements.").withStyle(ChatFormatting.GRAY));
            int left = bp.maxElements() - bp.getElements().size();
            if (left > 0 && bp.getElements().size() < Element.values().length) {
                player.sendSystemMessage(Component.literal("You can still choose " + left + " more.").withStyle(ChatFormatting.GOLD));
            }
            return;
        }
        bp.setElement(e);
        bp.save(player);
        BendingItem.ensure(player, bp, true);
        player.sendSystemMessage(Component.literal("You are now " + benderName(e) + ".").withStyle(e.color));
        wheelHint(player);
        com.avatarawakens.korraforge.spirit.SpiritRealm.flightCheck(player);
    }

    /**
     * Give a player the right to choose one more element (what beating an Avatar spirit earns). Returns false if they
     * already have, or can already choose, every element.
     */
    public static boolean grantElementPick(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        if (bp.maxElements() >= Element.values().length) return false;
        bp.setBonusElements(bp.getBonusElements() + 1);
        bp.save(player);
        com.avatarawakens.korraforge.net.Network.syncWheel(player, false);   // 2.15.1: artifacts grow stronger
        player.sendSystemMessage(Component.literal("Your artifact grows stronger.").withStyle(ChatFormatting.LIGHT_PURPLE));
        player.sendSystemMessage(Component.literal("You may choose a new element! ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .append(Component.literal("Press Shift+F and click the element you want.").withStyle(ChatFormatting.GRAY)));
        return true;
    }

    /** How to bend now that moves are on a wheel. */
    public static void wheelHint(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("Press Shift+F to open the bending menu: spend skill points on your skill tree to unlock moves, then add them to your move wheel. Then hold F to pick a move, and hold your bending item to bend. Ctrl+F turns bending on or off.")
                .withStyle(ChatFormatting.GRAY));
    }

    /**
     * Start over from the bending menu: remove the player's element, sub-elements and binds and reset their bending
     * level, so they can choose a new element. (Unlike an admin's /bending remove, they're allowed to choose again.)
     */
    public static void startOver(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        if (com.avatarawakens.korraforge.rpg.Avatar.isCurrent(player.getUUID())) {
            com.avatarawakens.korraforge.rpg.Avatar.revoke(player.getServer(), player.getUUID());
        }
        AbilityManager.removeAll(player);
        bp.setAll(java.util.EnumSet.noneOf(Element.class), java.util.EnumSet.noneOf(SubElement.class), java.util.EnumSet.noneOf(SubElement.class));
        bp.clearWheel();
        bp.clearRanks();
        bp.clearXp();
        bp.setToggled(true);
        bp.save(player);
        BendingBoard.hide(player);
        // The elements they earned from Avatar spirits aren't lost: they get to choose that many again.
        int n = bp.maxElements();
        player.sendSystemMessage(Component.literal("Your bending has been reset. Choose " + (n > 1 ? n + " elements" : "a new element")
                + " in the bending menu to begin again.").withStyle(ChatFormatting.GOLD));
    }

    /** Turn a player's bending on or off (/bending toggle, Shift+F). */
    public static void toggle(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        bp.setToggled(!bp.isToggled());
        bp.save(player);
        if (!bp.isToggled()) AbilityManager.removeAll(player);
        player.displayClientMessage(bp.isToggled() ? Component.literal("Your bending has been toggled back on.").withStyle(ChatFormatting.GREEN)
                : Component.literal("Your bending has been toggled off. You won't be able to use any abilities until you toggle it back.")
                .withStyle(ChatFormatting.RED), false);
    }

    /** Put an ability on the player's move wheel if they can. Returns the reason it can't, or null when added. */
    public static Component bindAbility(ServerPlayer p, Ability a) {
        BendingPlayer bp = BendingData.get(p);
        if (!bp.hasElement(a.element)) return Component.literal("You can't bend " + a.element.displayName + ".").withStyle(ChatFormatting.RED);
        if (!bp.canUse(a)) {
            if (a.partner != null) return Component.literal(a.name + " needs both " + a.element.displayName + " and " + a.partner.displayName + ".").withStyle(ChatFormatting.RED);
            return Component.literal("You need " + a.subElement.displayName + "bending to use " + a.name + ".").withStyle(ChatFormatting.RED);
        }
        if (!com.avatarawakens.korraforge.rpg.Leveling.isUnlocked(p, bp, a)) {
            int need = com.avatarawakens.korraforge.rpg.Leveling.unlockLevelFor(bp, a);
            if (SkillTree.forMove(a.name) != null || a.partner != null) {
                return Component.literal(a.name + " is locked. Unlock it on your skill tree (Shift+F).").withStyle(ChatFormatting.RED);
            }
            return Component.literal(a.name + " is locked" + (need > 0 ? " until bending level " + need : "") + ". Use /bending rpg level moves to see your moves.")
                    .withStyle(ChatFormatting.RED);
        }
        if (bp.onWheel(a.name)) return Component.literal(a.name + " is already on your wheel.").withStyle(ChatFormatting.YELLOW);
        if (bp.isWheelFull()) return Component.literal("Your wheel is full (" + bp.wheelSize() + " moves). Take a move off first.").withStyle(ChatFormatting.RED);
        bp.addToWheel(a.name);
        bp.save(p);
        com.avatarawakens.korraforge.net.Network.syncWheel(p, false);
        return null;
    }

    private static int add(CommandContext<CommandSourceStack> c, ServerPlayer target) {
        SubElement sub = SubElement.fromName(StringArgumentType.getString(c, "element"));
        if (sub != null) {
            BendingPlayer bp = BendingData.get(target);
            bp.addSubElement(sub);
            bp.save(target);
            target.sendSystemMessage(Component.literal("You can now use ").append(name(sub)).append("bending."));
            ok(c.getSource(), "Added " + sub.displayName + " to " + target.getName().getString() + ".");
            return 1;
        }
        Element e = element(c);
        if (e == null) return 0;
        BendingPlayer bp = BendingData.get(target);
        bp.addElement(e);
        bp.save(target);
        target.sendSystemMessage(Component.literal("You can now bend ").append(name(e)).append("."));
        ok(c.getSource(), "Added " + e.displayName + " to " + target.getName().getString() + ".");
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> c, ServerPlayer target, String elementName) {
        BendingPlayer bp = BendingData.get(target);
        // Removing bending from the avatar ends their avatar life first (ProjectKorraRPG does the same).
        if (com.avatarawakens.korraforge.rpg.Avatar.isCurrent(target.getUUID())) {
            com.avatarawakens.korraforge.rpg.Avatar.revoke(target.getServer(), target.getUUID());
        }
        if (elementName == null) {
            bp.removeAllElements();
            AbilityManager.removeAll(target);
            ok(c.getSource(), "Removed all bending from " + target.getName().getString() + ".");
        } else {
            SubElement sub = SubElement.fromName(elementName);
            Element e = Element.fromName(elementName);
            if (sub != null) {
                bp.removeSubElement(sub);
                com.avatarawakens.korraforge.rpg.Leveling.enforceBinds(target, bp);
                ok(c.getSource(), "Removed " + sub.displayName + " from " + target.getName().getString() + ".");
                bp.save(target);
                return 1;
            }
            if (e == null) {
                c.getSource().sendFailure(Component.literal("Unknown element."));
                return 0;
            }
            bp.removeElement(e);
            com.avatarawakens.korraforge.rpg.Leveling.enforceBinds(target, bp);
            ok(c.getSource(), "Removed " + e.displayName + " from " + target.getName().getString() + ".");
        }
        bp.save(target);
        return 1;
    }

    private static int bind(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Ability a = Abilities.get(StringArgumentType.getString(c, "ability"));
        if (a == null) {
            c.getSource().sendFailure(Component.literal("Unknown ability. Use /bending display to see yours."));
            return 0;
        }
        Component error = bindAbility(p, a);
        if (error != null) {
            c.getSource().sendFailure(error);
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("Added ").append(Component.literal(a.name).withStyle(a.color()))
                .append(" to your move wheel."), false);
        return 1;
    }

    private static int unbind(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BendingPlayer bp = BendingData.get(p);
        String name = StringArgumentType.getString(c, "ability");
        if (!bp.removeFromWheel(name)) {
            c.getSource().sendFailure(Component.literal(name + " isn't on your wheel."));
            return 0;
        }
        bp.save(p);
        com.avatarawakens.korraforge.net.Network.syncWheel(p, false);
        ok(c.getSource(), "Took " + name + " off your move wheel.");
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BendingPlayer bp = BendingData.get(p);
        bp.clearWheel();
        bp.save(p);
        com.avatarawakens.korraforge.net.Network.syncWheel(p, false);
        ok(c.getSource(), "Cleared your move wheel.");
        return 1;
    }

    private static int toggleBoard(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BendingPlayer bp = BendingData.get(p);
        bp.setBoardEnabled(!bp.isBoardEnabled());
        bp.save(p);
        if (bp.isBoardEnabled()) BendingBoard.update(p, bp);
        else BendingBoard.hide(p);
        ok(c.getSource(), bp.isBoardEnabled() ? "Bending board shown." : "Bending board hidden.");
        return 1;
    }

    private static int displayBinds(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        BendingPlayer bp = BendingData.get(p);
        if (!bp.hasAnyElement()) {
            src.sendFailure(Component.literal("You don't have an element yet. Use /bending choose <element>."));
            return 0;
        }
        var wheel = bp.getWheel();
        src.sendSuccess(() -> Component.literal("Your move wheel (" + wheel.size() + "/" + bp.wheelSize() + "):").withStyle(ChatFormatting.BOLD), false);
        if (wheel.isEmpty()) src.sendSuccess(() -> Component.literal("(empty) Add moves with Shift+F or /bending bind <ability>").withStyle(ChatFormatting.DARK_GRAY), false);
        for (int i = 0; i < wheel.size(); i++) {
            Ability a = Abilities.get(wheel.get(i));
            boolean sel = i == bp.getSelected();
            MutableComponent line = Component.literal((sel ? "> " : "  ") + (i + 1) + ". ");
            line.append(a == null ? Component.literal(wheel.get(i)).withStyle(ChatFormatting.DARK_GRAY)
                    : Component.literal(a.name).withStyle(a.color()));
            src.sendSuccess(() -> line, false);
        }
        String els = bp.getElements().stream().map(e -> e.displayName.toLowerCase(Locale.ROOT)).collect(Collectors.joining(" "));
        src.sendSuccess(() -> Component.literal("See your abilities with /bending display " + els).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int displayElement(CommandSourceStack src, String elementName) {
        SubElement sub = SubElement.fromName(elementName);
        if (sub != null) {
            var subs = Abilities.bySubElement(sub);
            if (subs.isEmpty()) {
                src.sendSuccess(() -> Component.literal("No " + sub.displayName + " abilities are ported yet.").withStyle(ChatFormatting.GRAY), false);
                return 1;
            }
            src.sendSuccess(() -> name(sub).append(" abilities:").withStyle(ChatFormatting.BOLD), false);
            for (Ability a : subs) {
                src.sendSuccess(() -> Component.literal(a.name).withStyle(a.color())
                        .append(Component.literal(" - " + a.description).withStyle(ChatFormatting.GRAY)), false);
            }
            return 1;
        }
        Element e = Element.fromName(elementName);
        if (e == null) {
            src.sendFailure(Component.literal("Unknown element."));
            return 0;
        }
        var list = Abilities.byElement(e);
        if (list.isEmpty()) {
            src.sendSuccess(() -> Component.literal("No " + e.displayName + " abilities are ported yet.").withStyle(ChatFormatting.GRAY), false);
            return 1;
        }
        src.sendSuccess(() -> name(e).append(" abilities:").withStyle(ChatFormatting.BOLD), false);
        for (Ability a : list) {
            src.sendSuccess(() -> Component.literal(a.name).withStyle(a.color())
                    .append(Component.literal(" - " + a.description).withStyle(ChatFormatting.GRAY)), false);
        }
        var combos = com.avatarawakens.korraforge.combo.Combos.byElement(e);
        if (!combos.isEmpty()) {
            src.sendSuccess(() -> name(e).append(" combos:").withStyle(ChatFormatting.BOLD), false);
            for (Ability a : combos) {
                src.sendSuccess(() -> Component.literal(a.name).withStyle(a.color())
                        .append(Component.literal(" - " + a.instructions).withStyle(ChatFormatting.GRAY)), false);
            }
            src.sendSuccess(() -> Component.literal("Combos trigger on their own when you do the steps. /bending help <combo> for details.").withStyle(ChatFormatting.DARK_GRAY), false);
        }
        return 1;
    }

    private static int abilityHelp(CommandSourceStack src, String abilityName) {
        Ability found = Abilities.get(abilityName);
        if (found == null) found = com.avatarawakens.korraforge.combo.Combos.get(abilityName);
        if (found == null) {
            src.sendFailure(Component.literal("Unknown ability."));
            return 0;
        }
        final Ability a = found;
        src.sendSuccess(() -> Component.literal(a.name).withStyle(a.color(), ChatFormatting.BOLD), false);
        src.sendSuccess(() -> Component.literal(a.description), false);
        src.sendSuccess(() -> Component.literal(a.instructions).withStyle(ChatFormatting.GOLD), false);
        if (a instanceof com.avatarawakens.korraforge.combo.Combo combo) {
            src.sendSuccess(() -> Component.literal("Combo: " + com.avatarawakens.korraforge.combo.Combos.sequenceText(combo)).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int who(CommandSourceStack src, ServerPlayer target) {
        BendingPlayer bp = BendingData.get(target);
        MutableComponent line = Component.literal(target.getName().getString() + ": ");
        if (!bp.hasAnyElement()) line.append(Component.literal("no bending").withStyle(ChatFormatting.DARK_GRAY));
        else bp.getElements().forEach(e -> line.append(name(e)).append(" "));
        src.sendSuccess(() -> line, false);
        if (bp.hasAnyElement()) {
            MutableComponent subs = Component.literal("  Sub-elements: ").withStyle(ChatFormatting.GRAY);
            var list = bp.getSubElements();
            if (list.isEmpty()) subs.append(Component.literal("none").withStyle(ChatFormatting.DARK_GRAY));
            else list.forEach(s -> subs.append(name(s)).append(" "));
            src.sendSuccess(() -> subs, false);
        }
        return 1;
    }

    private static int help(CommandSourceStack src) {
        String[] lines = {
                "/bending choose <element> - pick your element",
                "/bending bind <ability> - add a move to your move wheel",
                "/bending display [element] - show your move wheel or an element's abilities",
                "/bending help <ability> - how to use an ability",
                "/bending unbind <ability>, /bending clear - take moves off your wheel",
                "/bending board - show or hide the bending board",
                "/bending toggle - turn your bending off or on (Shift+F also works)",
                "/bending rpg - levels, the bending menu, world events and the avatar",
                "/bending who <player> - see someone's elements and sub-elements",
                "/bending display ice (or lava, metal...) - a sub-element's abilities"
        };
        src.sendSuccess(() -> Component.literal("Bending commands (/b works too):").withStyle(ChatFormatting.BOLD), false);
        for (String l : lines) src.sendSuccess(() -> Component.literal(l).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static MutableComponent name(SubElement s) {
        return Component.literal(s.displayName).withStyle(s.color);
    }

    private static MutableComponent name(Element e) {
        return Component.literal(e.displayName).withStyle(e.color);
    }

    private static void ok(CommandSourceStack src, String msg) {
        src.sendSuccess(() -> Component.literal(msg), true);
    }
}
