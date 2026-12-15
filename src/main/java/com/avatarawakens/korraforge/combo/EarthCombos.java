package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.TempBlocks;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.avatarawakens.korraforge.combo.Combo.Click.LEFT_CLICK;
import static com.avatarawakens.korraforge.combo.Combo.Click.RIGHT_CLICK_BLOCK;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_DOWN;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_UP;

/** ProjectKorra's earth combos: EarthDome (on yourself or sent at someone) and EarthPillars. */
final class EarthCombos {
    private EarthCombos() {}

    static final String DOME_COOLDOWN = "EarthDome";
    static final long DOME_COOLDOWN_MS = 10_000;
    static final double DOME_RADIUS = 2;
    static final int DOME_HEIGHT = 3;
    static final double DOME_RANGE = 14;
    /** Bent earth from these combos crumbles back after this long. */
    static final long REVERT = 15_000;

    /** The earth block on top of the ground in this column (searching a few blocks up and down), or null. */
    static BlockPos earthTop(ServerLevel level, int x, int y, int z) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = new BlockPos(x, y + dy, z);
            if (Util.isSolid(level, p) && !Util.isSolid(level, p.above())) return Util.isEarth(level.getBlockState(p)) ? p : null;
        }
        return null;
    }

    /** Raise a ring of earth around a point, a layer per tick. */
    static final class Dome extends ActiveAbility {
        private final List<BlockPos> grounds = new ArrayList<>();
        private int layer;

        Dome(ServerPlayer player, BendingPlayer bp, Vec3 center) {
            super(player, bp);
            double radius = Scaling.of("Radius", DOME_RADIUS);
            int r = (int) Math.ceil(radius) + 1;
            BlockPos c = BlockPos.containing(center);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < radius - 0.5 || d > radius + 0.5) continue;
                    BlockPos g = earthTop(level, c.getX() + x, c.getY() - 1, c.getZ() + z);
                    if (g != null) grounds.add(g);
                }
            }
        }

        boolean empty() { return grounds.isEmpty(); }

        @Override
        public String name() { return DOME_COOLDOWN; }

        @Override
        public boolean tick() {
            layer++;
            int height = Scaling.of("Height", DOME_HEIGHT);
            for (BlockPos g : grounds) {
                BlockPos p = g.above(layer);
                BlockState earth = level.getBlockState(g);
                if (level.getBlockState(p).canBeReplaced()) TempBlocks.place(level, p, earth, REVERT, player);
                if (layer == 1) Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), Vec3.atCenterOf(p), 4, 0.3, 0.05);
            }
            if (layer == 1 && !grounds.isEmpty()) Util.sound(level, Vec3.atCenterOf(grounds.get(0)), SoundEvents.GRAVEL_BREAK, 1.0f, 0.6f);
            return layer < height;
        }
    }

    // ---------------- EarthDome (self) ----------------

    /** Wrap yourself in a dome of earth. ProjectKorra defaults: radius 2, height 3, cooldown 10 s. */
    static final class EarthDomeSelf extends Combo {
        EarthDomeSelf() {
            super("EarthDomeSelf", Element.EARTH, "Surround yourself in a ring of earth, temporarily stopping anything from getting in or out.",
                    "RaiseEarth (Right click a block) > Shockwave (Right click a block)",
                    s("RaiseEarth", RIGHT_CLICK_BLOCK), s("Shockwave", RIGHT_CLICK_BLOCK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(DOME_COOLDOWN)) return;
            Dome dome = new Dome(player, bp, player.position());
            if (dome.empty()) return;
            AbilityManager.start(dome);
            bp.addCooldown(DOME_COOLDOWN, DOME_COOLDOWN_MS);
        }
    }

    // ---------------- EarthDome (others) ----------------

    /** Send a ripple along the ground; the first creature it reaches is trapped in a dome. Range 14. */
    static final class EarthDomeOthers extends Combo {
        EarthDomeOthers() {
            super("EarthDomeOthers", Element.EARTH, "Send a ripple through the ground that traps the first creature it reaches in a ring of earth.",
                    "RaiseEarth (Right click a block) > Shockwave (Left click)",
                    s("RaiseEarth", RIGHT_CLICK_BLOCK), s("Shockwave", LEFT_CLICK));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(DOME_COOLDOWN)) return;
            if (earthTop(player.serverLevel(), player.getBlockX(), player.getBlockY() - 1, player.getBlockZ()) == null) return;
            AbilityManager.start(new Ripple(player, bp));
        }

        static final class Ripple extends ActiveAbility {
            private final Vec3 direction;
            private Vec3 location;
            private int travelled;

            Ripple(ServerPlayer player, BendingPlayer bp) {
                super(player, bp);
                Vec3 look = player.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z);
                this.direction = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
                this.location = player.position();
            }

            @Override
            public String name() { return "EarthDomeOthers"; }

            @Override
            public boolean tick() {
                if (travelled++ >= Scaling.of("Range", DOME_RANGE)) {
                    bp.addCooldown(DOME_COOLDOWN, DOME_COOLDOWN_MS);
                    return false;
                }
                location = location.add(direction);
                BlockPos top = earthTop(level, (int) Math.floor(location.x), (int) Math.floor(location.y) - 1, (int) Math.floor(location.z));
                if (top == null) {
                    bp.addCooldown(DOME_COOLDOWN, DOME_COOLDOWN_MS);
                    return false;
                }
                location = new Vec3(location.x, top.getY() + 1, location.z);
                Util.particles(level, ParticleTypes.CRIT, location, 9, 0.4, 0.001);
                Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(top)), location, 7, 0.2, 0.001);
                for (LivingEntity e : Util.livingAround(level, location, 2, player)) {
                    Dome dome = new Dome(player, bp, e.position());
                    if (!dome.empty()) AbilityManager.start(dome);
                    bp.addCooldown(DOME_COOLDOWN, DOME_COOLDOWN_MS);
                    return false;
                }
                return true;
            }
        }
    }

    // ---------------- EarthPillars ----------------

    /**
     * Pillars of earth shoot up under everyone around you standing on earth, launching them. ProjectKorra defaults:
     * radius 9, knockup 1.2, damage 2, cooldown 8 s. Also triggers when you land from 12+ blocks with Catapult selected
     * (radius 12, stronger the further you fell).
     */
    static final class EarthPillars extends Combo {
        static final String NAME = "EarthPillars";
        static final double RADIUS = 9;
        static final double KNOCKUP = 1.2;
        static final float DAMAGE = 4;
        static final long COOLDOWN = 8000;
        static final double FALL_THRESHOLD = 12;

        EarthPillars() {
            super(NAME, Element.EARTH, "Send players and entities flying into the air by raising pillars of earth under their feet, dealing damage as well. Also works by landing from high up with Catapult selected.",
                    "Shockwave (Tap sneak) > Shockwave (Hold sneak) > Catapult (Release sneak)",
                    s("Shockwave", SNEAK_DOWN), s("Shockwave", SNEAK_UP), s("Shockwave", SNEAK_DOWN), s("Catapult", SNEAK_UP));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            launch(player, bp, Scaling.of("Radius", RADIUS), Scaling.of("Knockback", KNOCKUP), DAMAGE);
        }

        /** Landing with Catapult selected after a long fall. */
        static void onLand(ServerPlayer player, BendingPlayer bp, float fallDistance) {
            if (fallDistance < FALL_THRESHOLD || bp.isOnCooldown(NAME)) return;
            if (earthTop(player.serverLevel(), player.getBlockX(), player.getBlockY() - 1, player.getBlockZ()) == null) return;
            Combo self = Combos.get(NAME);
            if (self == null || !bp.canUse(self)) return;
            double knockup = KNOCKUP + Math.max(fallDistance, FALL_THRESHOLD) / 100.0;
            launch(player, bp, FALL_THRESHOLD, knockup, (float) (DAMAGE * KNOCKUP));
        }

        private static void launch(ServerPlayer player, BendingPlayer bp, double radius, double knockup, float damage) {
            ServerLevel level = player.serverLevel();
            if (earthTop(level, player.getBlockX(), player.getBlockY() - 1, player.getBlockZ()) == null) return;
            Map<LivingEntity, BlockPos> targets = new LinkedHashMap<>();
            for (LivingEntity e : Util.livingAround(level, player.position(), radius, player)) {
                if (e.distanceTo(player) > radius) continue;
                BlockPos g = earthTop(level, e.getBlockX(), e.getBlockY() - 1, e.getBlockZ());
                if (g != null) targets.put(e, g);
            }
            if (targets.isEmpty()) return;
            AbilityManager.start(new Pillars(player, bp, targets, knockup, damage));
            bp.addCooldown(NAME, COOLDOWN);
        }

        static final class Pillars extends ActiveAbility {
            private final Map<LivingEntity, BlockPos> targets;
            private final double knockup;
            private final float damage;
            private int layer;

            Pillars(ServerPlayer player, BendingPlayer bp, Map<LivingEntity, BlockPos> targets, double knockup, float damage) {
                super(player, bp);
                this.targets = targets;
                this.knockup = knockup;
                this.damage = damage;
            }

            @Override
            public String name() { return NAME; }

            @Override
            public boolean tick() {
                layer++;
                for (Map.Entry<LivingEntity, BlockPos> en : targets.entrySet()) {
                    LivingEntity e = en.getKey();
                    BlockPos g = en.getValue();
                    BlockState earth = level.getBlockState(g);
                    if (layer == 1) {
                        // The pillar rises under them and throws them up.
                        if (e.isAlive()) {
                            Util.setVelocity(e, new Vec3(e.getDeltaMovement().x, knockup, e.getDeltaMovement().z));
                            Util.damage(e, player, damage);
                        }
                        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, earth), Vec3.atCenterOf(g.above()), 10, 0.5, 0.1);
                        Util.sound(level, Vec3.atCenterOf(g), SoundEvents.STONE_BREAK, 1.0f, 0.6f);
                    }
                    BlockPos p = g.above(layer);
                    if (level.getBlockState(p).canBeReplaced() && !e.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p))) {
                        TempBlocks.place(level, p, earth, REVERT, player);
                    }
                }
                return layer < 3;
            }
        }
    }
}
