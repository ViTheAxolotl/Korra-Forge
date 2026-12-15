package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Shoot iron clips that wrap around enemies so you can drag them around. Ported from ProjectKorra's MetalClips:
 * Left click to shoot a clip (uses 1 iron ingot; speed 1.2, damage 2, shoot cooldown 0.6 s). Clips stick to any
 * creature (ProjectKorra only lets them stick to players, zombies and skeletons). Up to 3 clips (server operators
 * get the 4th, like ProjectKorra's permission). Each clip slows the target more. Hold sneak while your clipped
 * target is within 10 blocks to move them where you look (stronger with more clips); left click while doing that to throw them. With 4 clips, holding them also
 * crushes them (1 damage every 2 s). Clips fall off after 10 s and drop as ingots. Cooldown 6 s when they come off.
 * Hold sneak with no clipped target to magnetize nearby iron items to you (range 20, speed 0.6).
 */
public class MetalClips extends ActiveAbility {
    public static final String NAME = "MetalClips";
    static final String SHOOT_KEY = NAME + "Shoot";
    static final float DAMAGE = 3;
    static final double RANGE = 10;
    static final long COOLDOWN = 6000;
    static final long DURATION = 10_000;
    static final long SHOOT_COOLDOWN = 600;
    static final double SHOOT_SPEED = 1.2;
    static final double MAGNET_RANGE = 20;
    static final double MAGNET_SPEED = 0.6;
    static final float CRUSH_DAMAGE = 2;
    static final long CRUSH_COOLDOWN = 2000;
    static final double THROW_SPEED = 2.0;

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.METAL, "Control: iron clips that wrap around enemies so you can drag, throw and crush them.",
                    "Carry iron ingots. Left click to shoot a clip. Hold sneak at a clipped enemy to move them, and left click while holding them to throw them. Hold sneak with nobody clipped to pull iron items to you.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            MetalClips mc = AbilityManager.get(player, MetalClips.class);
            if (mc != null && mc.controlling) {
                mc.throwTarget();
                return;
            }
            if (bp.isOnCooldown(NAME) || bp.isOnCooldown(SHOOT_KEY)) return;
            if (!player.getAbilities().instabuild) {
                if (!MetalUtil.take(player, Items.IRON_INGOT)) {   // 2.17.0: Bender's Pouch first
                    player.displayClientMessage(Component.literal("You need iron ingots to make clips.").withStyle(ChatFormatting.GRAY), true);
                    return;
                }
            }
            if (mc == null) {
                mc = new MetalClips(player, bp);
                AbilityManager.start(mc);
            }
            mc.shoot();
            bp.addCooldown(SHOOT_KEY, SHOOT_COOLDOWN);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            MetalClips mc = AbilityManager.get(player, MetalClips.class);
            if (mc == null) {
                mc = new MetalClips(player, bp);
                AbilityManager.start(mc);
            }
            mc.startHolding();
        }
    }

    private final List<ItemEntity> flying = new ArrayList<>();
    private LivingEntity target;
    private int clips;
    private long lastClip;
    private long lastCrush;
    private boolean holding;
    boolean controlling;
    private double holdDistance;

    public MetalClips(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
    }

    @Override
    public String name() { return NAME; }

    private int maxClips() {
        return player.hasPermissions(2) ? 4 : 3;
    }

    void shoot() {
        Vec3 look = player.getLookAngle();
        Vec3 from = player.getEyePosition().add(look.scale(0.8));
        ItemEntity clip = new ItemEntity(level, from.x, from.y, from.z, new ItemStack(Items.IRON_INGOT));
        clip.setPickUpDelay(40);
        clip.setDeltaMovement(look.scale(SHOOT_SPEED));
        level.addFreshEntity(clip);
        flying.add(clip);
        Util.sound(level, from, SoundEvents.CHAIN_PLACE, 1.0f, 1.4f);
    }

    void startHolding() {
        holding = true;
        tryControl();
    }

    /** Grab your clipped target if it's within range (you don't have to be looking right at it). */
    private void tryControl() {
        if (!controlling && target != null && target.isAlive() && target.distanceTo(player) <= Scaling.of("Range", RANGE) + 2) {
            controlling = true;
            holdDistance = Math.max(3, Math.min(Scaling.of("Range", RANGE), target.distanceTo(player)));
        }
    }

    void throwTarget() {
        if (target == null) return;
        Util.setVelocity(target, player.getLookAngle().scale(THROW_SPEED));
        release();
    }

    /** Take the clips off the target; they drop as ingots. */
    private void release() {
        if (target != null && clips > 0) {
            if (!freeClips()) {
                ItemEntity drop = new ItemEntity(level, target.getX(), target.getY() + 0.5, target.getZ(), new ItemStack(Items.IRON_INGOT, clips));
                level.addFreshEntity(drop);
            }
            target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            bp.addCooldown(NAME, COOLDOWN);
        }
        target = null;
        clips = 0;
        controlling = false;
    }

    /** Clips stick to any creature except armor stands. */
    private static boolean canBeClipped(LivingEntity e) {
        return !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    /** In creative no ingot is used up, so no ingots may be left behind either. */
    private boolean freeClips() {
        return player.getAbilities().instabuild;
    }

    @Override
    public boolean tick() {
        tickClips();
        if (target != null) {
            if (!target.isAlive() || target.level() != level || System.currentTimeMillis() - lastClip > Scaling.of("Duration", DURATION)
                    || target.distanceTo(player) > Scaling.of("Range", RANGE) * 3) {
                release();
            } else if (ticks % 20 == 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, Math.min(clips - 1, 3)));
            }
        }
        if (holding && (!player.isShiftKeyDown() || !stillBound(NAME))) {
            holding = false;
            controlling = false;
        }
        if (holding) tryControl();
        if (controlling && target != null) control();
        else if (holding) magnet();
        return !flying.isEmpty() || target != null || holding;
    }

    private void tickClips() {
        for (Iterator<ItemEntity> it = flying.iterator(); it.hasNext(); ) {
            ItemEntity clip = it.next();
            if (!clip.isAlive() || clip.onGround() || clip.tickCount > 60) {
                if (freeClips()) clip.discard();
                it.remove();
                continue;
            }
            // Cover the whole stretch the clip flew this tick, so fast clips can't skip past a target.
            Vec3 v = clip.getDeltaMovement();
            AABB box = clip.getBoundingBox().expandTowards(-v.x, -v.y, -v.z).inflate(0.5);
            LivingEntity hit = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator())) {
                hit = e;
                break;
            }
            if (hit == null) continue;
            it.remove();
            Util.damage(hit, player, DAMAGE);
            if (!canBeClipped(hit) || (hit == target && clips >= maxClips())) {
                // Doesn't stick (already fully clipped): the ingot just drops.
                if (freeClips()) {
                    clip.discard();
                } else {
                    clip.setDeltaMovement(Vec3.ZERO);
                    clip.setPickUpDelay(10);
                }
                continue;
            }
            if (hit != target) {
                release();
                target = hit;
            }
            clip.discard();
            clips++;
            lastClip = System.currentTimeMillis();
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, Math.min(clips - 1, 3)));
            Util.sound(level, target.position(), SoundEvents.ARMOR_EQUIP_IRON, 1.0f, 1.0f);
            if (target instanceof ServerPlayer victim) {
                victim.displayClientMessage(Component.literal("* MetalClipped *").withStyle(ChatFormatting.DARK_GREEN), true);
            }
        }
    }

    private void control() {
        Vec3 want = player.getEyePosition().add(player.getLookAngle().scale(holdDistance));
        Vec3 to = want.subtract(target.position());
        double strength = 0.4 * Math.min(clips, 3);
        Util.setVelocity(target, to.length() < 0.4 ? Vec3.ZERO : to.normalize().scale(Math.min(strength, to.length())));
        target.fallDistance = 0;
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            mob.getNavigation().stop();
            mob.setTarget(null);
        }
        if (ticks % 2 == 0) Util.particles(level, new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.75f, 0.75f, 0.8f), 1.0f),
                target.position().add(0, target.getBbHeight() / 2, 0), 2, 0.3, 0.0);
        lastClip = Math.max(lastClip, System.currentTimeMillis() - Scaling.of("Duration", DURATION) + 1000); // don't fall off while held
        if (target instanceof ServerPlayer victim) BendingData.get(victim).chiBlock(250);
        if (clips >= 4) {
            long now = System.currentTimeMillis();
            if (now - lastCrush >= CRUSH_COOLDOWN) {
                lastCrush = now;
                Util.damage(target, player, CRUSH_DAMAGE);
                Util.sound(level, target.position(), SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
            }
        }
    }

    private void magnet() {
        AABB box = player.getBoundingBox().inflate(MAGNET_RANGE);
        Vec3 to = player.position().add(0, 1, 0);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box, i -> isIron(i.getItem()))) {
            if (flying.contains(item)) continue;
            Vec3 dir = to.subtract(item.position());
            if (dir.length() < 1.2) continue;
            item.setDeltaMovement(dir.normalize().scale(MAGNET_SPEED));
            item.hurtMarked = true;
        }
    }

    private static boolean isIron(ItemStack s) {
        return s.is(Items.IRON_INGOT) || s.is(Items.IRON_NUGGET) || s.is(Items.RAW_IRON) || s.is(Items.IRON_BLOCK)
                || s.is(Items.IRON_SWORD) || s.is(Items.IRON_AXE) || s.is(Items.IRON_PICKAXE) || s.is(Items.IRON_SHOVEL)
                || s.is(Items.IRON_HOE) || s.is(Items.IRON_HELMET) || s.is(Items.IRON_CHESTPLATE) || s.is(Items.IRON_LEGGINGS)
                || s.is(Items.IRON_BOOTS) || s.is(Items.SHEARS) || s.is(Items.BUCKET) || s.is(Items.MINECART) || s.is(Items.CHAIN);
    }

    @Override
    public void onRemove() {
        release();
    }
}
