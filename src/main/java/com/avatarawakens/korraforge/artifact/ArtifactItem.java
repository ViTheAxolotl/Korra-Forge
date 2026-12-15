package com.avatarawakens.korraforge.artifact;

import com.avatarawakens.korraforge.core.Element;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A bending artifact: Air Glider, Tide Gourd, Sun Gauntlets, Earthshaker Totem. In hand it bends like the Bending
 * item with +20% to every aspect; Ctrl + right-click puts it in the Artifact slot (Curios), where it gives its power,
 * and the Artifact key (V) uses it. Only for benders of its element. The Glider also works as a chestplate.
 */
public class ArtifactItem extends Item implements Equipable {
    public enum Kind {
        GLIDER(Element.AIR, "air_glider", "incomplete_air_glider", "String, Phantom Membrane, Leather",
                "An unbreakable elytra (Artifact slot needs Caelus; or wear it as a chestplate).",
                "V while gliding: a rocket boost. 3 boosts, then 20 s to recharge."),
        GOURD(Element.WATER, "tide_gourd", "cracked_tide_gourd", "String, Nautilus Shells, Prismarine Crystals",
                "Water that never runs dry: bottlebend anywhere. Water Breathing.",
                "Hold V: Water Jet, a stream that carries you. Runs dry after 6 s; refill it in water or rain."),
        GAUNTLETS(Element.FIRE, "sun_gauntlets", "smoldering_sun_gauntlets", "Blaze Rods, Magma Cream, Gold Ingots",
                "Lava can't hurt you and you can see in it. Whoever hits you catches fire.",
                "Hold V: Fire Jet flight. Overheats after 6 s; cools on the ground."),
        TOTEM(Element.EARTH, "earthshaker_totem", "sleeping_earth_totem", "Amethyst Shards, Iron Blocks, Polished Deepslate",
                "Tremorsense: on the ground, creatures within 24 blocks show through walls. No fall damage onto earth.",
                "Hold V: Earth Surf, riding a wave of earth across the ground.");

        public final Element element;
        public final String id, brokenId, recipe, worn, key;

        Kind(Element element, String id, String brokenId, String recipe, String worn, String key) {
            this.element = element;
            this.id = id;
            this.brokenId = brokenId;
            this.recipe = recipe;
            this.worn = worn;
            this.key = key;
        }
    }

    public final Kind kind;

    public ArtifactItem(Kind kind) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.kind = kind;
    }

    public Element element() {
        return kind.element;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(kind.element.displayName + " artifact: " + kind.element.displayName.toLowerCase() + "benders only")
                .withStyle(kind.element.color));
        tip.add(Component.literal("In hand: bends like the Bending item.").withStyle(ChatFormatting.GRAY));
        Integer kills = level != null && level.isClientSide
                ? DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> com.avatarawakens.korraforge.client.ClientHooks::avatarKills) : null;
        int k = kills == null ? 0 : kills;
        tip.add(Component.literal("Carried or worn: +" + Math.round(Artifacts.bonus(k) * 100) + "% to every aspect of your bending.").withStyle(ChatFormatting.GRAY));
        if (k > 0) tip.add(Component.literal("Strengthened by " + k + " Avatar spirit" + (k == 1 ? "" : "s") + ": "
                + (kind == Kind.TOTEM ? "" : "movement lasts +" + Math.round((Artifacts.moveFuel(k) - 1) * 100) + "% longer")
                + (kind == Kind.GLIDER ? ", +" + k + " boost" + (k == 1 ? "" : "s") : "")
                + (kind == Kind.TOTEM ? "a stronger bending bonus" : "") + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
        else tip.add(Component.literal("Grows stronger with each Avatar spirit you beat.").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Ctrl + right-click: into the Artifact slot.").withStyle(ChatFormatting.GRAY));
        if (Artifacts.isBound(stack)) {
            String who = Artifacts.boundName(stack);
            tip.add(Component.literal("Soulbound" + (who.isEmpty() ? "" : " to " + who)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tip.add(Component.literal("Worn: " + kind.worn).withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal(kind.key).withStyle(ChatFormatting.BLUE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            Boolean ctrl = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> com.avatarawakens.korraforge.client.ClientHooks::ctrlDown);
            if (Boolean.TRUE.equals(ctrl)) {
                com.avatarawakens.korraforge.net.Network.CHANNEL.sendToServer(new ArtifactAction(ArtifactAction.EQUIP, hand.ordinal()));
                return InteractionResultHolder.success(stack);
            }
        }
        return InteractionResultHolder.pass(stack);
    }

    // ---- the Glider as a chestplate: an elytra that never breaks ----

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return kind == Kind.GLIDER ? EquipmentSlot.CHEST : EquipmentSlot.MAINHAND;
    }

    @Override
    public @Nullable EquipmentSlot getEquipmentSlot(ItemStack stack) {
        return kind == Kind.GLIDER ? EquipmentSlot.CHEST : null;
    }

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return kind == Kind.GLIDER && Artifacts.mayUse(entity, kind.element);
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        return kind == Kind.GLIDER;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }
}
