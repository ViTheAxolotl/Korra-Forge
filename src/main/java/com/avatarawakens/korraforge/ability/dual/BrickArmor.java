package com.avatarawakens.korraforge.ability.dual;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * Brick Armor (Earth + Fire, dual): left click to bake a shell of bricks round yourself. It soaks up 12 points of
 * damage (six gold hearts) and then breaks, or falls away after 40 seconds. Cooldown 60 s.
 */
public class BrickArmor extends ActiveAbility {
    public static final String NAME = "BrickArmor";
    /** Damage the armor soaks up before it breaks. */
    static final double DAMAGE = 12;
    static final long DURATION = 40_000;
    static final long COOLDOWN = 60_000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, Element.FIRE, "Clay (Earth + Fire): bake a shell of bricks round yourself that soaks up a set amount of damage, then breaks.",
                    "Left click. The armor absorbs 12 damage (shown as gold hearts), then breaks. Long cooldown.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            AbilityManager.removeIf(player, BrickArmor.class);
            AbilityManager.start(new BrickArmor(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final float amount;
    private boolean broke;

    public BrickArmor(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.amount = (float) Scaling.of("Damage", DAMAGE);
        player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), amount));
        Util.sound(level, player.position(), SoundEvents.STONE_PLACE, 1.2f, 0.7f);
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRICKS.defaultBlockState()), player.position().add(0, 1, 0), 30, 0.5, 0.05);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > Scaling.of("Duration", DURATION)) return false;
        if (player.getAbsorptionAmount() <= 0) {
            broke = true;
            return false;
        }
        if (ticks % 8 == 0) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRICKS.defaultBlockState()), player.position().add(0, 1, 0), 2, 0.4, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        if (broke) {
            Util.sound(level, player.position(), SoundEvents.GLASS_BREAK, 1.0f, 0.6f);
            Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRICKS.defaultBlockState()), player.position().add(0, 1, 0), 40, 0.6, 0.1);
        } else {
            player.setAbsorptionAmount(0);   // it crumbled away unused
        }
    }
}
