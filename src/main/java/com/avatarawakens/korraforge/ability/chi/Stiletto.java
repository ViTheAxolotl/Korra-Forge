package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Shot;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Stiletto (Avatar Awakens original, level 1 starter): flick a throwing knife where you're looking. Range 20,
 * damage 1.5 hearts, 10% chance to block the target's chi. Cooldown 1 s. Aims at whoever is under your crosshair.
 */
public class Stiletto extends Ability {
    public static final String NAME = "Stiletto";
    static final double RANGE = 20;
    static final double SPEED = 50;
    static final float DAMAGE = 3;
    static final double CHI_BLOCK_CHANCE = 10;
    static final long COOLDOWN = 1000;

    public static class Def extends Stiletto {}

    public Stiletto() {
        super(NAME, Element.CHI, "Starter attack: throw a knife from range. Gives chiblockers something to do before they can close the distance.",
                "Left click to throw. It flies straight at whoever is under your crosshair, or where you're looking.");
    }

    @Override
    public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.15, 0);
        double range = Scaling.of("Range", RANGE);
        AbilityManager.start(new Shot(player, bp, NAME, from, Shot.aim(player, from, range), Scaling.of("Speed", SPEED) / 20.0,
                range, DAMAGE, 0.5, 0.1, ParticleTypes.CRIT, 1)
                .onHit(target -> {
                    ChiUtil.tryChiBlock(player, target, CHI_BLOCK_CHANCE);
                    Util.sound(player.serverLevel(), target.position(), SoundEvents.TRIDENT_HIT, 0.8f, 1.6f);
                }));
        Util.sound(player.serverLevel(), from, SoundEvents.TRIDENT_THROW, 0.7f, 1.8f);
        bp.addCooldown(NAME, COOLDOWN);
    }
}
