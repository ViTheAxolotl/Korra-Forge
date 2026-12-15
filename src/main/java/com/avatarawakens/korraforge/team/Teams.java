package com.avatarawakens.korraforge.team;

import com.avatarawakens.korraforge.mount.BendingMount;
import com.avatarawakens.korraforge.net.Network;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Teams (2.15.0): players on the same team can't hurt each other, or each other's pets, mounts and summons (anything
 * that records an owner). Their pets don't target each other, and bending doesn't knock back or ignite teammates.
 * Made from the Team page (Shift+F menu) or /bending team. Saved with the world as korraforge_teams.dat.
 */
public final class Teams {
    private Teams() {}

    public static final int MAX_SIZE = 8;
    /** Name-tag dot colors, picked by team. */
    public static final int[] COLORS = {0x4FC3F7, 0xFF8A65, 0x81C784, 0xFFD54F, 0xBA68C8, 0xF06292, 0x4DB6AC, 0xE0E0E0};
    private static final long INVITE_MS = 60_000;

    static final class Team {
        UUID leader;
        final List<UUID> members = new ArrayList<>();
        int color;
    }

    record Invite(UUID from, long expires) {}

    /** Who each player was invited by (only the latest invite counts). Not saved: invites expire after a minute. */
    private static final Map<UUID, Invite> INVITES = new HashMap<>();

    static final class Data extends SavedData {
        final Map<UUID, Team> teams = new LinkedHashMap<>();   // keyed by a team id
        final Map<UUID, UUID> teamOf = new HashMap<>();        // player -> team id
        final Map<UUID, String> names = new HashMap<>();

        static Data load(CompoundTag tag) {
            Data d = new Data();
            CompoundTag ts = tag.getCompound("teams");
            for (String key : ts.getAllKeys()) {
                try {
                    CompoundTag t = ts.getCompound(key);
                    Team team = new Team();
                    team.leader = t.getUUID("leader");
                    team.color = t.getInt("color");
                    for (Tag m : t.getList("members", Tag.TAG_STRING)) team.members.add(UUID.fromString(m.getAsString()));
                    if (team.members.size() < 2) continue;
                    UUID id = UUID.fromString(key);
                    d.teams.put(id, team);
                    for (UUID m : team.members) d.teamOf.put(m, id);
                } catch (IllegalArgumentException ignored) {
                }
            }
            CompoundTag ns = tag.getCompound("names");
            for (String key : ns.getAllKeys()) {
                try {
                    d.names.put(UUID.fromString(key), ns.getString(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            CompoundTag ts = new CompoundTag();
            teams.forEach((id, team) -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("leader", team.leader);
                t.putInt("color", team.color);
                ListTag ms = new ListTag();
                for (UUID m : team.members) ms.add(net.minecraft.nbt.StringTag.valueOf(m.toString()));
                t.put("members", ms);
                ts.put(id.toString(), t);
            });
            tag.put("teams", ts);
            CompoundTag ns = new CompoundTag();
            names.forEach((id, n) -> ns.putString(id.toString(), n));
            tag.put("names", ns);
            return tag;
        }
    }

    private static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "korraforge_teams");
    }

    private static Data data() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : data(server);
    }

    // ---- who is friendly ----

    /** The player who owns this entity: a player owns themselves; pets, mounts, summons and projectiles their owner. */
    public static UUID ownerOf(Entity e) {
        for (int depth = 0; e != null && depth < 4; depth++) {
            if (e instanceof Player p) return p.getUUID();
            if (e instanceof BendingMount m) return m.isTamed() ? m.getOwnerUUID() : null;
            if (e instanceof AbstractHorse h) return h.isTamed() ? h.getOwnerUUID() : null;
            if (e instanceof OwnableEntity o) {
                UUID id = o.getOwnerUUID();
                if (id != null) return id;
                return null;
            }
            if (e instanceof Projectile pr) e = pr.getOwner();
            else if (e instanceof TraceableEntity t) e = t.getOwner();
            else return null;
        }
        return null;
    }

    public static boolean sameTeam(UUID a, UUID b) {
        if (a == null || b == null || a.equals(b)) return false;
        Data d = data();
        if (d == null) return false;
        UUID ta = d.teamOf.get(a);
        return ta != null && ta.equals(d.teamOf.get(b));
    }

    /** True if a and b belong to two different players on the same team (server side only). */
    public static boolean friendly(Entity a, Entity b) {
        if (a == null || b == null || a.level().isClientSide) return false;
        return sameTeam(ownerOf(a), ownerOf(b));
    }

    // ---- events ----

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        DamageSource src = event.getSource();
        Entity by = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
        if (by != null && friendly(by, event.getEntity())) event.setCanceled(true);
    }

    /** A teammate's pet never picks a teammate (or their pets) as a target. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() != null && friendly(event.getEntity(), event.getNewTarget())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Data d = data(p.server);
        String old = d.names.get(p.getUUID());
        if (d.teamOf.containsKey(p.getUUID()) && !p.getGameProfile().getName().equals(old)) {
            d.names.put(p.getUUID(), p.getGameProfile().getName());
            d.setDirty();
        }
        sync(p);
    }

    // ---- actions ----

    private static Component msg(String s, ChatFormatting color) {
        return Component.literal("[Team] ").withStyle(ChatFormatting.GOLD).append(Component.literal(s).withStyle(color));
    }

    public static void invite(ServerPlayer from, ServerPlayer to) {
        if (from == to) return;
        Data d = data(from.server);
        UUID tf = d.teamOf.get(from.getUUID());
        if (tf != null && tf.equals(d.teamOf.get(to.getUUID()))) {
            from.sendSystemMessage(msg(to.getGameProfile().getName() + " is already on your team.", ChatFormatting.GRAY));
            return;
        }
        if (tf != null && d.teams.get(tf).members.size() >= MAX_SIZE) {
            from.sendSystemMessage(msg("Your team is full (" + MAX_SIZE + " players).", ChatFormatting.RED));
            return;
        }
        INVITES.put(to.getUUID(), new Invite(from.getUUID(), System.currentTimeMillis() + INVITE_MS));
        MutableComponent accept = Component.literal("[Accept]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bending team accept"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Join " + from.getGameProfile().getName() + "'s team"))));
        MutableComponent decline = Component.literal("[Decline]").withStyle(Style.EMPTY.withColor(ChatFormatting.RED).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bending team decline")));
        to.sendSystemMessage(msg(from.getGameProfile().getName() + " invited you to their team  ", ChatFormatting.WHITE)
                .copy().append(accept).append(Component.literal(" ")).append(decline));
        from.sendSystemMessage(msg("Invited " + to.getGameProfile().getName() + ". The invite lasts 60 seconds.", ChatFormatting.GRAY));
        sync(to);
    }

    public static void accept(ServerPlayer p) {
        Invite inv = INVITES.remove(p.getUUID());
        if (inv == null || inv.expires < System.currentTimeMillis()) {
            p.sendSystemMessage(msg("You have no team invite (they last 60 seconds).", ChatFormatting.GRAY));
            sync(p);
            return;
        }
        Data d = data(p.server);
        if (d.teamOf.containsKey(p.getUUID())) {
            UUID mine = d.teamOf.get(p.getUUID());
            if (mine.equals(d.teamOf.get(inv.from))) return;
            removeMember(p.server, d, p.getUUID(), false);
        }
        UUID id = d.teamOf.get(inv.from);
        Team team;
        if (id == null) {
            team = new Team();
            team.leader = inv.from;
            team.members.add(inv.from);
            id = UUID.randomUUID();
            team.color = Math.floorMod(id.hashCode(), COLORS.length);
            d.teams.put(id, team);
            d.teamOf.put(inv.from, id);
            ServerPlayer leader = p.server.getPlayerList().getPlayer(inv.from);
            if (leader != null) d.names.put(inv.from, leader.getGameProfile().getName());
        } else {
            team = d.teams.get(id);
        }
        if (team.members.size() >= MAX_SIZE) {
            p.sendSystemMessage(msg("That team is full (" + MAX_SIZE + " players).", ChatFormatting.RED));
            return;
        }
        team.members.add(p.getUUID());
        d.teamOf.put(p.getUUID(), id);
        d.names.put(p.getUUID(), p.getGameProfile().getName());
        d.setDirty();
        tellTeam(p.server, team, p.getGameProfile().getName() + " joined the team.");
        syncTeam(p.server, team);
    }

    public static void decline(ServerPlayer p) {
        Invite inv = INVITES.remove(p.getUUID());
        if (inv != null) {
            ServerPlayer from = p.server.getPlayerList().getPlayer(inv.from);
            if (from != null) from.sendSystemMessage(msg(p.getGameProfile().getName() + " declined your invite.", ChatFormatting.GRAY));
        }
        sync(p);
    }

    public static void leave(ServerPlayer p) {
        Data d = data(p.server);
        if (!d.teamOf.containsKey(p.getUUID())) {
            p.sendSystemMessage(msg("You aren't on a team.", ChatFormatting.GRAY));
            return;
        }
        removeMember(p.server, d, p.getUUID(), false);
    }

    public static void kick(ServerPlayer leader, UUID target) {
        Data d = data(leader.server);
        UUID id = d.teamOf.get(leader.getUUID());
        if (id == null || target.equals(leader.getUUID())) return;
        Team team = d.teams.get(id);
        if (!team.leader.equals(leader.getUUID())) {
            leader.sendSystemMessage(msg("Only the team leader can remove players.", ChatFormatting.RED));
            return;
        }
        if (!id.equals(d.teamOf.get(target))) return;
        removeMember(leader.server, d, target, true);
    }

    private static void removeMember(MinecraftServer server, Data d, UUID who, boolean kicked) {
        UUID id = d.teamOf.remove(who);
        if (id == null) return;
        Team team = d.teams.get(id);
        String name = d.names.getOrDefault(who, "A player");
        team.members.remove(who);
        ServerPlayer gone = server.getPlayerList().getPlayer(who);
        if (gone != null) {
            gone.sendSystemMessage(msg(kicked ? "You were removed from the team." : "You left the team.", ChatFormatting.GRAY));
            sync(gone);
        }
        if (team.members.size() < 2) {
            // A team of one is no team: it ends.
            for (UUID m : team.members) {
                d.teamOf.remove(m);
                ServerPlayer p = server.getPlayerList().getPlayer(m);
                if (p != null) {
                    p.sendSystemMessage(msg(name + (kicked ? " was removed" : " left") + ", so the team ended.", ChatFormatting.GRAY));
                    sync(p);
                }
            }
            d.teams.remove(id);
        } else {
            if (team.leader.equals(who)) team.leader = team.members.get(0);
            tellTeam(server, team, name + (kicked ? " was removed from the team." : " left the team.")
                    + (team.leader.equals(who) ? "" : ""));
            syncTeam(server, team);
        }
        d.setDirty();
    }

    private static void tellTeam(MinecraftServer server, Team team, String text) {
        for (UUID m : team.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m);
            if (p != null) p.sendSystemMessage(msg(text, ChatFormatting.WHITE));
        }
    }

    // ---- syncing to clients ----

    private static void syncTeam(MinecraftServer server, Team team) {
        for (UUID m : team.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m);
            if (p != null) sync(p);
        }
    }

    public static void sync(ServerPlayer p) {
        Data d = data(p.server);
        UUID id = d.teamOf.get(p.getUUID());
        List<String> members = new ArrayList<>();
        String leader = "";
        int color = 0;
        if (id != null) {
            Team team = d.teams.get(id);
            leader = team.leader.toString();
            color = COLORS[Math.floorMod(team.color, COLORS.length)];
            for (UUID m : team.members) members.add(m + "|" + d.names.getOrDefault(m, "?"));
        }
        String inviteFrom = "";
        Invite inv = INVITES.get(p.getUUID());
        if (inv != null && inv.expires >= System.currentTimeMillis()) {
            ServerPlayer from = p.server.getPlayerList().getPlayer(inv.from);
            inviteFrom = from != null ? from.getGameProfile().getName() : d.names.getOrDefault(inv.from, "Someone");
        }
        Network.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new TeamNetwork.TeamSync(leader, color, members, inviteFrom));
    }

    // ---- /bending team ----

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("team")
                .executes(c -> list(c.getSource().getPlayerOrException()))
                .then(Commands.literal("list").executes(c -> list(c.getSource().getPlayerOrException())))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> {
                            invite(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player"));
                            return 1;
                        })))
                .then(Commands.literal("accept").executes(c -> {
                    accept(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("decline").executes(c -> {
                    decline(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("leave").executes(c -> {
                    leave(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("kick").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> {
                            Data d = data(c.getSource().getServer());
                            UUID me = c.getSource().getPlayer() == null ? null : c.getSource().getPlayer().getUUID();
                            UUID id = me == null ? null : d.teamOf.get(me);
                            List<String> names = new ArrayList<>();
                            if (id != null) for (UUID m : d.teams.get(id).members) if (!m.equals(me)) names.add(d.names.getOrDefault(m, m.toString()));
                            return SharedSuggestionProvider.suggest(names, b);
                        })
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            String name = StringArgumentType.getString(c, "name");
                            Data d = data(p.server);
                            UUID id = d.teamOf.get(p.getUUID());
                            if (id != null) for (UUID m : new ArrayList<>(d.teams.get(id).members)) {
                                if (name.equalsIgnoreCase(d.names.get(m)) || name.equals(m.toString())) {
                                    kick(p, m);
                                    return 1;
                                }
                            }
                            p.sendSystemMessage(msg("No teammate named " + name + ".", ChatFormatting.GRAY));
                            return 0;
                        })));
    }

    private static int list(ServerPlayer p) {
        Data d = data(p.server);
        UUID id = d.teamOf.get(p.getUUID());
        if (id == null) {
            p.sendSystemMessage(msg("You aren't on a team. Invite someone with /bending team invite <player> or from the Shift+F menu.", ChatFormatting.GRAY));
            return 1;
        }
        Team team = d.teams.get(id);
        MutableComponent line = Component.literal("");
        for (int i = 0; i < team.members.size(); i++) {
            UUID m = team.members.get(i);
            boolean online = p.server.getPlayerList().getPlayer(m) != null;
            if (i > 0) line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            line.append(Component.literal(d.names.getOrDefault(m, "?") + (m.equals(team.leader) ? " (leader)" : ""))
                    .withStyle(online ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }
        p.sendSystemMessage(msg("Your team (" + team.members.size() + "/" + MAX_SIZE + "): ", ChatFormatting.GRAY).copy().append(line));
        return 1;
    }

    /** Called when the server stops, so invites from one world don't carry into the next. */
    public static void clear() {
        INVITES.clear();
    }
}
