package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.AbilityManager;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SubElement;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * ProjectKorraRPG's avatar system (off unless Avatar.Enabled is true in korraforge-rpg.toml).
 * An admin declares an avatar, who gets every bending element and sub-element; their old bending is saved and
 * given back when they stop being the avatar. When the avatar dies, the avatar is reincarnated as a random online
 * player who hasn't been the avatar before and bends the next element in the cycle (Fire, Air, Water, Earth).
 * Stored in the world's data folder as korraforge_avatar.dat.
 */
public final class Avatar {
    record Past(String name, Set<Element> elements, Set<SubElement> granted, Set<SubElement> revoked) {}

    static final class Data extends SavedData {
        UUID current;
        final LinkedList<Element> cycle = new LinkedList<>(List.of(Element.FIRE, Element.AIR, Element.WATER, Element.EARTH));
        final Map<UUID, Past> past = new LinkedHashMap<>();
        final Set<UUID> pendingRevoke = new HashSet<>();

        static Data load(CompoundTag tag) {
            Data d = new Data();
            if (tag.hasUUID("current")) d.current = tag.getUUID("current");
            ListTag cyc = tag.getList("cycle", Tag.TAG_STRING);
            if (cyc.size() == 4) {
                d.cycle.clear();
                for (int i = 0; i < 4; i++) {
                    Element e = Element.fromName(cyc.getString(i));
                    d.cycle.add(e == null ? Element.FIRE : e);
                }
            }
            CompoundTag pasts = tag.getCompound("past");
            for (String key : pasts.getAllKeys()) {
                try {
                    CompoundTag p = pasts.getCompound(key);
                    Set<Element> els = EnumSet.noneOf(Element.class);
                    for (Tag t : p.getList("elements", Tag.TAG_STRING)) {
                        Element e = Element.fromName(t.getAsString());
                        if (e != null) els.add(e);
                    }
                    d.past.put(UUID.fromString(key), new Past(p.getString("name"), els,
                            subs(p.getList("granted", Tag.TAG_STRING)), subs(p.getList("revoked", Tag.TAG_STRING))));
                } catch (IllegalArgumentException ignored) {
                }
            }
            for (Tag t : tag.getList("pendingRevoke", Tag.TAG_STRING)) {
                try {
                    d.pendingRevoke.add(UUID.fromString(t.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            if (current != null) tag.putUUID("current", current);
            ListTag cyc = new ListTag();
            for (Element e : cycle) cyc.add(StringTag.valueOf(e.name()));
            tag.put("cycle", cyc);
            CompoundTag pasts = new CompoundTag();
            for (Map.Entry<UUID, Past> en : past.entrySet()) {
                CompoundTag p = new CompoundTag();
                p.putString("name", en.getValue().name());
                ListTag els = new ListTag();
                for (Element e : en.getValue().elements()) els.add(StringTag.valueOf(e.name()));
                p.put("elements", els);
                p.put("granted", subTags(en.getValue().granted()));
                p.put("revoked", subTags(en.getValue().revoked()));
                pasts.put(en.getKey().toString(), p);
            }
            tag.put("past", pasts);
            ListTag pending = new ListTag();
            for (UUID u : pendingRevoke) pending.add(StringTag.valueOf(u.toString()));
            tag.put("pendingRevoke", pending);
            return tag;
        }

        private static Set<SubElement> subs(ListTag list) {
            Set<SubElement> out = EnumSet.noneOf(SubElement.class);
            for (Tag t : list) {
                try {
                    out.add(SubElement.valueOf(t.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            }
            return out;
        }

        private static ListTag subTags(Set<SubElement> subs) {
            ListTag l = new ListTag();
            for (SubElement s : subs) l.add(StringTag.valueOf(s.name()));
            return l;
        }
    }

    private static Data data;
    private static long retryAtTick = -1;

    private Avatar() {}

    public static void serverStarted(MinecraftServer server) {
        data = server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "korraforge_avatar");
    }

    public static void serverStopped() {
        data = null;
        retryAtTick = -1;
    }

    public static boolean enabled() {
        return RpgConfig.AVATAR_ENABLED.get();
    }

    public static boolean isCurrent(UUID uuid) {
        return data != null && uuid.equals(data.current);
    }

    public static UUID current() {
        return data == null ? null : data.current;
    }

    public static boolean hasBeenAvatar(UUID uuid) {
        return data != null && (isCurrent(uuid) || data.past.containsKey(uuid));
    }

    public static List<String> pastNames() {
        List<String> out = new ArrayList<>();
        if (data != null) for (Past p : data.past.values()) out.add(p.name());
        return out;
    }

    /** Forget past avatars (so they can be chosen again). The current avatar's saved bending is kept. */
    public static void clearPast() {
        if (data == null) return;
        data.past.keySet().removeIf(u -> !u.equals(data.current));
        data.setDirty();
    }

    /** Make this player the avatar: save their bending, then give them every bending element and sub-element. */
    public static void set(MinecraftServer server, ServerPlayer target) {
        if (data == null) return;
        if (data.current != null && !data.current.equals(target.getUUID())) revoke(server, data.current);
        BendingPlayer bp = BendingData.get(target);
        data.past.put(target.getUUID(), new Past(target.getName().getString(), EnumSet.copyOf(withNone(bp.getElements())),
                bp.getGrantedSubs(), bp.getRevokedSubs()));
        Set<Element> els = EnumSet.noneOf(Element.class);
        els.addAll(bp.getElements());
        els.addAll(List.of(Element.AIR, Element.WATER, Element.EARTH, Element.FIRE));
        Set<SubElement> granted = EnumSet.noneOf(SubElement.class);
        for (SubElement s : SubElement.values()) if (els.contains(s.parent) && !s.standard) granted.add(s);
        bp.setAll(els, granted, EnumSet.noneOf(SubElement.class));
        bp.save(target);
        data.current = target.getUUID();
        data.setDirty();
    }

    private static Set<Element> withNone(Set<Element> s) {
        return s.isEmpty() ? EnumSet.noneOf(Element.class) : s;
    }

    /** Stop this player being the avatar and give back their old bending (now, or when they next log in). */
    public static void revoke(MinecraftServer server, UUID uuid) {
        if (data == null || !isCurrent(uuid)) return;
        data.current = null;
        ServerPlayer online = server.getPlayerList().getPlayer(uuid);
        if (online != null) restore(online);
        else data.pendingRevoke.add(uuid);
        data.setDirty();
    }

    private static void restore(ServerPlayer player) {
        BendingPlayer bp = BendingData.get(player);
        Past p = data.past.get(player.getUUID());
        AbilityManager.removeAll(player);
        if (p == null) {
            bp.setAll(EnumSet.noneOf(Element.class), EnumSet.noneOf(SubElement.class), EnumSet.noneOf(SubElement.class));
            player.sendSystemMessage(Component.literal("Your old bending couldn't be found, so it was cleared. Choose again with /bending choose.")
                    .withStyle(ChatFormatting.RED));
        } else {
            bp.setAll(p.elements(), p.granted(), p.revoked());
            player.sendSystemMessage(Component.literal("You are no longer the avatar.").withStyle(ChatFormatting.DARK_PURPLE));
        }
        Leveling.enforceBinds(player, bp);
        bp.save(player);
    }

    /** On login: finish a revoke that happened while the player was offline. */
    public static void onLogin(ServerPlayer player) {
        if (data != null && data.pendingRevoke.remove(player.getUUID())) {
            restore(player);
            data.setDirty();
        }
    }

    /** The avatar died: reincarnate them as someone else. */
    public static void onDeath(ServerPlayer player) {
        if (!enabled() || !isCurrent(player.getUUID()) || !RpgConfig.AVATAR_AUTO_CYCLE.get()) return;
        cycle(player.getServer(), player.getUUID());
    }

    /** Move the avatar on to the next element in the cycle. */
    public static void cycle(MinecraftServer server, UUID currentAvatar) {
        if (data == null || server == null) return;
        if (currentAvatar != null) revoke(server, currentAvatar);
        Element e = data.cycle.poll();
        data.cycle.add(e);
        data.setDirty();
        Element next = data.cycle.peek();
        List<ServerPlayer> eligible = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getUUID().equals(currentAvatar) || hasBeenAvatar(p.getUUID())) continue;
            if (BendingData.get(p).hasElement(next)) eligible.add(p);
        }
        if (eligible.isEmpty()) {
            // Nobody can take over right now: try again later (ProjectKorraRPG's AutoCycle.Interval).
            retryAtTick = server.getTickCount() + RpgConfig.AVATAR_CYCLE_INTERVAL.get() / 50L;
            KorraForge.LOGGER.info("No one can become the next {} avatar right now; trying again later.", next.displayName);
            return;
        }
        ServerPlayer chosen = eligible.get(new Random().nextInt(eligible.size()));
        set(server, chosen);
        server.getPlayerList().broadcastSystemMessage(Component.literal(chosen.getName().getString()).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" has been reincarnated as the next avatar!").withStyle(ChatFormatting.DARK_PURPLE)), false);
    }

    public static void tick(MinecraftServer server) {
        if (retryAtTick >= 0 && server.getTickCount() >= retryAtTick) {
            retryAtTick = -1;
            if (enabled() && data != null && data.current == null) {
                // Step the cycle back once, since cycle() steps it forward again.
                data.cycle.addFirst(data.cycle.removeLast());
                cycle(server, null);
            }
        }
    }
}
