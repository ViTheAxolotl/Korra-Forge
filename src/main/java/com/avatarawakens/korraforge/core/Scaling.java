package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.rpg.Leveling;
import com.avatarawakens.korraforge.rpg.WorldEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Applies the RPG multipliers (skill tree ranks, boosts and milestones, and world events like the full moon) to an ability's numbers.
 * This is the Forge version of ProjectKorra's attribute modifiers: abilities wrap their stats as
 * {@code Scaling.of("Range", RANGE)} and get the value for whoever is bending right now.
 *
 * "Right now" means the ability instance being ticked, or the player whose click/sneak is being handled.
 */
public final class Scaling {
    private static ServerPlayer ctxPlayer;
    private static BendingPlayer ctxBp;
    private static Ability ctxAbility;

    private Scaling() {}

    /** Called around ability activation (click, sneak, punch) so stats computed there are scaled too. */
    public static void enter(ServerPlayer player, BendingPlayer bp, Ability ability) {
        ctxPlayer = player;
        ctxBp = bp;
        ctxAbility = ability;
    }

    public static void exit() {
        ctxPlayer = null;
        ctxBp = null;
        ctxAbility = null;
    }

    /** The player whose ability is running right now, or null. */
    public static ServerPlayer currentPlayer() {
        return player();
    }

    private static ServerPlayer player() {
        ActiveAbility a = AbilityManager.current();
        return a != null ? a.player : ctxPlayer;
    }

    private static BendingPlayer bp() {
        ActiveAbility a = AbilityManager.current();
        return a != null ? a.bp : ctxBp;
    }

    /** The ability being used right now (the ticking one, or the click/sneak being handled), or null. */
    public static Ability currentAbility() {
        return ability();
    }

    private static Ability ability() {
        ActiveAbility a = AbilityManager.current();
        if (a == null) return ctxAbility;
        Ability def = Abilities.forKey(a.name());
        return def != null ? def : com.avatarawakens.korraforge.combo.Combos.get(a.name());
    }

    /** Multiplier for an attribute (Damage, Range, Cooldown...) of a player's ability. */
    public static double factor(ServerPlayer player, BendingPlayer bp, Ability ability, String attribute) {
        if (player == null || bp == null) return 1.0;
        double f = 1.0;
        try {
            // Skill tree: the move's rank, the element's boosts and the every-5-levels milestones.
            if (Leveling.enabled()) f *= com.avatarawakens.korraforge.rpg.Skills.factor(bp, ability, attribute);
            if (ability != null) f *= WorldEvents.factor(player.serverLevel(), ability, attribute);
            // Worn relics: necklaces of the move's element, Moon Charm, Sun Bracelet.
            f *= com.avatarawakens.korraforge.relic.Relics.factor(player, bp, ability, attribute);
            // Bending with an artifact in hand: +20% to every aspect.
            f *= com.avatarawakens.korraforge.artifact.Artifacts.factor(player, bp, ability, attribute);
        } catch (IllegalStateException notLoaded) {
            // Config not loaded yet: no scaling.
        }
        return f;
    }

    /** Multiplier for the ability being used right now. */
    public static double factor(String attribute) {
        return factor(player(), bp(), ability(), attribute);
    }

    /** Multiplier for a cooldown key of this player (looks the player up if needed). */
    static double cooldownFactor(BendingPlayer bp, Ability ability) {
        ServerPlayer p = player();
        if (p == null || !p.getUUID().equals(bp.uuid)) {
            var server = ServerLifecycleHooks.getCurrentServer();
            p = server == null ? null : server.getPlayerList().getPlayer(bp.uuid);
        }
        return factor(p, bp, ability, "Cooldown");
    }

    public static double of(String attribute, double value) {
        return value * factor(attribute);
    }

    public static float of(String attribute, float value) {
        return (float) (value * factor(attribute));
    }

    public static long of(String attribute, long value) {
        return Math.round(value * factor(attribute));
    }

    public static int of(String attribute, int value) {
        return (int) Math.round(value * factor(attribute));
    }
}
