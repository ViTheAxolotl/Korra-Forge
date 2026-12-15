package com.avatarawakens.korraforge.ability.chi;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Grapple (Avatar Awakens utility, unlocks at level 9): left click to fire a hook at a block up to 20 blocks away and
 * reel yourself to it. When you arrive you get a little boost to pull yourself over the edge. Tap sneak to let go.
 * You land safely. Cooldown 4 s.
 */
public class Grapple extends ActiveAbility {
    public static final String NAME = "Grapple";
    static final double RANGE = 20;
    static final double SPEED = 1.3;
    static final long COOLDOWN = 4000;

    public static class Def extends Ability {
        public Def() {
            super(NAME, Element.CHI, "Utility (movement): fire a grappling hook at a wall or ledge and reel yourself to it. The best climbing tool in the game.",
                    "Left click a block up to 20 blocks away. Tap sneak to let go early.");
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Grapple.class)) return;
            BlockHitResult hit = Util.clip(player, Scaling.of("Range", RANGE), ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.MISS) {
                player.displayClientMessage(Component.literal("Nothing in range to hook onto.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Grapple(player, bp, hit.getLocation()));
            bp.addCooldown(NAME, COOLDOWN);
            Util.sound(player.serverLevel(), player.position(), SoundEvents.FISHING_BOBBER_THROW, 1.0f, 0.8f);
            Util.sound(player.serverLevel(), hit.getLocation(), SoundEvents.CHAIN_HIT, 1.0f, 1.0f);
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            Grapple g = AbilityManager.get(player, Grapple.class);
            if (g != null) AbilityManager.remove(g);
        }
    }

    private final Vec3 anchor;
    private Vec3 lastPos;
    private int stuck;

    public Grapple(ServerPlayer player, BendingPlayer bp, Vec3 anchor) {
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
        double toFeet = feet.distanceTo(anchor);
        double toEyes = player.getEyePosition().distanceTo(anchor);
        stuck = feet.distanceToSqr(lastPos) < 0.0025 ? stuck + 1 : 0;
        lastPos = feet;
        if (Math.min(toFeet, toEyes) < 1.6 || stuck > 6) {
            // Pull yourself up over the edge.
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
            Util.setVelocity(player, flat.scale(0.3).add(0, 0.5, 0));
            return false;
        }
        Vec3 dir = anchor.subtract(feet).normalize();
        Util.setVelocity(player, dir.scale(Math.min(Scaling.of("Speed", SPEED), 0.4 + toFeet * 0.2)).add(0, 0.04, 0));
        player.resetFallDistance();
        // The line from your hand to the hook.
        Vec3 hand = player.getEyePosition().add(0, -0.4, 0);
        Vec3 d = anchor.subtract(hand);
        double len = d.length();
        for (double t = 0.5; t < len; t += 1.0) Util.particles(level, ParticleTypes.CRIT, hand.add(d.scale(t / len)), 1, 0.0, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        Passives.safeLanding(player, 3000);
    }
}
