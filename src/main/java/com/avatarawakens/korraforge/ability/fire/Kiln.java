package com.avatarawakens.korraforge.ability.fire;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Kiln (Avatar Awakens utility, unlocks at level 10): hold sneak with something smeltable in your main hand (raw ore,
 * sand, cobblestone, raw food...) to smelt it in your hands, one item every 1.5 s, with the same result and XP as a
 * furnace. Costs hunger instead of fuel (half a drumstick per item); stops when your hunger bar is down to 3.
 * Doesn't work in water.
 */
public class Kiln extends ActiveAbility {
    public static final String NAME = "Kiln";
    static final long CHARGE_TIME = 1500;
    static final float HUNGER_COST = 2.0f;
    static final int MIN_FOOD = 6;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.FIRE, "Utility (gathering): smelt ores, sand and food right in your hands, no furnace needed. Costs hunger instead of fuel.",
                    "Hold something smeltable in your main hand and hold sneak. One item every 1.5 seconds.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (AbilityManager.has(player, Kiln.class) || player.isInWater()) return;
            if (recipe(player).isEmpty()) {
                player.displayClientMessage(Component.literal("Hold something you can smelt in your main hand.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (player.getFoodData().getFoodLevel() <= MIN_FOOD) {
                player.displayClientMessage(Component.literal("You're too hungry to keep the fire going.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Kiln(player, bp));
        }
    }

    private long lastSmelt;

    public Kiln(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        lastSmelt = System.currentTimeMillis();
    }

    static Optional<SmeltingRecipe> recipe(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return Optional.empty();
        var level = player.serverLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack), level);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME) || player.isInWater()) return false;
        Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.4, 0);
        if (ticks % 2 == 0) Util.particles(level, ParticleTypes.FLAME, hand, 2, 0.1, 0.01);
        if (ticks % 10 == 0) Util.sound(level, hand, SoundEvents.FURNACE_FIRE_CRACKLE, 0.8f, 1.0f);
        if (System.currentTimeMillis() - lastSmelt < Scaling.of("ChargeTime", CHARGE_TIME)) return true;
        lastSmelt = System.currentTimeMillis();
        Optional<SmeltingRecipe> recipe = recipe(player);
        if (recipe.isEmpty()) return false;
        if (player.getFoodData().getFoodLevel() <= MIN_FOOD) {
            player.displayClientMessage(Component.literal("You're too hungry to keep the fire going.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        ItemStack result = recipe.get().getResultItem(level.registryAccess()).copy();
        if (result.isEmpty()) return false;
        player.getMainHandItem().shrink(1);
        if (!player.getInventory().add(result)) player.drop(result, false);
        player.causeFoodExhaustion(HUNGER_COST * 4); // 4 exhaustion = 1 hunger point
        float xp = recipe.get().getExperience();
        int whole = (int) Math.floor(xp);
        if (level.random.nextFloat() < xp - whole) whole++;
        if (whole > 0) player.giveExperiencePoints(whole);
        Util.particles(level, ParticleTypes.LAVA, hand, 3, 0.1, 0.0);
        Util.sound(level, hand, SoundEvents.FIRECHARGE_USE, 0.5f, 1.6f);
        return true;
    }
}
