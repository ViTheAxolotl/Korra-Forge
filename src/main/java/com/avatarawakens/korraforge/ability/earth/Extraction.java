package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * Pull the metal straight out of ore. Ported from ProjectKorra's Extraction: tap sneak while looking at an ore
 * within 5 blocks. The ore turns into its plain stone and the metal drops at your feet: 30% chance of double,
 * 10% chance of triple. Works on iron, gold and copper (and their deepslate forms), nether gold, nether quartz and
 * gilded blackstone. Tap sneak at an iron golem to rip an iron nugget out of it (4 damage). Cooldown 0.5 s.
 */
public class Extraction extends Ability {
    public static final String NAME = "Extraction";
    static final double SELECT_RANGE = 5;
    static final long COOLDOWN = 500;
    static final double TRIPLE_CHANCE = 0.10;
    static final double DOUBLE_CHANCE = 0.30;
    static final float GOLEM_DAMAGE = 4;

    record Yield(Block leaves, Item item, int count) {}

    static final Map<Block, Yield> ORES = Map.of(
            Blocks.IRON_ORE, new Yield(Blocks.STONE, Items.RAW_IRON, 2),
            Blocks.DEEPSLATE_IRON_ORE, new Yield(Blocks.DEEPSLATE, Items.RAW_IRON, 2),
            Blocks.GOLD_ORE, new Yield(Blocks.STONE, Items.RAW_GOLD, 2),
            Blocks.DEEPSLATE_GOLD_ORE, new Yield(Blocks.DEEPSLATE, Items.RAW_GOLD, 2),
            Blocks.COPPER_ORE, new Yield(Blocks.STONE, Items.RAW_COPPER, 2),
            Blocks.DEEPSLATE_COPPER_ORE, new Yield(Blocks.DEEPSLATE, Items.RAW_COPPER, 2),
            Blocks.NETHER_QUARTZ_ORE, new Yield(Blocks.NETHERRACK, Items.QUARTZ, 1),
            Blocks.NETHER_GOLD_ORE, new Yield(Blocks.NETHERRACK, Items.GOLD_NUGGET, 6),
            Blocks.GILDED_BLACKSTONE, new Yield(Blocks.BLACKSTONE, Items.GOLD_NUGGET, 5));

    public static class Def extends Extraction {}

    public Extraction() {
        super(NAME, SubElement.METAL, "Utility: rip metal straight out of ore, leaving plain stone behind.",
                "Tap sneak while looking at an iron, gold or copper ore (or nether gold, quartz or gilded blackstone) to extract the metal.");
    }

    @Override
    public void onSneak(ServerPlayer player, BendingPlayer bp) {
        if (bp.isOnCooldown(NAME)) return;
        ServerLevel level = player.serverLevel();
        LivingEntity target = Util.targetEntity(player, SELECT_RANGE);
        if (target instanceof IronGolem golem) {
            Util.damage(golem, player, GOLEM_DAMAGE);
            drop(level, player, new ItemStack(Items.IRON_NUGGET));
            bp.addCooldown(NAME, COOLDOWN);
            return;
        }
        BlockHitResult hit = Util.clip(player, SELECT_RANGE, ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.MISS) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Yield y = ORES.get(state.getBlock());
        // Bent (temporary) blocks can't be extracted, so moved earth can't be used to duplicate ore.
        if (y == null || TempBlocks.isTemp(level, pos) || !level.mayInteract(player, pos)) return;
        double roll = level.random.nextDouble();
        int mult = roll < TRIPLE_CHANCE ? 3 : roll < TRIPLE_CHANCE + DOUBLE_CHANCE ? 2 : 1;
        level.setBlock(pos, y.leaves().defaultBlockState(), 3);
        drop(level, player, new ItemStack(y.item(), y.count() * mult));
        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, state), Vec3.atCenterOf(pos), 20, 0.4, 0.05);
        Util.sound(level, Vec3.atCenterOf(pos), SoundEvents.ANVIL_PLACE, 0.4f, 1.6f);
        bp.addCooldown(NAME, COOLDOWN);
    }

    private static void drop(ServerLevel level, ServerPlayer player, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
        item.setNoPickUpDelay();
        level.addFreshEntity(item);
    }
}
