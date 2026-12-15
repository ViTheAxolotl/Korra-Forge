package com.avatarawakens.korraforge.rpg;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Ability;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * ProjectKorraRPG's world events: Full Moon, Sozin's Comet, eclipses, Harmonic Convergence and the Blood Moon.
 * Events start at sunrise or sunset on days that are a multiple of their frequency, show a boss bar while they last,
 * and multiply (or, with modifier 0, stop) the affected bending. They don't happen in the Nether or the End.
 */
public final class WorldEvents {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, WorldEvent> EVENTS = new LinkedHashMap<>();

    /** Per dimension: running events with their boss bars. */
    private static final Map<ResourceKey<Level>, Map<WorldEvent, ServerBossEvent>> ACTIVE = new HashMap<>();
    /** Per dimension: events an admin asked to skip next time. */
    private static final Map<ResourceKey<Level>, Set<WorldEvent>> SKIP = new HashMap<>();
    /** Per dimension: whether it was last day or night, so sunrise/sunset fire once. */
    private static final Map<ResourceKey<Level>, WorldEvent.Time> PHASE = new HashMap<>();

    private WorldEvents() {}

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve("korraforge").resolve("worldevents");
    }

    /** Load (and on first run, write) the event files. */
    public static void load() {
        EVENTS.clear();
        Path dir = folder();
        try {
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                for (JsonObject o : WorldEvent.defaults()) {
                    try (Writer w = Files.newBufferedWriter(dir.resolve(o.get("name").getAsString().toLowerCase(Locale.ROOT) + ".json"), StandardCharsets.UTF_8)) {
                        GSON.toJson(o, w);
                    }
                }
            }
            try (Stream<Path> files = Files.list(dir)) {
                List<Path> jsons = files.filter(p -> p.toString().endsWith(".json")).sorted().toList();
                for (Path f : jsons) {
                    try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                        WorldEvent e = WorldEvent.fromJson(GSON.fromJson(r, JsonObject.class));
                        EVENTS.put(e.name.toLowerCase(Locale.ROOT), e);
                    } catch (Exception ex) {
                        KorraForge.LOGGER.error("World event {} won't be loaded until it's fixed: {}", f.getFileName(), ex.getMessage());
                    }
                }
            }
        } catch (IOException ex) {
            KorraForge.LOGGER.error("Couldn't read world events from {}", dir, ex);
        }
        KorraForge.LOGGER.info("Loaded {} world events", EVENTS.size());
    }

    public static Collection<WorldEvent> all() {
        return EVENTS.values();
    }

    public static WorldEvent get(String nameOrAlias) {
        if (nameOrAlias == null) return null;
        WorldEvent e = EVENTS.get(nameOrAlias.toLowerCase(Locale.ROOT));
        if (e != null) return e;
        for (WorldEvent w : EVENTS.values()) if (w.matches(nameOrAlias)) return w;
        return null;
    }

    static boolean eventsAllowed(ServerLevel level) {
        return level.dimension() != Level.NETHER && level.dimension() != Level.END;
    }

    public static List<WorldEvent> happening(ServerLevel level) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        return m == null ? List.of() : new ArrayList<>(m.keySet());
    }

    public static boolean isHappening(ServerLevel level, WorldEvent e) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        return m != null && m.containsKey(e);
    }

    // ---- effect on bending ----

    /** Combined multiplier of every running event on this attribute of the ability. */
    public static double factor(ServerLevel level, Ability ability, String attribute) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return 1.0;
        double f = 1.0;
        for (WorldEvent e : m.keySet()) {
            if (e.modifier <= 0 || !e.affects(ability)) continue;
            for (String entry : e.attributes) {
                String[] split = entry.split("::");
                if (split.length < 2 || !split[0].equalsIgnoreCase(attribute)) continue;
                if (split[1].equalsIgnoreCase("DIVISION")) f /= e.modifier;
                else if (split[1].equalsIgnoreCase("MULTIPLICATION")) f *= e.modifier;
                else if (split[1].equalsIgnoreCase("ADDITION")) f *= 1.0 + e.modifier;
            }
        }
        return f;
    }

    /** True if a running event (modifier 0, like an eclipse) stops this ability from being used. */
    public static boolean blocks(ServerLevel level, Ability ability) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty() || ability == null) return false;
        for (WorldEvent e : m.keySet()) if (e.modifier <= 0 && e.affects(ability)) return true;
        return false;
    }

    // ---- running events ----

    /** Called every server tick. */
    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (!eventsAllowed(level)) continue;
            long time = level.getDayTime() % 24000L;
            WorldEvent.Time phase = PHASE.get(level.dimension());
            if (time >= 23500L) {
                if (phase != WorldEvent.Time.DAY) {
                    PHASE.put(level.dimension(), WorldEvent.Time.DAY);
                    if (phase != null) sunrise(level);
                }
            } else if (time >= 11500L && time <= 12000L) {
                if (phase != WorldEvent.Time.NIGHT) {
                    PHASE.put(level.dimension(), WorldEvent.Time.NIGHT);
                    if (phase != null) sunset(level);
                }
            } else if (phase == WorldEvent.Time.NIGHT && time < 11500L) {
                // 2.18.3: the clock jumped past sunrise (sleeping, /time set): count it as sunrise, so nothing is stuck.
                PHASE.put(level.dimension(), WorldEvent.Time.DAY);
                sunrise(level);
            } else if (phase == WorldEvent.Time.DAY && time > 12000L && time < 23500L) {
                PHASE.put(level.dimension(), WorldEvent.Time.NIGHT);
                sunset(level);
            } else if (phase == null) {
                // First tick after start-up: remember whether it's day or night without firing anything.
                PHASE.put(level.dimension(), time < 12000L ? WorldEvent.Time.DAY : WorldEvent.Time.NIGHT);
            }
            if (level.getGameTime() % 20 == 0) updateBars(level);
        }
    }

    private static long day(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    private static void sunrise(ServerLevel level) {
        for (WorldEvent e : EVENTS.values()) {
            if (e.time == WorldEvent.Time.BOTH && isHappening(level, e)) {
                end(level, e, false);
            } else if (e.time == WorldEvent.Time.DAY || e.time == WorldEvent.Time.BOTH) {
                if (day(level) % e.frequency == 0) naturalStart(level, e);
            } else if (isHappening(level, e)) {
                end(level, e, false);
            }
        }
    }

    private static void sunset(ServerLevel level) {
        for (WorldEvent e : EVENTS.values()) {
            if (e.time == WorldEvent.Time.NIGHT) {
                if (day(level) % e.frequency == 0) naturalStart(level, e);
            } else if (e.time == WorldEvent.Time.DAY && isHappening(level, e)) {
                end(level, e, false);
            }
        }
    }

    private static void naturalStart(ServerLevel level, WorldEvent e) {
        Set<WorldEvent> skip = SKIP.get(level.dimension());
        if (skip != null && skip.remove(e)) {
            KorraForge.LOGGER.info("Skipped world event {} in {}", e.name, level.dimension().location());
            return;
        }
        start(level, e);
    }

    /** Start an event. Events on its blacklist end; it won't start if a running event blacklists it. */
    public static boolean start(ServerLevel level, WorldEvent e) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.computeIfAbsent(level.dimension(), k -> new LinkedHashMap<>());
        if (m.containsKey(e)) return false;
        for (WorldEvent running : new ArrayList<>(m.keySet())) {
            if (containsIgnoreCase(running.blacklist, e.name)) return false;
        }
        for (WorldEvent running : new ArrayList<>(m.keySet())) {
            if (containsIgnoreCase(e.blacklist, running.name)) end(level, running, true);
        }
        ServerBossEvent bar = new ServerBossEvent(Component.literal(e.name).withStyle(e.textColor, net.minecraft.ChatFormatting.BOLD),
                e.barColor, BossEvent.BossBarOverlay.PROGRESS);
        bar.setDarkenScreen(e.darkenSky);
        bar.setCreateWorldFog(e.createFog);
        m.put(e, bar);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal(e.startMessage).withStyle(e.textColor));
            bar.addPlayer(p);
        }
        updateBars(level);
        return true;
    }

    /**
     * Start an event by command. Like ProjectKorraRPG, this moves the clock to the event's time of day (sunset for a
     * night event, sunrise for a day event) so it ends naturally; unlike it, it doesn't fast-forward days.
     */
    public static boolean startByCommand(ServerLevel level, WorldEvent e) {
        if (isHappening(level, e)) return false;
        long time = level.getDayTime() % 24000L;
        boolean night = time >= 12000L;
        if (e.time == WorldEvent.Time.NIGHT && !night) {
            level.setDayTime(level.getDayTime() + (12000L - time));
            PHASE.put(level.dimension(), WorldEvent.Time.NIGHT);
        } else if (e.time == WorldEvent.Time.DAY && night) {
            level.setDayTime(level.getDayTime() + (24000L - time));
            PHASE.put(level.dimension(), WorldEvent.Time.DAY);
        }
        return start(level, e);
    }

    public static boolean end(ServerLevel level, WorldEvent e, boolean overpowered) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        if (m == null) return false;
        ServerBossEvent bar = m.remove(e);
        if (bar == null) return false;
        bar.removeAllPlayers();
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal(overpowered ? e.name + " was overpowered by another event!" : e.endMessage).withStyle(e.textColor));
        }
        return true;
    }

    public static void endAll(ServerLevel level) {
        for (WorldEvent e : happening(level)) end(level, e, false);
    }

    public static boolean setSkipping(ServerLevel level, WorldEvent e, boolean skip) {
        Set<WorldEvent> s = SKIP.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>());
        return skip ? s.add(e) : s.remove(e);
    }

    /** Keep boss bars on exactly the players in each dimension, and show how much of the event is left. */
    private static void updateBars(ServerLevel level) {
        Map<WorldEvent, ServerBossEvent> m = ACTIVE.get(level.dimension());
        if (m == null) return;
        long time = level.getDayTime() % 24000L;
        for (Map.Entry<WorldEvent, ServerBossEvent> en : m.entrySet()) {
            ServerBossEvent bar = en.getValue();
            for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) if (p.level() != level || p.hasDisconnected()) bar.removePlayer(p);
            for (ServerPlayer p : level.players()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            // Fraction left: day events run sunrise -> sunset, night events sunset -> sunrise, BOTH a full day from sunrise.
            float left = switch (en.getKey().time) {
                case DAY -> 1f - (float) ((time + 500L) % 24000L) / 12500f;
                case NIGHT -> 1f - (float) (time - 11500L) / 12000f;
                case BOTH -> 1f - (float) ((time + 500L) % 24000L) / 24000f;
            };
            bar.setProgress(Math.max(0f, Math.min(1f, left)));
        }
    }

    /** Take a logged-out player off every boss bar. */
    public static void forget(ServerPlayer player) {
        for (Map<WorldEvent, ServerBossEvent> m : ACTIVE.values()) for (ServerBossEvent bar : m.values()) bar.removePlayer(player);
    }

    public static void clear() {
        for (Map<WorldEvent, ServerBossEvent> m : ACTIVE.values()) for (ServerBossEvent bar : m.values()) bar.removeAllPlayers();
        ACTIVE.clear();
        SKIP.clear();
        PHASE.clear();
    }

    private static boolean containsIgnoreCase(List<String> list, String s) {
        for (String x : list) if (x.equalsIgnoreCase(s)) return true;
        return false;
    }
}
