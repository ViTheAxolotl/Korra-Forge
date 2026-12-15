package com.avatarawakens.korraforge.ability.earth;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * MetalCable (Avatar Awakens, Metal, unlocks at level 17): needs an iron ingot in your inventory (it isn't used up).
 * Left click a creature within 20 blocks to yank it to you (half a heart), or a block to reel yourself to it. Tap
 * sneak to let go of a block. You land safely. Cooldown 4 s.
 */
public class MetalCable extends ActiveAbility {
    public static final String NAME = "MetalCable";
    static final double RANGE = 20;
    static final double SPEED = 1.3;
    static final float DAMAGE = 1;
    static final long COOLDOWN = 4000;
    private static final DustParticleOptions CABLE = new DustParticleOptions(new Vector3f(0.7f, 0.72f, 0.76f), 0.8f);

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.METAL, "Utility: fire a metal cable to yank an enemy to you, or to reel yourself up to a wall or ledge.",
                    "Carry an iron ingot (not used up). Left click a creature to pull it in, or a block to pull yourself there. Tap sneak to let go.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, MetalCable.class)) return;
            if (!MetalUtil.has(player, Items.IRON_INGOT)) {
                player.displayClientMessage(Component.literal("You need an iron ingot to make a cable.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            double range = Scaling.of("Range", RANGE);
            LivingEntity target = Util.targetEntity(player, range);
            if (target != null) {
                line(player, target.getBoundingBox().getCenter());
                Util.damage(target, player, DAMAGE);
                Vec3 d = player.position().subtract(target.position());
                double dist = d.length();
                if (dist > 1.0e-3) Util.setVelocity(target, d.normalize().scale(Math.min(2.0, 0.4 + dist * 0.12)).add(0, 0.35, 0));
                Util.sound(player.serverLevel(), target.position(), SoundEvents.CHAIN_HIT, 1.0f, 1.0f);
                bp.addCooldown(NAME, COOLDOWN);
                return;
            }
            BlockHitResult hit = Util.clip(player, range, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) {
                player.displayClientMessage(Component.literal("Nothing in range to attach the cable to.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new MetalCable(player, bp, hit.getLocation()));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), hit.getLocation(), SoundEvents.CHAIN_PLACE, 1.0f, 1.0f);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            MetalCable c = AbilityManager.get(player, MetalCable.class);
            if (c != null) AbilityManager.remove(c);
        }
    }

    static void line(ServerPlayer player, Vec3 to) {
        Vec3 from = player.getEyePosition().add(0, -0.4, 0);
        Vec3 d = to.subtract(from);
        double len = d.length();
        for (double t = 0.3; t < len; t += 0.5) Util.particles(player.serverLevel(), CABLE, from.add(d.scale(t / len)), 1, 0.0, 0.0);
    }

    private final Vec3 anchor;
    private Vec3 lastPos;
    private int stuck;

    public MetalCable(ServerPlayer player, BendingPlayer bp, Vec3 anchor) {
        super(player, bp);
        this.anchor = anchor;
        this.lastPos = player.position();
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (elapsed() > 3000) return false;
        Vec3 feet = player.position();
        stuck = feet.distanceToSqr(lastPos) < 0.0025 ? stuck + 1 : 0;
        lastPos = feet;
        if (Math.min(feet.distanceTo(anchor), player.getEyePosition().distanceTo(anchor)) < 1.6 || stuck > 6) {
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
            Util.setVelocity(player, flat.scale(0.3).add(0, 0.5, 0));
            return false;
        }
        Util.setVelocity(player, anchor.subtract(feet).normalize().scale(Math.min(Scaling.of("Speed", SPEED), 0.4 + feet.distanceTo(anchor) * 0.2)).add(0, 0.04, 0));
        player.resetFallDistance();
        line(player, anchor);
        return true;
    }

    @Override
    public void onRemove() {
        Passives.safeLanding(player, 3000);
    }
}
