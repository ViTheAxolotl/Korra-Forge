package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Mount Whistle: blow it and the closest of your tamed mounts in this dimension walks (or flies) to you, from any
 * distance. Every tamed mount reports where it is now and then (a world save keeps the list), so it can be found when
 * its area isn't loaded; its area stays loaded around it while it travels (see BendingMount's call).
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID)
public class MountWhistle extends Item {
    static final TicketType<ChunkPos> TICKET = TicketType.create("korraforge_whistle", Comparator.comparingLong(ChunkPos::toLong), 100);
    /** Mounts being fetched from an unloaded area: waiting for them to load. */
    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(UUID player, UUID mount, ResourceKey<Level> dim, long giveUpAt) {}

    public MountWhistle(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Calls the closest of your tamed mounts to you, however far away.").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.get(), SoundSource.PLAYERS, 1.0f, 1.6f);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, true);
        player.getCooldowns().addCooldown(this, 60);
        call(sp);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    // ---- finding the mount ----

    private static void call(ServerPlayer player) {
        Data data = data(player.server);
        Map<UUID, Spot> mine = data.owned.get(player.getUUID());
        if (mine == null || mine.isEmpty()) {
            say(player, "You have no tamed mounts to call.", ChatFormatting.GRAY);
            return;
        }
        // Closest in this dimension (mounts in other dimensions can't hear it).
        UUID best = null;
        Spot bestSpot = null;
        double bestD = Double.MAX_VALUE;
        for (var e : mine.entrySet()) {
            Spot s = e.getValue();
            if (!s.dim.equals(player.level().dimension())) continue;
            double d = s.pos.distSqr(player.blockPosition());
            // a loaded mount's real position beats the remembered one
            Entity live = player.serverLevel().getEntity(e.getKey());
            if (live != null) d = live.distanceToSqr(player);
            if (d < bestD) {
                bestD = d;
                best = e.getKey();
                bestSpot = s;
            }
        }
        if (best == null) {
            say(player, "Your mounts are in another dimension and can't hear you.", ChatFormatting.GRAY);
            return;
        }
        if (best == null) return;
        ServerLevel there = player.server.getLevel(bestSpot.dim);
        if (there == null) {
            mine.remove(best);
            data.setDirty();
            say(player, "Your mount couldn't be found.", ChatFormatting.GRAY);
            return;
        }
        Entity live = there.getEntity(best);
        if (live instanceof BendingMount m) {
            bring(player, m);
        } else {
            // Load its area for a moment and fetch it once it's there.
            there.getChunkSource().addRegionTicket(TICKET, new ChunkPos(bestSpot.pos), 2, new ChunkPos(bestSpot.pos));
            PENDING.add(new Pending(player.getUUID(), best, bestSpot.dim, player.server.getTickCount() + 200));
            say(player, "You blow the whistle...", ChatFormatting.GRAY);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(p.player);
            ServerLevel there = server.getLevel(p.dim);
            if (player == null || there == null) {
                it.remove();
                continue;
            }
            if (there.getEntity(p.mount) instanceof BendingMount m) {
                it.remove();
                bring(player, m);
            } else if (server.getTickCount() > p.giveUpAt) {
                it.remove();
                Data data = data(server);
                Map<UUID, Spot> mine = data.owned.get(p.player);
                if (mine != null && mine.remove(p.mount) != null) data.setDirty();   // it's gone: forget it
                say(player, "Your mount didn't answer. It may be gone.", ChatFormatting.GRAY);
            }
        }
    }

    /** It heard: it gets up and heads for the player (walking, or flying for the bison). */
    private static void bring(ServerPlayer player, BendingMount m) {
        if (!m.isOwnedBy(player)) return;
        if (m.level() != player.level()) {
            say(player, "Your mount is in another dimension and can't hear you.", ChatFormatting.GRAY);
            return;
        }
        m.callTo(player);
        say(player, "Your " + m.getDisplayName().getString() + " heard you and is on its way!", ChatFormatting.GREEN);
    }

    private static void say(ServerPlayer player, String text, ChatFormatting color) {
        player.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    // ---- where every tamed mount is ----

    /** Called by a tamed mount now and then (and after it's moved): remember where it is and whose it is. */
    public static void track(BendingMount m) {
        if (!(m.level() instanceof ServerLevel sl) || m.getOwnerUUID() == null || !m.isTamed()) return;
        Data data = data(sl.getServer());
        // a mount can only have one owner: drop it from anyone else's list
        for (var e : data.owned.entrySet()) {
            if (!e.getKey().equals(m.getOwnerUUID()) && e.getValue().remove(m.getUUID()) != null) data.setDirty();
        }
        Spot was = data.owned.computeIfAbsent(m.getOwnerUUID(), k -> new HashMap<>()).put(m.getUUID(), new Spot(sl.dimension(), m.blockPosition()));
        if (was == null || !was.pos.equals(m.blockPosition()) || !was.dim.equals(sl.dimension())) data.setDirty();
    }

    /** It died or was removed for good. */
    public static void forget(BendingMount m) {
        if (!(m.level() instanceof ServerLevel sl)) return;
        Data data = data(sl.getServer());
        for (Map<UUID, Spot> mine : data.owned.values()) if (mine.remove(m.getUUID()) != null) data.setDirty();
    }

    private record Spot(ResourceKey<Level> dim, BlockPos pos) {}

    private static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "korraforge_mounts");
    }

    static final class Data extends SavedData {
        final Map<UUID, Map<UUID, Spot>> owned = new HashMap<>();

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (String owner : tag.getAllKeys()) {
                try {
                    CompoundTag mine = tag.getCompound(owner);
                    Map<UUID, Spot> map = new HashMap<>();
                    for (String id : mine.getAllKeys()) {
                        CompoundTag s = mine.getCompound(id);
                        map.put(UUID.fromString(id), new Spot(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(s.getString("dim"))),
                                BlockPos.of(s.getLong("pos"))));
                    }
                    d.owned.put(UUID.fromString(owner), map);
                } catch (IllegalArgumentException ignored) {
                }
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            for (var e : owned.entrySet()) {
                if (e.getValue().isEmpty()) continue;
                CompoundTag mine = new CompoundTag();
                for (var m : e.getValue().entrySet()) {
                    CompoundTag s = new CompoundTag();
                    s.putString("dim", m.getValue().dim.location().toString());
                    s.putLong("pos", m.getValue().pos.asLong());
                    mine.put(m.getKey().toString(), s);
                }
                tag.put(e.getKey().toString(), mine);
            }
            return tag;
        }
    }
}
