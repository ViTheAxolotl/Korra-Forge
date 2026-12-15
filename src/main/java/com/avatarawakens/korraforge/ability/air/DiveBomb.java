package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * DiveBomb (Avatar Awakens, Flight, unlocks at level 15): tap sneak at least 3 blocks up in the air to dive
 * straight down and slam the ground. Everyone within 4 blocks of where you land takes 1 heart, plus half a heart
 * for every 2 blocks you fell (up to 5 hearts), and is knocked away. You land safely. Cooldown 10 s.
 */
public class DiveBomb extends ActiveAbility {
    public static final String NAME = "DiveBomb";
    static final double RADIUS = 4;
    static final float DAMAGE = 10; // the most it can deal
    static final double KNOCKBACK = 1.1;
    static final long COOLDOWN = 10_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.FLIGHT, "Area attack: dive out of the sky and slam into the ground. The higher you dive from, the harder it hits.",
                    "Get at least 3 blocks up in the air, then tap sneak.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, DiveBomb.class)) return;
            int ground = Util.groundBelow(player.serverLevel(), player.blockPosition(), 64);
            double height = ground == Integer.MIN_VALUE ? 64 : player.getY() - (ground + 1);
            if (player.onGround() || height < 3) {
                player.displayClientMessage(Component.literal("Get higher up in the air to dive.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new DiveBomb(player, bp, height));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.PHANTOM_SWOOP, 1.0f, 0.8f);
        }
    }

    private final double height;

    public DiveBomb(ServerPlayer player, BendingPlayer bp, double height) {
        super(player, bp);
        this.height = height;
        Passives.safeLanding(player, 10_000);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks > 3 && (player.onGround() || player.isInWater())) {
            slam();
            return false;
        }
        if (ticks > 200) return false;
        Vec3 look = player.getLookAngle();
        Util.setVelocity(player, new Vec3(look.x * 0.3, -2.0, look.z * 0.3));
        player.resetFallDistance();
        Util.particles(level, ParticleTypes.CLOUD, player.position().add(0, 1, 0), 4, 0.3, 0.02);
        return true;
    }

    private void slam() {
        float damage = (float) Math.min(DAMAGE, 2 + height / 2.0);
        double r = Scaling.of("Radius", RADIUS);
        for (LivingEntity e : Util.livingAround(level, player.position().add(0, 0.5, 0), r, player)) {
            Util.damage(e, player, damage);
            Vec3 d = e.position().subtract(player.position());
            d = new Vec3(d.x, 0, d.z);
            if (d.lengthSqr() > 1.0e-4) Util.setVelocity(e, d.normalize().scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.5, 0));
        }
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            Util.particles(level, ParticleTypes.CLOUD, player.position().add(Math.cos(a) * r * 0.7, 0.2, Math.sin(a) * r * 0.7), 2, 0.1, 0.05);
        }
        Util.particles(level, ParticleTypes.EXPLOSION, player.position(), 1, 0.0, 0.0);
        Util.sound(level, player.position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.7f);
    }
}
