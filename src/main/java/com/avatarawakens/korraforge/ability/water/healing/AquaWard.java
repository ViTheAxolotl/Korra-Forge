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
import net.minecraft.world.entity.LivingEntity;

/**
 * AquaWard (Avatar Awakens, Healing, unlocks at level 16): tap sneak to wrap the player you're looking at (or
 * yourself) in a shell of water that soaks up 3 hearts of damage (as absorption hearts) for 15 s. Needs water
 * access. Cooldown 20 s.
 */
public class AquaWard extends ActiveAbility {
    public static final String NAME = "AquaWard";
    static final double RANGE = 10;
    static final float SHIELD = 6;
    static final long DURATION = 15_000;
    static final long COOLDOWN = 20_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.HEALING, "Defence: wrap a friend or yourself in a shell of water that soaks up 3 hearts of damage for 15 seconds.",
                    "Look at a player, or one of your own pets or mounts, and tap sneak to shield them, or tap sneak looking anywhere else to shield yourself. Needs water access.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (!WaterUtil.hasWaterAccess(player, 8)) {
                player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            LivingEntity aimed = Util.targetEntity(player, RANGE);
            // Other players and your own pets and mounts can be warded; anything else you look at, the ward goes on you.
            LivingEntity target = aimed instanceof ServerPlayer || Util.isOwnPet(aimed, player)
                    || com.avatarawakens.korraforge.team.Teams.friendly(player, aimed) ? aimed : player;
            AbilityManager.start(new AquaWard(player, bp, target, Scaling.of("Damage", SHIELD)));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), target.position(), SoundEvents.BUCKET_EMPTY, 1.0f, 1.2f);
        }
    }

    private final LivingEntity target;
    private float given;

    public AquaWard(ServerPlayer player, BendingPlayer bp, LivingEntity target, float amount) {
        super(player, bp);
        this.target = target;
        float before = target.getAbsorptionAmount();
        target.setAbsorptionAmount(before + amount);
        this.given = amount;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!target.isAlive() || elapsed() > DURATION) return false;
        // Whatever the shell absorbed is used up.
        given = Math.min(given, target.getAbsorptionAmount());
        if (given <= 0) return false;
        if (ticks % 6 == 0) Util.particles(level, ParticleTypes.BUBBLE_POP, target.position().add(0, 1, 0), 6, 0.5, 0.02);
        if (ticks % 12 == 0) Util.particles(level, ParticleTypes.SPLASH, target.position().add(0, 1, 0), 6, 0.5, 0.05);
        return true;
    }

    @Override
    public void onRemove() {
        if (target.isAlive() && given > 0) target.setAbsorptionAmount(Math.max(0, target.getAbsorptionAmount() - given));
        Util.particles(level, ParticleTypes.SPLASH, target.position().add(0, 1, 0), 20, 0.5, 0.1);
    }
}
