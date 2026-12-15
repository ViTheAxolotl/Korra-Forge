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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * MendingWave (Avatar Awakens, Healing, unlocks at level 17): left click to send a wave of water rolling forward
 * up to 12 blocks. Players it passes through heal 1.5 hearts; creatures are pushed back and take 1 heart.
 * Needs water access. Cooldown 8 s.
 */
public class MendingWave extends ActiveAbility {
    public static final String NAME = "MendingWave";
    static final double RANGE = 12;
    static final float HEAL = 3;
    static final float DAMAGE = 2;
    static final double KNOCKBACK = 0.8;
    static final long COOLDOWN = 8000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.HEALING, "Area: a rolling wave that heals the players it washes over and shoves creatures away.",
                    "Left click to send the wave where you're looking. Players in its path heal; creatures are pushed back. Needs water access.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (!WaterUtil.hasWaterAccess(player, 8)) {
                player.displayClientMessage(Component.literal("You need water nearby, rain, or a water bottle.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new MendingWave(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.PLAYER_SPLASH, 1.0f, 1.0f);
        }
    }

    private final Vec3 direction;
    private Vec3 location;
    private double travelled;
    private final Set<Integer> hit = new HashSet<>();

    public MendingWave(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        this.direction = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        this.location = player.position().add(direction);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        location = location.add(direction.scale(0.8));
        travelled += 0.8;
        if (travelled > Scaling.of("Range", RANGE) || Util.isSolid(level, BlockPos.containing(location.add(0, 0.5, 0)))) return false;
        Vec3 side = new Vec3(-direction.z, 0, direction.x);
        for (int s = -2; s <= 2; s++) {
            Vec3 p = location.add(side.scale(s * 0.6));
            Util.particles(level, ParticleTypes.SPLASH, p.add(0, 0.6, 0), 3, 0.15, 0.05);
            Util.particles(level, ParticleTypes.FALLING_WATER, p.add(0, 1.2, 0), 1, 0.1, 0.0);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(location, location).inflate(1.8, 1.5, 1.8),
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            if (!hit.add(e.getId())) continue;
            if (e instanceof ServerPlayer) {
                e.heal(Scaling.of("Damage", HEAL));
                Util.particles(level, ParticleTypes.HEART, e.getEyePosition(), 2, 0.3, 0.0);
            } else {
                Util.damage(e, player, DAMAGE);
                Util.setVelocity(e, direction.scale(Scaling.of("Knockback", KNOCKBACK)).add(0, 0.3, 0));
            }
        }
        if (ticks % 4 == 0) Util.sound(level, location, SoundEvents.WATER_AMBIENT, 0.6f, 1.2f);
        return true;
    }
}
