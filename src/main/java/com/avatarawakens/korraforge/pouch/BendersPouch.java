package com.avatarawakens.korraforge.pouch;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Bender's Pouch (2.17.0): right-click to open its 18 slots of bending materials; right-click water to fill
 * every empty bottle in it. Bending draws from it before the rest of your inventory.
 */
public class BendersPouch extends Item {
    public BendersPouch(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Looking at water: fill every empty bottle inside.
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            FluidState fluid = level.getFluidState(pos);
            if (fluid.is(net.minecraft.tags.FluidTags.WATER) && fluid.isSource()) {
                if (level.isClientSide) return InteractionResultHolder.success(stack);
                int n = Pouch.fillAll(stack);
                if (n > 0) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0f, 1.0f);
                    player.displayClientMessage(Component.literal("Filled " + n + " bottle" + (n == 1 ? "" : "s")).withStyle(ChatFormatting.AQUA), true);
                } else {
                    player.displayClientMessage(Component.literal("No empty bottles in the pouch").withStyle(ChatFormatting.GRAY), true);
                }
                return InteractionResultHolder.consume(stack);
            }
        }
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        int locked = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : PouchMenu.OFFHAND;
        NetworkHooks.openScreen((ServerPlayer) player,
                new SimpleMenuProvider((id, inv, p) -> new PouchMenu(id, inv, stack, locked), stack.getHoverName()),
                buf -> buf.writeVarInt(locked));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.8f, 1.0f);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        NonNullList<ItemStack> items = Pouch.load(stack);
        int water = 0, empty = 0, ingots = 0, nuggets = 0;
        for (ItemStack s : items) {
            if (Pouch.isWater(s)) water += s.getCount();
            else if (s.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) empty += s.getCount();
            else if (s.is(net.minecraft.world.item.Items.IRON_INGOT)) ingots += s.getCount();
            else if (s.is(net.minecraft.world.item.Items.IRON_NUGGET)) nuggets += s.getCount();
        }
        if (water + empty + ingots + nuggets == 0) tip.add(Component.literal("Empty").withStyle(ChatFormatting.DARK_GRAY));
        if (water > 0) tip.add(Component.literal(water + " Water Bottle" + (water == 1 ? "" : "s")).withStyle(ChatFormatting.AQUA));
        if (empty > 0) tip.add(Component.literal(empty + " Empty Bottle" + (empty == 1 ? "" : "s")).withStyle(ChatFormatting.GRAY));
        if (ingots > 0) tip.add(Component.literal(ingots + " Iron Ingot" + (ingots == 1 ? "" : "s")).withStyle(ChatFormatting.WHITE));
        if (nuggets > 0) tip.add(Component.literal(nuggets + " Iron Nugget" + (nuggets == 1 ? "" : "s")).withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("Right-click to open. Right-click water to fill its bottles.").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Bending uses it before your inventory.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
