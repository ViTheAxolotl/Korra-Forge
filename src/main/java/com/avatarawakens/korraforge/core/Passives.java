package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.ability.chi.ChiUtil;
import com.avatarawakens.korraforge.ability.fire.FireJet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Always-on element bonuses, ported from ProjectKorra's passives with its defaults:
 * Air: AirAgility (Speed II, Jump Boost III), GracefulDescent (no fall damage), AirSaturation (hunger drains at 30%).
 * Water: FastSwim (sneak in water to swim fast, speed 0.7), HydroSink (no fall damage landing on water, ice or snow).
 * Earth: DensityShift (no fall damage landing on earth), no suffocating inside bent earth.
 * Fire: burning is capped at 4 s; no fire damage while holding HeatControl or using FireJet.
 * Chi: ChiAgility (Speed I, Jump Boost I), ChiSaturation (hunger drains at 30%), Acrobatics (half fall damage),
 * and a 25% chance for a bare-handed punch to block a player's chi for 1 s.
 */
public final class Passives {
    static final double FAST_SWIM_SPEED = 0.7;
    static final float SATURATION_FACTOR = 0.3f;
    static final int MAX_FIRE_TICKS = 80;
    static final float ACROBATICS_FACTOR = 0.5f;
    static final double CHI_PASSIVE_CHANCE = 25;

    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<>();
    private static final Map<Class<?>, Boolean> USES_SNEAK = new HashMap<>();

    private Passives() {}

    /** Called every tick for every player. */
    public static void tick(ServerPlayer player, BendingPlayer bp) {
        if (!bp.hasAnyElement() || !bp.isToggled() || !player.isAlive() || player.isSpectator()) {
            LAST_EXHAUSTION.remove(player.getUUID());
            return;
        }
        boolean blocked = bp.isChiBlocked();

        if (!blocked && player.tickCount % 10 == 0) {
            if (bp.hasElement(Element.AIR)) {
                effect(player, MobEffects.MOVEMENT_SPEED, 1);
                effect(player, MobEffects.JUMP, 2);
            } else if (bp.hasElement(Element.CHI)) {
                effect(player, MobEffects.MOVEMENT_SPEED, 0);
                effect(player, MobEffects.JUMP, 0);
            }
        }

        if (!blocked && bp.hasElement(Element.WATER) && player.isShiftKeyDown() && player.isInWater()) {
            Ability bound = bp.getBoundAbility(player);
            if (bound == null || !usesSneak(bound)) {
                Util.setVelocity(player, player.getLookAngle().normalize().scale(FAST_SWIM_SPEED));
            }
        }

        if (bp.hasElement(Element.FIRE)) {
            Ability bound = bp.getBoundAbility(player);
            boolean immune = !blocked && ((bound != null && "HeatControl".equals(bound.name)) || AbilityManager.has(player, FireJet.class));
            if (immune) player.clearFire();
            else if (player.getRemainingFireTicks() > MAX_FIRE_TICKS) player.setRemainingFireTicks(MAX_FIRE_TICKS);
        }

        // Slower hunger: let only 30% of new exhaustion through.
        if (bp.hasElement(Element.AIR) || bp.hasElement(Element.CHI)) {
            var food = player.getFoodData();
            float now = food.getExhaustionLevel();
            Float last = LAST_EXHAUSTION.get(player.getUUID());
            if (last != null && now > last) {
                now = last + (now - last) * SATURATION_FACTOR;
                food.setExhaustion(now);
            }
            LAST_EXHAUSTION.put(player.getUUID(), now);
        }
    }

    private static void effect(ServerPlayer p, net.minecraft.world.effect.MobEffect type, int amplifier) {
        p.addEffect(new MobEffectInstance(type, 25, amplifier, true, false));
    }

    /** True if the ability does something when you start sneaking (so FastSwim shouldn't take over sneak). */
    private static boolean usesSneak(Ability a) {
        return USES_SNEAK.computeIfAbsent(a.getClass(), c -> {
            try {
                Method m = c.getMethod("onSneak", ServerPlayer.class, BendingPlayer.class);
                return m.getDeclaringClass() != Ability.class;
            } catch (NoSuchMethodException e) {
                return false;
            }
        });
    }

    /**
     * Metalbending's FerroControl: left click an iron door or iron trapdoor within 5 blocks to open or close it.
     * Returns true if a door was toggled (so the click isn't also used for an ability).
     */
    public static boolean ferroControl(ServerPlayer player, BendingPlayer bp) {
        if (!bp.hasSubElement(SubElement.METAL) || bp.isChiBlocked() || !bp.isToggled() || player.isSpectator()) return false;
        var hit = Util.clip(player, 5, net.minecraft.world.level.ClipContext.Fluid.NONE);
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return false;
        var level = player.serverLevel();
        var pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)) return false;
        var state = level.getBlockState(pos);
        if (state.is(net.minecraft.world.level.block.Blocks.IRON_DOOR)) {
            boolean open = state.getValue(net.minecraft.world.level.block.DoorBlock.OPEN);
            ((net.minecraft.world.level.block.DoorBlock) state.getBlock()).setOpen(player, level, state, pos, !open);
            return true;
        }
        if (state.is(net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR)) {
            boolean open = state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN);
            level.setBlock(pos, state.setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, !open), 3);
            level.playSound(null, pos, open ? net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE : net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            return true;
        }
        return false;
    }

    public static void forget(ServerPlayer player) {
        LAST_EXHAUSTION.remove(player.getUUID());
    }

    // ---- fall damage ----

    /** Players who just used a movement move (Riptide, FlameHop, Grapple...) and land safely until this time. */
    private static final Map<UUID, Long> SAFE_LANDING_UNTIL = new HashMap<>();

    /** Cancel this player's fall damage for the next few milliseconds (a movement move just threw them). */
    public static void safeLanding(ServerPlayer player, long millis) {
        SAFE_LANDING_UNTIL.put(player.getUUID(), System.currentTimeMillis() + millis);
    }

    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long safeUntil = SAFE_LANDING_UNTIL.get(player.getUUID());
        if (safeUntil != null) {
            if (safeUntil >= System.currentTimeMillis()) {
                event.setCanceled(true);
                return;
            }
            SAFE_LANDING_UNTIL.remove(player.getUUID());
        }
        BendingPlayer bp = BendingData.get(player);
        if (!bp.hasAnyElement() || bp.isChiBlocked() || !bp.isToggled()) return;
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        BlockState below = level.getBlockState(feet.below());

        if (bp.hasElement(Element.AIR)) {
            event.setCanceled(true);
            return;
        }
        if (bp.hasElement(Element.EARTH)) {
            // Check under the whole of your feet, not just the centre, so landing on an edge still counts. Any rock
            // or earth type block counts, whatever the height: ores, modded stone, stone bricks, pointed dripstone.
            BlockState earth = Util.footingUnder(level, player);
            if (earth != null) {
                event.setCanceled(true);
                Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), player.position(), 20, 0.5, 0.1);
                return;
            }
        }
        if (bp.hasElement(Element.WATER) && (isWaterish(level, feet) || isWaterish(level, feet.below()))) {
            event.setCanceled(true);
            return;
        }
        if (bp.hasElement(Element.CHI)) {
            event.setDamageMultiplier(event.getDamageMultiplier() * ACROBATICS_FACTOR);
        }
    }

    private static boolean isWaterish(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return level.getFluidState(pos).is(FluidTags.WATER) || s.is(BlockTags.ICE) || s.is(Blocks.SNOW_BLOCK)
                || s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW);
    }

    // ---- damage ----

    public static void onAttacked(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim instanceof ServerPlayer player) {
            BendingPlayer bp = BendingData.get(player);
            if (bp.hasAnyElement() && !bp.isChiBlocked() && bp.isToggled()) {
                var source = event.getSource();
                // Firebenders holding HeatControl or using FireJet don't burn.
                if (bp.hasElement(Element.FIRE) && source.is(DamageTypeTags.IS_FIRE)) {
                    Ability bound = bp.getBoundAbility(player);
                    if ((bound != null && "HeatControl".equals(bound.name)) || AbilityManager.has(player, FireJet.class)) {
                        event.setCanceled(true);
                        return;
                    }
                }
                // Backup for the fall check: earthbenders never take fall or stalagmite (pointed dripstone) damage
                // when they land on rock or earth, whatever route the damage comes by.
                if (bp.hasElement(Element.EARTH) && (source.is(DamageTypes.FALL) || source.is(DamageTypes.STALAGMITE))
                        && Util.footingUnder(player.serverLevel(), player) != null) {
                    event.setCanceled(true);
                    return;
                }
                // Earthbenders don't suffocate inside their own bent earth.
                if (bp.hasElement(Element.EARTH) && source.is(DamageTypes.IN_WALL)
                        && TempBlocks.isTemp(player.serverLevel(), BlockPos.containing(player.getEyePosition()))) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // ChiPassive: a bare-handed punch from a chiblocker may block the victim's chi.
        if (victim instanceof ServerPlayer target && event.getSource().getDirectEntity() instanceof ServerPlayer attacker
                && event.getSource().is(DamageTypes.PLAYER_ATTACK) && attacker.getMainHandItem().isEmpty()) {
            BendingPlayer abp = BendingData.get(attacker);
            Ability bound = abp.getBoundAbility(attacker);
            if (abp.hasElement(Element.CHI) && !abp.isChiBlocked() && abp.isToggled() && (bound == null || bound.element != Element.CHI)
                    && attacker.getRandom().nextDouble() * 100 < CHI_PASSIVE_CHANCE) {
                ChiUtil.block(target, ChiUtil.CHIBLOCK_DURATION);
            }
        }
    }
}
