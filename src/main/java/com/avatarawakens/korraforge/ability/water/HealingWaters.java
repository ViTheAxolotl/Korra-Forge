package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/**
 * Heal yourself or someone else with water. Ported from ProjectKorra's HealingWaters: hold sneak, charge 1 s,
 * then every 0.75 s give Regeneration II and clear harmful effects. Look at someone within 5 blocks to heal them
 * instead of yourself. You (or they) must stand in water, or you must carry a water bottle; a bottle is emptied
 * while you heal and refilled when you stop.
 */
public class HealingWaters extends ActiveAbility {
    public static final String NAME = "HealingWaters";
    static final double RANGE = 5;
    static final long INTERVAL = 750;
    static final long CHARGE_TIME = 1000;
    static final int POTENCY = 1;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.HEALING, "Use water to heal your wounds, or those of an ally.",
                    "Hold sneak to heal yourself, or hold sneak while looking at someone to heal them. You or they need to be in water, or you need a water bottle in your inventory, or a Tide Gourd.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (AbilityManager.has(player, HealingWaters.class)) return;
            if (!player.isInWater() && !WaterUtil.hasWaterBottle(player)) {
                LivingEntity t = Util.targetEntity(player, Scaling.of("Range", RANGE));
                if (t == null || !t.isInWater()) {
                    player.displayClientMessage(Component.literal("You need to be in water or carry a water bottle or Tide Gourd to heal.").withStyle(ChatFormatting.GRAY), true);
                    return;
                }
            }
            AbilityManager.start(new HealingWaters(player, bp));
        }
    }

    private boolean charged;
    private int bottleSlot = -1;
    /** 2.17.0: the bottle came from the Bender's Pouch. */
    private boolean pouchBottle;
    private long lastHeal;

    public HealingWaters(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    static int waterBottleSlot(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.POTION) && PotionUtils.getPotion(s) == Potions.WATER) return i;
        }
        return -1;
    }

    @Override
    public boolean tick() {
        if (!player.isShiftKeyDown() || !stillBound(NAME)) return false;
        LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
        if (target == null) target = player;
        boolean water = target.isInWater() || player.isInWater() || bottleSlot >= 0 || pouchBottle || WaterUtil.hasWaterBottle(player);
        if (!water) return false;

        if (!charged) {
            if (elapsed() >= Scaling.of("ChargeTime", CHARGE_TIME)) {
                charged = true;
                lastHeal = 0;
                if (!player.isInWater() && !target.isInWater()) {
                    // Use up a water bottle for this heal; it's filled again when you stop.
                    // 2.17.0: from the Bender's Pouch first (it gets refilled there when you stop)
                    if (com.avatarawakens.korraforge.artifact.Artifacts.hasGourd(player)) {
                        // 2.18.5: the Tide Gourd's water: no bottle used
                    } else if (com.avatarawakens.korraforge.pouch.Pouch.useWater(player)) {
                        pouchBottle = true;
                    } else if (waterBottleSlot(player) >= 0) {
                        int slot = waterBottleSlot(player);
                        player.getInventory().setItem(slot, new ItemStack(Items.GLASS_BOTTLE));
                        bottleSlot = slot;
                    }
                }
            } else {
                if (ticks % 3 == 0) Util.particles(level, ParticleTypes.SPLASH, player.position().add(0, 1, 0), 4, 0.4, 0.0);
                return true;
            }
        }

        Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
        if (ticks % 2 == 0) Util.particles(level, ParticleTypes.DRIPPING_WATER, at, 3, 0.4, 0.0);
        long now = System.currentTimeMillis();
        if (now - lastHeal >= INTERVAL) {
            lastHeal = now;
            heal(target);
        }
        return true;
    }

    private void heal(LivingEntity e) {
        for (MobEffectInstance effect : new ArrayList<>(e.getActiveEffects())) {
            if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(effect.getEffect());
        }
        if (e.getHealth() < e.getMaxHealth()) {
            e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30, POTENCY));
            Util.particles(level, ParticleTypes.HAPPY_VILLAGER, e.position().add(0, e.getBbHeight() * 0.6, 0), 4, 0.4, 0.0);
        }
    }

    @Override
    public void onRemove() {
        if (pouchBottle) {
            if (!com.avatarawakens.korraforge.pouch.Pouch.fillOne(player)) WaterUtil.fillBottle(player);
            return;
        }
        if (bottleSlot >= 0) {
            var inv = player.getInventory();
            ItemStack water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
            // Refill the empty bottle we made (wherever it was moved to), so nothing is duplicated.
            int slot = inv.getItem(bottleSlot).is(Items.GLASS_BOTTLE) ? bottleSlot : inv.findSlotMatchingItem(new ItemStack(Items.GLASS_BOTTLE));
            if (slot < 0) return;
            ItemStack s = inv.getItem(slot);
            if (s.getCount() == 1) {
                inv.setItem(slot, water);
            } else {
                s.shrink(1);
                if (!inv.add(water)) player.drop(water, false);
            }
        }
    }
}
