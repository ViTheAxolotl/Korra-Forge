package com.avatarawakens.korraforge.core;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Bending Guide (1.4.0): everyone gets one the first time they join; craft another from a book and any essence. */
public class GuideBookItem extends Item {
    public static final RegistryObject<Item> GUIDE = BendingItem.ITEMS.register("bending_guide", GuideBookItem::new);
    private static final String GIVEN = "korraforge_guide_given";

    public GuideBookItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    /** Loads the class (registers the item); called from the mod constructor. */
    public static void init() {}

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.avatarawakens.korraforge.client.ClientHooks::openGuide);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Right-click to read.").withStyle(ChatFormatting.GRAY));
    }

    /** First time a player joins: give them the guide. */
    public static void giveOnFirstJoin(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIVEN)) return;
        persisted.putBoolean(GIVEN, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        ItemStack book = new ItemStack(GUIDE.get());
        if (!player.getInventory().add(book)) player.drop(book, false);
        player.sendSystemMessage(Component.literal("You received the Bending Guide. Right-click it to read.").withStyle(ChatFormatting.GOLD));
    }
}
