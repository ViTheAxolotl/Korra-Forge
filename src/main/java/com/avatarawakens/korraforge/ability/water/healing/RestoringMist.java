package com.avatarawakens.korraforge.ability.water.healing;

import com.avatarawakens.korraforge.ability.water.WaterUtil;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * RestoringMist (Avatar Awakens, Healing, unlocks at level 14): tap sneak to release a healing mist around you
 * (radius 5) for 5 s. Every player in it (you too) heals 2 hearts over that time. Needs water access. Cooldown 20 s.
 */
public class RestoringMist extends ActiveAbility {
    public static final String NAME = "RestoringMist";
    static final double RADIUS = 5;
    static final long DURATION = 5000;
    static final float HEAL_PER_PULSE = 0.8f;
    static final long COOLDOWN = 20_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.HEALING, "Area heal: release a healing mist that slowly mends every player around you, you included.",
                    "Tap sneak. The mist stays where you released it for 5 seconds. Needs water nearby, rain, or a water bottle.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, RestoringMist.class)) return;
            if (!WaterUtil.hasWaterAccess(player, 8)) {
                player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new RestoringMist(player, bp, Scaling.of("Radius", RADIUS)));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 0.8f, 1.4f);
        }
    }

    private final Vec3 centre;
    private final double radius;

    public RestoringMist(ServerPlayer player, BendingPlayer bp, double radius) {
        super(player, bp);
        this.centre = player.position();
        this.radius = radius;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > DURATION) return false;
        for (int i = 0; i < 6; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = level.random.nextDouble() * radius;
            Util.particles(level, ParticleTypes.SPLASH, centre.add(Math.cos(a) * r, 0.3 + level.random.nextDouble() * 1.5, Math.sin(a) * r), 1, 0.05, 0.0);
        }
        if (ticks % 10 == 0) Util.particles(level, ParticleTypes.HAPPY_VILLAGER, centre.add(0, 1, 0), 4, radius * 0.5, 0.0);
        if (ticks % 20 == 0) {
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(centre, centre).inflate(radius),
                    p -> p.isAlive() && p.position().distanceTo(centre) <= radius)) {
                p.heal(Scaling.of("Damage", HEAL_PER_PULSE));
            }
        }
        return true;
    }
}
