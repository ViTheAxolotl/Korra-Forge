package com.avatarawakens.korraforge.ability.earth;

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
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * EarthBridge (Avatar Awakens utility, unlocks at level 10): tap sneak while standing on earth to push a 1-wide
 * bridge of that earth straight out from your feet (north, south, east or west, whichever you face most), up to
 * 12 blocks or until it reaches land. Lasts 5 minutes; two bridges at a time, so a third crumbles the oldest.
 * Mining it just removes it, no drops. Cooldown 5 s.
 */
public class EarthBridge extends ActiveAbility {
    public static final String NAME = "EarthBridge";
    static final double RANGE = 12;
    static final long DURATION = 300_000;
    static final long COOLDOWN = 5000;
    static final int MAX_BRIDGES = 2;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.EARTH, "Utility (bridging): push a bridge of earth out across a gap, a ravine or water. Two at a time; each lasts 5 minutes.",
                    "Stand on earth at the edge and tap sneak. The bridge grows straight ahead of you, up to 12 blocks.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME)) return;
            BlockState ground = Util.earthUnder(player.serverLevel(), player);
            if (ground == null) {
                player.displayClientMessage(Component.literal("Stand on earth to build a bridge from it.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            // Ores and grass make an odd bridge: use stone or dirt instead.
            BlockState material = !Util.isEarth(ground) ? Blocks.STONE.defaultBlockState()
                    : ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.FARMLAND) || ground.is(Blocks.DIRT_PATH) ? Blocks.DIRT.defaultBlockState() : ground;
            // Two bridges at a time, so building the next one while standing on the last doesn't drop you.
            var bridges = AbilityManager.getAll(player, EarthBridge.class);
            if (bridges.size() >= MAX_BRIDGES) {
                EarthBridge oldest = bridges.get(0);
                oldest.crumble = true;
                AbilityManager.remove(oldest);
            }
            AbilityManager.start(new EarthBridge(player, bp, material, player.getDirection(), (int) Scaling.of("Range", RANGE)));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final BlockState material;
    private final Direction direction;
    private final int length;
    private final BlockPos start;
    private final List<BlockPos> placed = new ArrayList<>();
    private int next = 1;
    private boolean done;
    boolean crumble;

    public EarthBridge(ServerPlayer player, BendingPlayer bp, BlockState material, Direction direction, int length) {
        super(player, bp);
        this.material = material;
        this.direction = direction;
        this.length = length;
        this.start = BlockPos.containing(player.getX(), Math.floor(player.getY() - 0.01) - 1, player.getZ());
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!done) {
            BlockPos p = start.relative(direction, next);
            BlockState here = level.getBlockState(p);
            boolean open = (here.isAir() || here.canBeReplaced()) && !TempBlocks.isTemp(level, p);
            if (!open && placed.isEmpty() && next < 3) {
                next++; // still on solid ground near your feet: start at the edge
            } else if (next > length || !open) {
                done = true; // reached land (or full length)
            } else if (TempBlocks.place(level, p, material, DURATION, player)) {
                placed.add(p);
                Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, material), Vec3.atCenterOf(p), 8, 0.4, 0.05);
                Util.sound(level, Vec3.atCenterOf(p), SoundEvents.STONE_PLACE, 0.7f, 0.8f);
                next++;
            } else {
                done = true;
            }
        }
        return elapsed() < DURATION;
    }

    @Override
    public void onRemove() {
        if (!crumble) return;
        for (BlockPos p : placed) {
            if (TempBlocks.isTemp(level, p) && level.getBlockState(p) == material) TempBlocks.revert(level, p);
        }
    }
}
