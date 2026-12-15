package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Clay Trap (Earth + Fire, dual): left click a creature (within 18 blocks) to close soft clay round it in a small
 * cube. After a moment the fire in your hands bakes it into hard bricks, and the cramped target starts to suffocate.
 * Break a brick (or wait 5 minutes) and the cube falls apart. Cooldown 22 s.
 */
public class ClayTrap extends ActiveAbility {
    public static final String NAME = "ClayTrap";
    static final double DAMAGE = 2;
    static final double RANGE = 18;
    static final long DURATION = 300_000;
    static final long COOLDOWN = 22_000;
    /** Ticks the clay stays soft before it hardens into bricks. */
    static final int SOFT_TICKS = 16;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, Element.FIRE, "Clay (Earth + Fire): wrap a target in soft clay, then bake it into a cube of bricks that suffocates them.",
                    "Left click a creature. The bricks hold for 5 minutes, and the cube falls apart if a brick is broken.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target == null) {
                player.displayClientMessage(Component.literal("Aim at a creature.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new ClayTrap(player, bp, target));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final LivingEntity target;
    private final List<BlockPos> shell = new ArrayList<>();
    private boolean hardened;
    /** A brick was broken: pull the whole cube down now. Otherwise the blocks stay until their five minutes are up. */
    private boolean collapse;

    public ClayTrap(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
        super(player, bp);
        this.target = target;
        BlockPos feet = target.blockPosition();
        long total = Scaling.of("Duration", DURATION);
        // A cube three wide and four tall round the target's feet: the walls, the floor under them and the lid.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    boolean wall = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                    if (!wall && dy >= 0 && dy <= 1) continue;   // the hollow they stand in
                    BlockPos p = feet.offset(dx, dy, dz);
                    var s = level.getBlockState(p);
                    if (!s.isAir() && !s.canBeReplaced()) continue;
                    if (TempBlocks.place(level, p, Blocks.CLAY.defaultBlockState(), total, player)) shell.add(p.immutable());
                }
            }
        }
        Util.sound(level, target.position(), SoundEvents.SLIME_BLOCK_PLACE, 1.4f, 0.5f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        long total = Scaling.of("Duration", DURATION);
        if (elapsed() > total || !target.isAlive() || shell.isEmpty()) return false;
        if (!hardened && ticks >= SOFT_TICKS) {
            hardened = true;
            for (BlockPos p : shell) {
                if (level.getBlockState(p).is(Blocks.CLAY)) TempBlocks.place(level, p, Blocks.BRICKS.defaultBlockState(), Math.max(500, total - elapsed()), player);
            }
            Util.sound(level, target.position(), SoundEvents.STONE_PLACE, 1.4f, 0.6f);
            // Fired in the caster's flame: sparks and embers pour off the cube as the clay bakes.
            for (BlockPos p : shell) {
                Vec3 c = Vec3.atCenterOf(p);
                Util.particles(level, ParticleTypes.FLAME, c, 5, 0.35, 0.03);
                Util.particles(level, ParticleTypes.LAVA, c, 1, 0.3, 0.0);
                Util.particles(level, ParticleTypes.SMOKE, c.add(0, 0.4, 0), 2, 0.3, 0.01);
            }
            Util.sound(level, target.position(), SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
        }
        if (hardened) {
            // A broken brick lets the air in: the trap ends.
            for (BlockPos p : shell) if (!level.getBlockState(p).is(Blocks.BRICKS)) { collapse = true; return false; }
            if (ticks % 10 == 0) {
                Util.damage(target, player, (float) Scaling.of("Damage", DAMAGE));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, false, false));
                Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRICKS.defaultBlockState()), target.position().add(0, 1, 0), 6, 0.3, 0.02);
            }
        } else if (ticks % 3 == 0) {
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CLAY.defaultBlockState()), target.position().add(0, 1, 0), 6, 0.5, 0.02);
        }
        return true;
    }

    @Override
    public void onRemove() {
        if (collapse) for (BlockPos p : shell) TempBlocks.revert(level, p);
    }
}
