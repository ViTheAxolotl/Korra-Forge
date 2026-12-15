package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.core.BendingCommand;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SubElement;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingSwapItemsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Hooks the RPG features into the game: element assignment, menu key, world events, avatar, XP bookkeeping. */
public class RpgEvents {

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        WorldEvents.load();
        Avatar.serverStarted(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        WorldEvents.clear();
        Avatar.serverStopped();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        WorldEvents.tick(event.getServer());
        Avatar.tick(event.getServer());
    }

    // Runs after BendingEvents' login handler (which loads the player's bending).
    /** 2.18.3: sleeping through the night ends any running world event right away. */
    @SubscribeEvent
    public void onSleepFinished(net.minecraftforge.event.level.SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) WorldEvents.endAll(level);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        BendingPlayer bp = BendingData.get(player);
        Avatar.onLogin(player);
        assignIfNeeded(player, bp);
        if (Leveling.enabled()) Leveling.enforceBinds(player, bp);
        if (!bp.hasAnyElement() && !bp.isRemoved()) promptChoose(player);
        else if (Leveling.enabled() && bp.hasAnyElement() && !Leveling.bypasses(bp) && Skills.points(bp) > 0) {
            player.sendSystemMessage(Component.literal("You have " + Skills.points(bp) + " skill points to spend! ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("Press Shift+F and open your element to see your skill tree.").withStyle(ChatFormatting.YELLOW)));
        }
    }

    /** Tell a player without an element how to pick one. */
    static void promptChoose(ServerPlayer player) {
        boolean key = RpgConfig.MENU_ENABLED.get() && RpgConfig.MENU_SWAP_KEY.get();
        String how = key ? "Press " + RpgConfig.MENU_KEY_NAME.get() + " to open the bending menu and choose your element."
                : "Use /bending rpg menu to choose your element.";
        player.sendSystemMessage(Component.literal("You haven't chosen an element yet! ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(how).withStyle(ChatFormatting.YELLOW)));
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Leveling.forget(player.getUUID());
            WorldEvents.forget(player);
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Avatar.onDeath(player);
    }

    // The F key (move wheel, Shift+F menu, Ctrl+F toggle) is handled by the Korra Forge client: see client/ClientEvents.

    // ---- random element on first join (ProjectKorraRPG's ElementAssign) ----

    static void assignIfNeeded(ServerPlayer player, BendingPlayer bp) {
        if (!RpgConfig.ASSIGN_ENABLED.get() || bp.hasAnyElement() || bp.isRemoved()) return;
        double roll = Math.random();
        double chance = 0;
        Element assign = null;
        for (Element e : Element.values()) {
            var c = RpgConfig.ELEMENT_CHANCES.get(e.displayName);
            if (c == null) continue;
            chance += c.get();
            if (roll < chance) {
                assign = e;
                break;
            }
        }
        if (assign == null) return;
        bp.setElement(assign);
        player.sendSystemMessage(Component.literal("You have been born as ").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(BendingCommand.benderName(assign).replaceFirst("^an? ", "")).withStyle(assign.color))
                .append(Component.literal("!").withStyle(ChatFormatting.YELLOW)));
        if (RpgConfig.SUB_ASSIGN_ENABLED.get()) rollSubElements(player, bp, assign);
        bp.save(player);
    }

    /** Roll each sub-element of the element: hits are given, standard ones that miss are taken away. */
    static void rollSubElements(ServerPlayer player, BendingPlayer bp, Element element) {
        List<SubElement> subs = SubElement.of(element);
        if (subs.isEmpty()) return;
        List<SubElement> got = new ArrayList<>();
        for (SubElement s : subs) {
            var c = RpgConfig.SUB_CHANCES.get(s.displayName);
            double chance = c == null ? 0 : c.get();
            if (Math.random() < chance) {
                bp.addSubElement(s);
                got.add(s);
            } else {
                bp.removeSubElement(s);
            }
        }
        if (got.isEmpty()) {
            player.sendSystemMessage(Component.literal("Unfortunately, you don't have any extra affinity for your element.").withStyle(ChatFormatting.RED));
            return;
        }
        MutableComponent msg = Component.literal("You have an affinity for ").withStyle(ChatFormatting.YELLOW);
        for (int i = 0; i < got.size(); i++) {
            if (i > 0) msg.append(Component.literal(i == got.size() - 1 ? ", and " : ", ").withStyle(ChatFormatting.YELLOW));
            msg.append(Component.literal(got.get(i).displayName).withStyle(got.get(i).color));
        }
        msg.append(Component.literal(".").withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(msg);
    }
}
