package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Shared chiblocking helpers. */
public final class ChiUtil {
    /** How long a chiblock stops someone from bending (ProjectKorra default: 1 s). */
    public static final long CHIBLOCK_DURATION = 1000;

    private ChiUtil() {}

    /** Roll to block the target's chi. AcrobatStance adds 3% (PK's ChiBlockBoost). */
    public static void tryChiBlock(ServerPlayer attacker, LivingEntity target, double chancePercent) {
        if (!(target instanceof ServerPlayer victim)) return;
        double chance = chancePercent + (AbilityManager.has(attacker, AcrobatStance.class) ? AcrobatStance.CHI_BLOCK_BOOST : 0);
        if (attacker.getRandom().nextDouble() * 100 < chance) block(victim, CHIBLOCK_DURATION);
    }

    public static void block(ServerPlayer victim, long millis) {
        BendingData.get(victim).chiBlock(millis);
        victim.displayClientMessage(Component.literal("Your chi has been blocked!").withStyle(ChatFormatting.GOLD), true);
    }
}
