package com.avatarawakens.korraforge.ability.air;

import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.ActiveAbility;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Scaling;
import com.avatarawakens.korraforge.core.SubElement;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * SpiritProjection (Avatar Awakens, Spiritual, unlocks at level 15): tap sneak to leave your body and drift around as
 * a spirit (spectator mode) for 10 s, up to 40 blocks away. Your body stays behind as a stand-in; if anything hits it,
 * you snap straight back. When it ends you return to your body. Cooldown 60 s.
 * If the server stops mid-projection, you're put back in your body the next time you join.
 */
public class SpiritProjection extends ActiveAbility {
    public static final String NAME = "SpiritProjection";
    static final long DURATION = 10_000;
    static final double RANGE = 40;
    static final long COOLDOWN = 60_000;
    static final String TAG = "korraforge_spirit";

    private static final Map<UUID, SpiritProjection> BY_BODY = new HashMap<>();

    public static class Def extends Ability {
        public Def() {
            super(NAME, SubElement.SPIRITUAL, "Scouting: leave your body and drift through walls as a spirit for a few seconds. Your body is left behind, and a hit on it snaps you back.",
                    "Tap sneak somewhere safe. You float as a spirit for 10 seconds, up to 40 blocks from your body, then return.");
        }

        @Override
        public void onSneak(ServerPlayer player, BendingPlayer bp) {
            if (bp.isOnCooldown(NAME) || AbilityManager.has(player, SpiritProjection.class)) return;
            if (player.isCreative() || player.isSpectator()) {
                player.displayClientMessage(Component.literal("Only in survival or adventure mode.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            AbilityManager.start(new SpiritProjection(player, bp));
            bp.addCooldown(NAME, COOLDOWN);
        }
    }

    private final Vec3 body;
    private final float yRot, xRot;
    private final ServerLevel bodyLevel;
    private final GameType mode;
    private final ArmorStand stand;
    private boolean snapped;

    public SpiritProjection(ServerPlayer player, BendingPlayer bp) {
        super(player, bp);
        this.body = player.position();
        this.yRot = player.getYRot();
        this.xRot = player.getXRot();
        this.bodyLevel = player.serverLevel();
        this.mode = player.gameMode.getGameModeForPlayer();
        stand = new ArmorStand(level, body.x, body.y, body.z);
        stand.setYRot(yRot);
        stand.setCustomName(Component.literal(player.getGameProfile().getName() + "'s body").withStyle(ChatFormatting.GRAY));
        stand.setCustomNameVisible(true);
        CompoundTag t = new CompoundTag();
        stand.addAdditionalSaveData(t);
        t.putInt("DisabledSlots", 4144959); // nothing can be put on or taken off it
        t.putBoolean("ShowArms", true);
        stand.readAdditionalSaveData(t);
        level.addFreshEntity(stand);
        BY_BODY.put(stand.getUUID(), this);
        remember(player, body, bodyLevel, mode, stand.getUUID());
        player.setGameMode(GameType.SPECTATOR);
        Util.particles(level, ParticleTypes.SOUL, body.add(0, 1, 0), 20, 0.4, 0.05);
        Util.sound(level, body, SoundEvents.SOUL_ESCAPE, 1.5f, 1.0f);
    }

    @Override
    public String name() { return NAME; }

    @Override
    public boolean tick() {
        if (snapped || !stand.isAlive() || elapsed() > Scaling.of("Duration", DURATION)) return false;
        if (player.level() != bodyLevel || player.position().distanceTo(body) > Scaling.of("Range", RANGE)) {
            player.displayClientMessage(Component.literal("You drifted too far from your body.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (ticks % 10 == 0) Util.particles(bodyLevel, ParticleTypes.SOUL, body.add(0, 1.8, 0), 1, 0.2, 0.0);
        long left = Scaling.of("Duration", DURATION) - elapsed();
        if (left < 3000 && ticks % 20 == 0) {
            player.displayClientMessage(Component.literal("Returning to your body in " + (left / 1000 + 1) + "...").withStyle(ChatFormatting.AQUA), true);
        }
        return true;
    }

    @Override
    public void onRemove() {
        BY_BODY.remove(stand.getUUID());
        returnToBody(player, bodyLevel, body, yRot, xRot, mode);
        stand.discard();
        Util.particles(bodyLevel, ParticleTypes.SOUL, body.add(0, 1, 0), 20, 0.4, 0.05);
        Util.sound(bodyLevel, body, SoundEvents.SOUL_ESCAPE, 1.0f, 1.4f);
    }

    private static void returnToBody(ServerPlayer player, ServerLevel level, Vec3 body, float yRot, float xRot, GameType mode) {
        player.teleportTo(level, body.x, body.y, body.z, yRot, xRot);
        player.setGameMode(mode == GameType.SPECTATOR ? GameType.SURVIVAL : mode);
        player.resetFallDistance();
        player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove(TAG);
    }

    /** Something hit the body: cancel the hit and snap the spirit back. */
    public static void onAttacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand)) return;
        SpiritProjection p = BY_BODY.get(stand.getUUID());
        if (p == null) return;
        event.setCanceled(true);
        p.snapped = true;
        p.player.displayClientMessage(Component.literal("Something disturbed your body!").withStyle(ChatFormatting.RED), true);
    }

    // ---- surviving a server stop ----

    private static void remember(ServerPlayer player, Vec3 body, ServerLevel level, GameType mode, UUID stand) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag t = new CompoundTag();
        t.putDouble("x", body.x);
        t.putDouble("y", body.y);
        t.putDouble("z", body.z);
        t.putString("dim", level.dimension().location().toString());
        t.putString("mode", mode.getName());
        t.putUUID("stand", stand);
        persisted.put(TAG, t);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** On login: if the player was still projecting when the server stopped, put them back in their body. */
    public static void restoreOnLogin(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(TAG)) return;
        CompoundTag t = persisted.getCompound(TAG);
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("dim")));
        ServerLevel level = player.server.getLevel(dim);
        if (level == null) level = player.serverLevel();
        GameType mode = GameType.byName(t.getString("mode"), GameType.SURVIVAL);
        if (t.hasUUID("stand")) {
            Entity old = level.getEntity(t.getUUID("stand"));
            if (old != null) old.discard();
        }
        returnToBody(player, level, new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")), player.getYRot(), player.getXRot(), mode);
    }
}
