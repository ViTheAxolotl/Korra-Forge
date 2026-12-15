package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tremor Taunt (Earth + Air, dual): left click while standing on the ground to send sound through the earth all
 * around you. Every hostile creature within 10 blocks (30 feet), bosses included, turns on you and ignores everyone
 * else for 8 seconds. Cooldown 30 s.
 */
public class TremorTaunt extends ActiveAbility {
    public static final String NAME = "TremorTaunt";
    static final double RADIUS = 10;
    static final long DURATION = 8000;
    static final long COOLDOWN = 30_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, Element.AIR, "Sound (Earth + Air): send sound through the earth so every hostile near you, bosses too, comes for you and no one else.",
                    "Left click while standing on the ground. Hostiles within 30 feet (10 blocks) target you for 8 seconds. Not for use in the air.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            if (!player.onGround()) {
                player.displayClientMessage(Component.literal("The earth carries the sound: stand on the ground.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new TremorTaunt(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.WARDEN_ROAR, 1.2f, 1.2f);
        }
    }

    private final double radius;
    private final int maxTicks;
    private final java.util.Set<Mob> taunted = new java.util.HashSet<>();

    public TremorTaunt(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.radius = Scaling.of("Radius", RADIUS);
        this.maxTicks = (int) (Math.min(Scaling.of("Duration", DURATION), DURATION * 3) / 50);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (ticks >= maxTicks) return false;
        Vec3 c = player.position();
        // A ring of dust rolls outward through the ground.
        double ring = (ticks % 20) / 20.0 * radius;
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * Math.PI * 2;
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()),
                    c.add(Math.cos(a) * ring, 0.15, Math.sin(a) * ring), 1, 0.05, 0.02);
        }
        if (ticks % 5 == 0) {
            List<Mob> mobs = level.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(radius, Math.max(3, radius), radius),
                    m -> m.isAlive() && m instanceof Enemy && m.position().distanceToSqr(c) <= radius * radius);
            for (Mob m : mobs) {
                taunted.add(m);
                if (m.getTarget() != player) m.setTarget(player);
                m.setLastHurtByMob(null);
            }
        }
        if (ticks % 20 == 0) Util.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.8f);
        return true;
    }

    /** The taunt is over: everything it pulled in lets go of you. */
    @Override
    public void onRemove() {
        for (Mob m : taunted) {
            if (m.isAlive() && m.getTarget() == player) m.setTarget(null);
        }
        taunted.clear();
    }
}
