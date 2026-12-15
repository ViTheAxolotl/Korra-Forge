package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Breeze (Avatar Awakens utility, unlocks at level 10): tap sneak to sweep every dropped item and XP orb within
 * 12 blocks to your feet with a gentle wind, over 1.5 s. Cooldown 3 s.
 */
public class Breeze extends ActiveAbility {
    public static final String NAME = "Breeze";
    static final double RADIUS = 12;
    static final long DURATION = 1500;
    static final long COOLDOWN = 3000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.AIR, "Utility (gathering): a gentle wind sweeps every dropped item and XP orb nearby to you. Great after mining or a fight.",
                    "Tap sneak. Pulls everything within 12 blocks.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Breeze.class)) return;
            AbilityManager.start(new Breeze(player, bp, Scaling.of("Radius", RADIUS)));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.ELYTRA_FLYING, 0.4f, 1.8f);
        }
    }

    private final double radius;

    public Breeze(ServerPlayer player, BendingPlayer bp, double radius) {
        super(player, bp);
        this.radius = radius;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > DURATION) return false;
        Vec3 to = player.position().add(0, 0.5, 0);
        for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(radius),
                e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) {
            Vec3 d = to.subtract(e.position());
            double dist = d.length();
            if (dist < 1.0 || dist > radius + 1) continue;
            Util.setVelocity(e, d.normalize().scale(Math.min(0.7, 0.15 + dist * 0.08)));
            if (ticks % 3 == 0) Util.particles(level, ParticleTypes.CLOUD, e.position(), 1, 0.05, 0.0);
        }
        return true;
    }
}
