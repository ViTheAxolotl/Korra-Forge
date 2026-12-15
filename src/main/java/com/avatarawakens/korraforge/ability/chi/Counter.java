package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

/**
 * Counter (Avatar Awakens original): tap sneak to brace for 1 s. The next hit you take in that window (a punch, an
 * arrow, or a bending move) is cancelled, and whoever threw it takes 2 hearts and has their chi blocked.
 * Cooldown 10 s, whether or not anything hits you.
 */
public class Counter extends ActiveAbility {
    public static final String NAME = "Counter";
    static final long DURATION = 1000;
    static final float DAMAGE = 4;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Defence: brace for a moment. If anything hits you in that window, you take nothing and strike the attacker back, blocking their chi.",
                    "Tap sneak just before a hit lands. You have one second.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Counter.class)) return;
            AbilityManager.start(new Counter(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.ARMOR_EQUIP_LEATHER, 1.0f, 1.4f);
        }
    }

    private boolean used;

    public Counter(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (used || elapsed() > DURATION) return false;
        if (ticks % 2 == 0) Util.particles(level, ParticleTypes.CRIT, player.position().add(0, 1, 0), 3, 0.4, 0.05);
        return true;
    }

    /** Called from BendingEvents before anything else sees the hit. Returns true if the hit was countered. */
    public static boolean tryCounter(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return false;
        Counter c = AbilityManager.get(player, Counter.class);
        if (c == null || c.used) return false;
        Entity direct = event.getSource().getDirectEntity();
        Entity source = event.getSource().getEntity();
        if (direct == null && source == null) return false; // falls, fire, drowning etc. can't be countered
        event.setCanceled(true);
        c.used = true;
        if (direct instanceof Projectile projectile) projectile.discard();
        Entity attacker = source != null ? source : direct;
        if (attacker instanceof LivingEntity living && living != player && living.isAlive()) {
            living.invulnerableTime = 0;
            Util.damage(living, player, DAMAGE);
            if (living instanceof ServerPlayer victim) ChiUtil.block(victim, ChiUtil.CHIBLOCK_DURATION);
            // A countered bending mob loses its bending for 6 s.
            if (living instanceof com.avatarawakens.korraforge.mob.BenderMob mob) mob.chiBlock(6000);
            Util.particles(player.serverLevel(), ParticleTypes.CRIT, living.getEyePosition(), 15, 0.3, 0.1);
        }
        Util.sound(player.serverLevel(), player.position(), SoundEvents.SHIELD_BLOCK, 1.0f, 1.2f);
        return true;
    }
}
