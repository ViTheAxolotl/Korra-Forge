package com.avatarawakens.korraforge.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.world.entity.LivingEntity;
import com.avatarawakens.korraforge.ability.chi.WarriorStance;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BendingEvents {
    private final Map<UUID, Boolean> lastSneak = new HashMap<>();

    // ---- activation ----

    public static void handleLeftClick(ServerPlayer player) {
        if (player.hasDisconnected() || !player.isAlive()) return;
        BendingPlayer bp = BendingData.get(player);
        if (Passives.ferroControl(player, bp)) return;
        com.avatarawakens.korraforge.combo.Combos.record(player, bp, com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK);
        Ability ability = bp.getBoundAbility(player);
        if (!bp.canBend(player, ability)) return;
        Scaling.enter(player, bp, ability);
        try {
            ability.onLeftClick(player, bp);
        } finally {
            Scaling.exit();
        }
    }

    private static void handleSneak(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        com.avatarawakens.korraforge.combo.Combos.record(player, bp, com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_DOWN);
        Ability ability = bp.getBoundAbility(player);
        if (!bp.canBend(player, ability)) return;
        Scaling.enter(player, bp, ability);
        try {
            ability.onSneak(player, bp);
        } finally {
            Scaling.exit();
        }
    }

    /** Punches: chiblocking abilities trigger when you hit something. */
    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof LivingEntity target)) return;
        BendingPlayer bp = BendingData.get(player);
        com.avatarawakens.korraforge.combo.Combos.record(player, bp, com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK_ENTITY);
        if (bp.isToggled() && !bp.isChiBlocked()) com.avatarawakens.korraforge.ability.fire.StaticCharge.onPunch(player, target);
        Ability ability = bp.getBoundAbility(player);
        if (!bp.canBend(player, ability)) return;
        Scaling.enter(player, bp, ability);
        try {
            ability.onHitEntity(player, bp, target);
        } finally {
            Scaling.exit();
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        // 2.18.4: Mire, Quicksand and Storm Call stop jumping with a Jump Boost of 128, which the game reads as -128.
        // That also added ~127 blocks of fall damage to any tiny drop (mud is lower than dirt), killing trapped mobs
        // outright. Take the negative boost back out of the fall, so the damage is what it would be without it.
        var jump = event.getEntity().getEffect(net.minecraft.world.effect.MobEffects.JUMP);
        if (jump != null && jump.getAmplifier() < 0) event.setDistance(event.getDistance() + jump.getAmplifier() + 1);
        // Fall protection first, before anything (like the EarthPillars combo) can change the blocks you landed on.
        Passives.onFall(event);
        if (event.getEntity() instanceof ServerPlayer player) {
            try {
                com.avatarawakens.korraforge.combo.Combos.onFall(player, BendingData.get(player), event.getDistance());
            } catch (RuntimeException e) {
                com.avatarawakens.korraforge.KorraForge.LOGGER.warn("EarthPillars failed on landing", e);
            }
        }
    }

    @SubscribeEvent
    public void onAttacked(LivingAttackEvent event) {
        // Your own bending never hurts your tamed pets and mounts.
        if (event.getSource().getEntity() instanceof ServerPlayer bender && Scaling.currentAbility() != null
                && Util.isOwnPet(event.getEntity(), bender)) {
            event.setCanceled(true);
            return;
        }
        if (com.avatarawakens.korraforge.mount.BurrowBadger.protectsRider(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
            return;
        }
        if (com.avatarawakens.korraforge.ability.chi.Counter.tryCounter(event)) return;
        com.avatarawakens.korraforge.ability.air.SpiritProjection.onAttacked(event);
        if (event.isCanceled()) return;
        if (com.avatarawakens.korraforge.ability.water.plant.BrambleField.protects(event)) return;
        com.avatarawakens.korraforge.ability.fire.StaticCharge.onAttacked(event);
        Passives.onAttacked(event);
    }

    /** WarriorStance trades defence for offence: its user takes extra damage. */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        // Diagnostics: if an earthbender still takes fall damage, record exactly what they landed on and why.
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FALL)) {
            BendingPlayer b = BendingData.get(p);
            if (b.hasElement(com.avatarawakens.korraforge.core.Element.EARTH)) {
                var lvl = p.serverLevel();
                com.avatarawakens.korraforge.KorraForge.LOGGER.warn(
                        "[FallDebug] Earthbender {} took {} fall damage. On: {} | below feet: {} | 2 below: {} | footing found: {} | toggled: {} | chiblocked: {} | pos: {}",
                        p.getGameProfile().getName(), event.getAmount(), lvl.getBlockState(p.getOnPos()),
                        lvl.getBlockState(p.blockPosition().below()), lvl.getBlockState(p.blockPosition().below(2)),
                        Util.footingUnder(lvl, p), b.isToggled(), b.isChiBlocked(), p.position());
            }
        }
        if (event.getEntity() instanceof ServerPlayer player && AbilityManager.has(player, WarriorStance.class)) {
            event.setAmount(event.getAmount() * WarriorStance.DAMAGE_TAKEN_MULTIPLIER);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        boolean sneaking = player.isShiftKeyDown();
        Boolean was = lastSneak.put(player.getUUID(), sneaking);
        if (sneaking && (was == null || !was)) handleSneak(player);
        else if (!sneaking && was != null && was) {
            com.avatarawakens.korraforge.combo.Combos.record(player, BendingData.get(player), com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_UP);
        }

        BendingPlayer bp = BendingData.get(player);
        Passives.tick(player, bp);
        if (player.tickCount % 4 == 0) BendingBoard.update(player, bp);
        if (player.tickCount % 10 == 0) com.avatarawakens.korraforge.net.Network.syncWheel(player, false);
        if (!bp.isBoardEnabled() && player.tickCount % 10 == 0) showBoundAbility(player);
    }

    /** Action-bar readout of the selected move and its cooldown, used when the board is turned off. */
    private static void showBoundAbility(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        if (!bp.hasAnyElement()) return;
        Ability ability = bp.getBoundAbility(player);
        if (ability == null) return;
        MutableComponent text = Component.literal(ability.name).withStyle(ability.color());
        long cd = bp.cooldownRemaining(ability.name);
        if (cd > 0) {
            text.append(Component.literal(String.format(" %.1fs", cd / 1000.0)).withStyle(ChatFormatting.DARK_GRAY));
        }
        player.displayClientMessage(text, true);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        com.avatarawakens.korraforge.combo.Combos.tick();
        AbilityManager.tickAll();
        TempBlocks.tick();
        FakeBlocks.tick();
    }

    // ---- player lifecycle ----

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BendingData.get(player);
            SwingListener.inject(player);
            lastSneak.put(player.getUUID(), player.isShiftKeyDown());
            com.avatarawakens.korraforge.net.Network.syncWheel(player, true);
            com.avatarawakens.korraforge.ability.air.SpiritProjection.restoreOnLogin(player);
            GuideBookItem.giveOnFirstJoin(player);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AbilityManager.removeAll(player);
            Flight.disable(player);
            Passives.forget(player);
            BendingBoard.forget(player);
            com.avatarawakens.korraforge.net.Network.forget(player.getUUID());
            BendingData.unload(player);
            lastSneak.remove(player.getUUID());
            com.avatarawakens.korraforge.combo.Combos.forget(player.getUUID());
        }
    }

    /**
     * Bent blocks (raised earth, boulders, ice, lava...) are temporary. Breaking one makes it crumble back to
     * what was there before instead of dropping an item, so bending can't be used to duplicate blocks.
     */
    @SubscribeEvent
    public void onBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (!TempBlocks.isTemp(level, event.getPos())) return;
        event.setCanceled(true);
        TempBlocks.revert(level, event.getPos());
    }

    /** A player building inside a bent space (e.g. a tunnel) keeps their block: it won't be reverted away. */
    @SubscribeEvent
    public void onPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level && TempBlocks.isTemp(level, event.getPos())) {
            TempBlocks.forget(level, event.getPos());
        }
    }

    /** Explosions don't get drops from bent blocks either: those blocks just revert. */
    @SubscribeEvent
    public void onExplode(net.minecraftforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        event.getAffectedBlocks().removeIf(pos -> {
            if (!TempBlocks.isTemp(level, pos)) return false;
            TempBlocks.revert(level, pos);
            return true;
        });
    }

    /** Right clicking a block counts for combos (EarthDome, FireWheel, IceBullet). */
    @SubscribeEvent
    public void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        // Bent blocks can't be used (no harvesting berries from brambles, no opening bent blocks...).
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level && TempBlocks.isTemp(level, event.getPos())
                && !level.getBlockState(event.getPos()).isAir()) {
            event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.DENY);
        }
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        com.avatarawakens.korraforge.combo.Combos.record(player, BendingData.get(player), com.avatarawakens.korraforge.combo.Combo.Click.RIGHT_CLICK_BLOCK);
    }

    @SubscribeEvent
    public void onRightClickItem(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        com.avatarawakens.korraforge.combo.Combos.rightClickAir(player, BendingData.get(player));
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BendingData.get(player).save(player);
        }
    }

    @SubscribeEvent
    public void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AbilityManager.removeAll(player);
        }
    }

    // ---- server lifecycle ----

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        BendingCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        AbilityManager.clear();
        TempBlocks.revertAll();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) BendingData.unload(p);
        BendingData.clear();
        BendingBoard.clear();
        FakeBlocks.clear();
        lastSneak.clear();
        com.avatarawakens.korraforge.combo.Combos.clear();
        com.avatarawakens.korraforge.team.Teams.clear();
    }
}
