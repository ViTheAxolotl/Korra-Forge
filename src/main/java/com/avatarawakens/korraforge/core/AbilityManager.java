package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Holds and ticks every running ability instance. */
public final class AbilityManager {
    private static final List<ActiveAbility> ACTIVE = new ArrayList<>();
    /** The ability currently being ticked (used for blue fire's damage bonus), or null. */
    private static ActiveAbility current;

    public static ActiveAbility current() { return current; }

    private AbilityManager() {}

    public static void start(ActiveAbility ability) {
        ACTIVE.add(ability);
    }

    public static void tickAll() {
        if (ACTIVE.isEmpty()) return;
        for (ActiveAbility a : new ArrayList<>(ACTIVE)) {
            if (!ACTIVE.contains(a)) continue;
            boolean keep;
            try {
                current = a;
                keep = a.player.isAlive() && !a.player.hasDisconnected() && a.tick();
            } catch (Exception ex) {
                KorraForge.LOGGER.error("Ability {} failed and was stopped", a.name(), ex);
                keep = false;
            } finally {
                current = null;
            }
            a.ticks++;
            if (!keep) remove(a);
        }
    }

    public static void remove(ActiveAbility a) {
        if (ACTIVE.remove(a)) {
            ActiveAbility outer = current;
            current = a;
            try {
                a.onRemove();
            } catch (Exception ex) {
                KorraForge.LOGGER.error("Error while removing ability {}", a.name(), ex);
            } finally {
                current = outer;
            }
            // A finished move earns RPG XP (ProjectKorraRPG gives XP when an ability ends).
            Ability def = Abilities.forKey(a.name());
            if (def != null && !a.player.hasDisconnected()) com.avatarawakens.korraforge.rpg.Leveling.awardUse(a.bp, def);
        }
    }

    public static <T extends ActiveAbility> T get(ServerPlayer player, Class<T> type) {
        UUID id = player.getUUID();
        for (ActiveAbility a : ACTIVE) {
            if (type.isInstance(a) && a.player.getUUID().equals(id)) return type.cast(a);
        }
        return null;
    }

    public static <T extends ActiveAbility> List<T> getAll(ServerPlayer player, Class<T> type) {
        UUID id = player.getUUID();
        List<T> out = new ArrayList<>();
        for (ActiveAbility a : ACTIVE) {
            if (type.isInstance(a) && a.player.getUUID().equals(id)) out.add(type.cast(a));
        }
        return out;
    }

    /** Stop every running instance of this ability type for the player. */
    public static void removeIf(ServerPlayer player, Class<? extends ActiveAbility> type) {
        UUID id = player.getUUID();
        for (ActiveAbility a : new ArrayList<>(ACTIVE)) {
            if (type.isInstance(a) && a.player.getUUID().equals(id)) remove(a);
        }
    }

    public static boolean has(ServerPlayer player, Class<? extends ActiveAbility> type) {
        return get(player, type) != null;
    }

    public static void removeAll(ServerPlayer player) {
        UUID id = player.getUUID();
        for (ActiveAbility a : new ArrayList<>(ACTIVE)) {
            if (a.player.getUUID().equals(id)) remove(a);
        }
    }

    public static void clear() {
        for (ActiveAbility a : new ArrayList<>(ACTIVE)) remove(a);
    }
}
