package com.avatarawakens.korraforge.mount;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The Mount Satchel: holds one of your tamed mounts, or (2.15.3) one of your spirit companions. Right-click your mount with it to pick it up (riders get off, its
 * chest, saddle, armor and everything else come along); right-click the ground to let it out again.
 */
public class MountSatchel extends Item {
    private static final String KEY = "Mount", NAME = "MountName";

    public MountSatchel(Properties props) {
        super(props);
    }

    public static boolean holdsMount(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(KEY);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return holdsMount(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (holdsMount(stack)) return Component.literal("Mount Satchel (" + stack.getTag().getString(NAME) + ")");
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (holdsMount(stack)) {
            tip.add(Component.literal("Holding: " + stack.getTag().getString(NAME)).withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("Right-click the ground to let it out.").withStyle(ChatFormatting.GRAY));
        } else {
            tip.add(Component.literal("Right-click one of your tamed mounts or companions to pick it up.").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Called from BendingMount's interaction: put this mount in the satchel (only its owner can). */
    public static InteractionResult capture(ItemStack stack, Player player, BendingMount m) {
        return capture(stack, player, m, m.isOwnedBy(player));
    }

    /** 2.15.3: Korra Forge's spirit companions (Cinder Fox, Mist Otter, Moss Beaver, Gale Hare) fit in the satchel too. */
    public static InteractionResult capture(ItemStack stack, Player player, net.minecraft.world.entity.TamableAnimal pet) {
        return capture(stack, player, pet, pet.isTame() && pet.isOwnedBy(player));
    }

    private static InteractionResult capture(ItemStack stack, Player player, net.minecraft.world.entity.Mob m, boolean owned) {
        if (holdsMount(stack)) {
            if (!player.level().isClientSide) say(player, "This satchel is already full.");
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        if (!owned) {
            if (!player.level().isClientSide) say(player, "Only its owner can pick it up.");
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        m.ejectPassengers();
        CompoundTag saved = new CompoundTag();
        if (!m.saveAsPassenger(saved)) return InteractionResult.FAIL;
        // Store it in a single satchel (split one off a stack if needed).
        ItemStack held = stack.getCount() > 1 ? stack.split(1) : stack;
        held.getOrCreateTag().put(KEY, saved);
        held.getTag().putString(NAME, m.getDisplayName().getString());
        if (held != stack && !player.getInventory().add(held)) player.drop(held, false);
        ServerLevel sl = (ServerLevel) player.level();
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(),
                30, m.getBbWidth() / 3, m.getBbHeight() / 3, m.getBbWidth() / 3, 0.02);
        sl.playSound(null, m.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1.0f, 0.7f);
        m.discard();
        return InteractionResult.SUCCESS;
    }

    /** Let it out where you click (it needs room: the Cloud Bison is big). */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        ItemStack stack = ctx.getItemInHand();
        if (!holdsMount(stack)) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos();
        if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) at = at.relative(ctx.getClickedFace());
        CompoundTag saved = stack.getTag().getCompound(KEY);
        Optional<Entity> made = EntityType.create(saved, level);
        if (made.isEmpty()) {
            if (ctx.getPlayer() != null) say(ctx.getPlayer(), "What's in this satchel can't come out.");
            return InteractionResult.FAIL;
        }
        Entity e = made.get();
        // Find room for it: where you clicked, or a little higher.
        Vec3 spot = null;
        for (int up = 0; up <= 4 && spot == null; up++) {
            Vec3 v = new Vec3(at.getX() + 0.5, at.getY() + up, at.getZ() + 0.5);
            if (level.noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(v))) spot = v;
        }
        if (spot == null) {
            if (ctx.getPlayer() != null) say(ctx.getPlayer(), "There's not enough room for it here.");
            return InteractionResult.FAIL;
        }
        float yaw = ctx.getPlayer() != null ? ctx.getPlayer().getYRot() + 180 : 0;
        e.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        if (!level.addFreshEntity(e)) return InteractionResult.FAIL;
        if (e instanceof BendingMount m) MountWhistle.track(m);
        stack.removeTagKey(KEY);
        stack.removeTagKey(NAME);
        ((ServerLevel) level).sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, spot.x, spot.y + e.getBbHeight() / 2, spot.z,
                30, e.getBbWidth() / 3, e.getBbHeight() / 3, e.getBbWidth() / 3, 0.02);
        level.playSound(null, BlockPos.containing(spot), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1.0f, 0.7f);
        return InteractionResult.CONSUME;
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }
}
