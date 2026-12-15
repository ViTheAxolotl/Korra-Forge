package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Wrap yourself in water tentacles. Ported from ProjectKorra's OctopusForm: left click on water (range 10)
 * to select it, hold sneak to form tentacles around you (radius 3), left click while formed to whip with a
 * tentacle (reach 2.5 beyond the ring, damage 2, knockback 1.75). Release sneak to let the water go.
 */
public class OctopusForm extends ActiveAbility {
    public static final String NAME = "OctopusForm";
    static final double SELECT_RANGE = 10;
    static final double RADIUS = 3;
    static final double ATTACK_RANGE = 2.5;
    static final float DAMAGE = 3;
    /** Time between tentacle lashes. */
    static final long LASH_COOLDOWN = 600;
    static final double KNOCKBACK = 1.75;
    static final double ANGLE_INCREMENT = 45;
    static final long SELECT_TIMEOUT = 15_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.WATER, "Close-range brawler: surround yourself with tentacles of water and lash everything in front of you, as fast as you can click.",
                    "Left click on water to select it (or just hold sneak to use a water bottle). Hold sneak to form the tentacles around you, and left click to strike with them.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            OctopusForm o = AbilityManager.get(player, OctopusForm.class);
            if (o != null && o.formed) {
                if (bp.isOnCooldown(NAME)) return;
                o.attack();
                bp.addCooldown(NAME, LASH_COOLDOWN);
                return;
            }
            if (o != null) return;
            BlockPos source = WaterUtil.selectSource(player, SELECT_RANGE);
            if (source != null) AbilityManager.start(new OctopusForm(player, bp, source));
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            OctopusForm o = AbilityManager.get(player, OctopusForm.class);
            if (o != null && !o.formed) {
                o.formed = true;
                Util.sound(player.serverLevel(), player.position(), SoundEvents.PLAYER_SPLASH, 0.6f, 1.0f);
            } else if (o == null && WaterUtil.useWaterBottle(player)) {
                // Bottlebending: no water selected, so form the tentacles from a bottle.
                OctopusForm b = new OctopusForm(player, bp, null);
                b.formed = true;
                AbilityManager.start(b);
                Util.sound(player.serverLevel(), player.position(), SoundEvents.BOTTLE_EMPTY, 0.6f, 1.0f);
            }
        }
    }

    private final BlockPos source;
    private boolean formed;
    private int lashTicks;
    private Vec3 lashDir;

    public OctopusForm(ServerPlayer player, BendingPlayer bp, BlockPos source) {
        super(player, bp);
        this.source = source;
    }

    @Override
    public String name() { return NAME; }

    @Override
    public void onRemove() {
        if (formed) WaterReturn.start(player, bp, player.position().add(0, 1, 0));
    }

    void attack() {
        Vec3 look = player.getLookAngle();
        lashDir = new Vec3(look.x, 0, look.z).normalize();
        lashTicks = 4;
        Vec3 center = player.position().add(0, 1, 0);
        for (LivingEntity e : Util.livingAround(level, center, Scaling.of("Radius", RADIUS) + ATTACK_RANGE, player)) {
            Vec3 d = e.position().subtract(player.position());
            d = new Vec3(d.x, 0, d.z);
            if (d.lengthSqr() < 1.0e-4 || Util.angleBetween(d, lashDir) > Math.toRadians(45)) continue;
            Util.damage(e, player, DAMAGE);
            Util.setVelocity(e, d.normalize().scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.3, 0));
            e.clearFire();
        }
        Util.sound(level, center, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.4f);
    }

    @Override
    public boolean tick() {
        if (!formed) {
            if (elapsed() > SELECT_TIMEOUT || !Util.isWaterSource(level, source)) return false;
            if (ticks % 4 == 0) Util.particles(level, ParticleTypes.SPLASH, Vec3.atCenterOf(source).add(0, 0.6, 0), 8, 0.3, 0.0);
            return true;
        }
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        // Eight tentacles turning slowly around you, rising and falling.
        for (double a = 0; a < 360; a += ANGLE_INCREMENT) {
            double ang = Math.toRadians(a + ticks * 6);
            double h = (Math.sin(Math.toRadians(ticks * 15 + a)) + 1) * 0.8;
            for (double y = 0; y <= h; y += 1.0) {
                Vec3 p = player.position().add(Math.cos(ang) * Scaling.of("Radius", RADIUS), y, Math.sin(ang) * Scaling.of("Radius", RADIUS));
                WaterUtil.showWater(level, BlockPos.containing(p), 100, player);
            }
        }
        if (lashTicks > 0) {
            lashTicks--;
            for (double d = Scaling.of("Radius", RADIUS); d <= Scaling.of("Radius", RADIUS) + ATTACK_RANGE; d += 0.7) {
                WaterUtil.showWater(level, BlockPos.containing(player.position().add(lashDir.scale(d)).add(0, 1, 0)), 100, player);
            }
        }
        return true;
    }
}
