package com.avatarawakens.korraforge.combo;

import com.avatarawakens.korraforge.ability.water.WaterUtil;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.FakeBlocks;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_DOWN;
import static com.avatarawakens.korraforge.combo.Combo.Click.SNEAK_UP;

/** ProjectKorra's water combos: IceBullet. (IceWave needs WaterSpout's wave, which isn't ported yet.) */
final class WaterCombos {
    private WaterCombos() {}

    /**
     * Pull water around yourself into a shell of ice, then punch shards out of it. ProjectKorra defaults: needs a
     * water source within 12 blocks, sphere radius 2.5, shard damage 2, range 12, up to 30 shards in 10 s, each hand
     * can fire every 0.5 s, cooldown 10 s. Keep holding sneak; left click (or right click a block) with IceBlast
     * selected to shoot - alternate the two to fire faster.
     */
    static final class IceBullet extends Combo {
        static final String NAME = "IceBullet";
        static final float DAMAGE = 2;
        static final double RADIUS = 2.5;
        static final double RANGE = 12;
        static final int MAX_SHOTS = 30;
        static final long SHOOT_TIME = 10_000;
        static final long COOLDOWN = 10_000;
        static final long SHOT_COOLDOWN = 500;

        IceBullet() {
            super(NAME, SubElement.ICE, "Using a large cavern of ice, you can punch ice shards at your opponent causing moderate damage. To rapid fire, alternate between left clicking and right clicking with IceBlast.",
                    "WaterBubble (Tap Shift) > IceBlast (Hold Shift) > wait for the ice to form > left click (or right click a block) with IceBlast to shoot",
                    s("WaterBubble", SNEAK_DOWN), s("WaterBubble", SNEAK_UP), s("IceBlast", SNEAK_DOWN));
        }

        @Override
        public void start(ServerPlayer player, BendingPlayer bp) {
            if (AbilityManager.has(player, Active.class)) return;
            BlockPos source = WaterUtil.selectSource(player, RANGE);
            if (source == null) {
                player.displayClientMessage(Component.literal("Look at water within 12 blocks to form IceBullet.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new Active(player, bp, source));
        }

        /** Left click with IceBlast selected while IceBullet is up: fire a shard. Returns true if it fired. */
        static boolean shoot(ServerPlayer player, boolean rightHand) {
            Active a = AbilityManager.get(player, Active.class);
            return a != null && a.shoot(rightHand);
        }

        static final class Active extends ActiveAbility {
            private final BlockPos source;
            private Vec3 grab;
            private long formedAt = -1;
            private int shots;
            private long lastLeft, lastRight;
            private final List<Stream> shards = new ArrayList<>();
            private final Set<BlockPos> shown = new HashSet<>();

            Active(ServerPlayer player, BendingPlayer bp, BlockPos source) {
                super(player, bp);
                this.source = source;
                this.grab = Vec3.atCenterOf(source);
            }

            @Override
            public String name() { return NAME; }

            boolean shoot(boolean rightHand) {
                if (formedAt < 0 || shots >= MAX_SHOTS) return false;
                long now = System.currentTimeMillis();
                if (rightHand) {
                    if (now - lastRight < SHOT_COOLDOWN) return false;
                    lastRight = now;
                } else {
                    if (now - lastLeft < SHOT_COOLDOWN) return false;
                    lastLeft = now;
                }
                shots++;
                Vec3 dir = player.getLookAngle();
                double radius = Scaling.of("Radius", RADIUS);
                Stream st = new Stream(player.getEyePosition().add(dir.scale(radius + 1.3)), dir, Scaling.of("Range", RANGE), 1.0,
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()));
                st.density = 6;
                st.spread = 0.1;
                st.collisionRadius = 1.2;
                shards.add(st);
                Util.sound(level, player.getEyePosition(), SoundEvents.GLASS_HIT, 1.0f, 1.6f);
                return true;
            }

            @Override
            public boolean tick() {
                if (!player.isShiftKeyDown() || shots >= MAX_SHOTS) return false;
                Vec3 eye = player.getEyePosition();
                if (formedAt < 0) {
                    // The water flows over to you first.
                    Vec3 to = eye.subtract(grab);
                    if (to.length() < 1.0) {
                        formedAt = System.currentTimeMillis();
                    } else {
                        grab = grab.add(to.normalize().scale(Math.min(1.0, to.length())));
                        Util.particles(level, ParticleTypes.SPLASH, grab, 8, 0.2, 0.0);
                        Util.particles(level, ParticleTypes.BUBBLE, grab, 2, 0.2, 0.0);
                        if (ticks > 60) return false;
                        return true;
                    }
                }
                long t = System.currentTimeMillis() - formedAt;
                if (t > Scaling.of("Duration", SHOOT_TIME)) return false;
                drawShell(eye, t < 1000 ? Blocks.WATER.defaultBlockState() : Blocks.ICE.defaultBlockState(), Math.min(1.0, (t + 100) / 1000.0));
                for (Stream st : new ArrayList<>(shards)) {
                    if (!st.tick(level)) {
                        shards.remove(st);
                        continue;
                    }
                    for (LivingEntity e : Util.livingAround(level, st.location, st.collisionRadius, player)) {
                        Util.damage(e, player, DAMAGE);
                        st.alive = false;
                        Util.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), st.location, 10, 0.3, 0.1);
                        break;
                    }
                }
                return true;
            }

            /** A hollow ball of (client-side only) water or ice around your head, growing out to its radius. */
            private void drawShell(Vec3 eye, BlockState state, double grown) {
                double radius = Scaling.of("Radius", RADIUS) * grown;
                int r = (int) Math.ceil(radius);
                BlockPos c = BlockPos.containing(eye);
                Set<BlockPos> now = new HashSet<>();
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
                    double d = Vec3.atCenterOf(p).distanceTo(eye);
                    if (d > radius || d < radius - 1.0) continue;
                    BlockPos q = p.immutable();
                    if (WaterUtil.show(level, q, state, 300)) now.add(q);
                }
                for (BlockPos old : shown) if (!now.contains(old)) FakeBlocks.hide(level, old);
                shown.clear();
                shown.addAll(now);
            }

            @Override
            public void onRemove() {
                for (BlockPos p : shown) FakeBlocks.hide(level, p);
                bp.addCooldown(NAME, COOLDOWN);
            }
        }
    }
}
