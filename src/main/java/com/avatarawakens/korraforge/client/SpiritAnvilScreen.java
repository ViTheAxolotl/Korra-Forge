package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.relic.SpiritAnvilMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The Spirit Anvil's screen: two necklaces in, the fused one out, and the cost (30 levels). */
public class SpiritAnvilScreen extends ItemCombinerScreen<SpiritAnvilMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(KorraForge.MODID, "textures/gui/spirit_anvil.png");

    public SpiritAnvilScreen(SpiritAnvilMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, TEXTURE);
    }

    /** Light text on the anvil's dark stone: the title in gold, then the cost (or what's wrong) under the slots. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, (imageWidth - font.width(title)) / 2, 4, 0xE8C060, false);
        g.drawString(font, playerInventoryTitle, 8, 74, 0xB8B0C0, false);
        String problem = menu.problem();
        if (problem != null) {
            g.drawString(font, problem, (imageWidth - font.width(problem)) / 2, 56, 0xFF7070, false);
        } else if (menu.getSlot(2).hasItem()) {
            boolean afford = minecraft.player.getAbilities().instabuild || minecraft.player.experienceLevel >= SpiritAnvilMenu.COST;
            String cost = "Needs " + SpiritAnvilMenu.COST + " Levels, Costs " + SpiritAnvilMenu.TAKES;
            g.drawString(font, cost, (imageWidth - font.width(cost)) / 2, 56, afford ? 0x90FF40 : 0xFF7070, false);
        } else {
            String hint = "Two of the Same Kind";
            g.drawString(font, hint, (imageWidth - font.width(hint)) / 2, 56, 0x8A8494, false);
        }
    }

    @Override
    protected void renderErrorIcon(GuiGraphics g, int x, int y) {
        if (menu.problem() != null) g.blit(TEXTURE, x + 99, y + 29, imageWidth, 0, 28, 21);
    }
}
