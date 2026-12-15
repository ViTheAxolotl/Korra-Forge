package com.avatarawakens.korraforge.ability.air;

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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

/**
 * CalmingAura (Avatar Awakens, Spiritual, unlocks at level 14): tap sneak to spread a calm over the area: for 6 s,
 * hostile and angry mobs within 8 blocks of you forget their targets and stop attacking. Cooldown 25 s.
 */
public class CalmingAura extends ActiveAbility {
    public static final String NAME = "CalmingAura";
    static final double RADIUS = 8;
    static final long DURATION = 6000;
    static final long COOLDOWN = 25_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.SPIRITUAL, "Area defence: spread a spiritual calm that makes hostile and angry mobs around you stop attacking for a few seconds.",
                    "Tap sneak. Lasts 6 seconds and moves with you.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, CalmingAura.class)) return;
            AbilityManager.start(new CalmingAura(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.BEACON_ACTIVATE, 0.8f, 1.4f);
        }
    }

    public CalmingAura(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        double r = Scaling.of("Radius", RADIUS);
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(r),
                m -> m.isAlive() && (m instanceof Enemy || m instanceof NeutralMob))) {
            if (m instanceof com.avatarawakens.korraforge.spirit.HollowShade shade) shade.soothe(player);   // for good
            m.setTarget(null);
            m.setAggressive(false);
            if (m instanceof NeutralMob n) n.stopBeingAngry();
            m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            if (ticks % 10 == 0) Util.particles(level, ParticleTypes.END_ROD, m.getEyePosition().add(0, 0.5, 0), 1, 0.2, 0.0);
        }
        if (ticks % 4 == 0) {
            double a = ticks * 0.3;
            Util.particles(level, ParticleTypes.END_ROD, player.position().add(Math.cos(a) * 1.5, 1, Math.sin(a) * 1.5), 1, 0.05, 0.0);
            Util.particles(level, ParticleTypes.ENCHANT, player.position().add(0, 1.5, 0), 4, r * 0.4, 0.2);
        }
        return true;
    }
}
