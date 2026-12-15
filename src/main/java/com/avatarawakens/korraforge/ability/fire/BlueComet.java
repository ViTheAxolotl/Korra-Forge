package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * BlueComet (Avatar Awakens, Blue Fire, unlocks at level 16): left click to dash forward wrapped in blue flame for
 * about 8 blocks. Everyone you pass through takes 2 hearts and burns for 3 s. You land safely. Doesn't work in
 * water. Cooldown 8 s.
 */
public class BlueComet extends ActiveAbility {
    public static final String NAME = "BlueComet";
    static final double SPEED = 1.6;
    static final float DAMAGE = 4;
    static final int DASH_TICKS = 6;
    static final long COOLDOWN = 8000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.BLUE_FIRE, "Attack and movement: dash forward as a streak of blue fire, burning everyone you pass through.",
                    "Left click to dash where you're looking. Doesn't work in water.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater() || AbilityManager.has(player, BlueComet.class)) return;
            AbilityManager.start(new BlueComet(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.BLAZE_SHOOT, 1.0f, 0.6f);
        }
    }

    private final Vec3 direction;
    private final Set<Integer> hit = new HashSet<>();

    public BlueComet(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        this.direction = new Vec3(look.x, Math.max(-0.3, Math.min(0.5, look.y)), look.z).normalize();
        Passives.safeLanding(player, 5000);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks >= DASH_TICKS) return false;
        Util.setVelocity(player, direction.scale(Scaling.of("Speed", SPEED)).add(0, 0.05, 0));
        player.resetFallDistance();
        Util.particles(level, ParticleTypes.SOUL_FIRE_FLAME, player.position().add(0, 1, 0), 12, 0.4, 0.03);
        for (LivingEntity e : Util.livingAround(level, player.position().add(0, 1, 0), 1.5, player)) {
            if (!hit.add(e.getId())) continue;
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, 3);
        }
        return true;
    }
}
