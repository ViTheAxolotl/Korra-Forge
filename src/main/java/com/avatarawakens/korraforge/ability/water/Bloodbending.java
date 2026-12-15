package com.avatarawakens.korraforge.ability.water;

import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Set;

/**
 * Control another creature's body. Ported from ProjectKorra's Bloodbending: range 10, hold sneak on a target to
 * move it wherever you look, left click to throw it (knockback 2). Cooldown 3 s.
 * Like ProjectKorra's defaults it only works at night during a full moon (server operators can bloodbend any time,
 * like ProjectKorra's "anytime" permission), can't be used on other bloodbenders, and doesn't work on bloodless
 * mobs (skeletons, golems, blazes, magma cubes, shulkers, strays...). A bloodbent player can't bend.
 */
public class Bloodbending extends ActiveAbility {
    public static final String NAME = "Bloodbending";
    static final double RANGE = 10;
    static final double KNOCKBACK = 2;
    static final long COOLDOWN = 3000;
    static final double HOLD_DISTANCE = 6;
    static final Set<EntityType<?>> BLOODLESS = Set.of(EntityType.SKELETON, EntityType.IRON_GOLEM, EntityType.BLAZE,
            EntityType.MAGMA_CUBE, EntityType.SHULKER, EntityType.SKELETON_HORSE, EntityType.WITHER_SKELETON, EntityType.STRAY,
            EntityType.SNOW_GOLEM, EntityType.ALLAY, EntityType.VEX);
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6f, 0.0f, 0.0f), 1.0f);

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.BLOOD, "Take control of another creature's body through the water in their blood.",
                    "Hold sneak while looking at a creature to control it; it moves wherever you look. Left click while holding it to throw it. Only works at night during a full moon.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, Bloodbending.class)) return;
            String why = whyNot(player);
            if (why != null) {
                player.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.GRAY), true);
                return;
            }
            LivingEntity target = Util.targetEntity(player, Scaling.of("Range", RANGE));
            if (target == null || BLOODLESS.contains(target.getType())) return;
            if (target instanceof ServerPlayer other && BendingData.get(other).hasSubElement(SubElement.BLOOD)) {
                player.displayClientMessage(Component.literal("Bloodbenders can't be bloodbent.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Bloodbending(player, bp, target));
        }

        @Override
        public void onLeftClick(ServerPlayer player, BendingPlayer bp) {
            Bloodbending b = AbilityManager.get(player, Bloodbending.class);
            if (b != null) b.throwTarget();
        }
    }

    /** Null if the player may bloodbend right now, else the reason they can't. */
    static String whyNot(ServerPlayer player) {
        if (player.hasPermissions(2)) return null;
        ServerLevel level = player.serverLevel();
        if (!level.isNight()) return "You can only bloodbend at night.";
        if (level.getMoonPhase() != 0) return "You can only bloodbend during a full moon.";
        return null;
    }

    private final LivingEntity target;
    private boolean thrown;

    public Bloodbending(ServerPlayer player, BendingPlayer bp, LivingEntity target) {
        super(player, bp);
        this.target = target;
    }

    @Override
    public String name() { return NAME; }

    void throwTarget() {
        if (thrown) return;
        thrown = true;
        Util.setVelocity(target, player.getLookAngle().scale(Scaling.of("Knockback", KNOCKBACK)));
    }

    @Override
    public boolean tick() {
        if (thrown || !player.isShiftKeyDown() || !stillBound(NAME)) return false;
        if (!target.isAlive() || target.level() != level || target.distanceTo(player) > Scaling.of("Range", RANGE) + 4 || whyNot(player) != null) return false;
        Vec3 want = player.getEyePosition().add(player.getLookAngle().scale(HOLD_DISTANCE));
        Vec3 to = want.subtract(target.position());
        Vec3 velocity = to.length() < 0.6 ? Vec3.ZERO : to.normalize().scale(0.5);
        Util.setVelocity(target, velocity);
        target.fallDistance = 0;
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setTarget(null);
        }
        if (target instanceof ServerPlayer victim) {
            BendingData.get(victim).chiBlock(250);
            if (ticks % 10 == 0) victim.displayClientMessage(Component.literal("* Bloodbent *").withStyle(ChatFormatting.DARK_RED), true);
        }
        if (ticks % 3 == 0) Util.particles(level, BLOOD, target.position().add(0, target.getBbHeight() * 0.5, 0), 3, 0.3, 0.0);
        return true;
    }

    @Override
    public void onRemove() {
        bp.addCooldown(NAME, COOLDOWN);
    }
}
