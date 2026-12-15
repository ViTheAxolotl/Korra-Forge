package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.Abilities;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingCommand;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The bending menu from the Avatar Awakens ProjectKorraRPG build, as a server-side chest menu (no client mod needed).
 * Main page: your level and your element (or pick one if you have none). Element page: your moves in unlock order,
 * locked ones greyed out with the level they unlock at. Move page: description, how to use it, level bonuses and
 * a button to add it to (or take it off) your move wheel. Opened with Shift+F or /bending rpg menu.
 */
public final class BendingMenu {
    private static final int MOVES_PER_PAGE = 45;
    private static final List<Runnable> PENDING = new ArrayList<>();

    private enum View { MAIN, CONFIRM, RESET, ELEMENT, MOVE, WHEEL }

    /** On the Arrange Wheel page: the wheel position each player has picked up (to move it somewhere else). */
    private static final Map<java.util.UUID, Integer> PICKED = new HashMap<>();

    private record State(View view, Element element, String ability, int page) {}

    private BendingMenu() {}

    /** Run queued clicks after the click packet is done, so opening another page never happens mid-click. */
    public static void tick() {
        if (PENDING.isEmpty()) return;
        List<Runnable> run = new ArrayList<>(PENDING);
        PENDING.clear();
        run.forEach(Runnable::run);
    }

    public static void open(ServerPlayer player) {
        open(player, new State(View.MAIN, null, null, 0));
    }

    private static void open(ServerPlayer player, State state) {
        int rows = switch (state.view) {
            case MAIN -> 3;
            case CONFIRM, RESET -> 3;
            default -> 6;
        };
        Component title = switch (state.view) {
            case MAIN -> Component.literal("Bending").withStyle(ChatFormatting.DARK_AQUA);
            case CONFIRM -> Component.literal("Choose " + state.element.displayName + "?").withStyle(ChatFormatting.DARK_GREEN);
            case RESET -> Component.literal("Start over?").withStyle(ChatFormatting.DARK_RED);
            case ELEMENT -> Component.literal(state.element.displayName + " Moves").withStyle(ChatFormatting.DARK_AQUA);
            case MOVE -> Component.literal(state.ability).withStyle(ChatFormatting.DARK_AQUA);
            case WHEEL -> Component.literal("Arrange Your Wheel").withStyle(ChatFormatting.DARK_AQUA);
        };
        SimpleContainer container = new SimpleContainer(rows * 9);
        Map<Integer, Consumer<ServerPlayer>> actions = new HashMap<>();
        render(player, state, container, actions);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new Screen(id, inv, container, rows, actions, state), title));
    }

    /** Re-draw the page the player has open (after binding, toggling...). */
    private static void refresh(ServerPlayer player) {
        if (player.containerMenu instanceof Screen s) {
            s.actions.clear();
            for (int i = 0; i < s.container.getContainerSize(); i++) s.container.setItem(i, ItemStack.EMPTY);
            render(player, s.state, s.container, s.actions);
            s.broadcastChanges();
        }
    }

    /** True while the player has the bending menu open. */
    public static boolean isOpen(ServerPlayer player) {
        return player.containerMenu instanceof Screen;
    }

    /** A chest menu whose slots are buttons: clicks never move items. */
    private static final class Screen extends ChestMenu {
        final SimpleContainer container;
        final Map<Integer, Consumer<ServerPlayer>> actions;
        final State state;
        final int size;

        Screen(int id, Inventory inv, SimpleContainer container, int rows, Map<Integer, Consumer<ServerPlayer>> actions, State state) {
            super(rows == 3 ? MenuType.GENERIC_9x3 : MenuType.GENERIC_9x6, id, inv, container, rows);
            this.container = container;
            this.actions = actions;
            this.state = state;
            this.size = rows * 9;
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType, Player player) {
            if (player instanceof ServerPlayer sp && slotId >= 0 && slotId < size
                    && (clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE)) {
                Consumer<ServerPlayer> action = actions.get(slotId);
                if (action != null) PENDING.add(() -> {
                    if (sp.containerMenu == this) action.accept(sp);
                });
            }
            // Undo whatever the client predicted.
            setCarried(ItemStack.EMPTY);
            sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    // ---- pages ----

    private static void render(ServerPlayer player, State state, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        BendingPlayer bp = BendingData.get(player);
        switch (state.view) {
            case MAIN -> renderMain(player, bp, inv, actions);
            case CONFIRM -> renderConfirm(bp, state, inv, actions);
            case RESET -> renderReset(bp, inv, actions);
            case ELEMENT -> renderElement(player, bp, state, inv, actions);
            case MOVE -> renderMove(player, bp, state, inv, actions);
            case WHEEL -> renderWheel(player, bp, inv, actions);
        }
    }

    private static void renderMain(ServerPlayer player, BendingPlayer bp, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        inv.setItem(4, levelItem(bp));
        Element[] groups = Element.values();
        List<String> owned = new ArrayList<>();
        for (Element g : groups) if (bp.hasElement(g)) owned.add(g.displayName);
        int start = 9 + (9 - groups.length) / 2;
        for (int i = 0; i < groups.length; i++) {
            Element g = groups[i];
            int slot = start + i;
            MutableComponent name = Component.literal(g.displayName).withStyle(g.color, ChatFormatting.BOLD);
            if (bp.hasElement(g)) {
                List<Ability> available = Leveling.available(bp, g);
                int unlocked = Leveling.unlockedFor(bp, available);
                inv.setItem(slot, item(elementIcon(g), name, lines(
                        line("Your element", ChatFormatting.GREEN),
                        line("Moves unlocked: ", ChatFormatting.GRAY).append(line(unlocked + "", ChatFormatting.WHITE)).append(line("/" + available.size(), ChatFormatting.GRAY)),
                        line("", ChatFormatting.GRAY),
                        line("Click to see your moves", ChatFormatting.YELLOW)), true));
                actions.put(slot, p -> open(p, new State(View.ELEMENT, g, null, 0)));
            } else if (bp.isRemoved()) {
                inv.setItem(slot, item(Items.BARRIER, line(g.displayName, ChatFormatting.DARK_GRAY), lines(
                        line("Locked", ChatFormatting.RED), line("Your bending has been removed.", ChatFormatting.GRAY)), false));
            } else if (!owned.isEmpty()) {
                inv.setItem(slot, item(Items.GRAY_DYE, line(g.displayName, ChatFormatting.DARK_GRAY), lines(
                        line("Locked", ChatFormatting.RED), line("You already chose " + String.join(", ", owned) + ".", ChatFormatting.GRAY)), false));
            } else {
                inv.setItem(slot, item(elementIcon(g), name, lines(
                        line("You have not chosen an element yet.", ChatFormatting.GRAY), line("", ChatFormatting.GRAY),
                        line("Click to choose " + g.displayName, ChatFormatting.YELLOW),
                        line("You can only choose one - the others lock.", ChatFormatting.RED)), false));
                actions.put(slot, p -> open(p, new State(View.CONFIRM, g, null, 0)));
            }
        }
        boolean on = bp.isToggled();
        List<Component> controls = new ArrayList<>();
        controls.add(line("F", ChatFormatting.WHITE).append(line(" (hold): your move wheel", ChatFormatting.GRAY)));
        controls.add(line("Shift+F", ChatFormatting.WHITE).append(line(": this menu", ChatFormatting.GRAY)));
        controls.add(line("Ctrl+F", ChatFormatting.WHITE).append(line(": turn bending on or off", ChatFormatting.GRAY)));
        controls.add(line("Ctrl+scroll", ChatFormatting.WHITE).append(line(": change move (bending item in hand)", ChatFormatting.GRAY)));
        controls.add(line("", ChatFormatting.GRAY));
        int size = inv.getContainerSize();
        if (bp.hasAnyElement()) {
            controls.add(line(bp.getWheel().size() + "/" + BendingPlayer.WHEEL_SIZE + " moves on your wheel", ChatFormatting.GRAY));
            controls.add(line("Click to arrange your wheel", ChatFormatting.YELLOW));
            actions.put(size - 5, p -> {
                PICKED.remove(p.getUUID());
                open(p, new State(View.WHEEL, null, null, 0));
            });
        } else {
            controls.add(line("Choose an element first.", ChatFormatting.GRAY));
        }
        inv.setItem(size - 5, item(com.avatarawakens.korraforge.core.BendingItem.MENU_WHEEL.get(), line("Move Wheel", ChatFormatting.AQUA), controls, false));
        inv.setItem(size - 4, item(on ? Items.LIME_DYE : Items.RED_DYE, on ? line("Bending: ON", ChatFormatting.GREEN) : line("Bending: OFF", ChatFormatting.RED),
                lines(line("Click to " + (on ? "disable" : "enable") + " bending.", ChatFormatting.GRAY),
                        line("While it is off, your hotbar works normally.", ChatFormatting.GRAY)), false));
        actions.put(size - 4, p -> {
            BendingCommand.toggle(p);
            refresh(p);
        });
        if (bp.hasAnyElement()) {
            inv.setItem(size - 6, item(Items.RECOVERY_COMPASS, line("Start Over", ChatFormatting.RED), lines(
                    line("Remove your element and reset your", ChatFormatting.GRAY),
                    line("bending level, then choose a new", ChatFormatting.GRAY),
                    line("element and begin again.", ChatFormatting.GRAY),
                    line("", ChatFormatting.GRAY),
                    line("Click to continue - you'll be", ChatFormatting.YELLOW),
                    line("asked to confirm.", ChatFormatting.YELLOW)), false));
            actions.put(size - 6, p -> open(p, new State(View.RESET, null, null, 0)));
        }
    }

    /** "Are you sure?" page for starting over. */
    private static void renderReset(BendingPlayer bp, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        List<String> els = new ArrayList<>();
        for (Element e : Element.values()) if (bp.hasElement(e)) els.add(e.displayName);
        int level = Leveling.level(bp);
        inv.setItem(13, item(Items.BARRIER, Component.literal("This can't be undone!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), lines(
                line("You will lose:", ChatFormatting.GRAY),
                line(" - your element: ", ChatFormatting.GRAY).append(line(els.isEmpty() ? "none" : String.join(", ", els), ChatFormatting.WHITE)),
                line(" - your sub-elements and move wheel", ChatFormatting.GRAY),
                line(" - bending level " + level + " (" + bp.getXp() + " XP)", ChatFormatting.GRAY),
                line("", ChatFormatting.GRAY),
                line("You'll start again at level 1 and", ChatFormatting.GRAY),
                line("choose a new element.", ChatFormatting.GRAY)), false));
        inv.setItem(11, item(Items.RED_STAINED_GLASS_PANE, Component.literal("Yes, start over").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                lines(line("Remove my element and reset my level.", ChatFormatting.GRAY)), false));
        actions.put(11, p -> {
            BendingCommand.startOver(p);
            open(p);
        });
        inv.setItem(15, item(Items.LIME_STAINED_GLASS_PANE, Component.literal("No, keep my bending").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                lines(line("Go back without changing anything.", ChatFormatting.GRAY)), false));
        actions.put(15, BendingMenu::open);
    }

    private static void renderConfirm(BendingPlayer bp, State state, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        Element e = state.element;
        inv.setItem(13, item(elementIcon(e), Component.literal(e.displayName).withStyle(e.color, ChatFormatting.BOLD), lines(
                line("Choosing an element is permanent", ChatFormatting.GRAY), line("and locks all the others.", ChatFormatting.GRAY)), true));
        inv.setItem(11, item(Items.LIME_STAINED_GLASS_PANE, Component.literal("Confirm").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                lines(line("Become " + BendingCommand.benderName(e) + ".", ChatFormatting.GRAY)), false));
        actions.put(11, p -> {
            BendingCommand.chooseFromMenu(p, e);
            open(p);
        });
        inv.setItem(15, item(Items.RED_STAINED_GLASS_PANE, Component.literal("Cancel").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                lines(line("Go back without choosing.", ChatFormatting.GRAY)), false));
        actions.put(15, BendingMenu::open);
    }

    private static void renderElement(ServerPlayer player, BendingPlayer bp, State state, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        Element g = state.element;
        List<Ability> available = Leveling.available(bp, g);
        int pages = Math.max(1, (available.size() + MOVES_PER_PAGE - 1) / MOVES_PER_PAGE);
        int page = Math.max(0, Math.min(state.page, pages - 1));
        int first = page * MOVES_PER_PAGE;
        for (int i = first; i < available.size() && i < first + MOVES_PER_PAGE; i++) {
            Ability a = available.get(i);
            int slot = i - first;
            boolean open = Leveling.isUnlockedAt(bp, available, i);
            boolean onWheel = bp.onWheel(a.name);
            List<Component> lore = new ArrayList<>();
            if (a.subElement != null) lore.add(line("Type: ", ChatFormatting.GRAY).append(line(a.subElement.displayName, a.color())));
            if (open) {
                lore.add(line("Unlocked", ChatFormatting.GREEN));
                if (onWheel) lore.add(line("On your move wheel", ChatFormatting.AQUA));
            } else {
                int need = Leveling.unlockLevelAt(available, i);
                lore.add(line("Locked" + (need > 0 ? " - unlocks at level " + need : ""), ChatFormatting.RED));
            }
            lore.add(line("", ChatFormatting.GRAY));
            lore.add(line("Click for details", ChatFormatting.YELLOW));
            inv.setItem(slot, open ? item(iconFor(a, g), line(a.name, a.color()), lore, onWheel)
                    : item(Items.GRAY_DYE, line(a.name, ChatFormatting.DARK_GRAY), lore, false));
            actions.put(slot, p -> open(p, new State(View.MOVE, g, a.name, page)));
        }
        if (available.isEmpty()) {
            inv.setItem(22, item(Items.BARRIER, line("No moves", ChatFormatting.RED), lines(line("There are no moves for this element.", ChatFormatting.GRAY)), false));
        }
        fillRow(inv, 45);
        inv.setItem(45, item(com.avatarawakens.korraforge.core.BendingItem.MENU_BACK.get(), line("Back", ChatFormatting.YELLOW), lines(line("Return to the element list.", ChatFormatting.GRAY)), false));
        actions.put(45, BendingMenu::open);
        inv.setItem(49, levelItem(bp));
        List<Component> comboLore = new ArrayList<>();
        for (var combo : com.avatarawakens.korraforge.combo.Combos.byElement(g)) {
            if (!bp.canUse(combo)) continue;
            if (!comboLore.isEmpty()) comboLore.add(line("", ChatFormatting.GRAY));
            comboLore.add(line(combo.name, combo.color()));
            comboLore.addAll(wrap(combo.instructions, 38));
        }
        if (!comboLore.isEmpty()) {
            comboLore.add(line("", ChatFormatting.GRAY));
            comboLore.add(line("Combos trigger on their own when you", ChatFormatting.DARK_GRAY));
            comboLore.add(line("do the steps with those moves bound.", ChatFormatting.DARK_GRAY));
            inv.setItem(53, item(Items.KNOWLEDGE_BOOK, line("Combos", ChatFormatting.GOLD), comboLore, true));
        }
        if (page > 0) {
            inv.setItem(48, item(Items.ARROW, line("Previous page", ChatFormatting.YELLOW), List.of(), false));
            actions.put(48, p -> open(p, new State(View.ELEMENT, g, null, page - 1)));
        }
        if (page < pages - 1) {
            inv.setItem(50, item(Items.ARROW, line("Next page", ChatFormatting.YELLOW), List.of(), false));
            actions.put(50, p -> open(p, new State(View.ELEMENT, g, null, page + 1)));
        }
    }

    private static void renderMove(ServerPlayer player, BendingPlayer bp, State state, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        Element g = state.element;
        Ability a = Abilities.get(state.ability);
        if (a == null) {
            inv.setItem(22, item(Items.BARRIER, line("Move not found", ChatFormatting.RED), List.of(), false));
            return;
        }
        List<Ability> available = Leveling.available(bp, g);
        int index = available.indexOf(a);
        boolean open = index >= 0 && Leveling.isUnlockedAt(bp, available, index);
        int need = index >= 0 ? Leveling.unlockLevelAt(available, index) : -1;
        List<Component> head = new ArrayList<>();
        head.add(line("Element: ", ChatFormatting.GRAY).append(line(a.subElement != null ? a.subElement.displayName : a.element.displayName, a.color())));
        head.add(open ? line("Unlocked", ChatFormatting.GREEN) : line("Locked" + (need > 0 ? " - unlocks at level " + need : ""), ChatFormatting.RED));
        inv.setItem(4, item(open ? iconFor(a, g) : Items.GRAY_DYE, Component.literal(a.name).withStyle(a.color(), ChatFormatting.BOLD), head, open));
        List<Component> description = wrap(a.description, 38);
        if (description.isEmpty()) description.add(line("No description available.", ChatFormatting.GRAY));
        inv.setItem(20, item(Items.BOOK, line("Description", ChatFormatting.GOLD), description, false));
        List<Component> how = wrap(a.instructions, 38);
        if (how.isEmpty()) how.add(line("No instructions listed.", ChatFormatting.GRAY));
        inv.setItem(22, item(Items.ARROW, line("How to use", ChatFormatting.GOLD), how, false));
        inv.setItem(24, item(Items.EXPERIENCE_BOTTLE, line("Level bonuses", ChatFormatting.GOLD), levelBonusLines(bp, a), false));
        // Move wheel: add this move to it, or take it off.
        int used = bp.getWheel().size();
        String count = used + "/" + BendingPlayer.WHEEL_SIZE + " moves on your wheel";
        ItemStack button;
        if (!open) {
            button = item(com.avatarawakens.korraforge.core.BendingItem.WHEEL_LOCKED.get(), line("Locked", ChatFormatting.RED),
                    lines(line("This move is locked" + (need > 0 ? " until level " + need + "." : "."), ChatFormatting.GRAY)), false);
        } else if (bp.onWheel(a.name)) {
            button = item(com.avatarawakens.korraforge.core.BendingItem.WHEEL_REMOVE.get(), line("On your move wheel", ChatFormatting.GREEN), lines(
                    line(count, ChatFormatting.GRAY), line("", ChatFormatting.GRAY), line("Click to take it off", ChatFormatting.YELLOW)), false);
            actions.put(40, p -> {
                BendingPlayer pb = BendingData.get(p);
                pb.removeFromWheel(a.name);
                pb.save(p);
                com.avatarawakens.korraforge.net.Network.syncWheel(p, false);
                refresh(p);
            });
        } else if (!bp.canUse(a)) {
            button = item(com.avatarawakens.korraforge.core.BendingItem.WHEEL_LOCKED.get(), line("Can't add", ChatFormatting.RED), lines(line("You can't use this move right now.", ChatFormatting.GRAY)), false);
        } else if (bp.isWheelFull()) {
            button = item(com.avatarawakens.korraforge.core.BendingItem.WHEEL_FULL.get(), line("Your wheel is full", ChatFormatting.GOLD), lines(
                    line(count, ChatFormatting.GRAY), line("Take a move off first.", ChatFormatting.GRAY)), false);
        } else {
            button = item(com.avatarawakens.korraforge.core.BendingItem.WHEEL_ADD.get(), line("Add to move wheel", ChatFormatting.WHITE), lines(
                    line(count, ChatFormatting.GRAY), line("", ChatFormatting.GRAY), line("Click to add it", ChatFormatting.YELLOW)), false);
            actions.put(40, p -> {
                Component error = BendingCommand.bindAbility(p, a);
                if (error != null) p.displayClientMessage(error, true);
                refresh(p);
            });
        }
        inv.setItem(40, button);
        fillRow(inv, 45);
        inv.setItem(45, item(com.avatarawakens.korraforge.core.BendingItem.MENU_BACK.get(), line("Back", ChatFormatting.YELLOW), lines(line("Return to " + g.displayName + " moves.", ChatFormatting.GRAY)), false));
        int backPage = state.page;
        actions.put(45, p -> open(p, new State(View.ELEMENT, g, null, backPage)));
        inv.setItem(49, levelItem(bp));
    }

    /**
     * Arrange Your Wheel: the wheel's 15 places in order (top of the wheel first, then clockwise; Ctrl+scroll goes
     * through them in this order too). Click a move to pick it up, then click where it should go.
     */
    private static void renderWheel(ServerPlayer player, BendingPlayer bp, SimpleContainer inv, Map<Integer, Consumer<ServerPlayer>> actions) {
        var wheel = bp.getWheel();
        Integer picked = PICKED.get(player.getUUID());
        if (picked != null && picked >= wheel.size()) {
            PICKED.remove(player.getUUID());
            picked = null;
        }
        inv.setItem(4, item(com.avatarawakens.korraforge.core.BendingItem.MENU_WHEEL.get(), line("Arrange your wheel", ChatFormatting.AQUA), lines(
                line("Click a move to pick it up, then", ChatFormatting.GRAY),
                line("click another move to swap them.", ChatFormatting.GRAY),
                line("", ChatFormatting.GRAY),
                line("Place 1 is the top of the wheel;", ChatFormatting.DARK_GRAY),
                line("the rest go clockwise. Ctrl+scroll", ChatFormatting.DARK_GRAY),
                line("goes through them in this order.", ChatFormatting.DARK_GRAY)), false));
        for (int i = 0; i < BendingPlayer.WHEEL_SIZE; i++) {
            int slot = 18 + i;
            final int index = i;
            if (i < wheel.size()) {
                Ability a = Abilities.get(wheel.get(i));
                String name = a == null ? wheel.get(i) : a.name;
                boolean isPicked = picked != null && picked == i;
                List<Component> lore = new ArrayList<>();
                if (i == bp.getSelected()) lore.add(line("Your current move", ChatFormatting.AQUA));
                if (isPicked) {
                    lore.add(line("Picked up", ChatFormatting.GOLD));
                    lore.add(line("Click again to put it back", ChatFormatting.YELLOW));
                } else if (picked != null) {
                    lore.add(line("Click to swap with your picked move", ChatFormatting.YELLOW));
                } else {
                    lore.add(line("Click to pick it up", ChatFormatting.YELLOW));
                }
                Item icon = a != null ? iconFor(a, a.element) : Items.PAPER;
                ItemStack stack = item(icon, line((i + 1) + ". " + name, isPicked ? ChatFormatting.GOLD : a != null ? a.color() : ChatFormatting.WHITE), lore, isPicked);
                stack.setCount(i + 1);
                inv.setItem(slot, stack);
            } else {
                inv.setItem(slot, item(Items.LIGHT_GRAY_STAINED_GLASS_PANE, line((i + 1) + ". Empty", ChatFormatting.DARK_GRAY), lines(
                        line(picked != null ? "Click to move your picked move to the end" : "Add moves from a move's page.", ChatFormatting.GRAY)), false));
            }
            actions.put(slot, p -> {
                BendingPlayer pb = BendingData.get(p);
                Integer from = PICKED.get(p.getUUID());
                if (from == null) {
                    if (index < pb.getWheel().size()) PICKED.put(p.getUUID(), index);
                } else {
                    PICKED.remove(p.getUUID());
                    if (from != index) {
                        // Dropped on another move: the two swap places. Dropped on an empty place: it moves to the end.
                        if (index < pb.getWheel().size()) pb.swapOnWheel(from, index);
                        else pb.moveOnWheel(from, pb.getWheel().size() - 1);
                        pb.save(p);
                        com.avatarawakens.korraforge.net.Network.syncWheel(p, false);
                    }
                }
                refresh(p);
            });
        }
        fillRow(inv, 45);
        inv.setItem(45, item(com.avatarawakens.korraforge.core.BendingItem.MENU_BACK.get(), line("Back", ChatFormatting.YELLOW), lines(line("Return to the main page.", ChatFormatting.GRAY)), false));
        actions.put(45, p -> {
            PICKED.remove(p.getUUID());
            open(p);
        });
        inv.setItem(49, levelItem(bp));
    }

    /** This move's numbers now, and what the next level changes them to. */
    private static List<Component> levelBonusLines(BendingPlayer bp, Ability ability) {
        int level = Leveling.level(bp);
        List<Component> out = new ArrayList<>();
        out.add(line("Your level: ", ChatFormatting.GRAY).append(line(String.valueOf(level), ChatFormatting.WHITE)));
        out.add(line("", ChatFormatting.GRAY));
        List<MoveStats.Stat> stats = MoveStats.of(ability);
        if (stats.isEmpty()) {
            out.add(line("This move has no numbers that", ChatFormatting.GRAY));
            out.add(line("change with your level.", ChatFormatting.GRAY));
            return out;
        }
        boolean maxed = !Leveling.enabled() || level >= Leveling.maxLevel();
        for (MoveStats.Stat st : stats) {
            double nowMult = Leveling.enabled() ? Leveling.multiplier(st.attribute(), level) : 1.0;
            double nextMult = Leveling.enabled() ? Leveling.multiplier(st.attribute(), level + 1) : 1.0;
            double now = st.base() * nowMult;
            double next = st.base() * nextMult;
            boolean better = Leveling.isImprovement(st.attribute(), nowMult);
            out.add(line(Leveling.pretty(st.attribute()) + ": ", ChatFormatting.WHITE)
                    .append(line(MoveStats.format(st.attribute(), now), nowMult == 1.0 ? ChatFormatting.WHITE : better ? ChatFormatting.GREEN : ChatFormatting.RED)));
            if (maxed || Math.abs(next - now) < 1.0e-9) {
                out.add(line("   maximum bonus reached", ChatFormatting.DARK_GRAY));
            } else {
                out.add(line("   level " + (level + 1) + ": ", ChatFormatting.DARK_GRAY)
                        .append(line(MoveStats.format(st.attribute(), next), ChatFormatting.GRAY))
                        .append(line(" (" + MoveStats.formatChange(st.attribute(), next - now) + ")", ChatFormatting.GREEN)));
            }
        }
        out.add(line("", ChatFormatting.GRAY));
        out.add(line("Full moons and other world events", ChatFormatting.DARK_GRAY));
        out.add(line("can boost these further.", ChatFormatting.DARK_GRAY));
        return out;
    }

    private static ItemStack levelItem(BendingPlayer bp) {
        int level = Leveling.level(bp);
        List<Component> lore = new ArrayList<>();
        if (level >= Leveling.maxLevel()) {
            lore.add(line("Maximum level reached", ChatFormatting.AQUA));
        } else {
            long into = Leveling.xpIntoLevel(bp);
            long need = Leveling.xpToNext(level);
            lore.add(line("XP: ", ChatFormatting.GRAY).append(line(String.valueOf(into), ChatFormatting.WHITE)).append(line("/" + need, ChatFormatting.GRAY)));
            lore.add(bar(into, need));
        }
        lore.add(line("Moves unlocked per element: ", ChatFormatting.GRAY).append(line(String.valueOf(Leveling.unlockedCount(level)), ChatFormatting.WHITE)));
        List<Component> bonuses = new ArrayList<>();
        for (String name : Leveling.scalingNames()) {
            double mult = Leveling.multiplier(name, level);
            if (mult == 1.0) continue;
            bonuses.add(line(Leveling.pretty(name) + ": ", ChatFormatting.GRAY)
                    .append(line(Leveling.format(mult), Leveling.isImprovement(name, mult) ? ChatFormatting.GREEN : ChatFormatting.RED)));
        }
        if (!bonuses.isEmpty()) {
            lore.add(line("", ChatFormatting.GRAY));
            lore.add(line("Move bonuses", ChatFormatting.GOLD));
            lore.addAll(bonuses);
        }
        return item(Items.EXPERIENCE_BOTTLE, Component.literal("Bending Level " + level).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), lore, false);
    }

    // ---- helpers ----


    private static String join(List<Integer> slots) {
        List<String> s = new ArrayList<>();
        for (Integer i : slots) s.add(String.valueOf(i));
        return String.join(", ", s);
    }

    private static Item elementIcon(Element e) {
        return switch (e) {
            case AIR -> Items.FEATHER;
            case WATER -> Items.WATER_BUCKET;
            case EARTH -> Items.GRASS_BLOCK;
            case FIRE -> Items.BLAZE_POWDER;
            case CHI -> Items.SHIELD;
        };
    }

    /** The move's own icon, or the element's generic one if it has none. */
    private static Item iconFor(Ability a, Element g) {
        Item icon = com.avatarawakens.korraforge.core.MoveIcons.get(a.name);
        return icon != null ? icon : moveIcon(g);
    }

    private static Item moveIcon(Element e) {
        return switch (e) {
            case AIR -> Items.FEATHER;
            case WATER -> Items.PRISMARINE_SHARD;
            case EARTH -> Items.CLAY_BALL;
            case FIRE -> Items.BLAZE_POWDER;
            case CHI -> Items.GOLD_NUGGET;
        };
    }

    private static void fillRow(SimpleContainer inv, int from) {
        for (int i = from; i < from + 9 && i < inv.getContainerSize(); i++) {
            inv.setItem(i, item(Items.GRAY_STAINED_GLASS_PANE, Component.literal(" "), List.of(), false));
        }
    }

    private static MutableComponent line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    private static List<Component> lines(Component... text) {
        return new ArrayList<>(List.of(text));
    }

    private static List<Component> wrap(String text, int width) {
        List<Component> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        for (String paragraph : text.split("\\r?\\n")) {
            StringBuilder lineText = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) continue;
                if (lineText.length() > 0 && lineText.length() + 1 + word.length() > width) {
                    out.add(line(lineText.toString(), ChatFormatting.GRAY));
                    lineText.setLength(0);
                }
                if (lineText.length() > 0) lineText.append(' ');
                lineText.append(word);
            }
            if (lineText.length() > 0) out.add(line(lineText.toString(), ChatFormatting.GRAY));
        }
        return out;
    }

    private static Component bar(long current, long max) {
        int total = 20;
        int filled = max <= 0 ? total : (int) Math.min(total, current * total / max);
        return line("|".repeat(filled), ChatFormatting.GREEN).append(line("|".repeat(total - filled), ChatFormatting.DARK_GRAY));
    }

    /** A button item with a name, lore lines (not italic) and an optional glow. All tooltips other than lore are hidden. */
    private static ItemStack item(Item item, Component name, List<Component> lore, boolean glow) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(name.copy().withStyle(s -> s.withItalic(false)));
        CompoundTag display = stack.getOrCreateTagElement("display");
        ListTag loreTag = new ListTag();
        for (Component c : lore) loreTag.add(StringTag.valueOf(Component.Serializer.toJson(c.copy().withStyle(s -> s.withItalic(false)))));
        display.put("Lore", loreTag);
        if (glow) stack.enchant(Enchantments.UNBREAKING, 1);
        stack.getOrCreateTag().putInt("HideFlags", 127);
        return stack;
    }
}
