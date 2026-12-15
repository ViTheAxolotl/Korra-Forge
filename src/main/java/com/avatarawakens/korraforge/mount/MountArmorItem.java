package com.avatarawakens.korraforge.mount;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A mount's armor: +11 armor and a boost, for one kind of mount (adults only). */
public class MountArmorItem extends Item {
    private final String mount;
    private final String boost;

    public MountArmorItem(String mount, String boost) {
        super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
        this.mount = mount;
        this.boost = boost;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("For an adult " + mount).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("+11 Armor").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal(boost).withStyle(ChatFormatting.GOLD));
    }
}
