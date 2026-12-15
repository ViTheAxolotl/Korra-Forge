package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * AzureWave (Avatar Awakens, Blue Fire, unlocks at level 16): tap sneak to send a ring of blue fire racing outward
 * from you to a radius of 5. Everyone it passes takes 2.5 hearts and burns for 4 s. Doesn't work in water.
 * Cooldown 12 s.
 */
public class AzureWave extends ActiveAbility {
    public static final String NAME = "AzureWave";
    static final double RADIUS = 5;
    static final float DAMAGE = 5;
    static final long COOLDOWN = 12_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.BLUE_FIRE, "Area attack: a ring of searing blue fire races outward from you, burning everyone it passes.",
                    "Tap sneak. Doesn't work in water.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || player.isInWater() || AbilityManager.has(player, AzureWave.class)) return;
            AbilityManager.start(new AzureWave(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.SOUL_ESCAPE, 1.5f, 0.8f);
        }
    }

    private final Vec3 centre;
    private double radius = 0.5;
    private final Set<Integer> hit = new HashSet<>();

    public AzureWave(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.centre = player.position();
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        radius += 0.5;
        double max = Scaling.of("Radius", RADIUS);
        if (radius > max) return false;
        int points = (int) (radius * 10);
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            Util.particles(level, ParticleTypes.SOUL_FIRE_FLAME, centre.add(Math.cos(a) * radius, 0.3, Math.sin(a) * radius), 1, 0.05, 0.02);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius + 1, 2, radius + 1),
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            double d = Math.hypot(e.getX() - centre.x, e.getZ() - centre.z);
            if (d > radius + 0.6 || !hit.add(e.getId())) continue;
            Util.damage(e, player, DAMAGE);
            com.avatarawakens.korraforge.core.Util.ignite(e, 4);
        }
        if (ticks % 3 == 0) Util.sound(level, centre, SoundEvents.FIRE_AMBIENT, 1.0f, 0.6f);
        return true;
    }
}
