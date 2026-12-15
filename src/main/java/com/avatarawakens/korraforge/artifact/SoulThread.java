package com.avatarawakens.korraforge.artifact;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Soul Thread: hold it in one hand and one of your artifacts in the other, then use it. The artifact is soulbound
 * to you for good: it stays with you when you die, instead of dropping. 2.18.0: works on any of Korra Forge's own
 * one-per-slot items, and also in a crafting grid (the item + a Soul Thread).
 */
public class SoulThread extends Item {
    public SoulThread() {
        super(new Item.Properties().rarity(Rarity.UNCOMMON));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Craft it with a tool, armor, Curios or Korra Forge item, or hold the item in your other hand and use it.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("The item is soulbound to you: it stays with you when you die.").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack thread = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!Artifacts.bindable(other)) {
            if (!level.isClientSide) say(player, "Hold a tool, armor, Curios or Korra Forge item in your other hand.");
            return InteractionResultHolder.fail(thread);
        }
        if (Artifacts.isBound(other)) {
            if (!level.isClientSide) say(player, "That's already soulbound.");
            return InteractionResultHolder.fail(thread);
        }
        if (level.isClientSide) return InteractionResultHolder.success(thread);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.fail(thread);
        if (other.getItem() instanceof ArtifactItem a && !Artifacts.mayUse(sp, a.element())) {
            say(player, "Only " + a.element().displayName.toLowerCase() + "benders can bind this.");
            return InteractionResultHolder.fail(thread);
        }
        Artifacts.bind(other, sp);
        if (!player.getAbilities().instabuild) thread.shrink(1);
        ServerLevel sl = (ServerLevel) level;
        sl.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.5, 0.6, 0.5, 0.03);
        sl.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.0f, 1.0f);
        say(player, other.getHoverName().getString() + " is soulbound to you.");
        return InteractionResultHolder.consume(thread);
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }
}
