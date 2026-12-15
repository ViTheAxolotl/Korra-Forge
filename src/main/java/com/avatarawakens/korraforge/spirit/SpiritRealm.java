package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.dungeon.DungeonBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Spirit Realm (1.5.0): the rift that opens between four Spirit Pedestals, the way in and the way back.
 *
 * <p>A rift opens in the middle of four pedestals standing 2 or 3 blocks out to the north, east, south and west of
 * the same spot, when each holds a different element's artifact; it closes the moment that stops being true. Every
 * rift leads to the realm's one arrival stone (at 0, 0), whose own rift takes each player back to the rift they came
 * through. If that rift has closed behind them they're stranded, until it's reopened or they find a Spirit Gate.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID)
public final class SpiritRealm {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(KorraForge.MODID, "spirit_realm"));
    private static final String CAME_FROM = "korraforge_rift_from", STAGE = "korraforge_guide_stage";
    /** The advancements that open up the Bending Guide: the first artifact (stage 1), entering the realm (stage 2). */
    private static final ResourceLocation ADV_ARTIFACT = new ResourceLocation(KorraForge.MODID, "first_artifact"),
            ADV_REALM = new ResourceLocation(KorraForge.MODID, "spirit_realm");
    /** Game time each player last went through a rift (so they don't bounce straight back). */
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private SpiritRealm() {}

    // ---- the ring of pedestals ----

    /** True if four pedestals around this spot (all 2, or all 3, blocks out) hold one artifact of each element. */
    public static boolean ringComplete(ServerLevel level, BlockPos center) {
        for (int r = 2; r <= 3; r++) {
            EnumSet<Element> seen = EnumSet.noneOf(Element.class);
            int filled = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (level.getBlockEntity(center.relative(d, r)) instanceof SpiritPedestalBlockEntity be && be.element() != null) {
                    filled++;
                    seen.add(be.element());
                }
            }
            if (filled == 4 && seen.size() == 4) return true;
        }
        return false;
    }

    /** A pedestal changed: open or close the rift at every spot it could be part of a ring around. */
    public static void refresh(ServerLevel level, BlockPos pedestal) {
        for (int r = 2; r <= 3; r++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos center = pedestal.relative(d, r);
                boolean open = level.getBlockState(center).is(DungeonBlocks.SPIRIT_RIFT.get());
                boolean should = ringComplete(level, center);
                if (should && !open) open(level, center);
                else if (!should && open) close(level, center);
            }
        }
    }

    /** How tall the rift in a ring of pedestals stands. */
    public static final int RIFT_HEIGHT = 15;

    private static void open(ServerLevel level, BlockPos center) {
        if (!level.getBlockState(center).canBeReplaced() || !level.getBlockState(center.above()).canBeReplaced()) {
            for (Player p : level.players()) {
                if (p.distanceToSqr(center.getX() + 0.5, center.getY(), center.getZ() + 0.5) < 100) {
                    p.displayClientMessage(Component.literal("The rift needs the middle of the ring clear, two blocks high.").withStyle(ChatFormatting.GRAY), true);
                }
            }
            return;
        }
        // A pillar of light into the sky: as tall as there is room for, up to RIFT_HEIGHT.
        BlockState rift = DungeonBlocks.SPIRIT_RIFT.get().defaultBlockState();
        for (int i = 0; i < RIFT_HEIGHT; i++) {
            BlockPos p = center.above(i);
            if (p.getY() >= level.getMaxBuildHeight() || !level.getBlockState(p).canBeReplaced()) break;
            level.setBlock(p, rift, Block.UPDATE_ALL);
        }
        level.playSound(null, center, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 1.3f);
        level.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5, 80, 0.3, 0.8, 0.3, 0.12);
    }

    public static void close(ServerLevel level, BlockPos center) {
        boolean any = false;
        for (int i = 0; i < RIFT_HEIGHT; i++) {
            BlockPos p = center.above(i);
            BlockState s = level.getBlockState(p);
            if (!s.is(DungeonBlocks.SPIRIT_RIFT.get()) || s.getValue(SpiritRiftBlock.RETURN) || s.getValue(SpiritRiftBlock.GATE)) break;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            any = true;
        }
        if (any) {
            level.playSound(null, center, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0f, 0.7f);
            level.sendParticles(ParticleTypes.SMOKE, center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5, 40, 0.3, 0.8, 0.3, 0.02);
        }
    }

    // ---- going through ----

    private static boolean justTravelled(ServerPlayer player) {
        long now = player.server.getTickCount();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 60) {
            LAST.put(player.getUUID(), now);      // still standing in it: keep waiting
            return true;
        }
        LAST.put(player.getUUID(), now);
        return false;
    }

    /** Through a rift into the realm: remember where it was, arrive on the realm's arrival stone. */
    public static void enter(ServerPlayer player, BlockPos rift) {
        if (justTravelled(player)) return;
        ServerLevel realm = player.server.getLevel(DIMENSION);
        if (realm == null) {
            player.displayClientMessage(Component.literal("The Spirit Realm can't be reached in this world.").withStyle(ChatFormatting.RED), true);
            return;
        }
        CompoundTag persisted = persisted(player);
        CompoundTag from = new CompoundTag();
        from.putString("dim", player.level().dimension().location().toString());
        from.putLong("pos", rift.asLong());
        persisted.put(CAME_FROM, from);
        save(player, persisted);

        int y = arrivalStone(realm);
        player.teleportTo(realm, 0.5, y, 2.5, 0, 0);
        realm.playSound(null, new BlockPos(0, y, 2), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.6f);
        grant(player, ADV_REALM);
    }

    /** Make sure an advancement is theirs (the realm one is also earned by the game's own "changed dimension" check). */
    private static void grant(ServerPlayer player, ResourceLocation id) {
        net.minecraft.advancements.Advancement adv = player.server.getAdvancements().getAdvancement(id);
        if (adv == null) return;
        net.minecraft.advancements.AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
        if (progress.isDone()) return;
        for (String criterion : progress.getRemainingCriteria()) player.getAdvancements().award(adv, criterion);
    }

    /** Through the arrival stone's rift: back to the rift you came by, or home if it has closed. */
    public static void leave(ServerPlayer player) {
        if (justTravelled(player)) return;
        CompoundTag from = persisted(player).getCompound(CAME_FROM);
        if (from.contains("dim")) {
            ServerLevel back = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(from.getString("dim"))));
            BlockPos rift = BlockPos.of(from.getLong("pos"));
            if (back != null && back.getBlockState(rift).is(DungeonBlocks.SPIRIT_RIFT.get())) {
                // beside the rift, between two pedestals
                player.teleportTo(back, rift.getX() + 1.5, rift.getY(), rift.getZ() + 1.5, player.getYRot(), 0);
                back.playSound(null, rift, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.6f);
                return;
            }
        }
        // The rift behind them is gone: they're stranded until it's reopened, or they find a Spirit Gate.
        player.displayClientMessage(Component.literal("The rift you came through has closed. There is no way back from here.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    // ---- Spirit Gates: the lasting way between the worlds ----

    /**
     * A Spirit Gate stands in each Spirit Shrine in the realm. The first time someone steps through one, a matching
     * gate rises at the same coordinates in the overworld, and from then on anyone can walk between the two, either
     * way, with no artifacts needed.
     */
    public static void gate(ServerPlayer player, BlockPos gate) {
        if (justTravelled(player)) return;
        boolean inRealm = player.level().dimension() == DIMENSION;
        ServerLevel to = inRealm ? player.server.overworld() : player.server.getLevel(DIMENSION);
        if (to == null) return;
        // Whoever walks through wakes the gate for good: its shrine's puzzle never seals it again.
        ServerLevel realmSide = inRealm ? (ServerLevel) player.level() : to;
        BlockPos other = findGate(to, gate.getX(), gate.getZ());
        BlockPos shrineGate = inRealm ? gate : other;
        if (shrineGate != null) {
            var puzzle = com.avatarawakens.korraforge.dungeon.PuzzleControllerBlockEntity.near(realmSide, shrineGate);
            if (puzzle != null) puzzle.lockSolved();
        }
        if (other == null) {
            if (!inRealm) {
                player.displayClientMessage(Component.literal("This gate's other side is gone.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            other = raiseGate(to, gate.getX(), gate.getZ());
            for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.literal("A Spirit Gate has opened between the worlds at " + other.getX() + ", " + other.getZ() + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        player.teleportTo(to, other.getX() + 0.5, other.getY(), other.getZ() + 2.5, player.getYRot(), 0);
        to.playSound(null, other, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.6f);
        if (!inRealm) grant(player, ADV_REALM);
    }

    /** The gate in this column (its lower block), or null. */
    private static BlockPos findGate(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        Block rift = DungeonBlocks.SPIRIT_RIFT.get();
        for (int y = level.getMinBuildHeight() + 1; y < level.getMaxBuildHeight() - 1; y++) {
            BlockState s = level.getBlockState(new BlockPos(x, y, z));
            if (s.is(rift) && s.getValue(SpiritRiftBlock.GATE)) return new BlockPos(x, y, z);
        }
        return null;
    }

    /** Build the overworld side of a gate: a small spirit-stone dais on the surface with the gate in its middle. */
    private static BlockPos raiseGate(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int y = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), level.getSeaLevel() + 1);
        BlockState stone = DungeonBlocks.SPIRIT_STONE.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                level.setBlock(new BlockPos(x + dx, y - 1, z + dz), stone, Block.UPDATE_CLIENTS);
                for (int k = 2; k <= 6; k++) {
                    BlockPos under = new BlockPos(x + dx, y - k, z + dz);
                    if (!level.getBlockState(under).canBeReplaced()) break;
                    level.setBlock(under, stone, Block.UPDATE_CLIENTS);
                }
                for (int k = 0; k <= 3; k++) {
                    BlockState put = corner && k == 0 ? stone : corner && k == 1 ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.setBlock(new BlockPos(x + dx, y + k, z + dz), put, Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockState gate = DungeonBlocks.SPIRIT_RIFT.get().defaultBlockState().setValue(SpiritRiftBlock.GATE, true);
        level.setBlock(new BlockPos(x, y, z), gate, Block.UPDATE_ALL);
        level.setBlock(new BlockPos(x, y + 1, z), gate, Block.UPDATE_ALL);
        return new BlockPos(x, y, z);
    }

    /**
     * The arrival stone at the realm's heart: a round platform with the way back in its middle. Built the first time
     * anyone arrives; returns the height to stand at.
     */
    private static int arrivalStone(ServerLevel realm) {
        realm.getChunk(0, 0);
        Block riftBlock = DungeonBlocks.SPIRIT_RIFT.get();
        for (int y = realm.getMaxBuildHeight() - 2; y > realm.getMinBuildHeight(); y--) {
            if (realm.getBlockState(new BlockPos(0, y, 0)).is(riftBlock) && !realm.getBlockState(new BlockPos(0, y - 1, 0)).is(riftBlock)) {
                raiseReturnRift(realm, y);       // one made before 2.4.4 was two blocks tall
                return y;
            }
        }
        int y = Math.max(realm.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0), realm.getSeaLevel() + 1);
        BlockState stone = DungeonBlocks.SPIRIT_STONE.get().defaultBlockState();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 5.3) continue;
                BlockPos floor = new BlockPos(dx, y - 1, dz);
                boolean light = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                realm.setBlock(floor, light ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : stone, Block.UPDATE_CLIENTS);
                // a footing down to the ground, so it never hangs in the air
                for (int k = 2; k <= 6; k++) {
                    BlockPos under = new BlockPos(dx, y - k, dz);
                    if (!realm.getBlockState(under).canBeReplaced()) break;
                    realm.setBlock(under, stone, Block.UPDATE_CLIENTS);
                }
                for (int k = 0; k <= 5; k++) realm.setBlock(new BlockPos(dx, y + k, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        raiseReturnRift(realm, y);
        return y;
    }

    /** The rift on the Arrival Stone: a pillar as tall as the one in a ring of pedestals. */
    private static void raiseReturnRift(ServerLevel realm, int y) {
        BlockState back = DungeonBlocks.SPIRIT_RIFT.get().defaultBlockState().setValue(SpiritRiftBlock.RETURN, true);
        for (int i = 0; i < RIFT_HEIGHT; i++) {
            BlockPos p = new BlockPos(0, y + i, 0);
            if (p.getY() >= realm.getMaxBuildHeight()) break;
            BlockState there = realm.getBlockState(p);
            if (there.is(back.getBlock())) continue;
            if (i >= 2 && !there.canBeReplaced()) break;
            realm.setBlock(p, back, Block.UPDATE_ALL);
        }
    }

    // ---- how much of the Bending Guide each player has opened up ----

    private static CompoundTag persisted(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void save(ServerPlayer player, CompoundTag persisted) {
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** 0: nothing yet. 1: has held a bending artifact (how to fix it, and the rift). 2: has entered the Spirit Realm. */
    public static int guideStage(ServerPlayer player) {
        return persisted(player).getInt(STAGE);
    }

    private static void raiseStage(ServerPlayer player, int stage) {
        CompoundTag persisted = persisted(player);
        if (persisted.getInt(STAGE) >= stage) return;
        persisted.putInt(STAGE, stage);
        save(player, persisted);
        syncStage(player);
        player.sendSystemMessage(Component.literal("Your Bending Guide has new pages.").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static void syncStage(ServerPlayer player) {
        com.avatarawakens.korraforge.net.Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new com.avatarawakens.korraforge.net.MenuMessages.GuideStage(guideStage(player)));
    }

    /** The two advancements open up the guide (their toasts say so). */
    @SubscribeEvent
    public static void onAdvancement(net.minecraftforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation id = event.getAdvancement().getId();
        if (id.equals(ADV_ARTIFACT)) raiseStage(player, 1);
        else if (id.equals(ADV_REALM)) {
            raiseStage(player, 2);
            flightCheck(player);
        }
    }

    /**
     * Any airbender who has reached the Spirit Realm can fly: they are given the Flight sub-element (Soar, Dive Bomb).
     * Any waterbender is given Blood in the same way.
     * Checked on entering the realm, on logging in, and when someone who has been there takes up air later.
     */
    public static void flightCheck(ServerPlayer player) {
        if (guideStage(player) < 2 && !player.level().dimension().equals(DIMENSION)) return;
        var bp = com.avatarawakens.korraforge.core.BendingData.get(player);
        if (bp.isRemoved()) return;
        var flight = com.avatarawakens.korraforge.core.SubElement.FLIGHT;
        var blood = com.avatarawakens.korraforge.core.SubElement.BLOOD;
        boolean changed = false;
        // Air's whole Spirit path: Flight (Soar, Dive Bomb) and Spiritual (Calming Aura, Spirit Projection) together,
        // since the path runs through both and one without the other leaves it blocked.
        var spiritual = com.avatarawakens.korraforge.core.SubElement.SPIRITUAL;
        if (bp.hasElement(Element.AIR) && (!bp.hasSubElement(flight) || !bp.hasSubElement(spiritual))) {
            boolean hadFlight = bp.hasSubElement(flight);
            bp.addSubElement(flight);
            bp.addSubElement(spiritual);
            changed = true;
            if (hadFlight) {
                player.sendSystemMessage(Component.literal("The Spirit Realm has opened your spirit. ").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)
                        .append(Component.literal("You can now learn Calming Aura and Spirit Projection in your Air skill tree (Shift+F).").withStyle(ChatFormatting.GRAY)));
            } else
            player.sendSystemMessage(Component.literal("The Spirit Realm has taught you to let go of the earth. ").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)
                    .append(Component.literal("You can now learn Flight and the Spiritual moves: they are in your Air skill tree (Shift+F).").withStyle(ChatFormatting.GRAY)));
        }
        // And any waterbender learns what the water in living things will do: Bloodbending.
        if (bp.hasElement(Element.WATER) && !bp.hasSubElement(blood)) {
            bp.addSubElement(blood);
            changed = true;
            player.sendSystemMessage(Component.literal("The Spirit Realm has shown you the water in all living things. ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .append(Component.literal("You can now learn Bloodbending: its moves are in your Water skill tree (Shift+F).").withStyle(ChatFormatting.GRAY)));
        }
        if (!changed) return;
        bp.save(player);
        com.avatarawakens.korraforge.net.Network.syncWheel(player, false);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncStage(player);
            flightCheck(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }
}
