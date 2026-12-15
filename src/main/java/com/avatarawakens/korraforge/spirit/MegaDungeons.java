package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.dungeon.Theme;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The four mega dungeons of the Spirit Realm (2.5.0, tidied in 2.5.1). There is exactly one of each, at a fixed place 800 blocks from
 * the Arrival Stone: north (air), west (water), south (earth) and east (fire), each with its way in turned toward the
 * Arrival Stone. A dungeon is too big for one structure piece, so it is made of tiles (structures/mega/<element>/,
 * listed with their offsets in index.json, written by dungeons/gen_mega2.py). The first time a player comes near its
 * place, the ground there is measured and the tiles are set down, two a tick, into the terrain:
 * <ul>
 * <li>"sunk" (water, earth): below the lowest ground over the whole footprint, so all of it is buried;</li>
 * <li>"fort" (fire): at the typical ground height of the footprint, which is first levelled (hills and trees cut away,
 *     hollows filled in) so it sits on the ground instead of hanging from a slope;</li>
 * <li>"sky" (air): at the typical ground height, floating.</li>
 * </ul>
 * Natural spawns are kept out of every dungeon's footprint ({@link #inside}).
 * Anything knocked loose while it's built (seeds, flowers) is cleared away afterwards.
 */
@Mod.EventBusSubscriber(modid = KorraForge.MODID)
public final class MegaDungeons {
    public static final int DISTANCE = 800;
    /** A player this close to a dungeon's place has it built. */
    private static final int BUILD_RANGE = 128;
    private static final int BUDGET_PER_TICK = 2;
    /** The dungeons' size before they are turned (dungeons/gen_mega2.py: W and L). */
    private static final int SIZE_W = 81, SIZE_L = 192;
    private static final int APRON = 5;

    public record Site(Theme theme, String name, int x, int z, Rotation rotation) {
        String folder() {
            return "mega/" + theme.getSerializedName();
        }
    }

    // The dungeons are made with their way in at the south (+z); each is turned so it faces the Arrival Stone.
    public static final Site[] SITES = {
            new Site(Theme.AIR, "The Hanging Monastery", 0, -DISTANCE, Rotation.NONE),
            new Site(Theme.WATER, "The Drowned Moon Court", -DISTANCE, 0, Rotation.COUNTERCLOCKWISE_90),
            new Site(Theme.EARTH, "The Buried Colossus", 0, DISTANCE, Rotation.CLOCKWISE_180),
            new Site(Theme.FIRE, "The Sunforge Citadel", DISTANCE, 0, Rotation.CLOCKWISE_90),
    };

    /** A dungeon being set down, a few tiles a tick. */
    private record Step(Runnable run, int cost) {}

    private record Job(Site site, Deque<Step> steps, AABB box, BlockPos ground) {}

    private static final List<Job> JOBS = new ArrayList<>();

    private MegaDungeons() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        ServerLevel realm = server.getLevel(SpiritRealm.DIMENSION);
        if (realm == null) return;
        // carry on with anything being built
        if (!JOBS.isEmpty()) {
            Job job = JOBS.get(0);
            int budget = BUDGET_PER_TICK;
            while (budget > 0 && !job.steps().isEmpty()) {
                Step step = job.steps().poll();
                step.run().run();
                budget -= step.cost();
            }
            if (job.steps().isEmpty()) {
                JOBS.remove(0);
                finish(realm, job);
            }
            return;
        }
        if (server.getTickCount() % 40 != 0 || realm.players().isEmpty()) return;
        Data data = data(realm);
        for (Site site : SITES) {
            if (data.built.containsKey(site.theme())) continue;
            for (ServerPlayer p : realm.players()) {
                double dx = p.getX() - site.x(), dz = p.getZ() - site.z();
                if (dx * dx + dz * dz > BUILD_RANGE * BUILD_RANGE) continue;
                start(realm, site, data);
                return;
            }
        }
    }

    // ---- building ----

    private static JsonObject index(MinecraftServer server, Site site) {
        ResourceLocation id = new ResourceLocation(KorraForge.MODID, "structures/" + site.folder() + "/index.json");
        Optional<Resource> res = server.getResourceManager().getResource(id);
        if (res.isEmpty()) return null;
        try (Reader r = res.get().openAsReader()) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            KorraForge.LOGGER.error("[Korra Forge] Couldn't read {}", id, e);
            return null;
        }
    }

    private static void start(ServerLevel realm, Site site, Data data) {
        JsonObject index = index(realm.getServer(), site);
        if (index == null) {
            KorraForge.LOGGER.error("[Korra Forge] Missing mega dungeon {}", site.folder());
            data.built.put(site.theme(), BlockPos.ZERO);   // don't try again every two seconds
            data.setDirty();
            return;
        }
        JsonArray size = index.getAsJsonArray("size");
        int w = size.get(0).getAsInt(), h = size.get(1).getAsInt(), l = size.get(2).getAsInt();
        int groundLayer = index.get("ground").getAsInt();
        String mode = index.get("mode").getAsString();
        Rotation rot = site.rotation();
        // where the whole dungeon goes once turned: its corner blocks, turned, give its box
        BlockPos a = new BlockPos(0, 0, 0).rotate(rot), b = new BlockPos(w - 1, 0, l - 1).rotate(rot);
        int rotMinX = Math.min(a.getX(), b.getX()), rotMinZ = Math.min(a.getZ(), b.getZ());
        int sizeX = Math.abs(a.getX() - b.getX()) + 1, sizeZ = Math.abs(a.getZ() - b.getZ()) + 1;
        int minX = site.x() - sizeX / 2, minZ = site.z() - sizeZ / 2;
        // have the ground there generated, then measure it
        for (int cx = minX >> 4; cx <= (minX + sizeX) >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= (minZ + sizeZ) >> 4; cz++) realm.getChunk(cx, cz);
        }
        List<Integer> heights = new ArrayList<>();
        for (int x = minX; x < minX + sizeX; x += 6) {
            for (int z = minZ; z < minZ + sizeZ; z += 6) {
                Heightmap.Types type = mode.equals("sunk") ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
                heights.add(realm.getHeight(type, x, z));
            }
        }
        Collections.sort(heights);
        int surface = mode.equals("sunk") ? heights.get(0) : heights.get(heights.size() / 2);
        int minY = Math.max(realm.getMinBuildHeight() + 2, Math.min(surface - groundLayer, realm.getMaxBuildHeight() - h - 2));
        Deque<Step> steps = new ArrayDeque<>();
        if (mode.equals("fort")) level(realm, steps, minX - APRON, minZ - APRON, minX + sizeX + APRON, minZ + sizeZ + APRON, minY + groundLayer);
        for (JsonElement el : index.getAsJsonArray("tiles")) {
            JsonObject t = el.getAsJsonObject();
            ResourceLocation id = new ResourceLocation(t.get("name").getAsString());
            int tx = t.get("x").getAsInt(), tz = t.get("z").getAsInt(), tw = t.get("w").getAsInt(), tl = t.get("l").getAsInt();
            BlockPos c1 = new BlockPos(tx, 0, tz).rotate(rot), c2 = new BlockPos(tx + tw - 1, 0, tz + tl - 1).rotate(rot);
            BlockPos corner = new BlockPos(minX + Math.min(c1.getX(), c2.getX()) - rotMinX, minY, minZ + Math.min(c1.getZ(), c2.getZ()) - rotMinZ);
            steps.add(new Step(() -> place(realm, id, corner, rot), 1));
        }
        AABB box = new AABB(minX - 4, minY - 4, minZ - 4, minX + sizeX + 4, minY + h + 8, minZ + sizeZ + 4);
        // mark it now, so it is never started twice
        BlockPos ground = new BlockPos(site.x(), minY + groundLayer, site.z());
        data.built.put(site.theme(), ground);
        data.setDirty();
        JOBS.add(new Job(site, steps, box, ground));
        KorraForge.LOGGER.info("[Korra Forge] Building {} at {} {} {} ({} tiles)", site.name(), site.x(), ground.getY(), site.z(), steps.size());
    }

    /**
     * Levels the ground for a dungeon that sits on it: everything above {@code groundY} is cut away (hills, trees) and
     * every hollow below it is filled in with blackstone, so the court has solid ground under all of it. Done in
     * 16 x 16 squares, one or two a tick.
     */
    private static void level(ServerLevel realm, Deque<Step> steps, int x0, int z0, int x1, int z1, int groundY) {
        for (int sx = x0; sx < x1; sx += 16) {
            for (int sz = z0; sz < z1; sz += 16) {
                int ax = sx, az = sz, bx = Math.min(sx + 16, x1), bz = Math.min(sz + 16, z1);
                steps.add(new Step(() -> levelSquare(realm, ax, az, bx, bz, groundY), 2));
            }
        }
    }

    private static boolean softGround(BlockState state) {
        return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS);
    }

    private static void levelSquare(ServerLevel realm, int x0, int z0, int x1, int z1, int groundY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState fill = Blocks.BLACKSTONE.defaultBlockState();
        for (int x = x0; x < x1; x++) {
            for (int z = z0; z < z1; z++) {
                int top = realm.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top - 1; y >= groundY; y--) {
                    pos.set(x, y, z);
                    if (!realm.getBlockState(pos).isAir()) realm.setBlock(pos, air, 2 | 16);
                }
                for (int y = groundY - 1; y > groundY - 48 && y > realm.getMinBuildHeight(); y--) {
                    pos.set(x, y, z);
                    if (!softGround(realm.getBlockState(pos))) break;
                    realm.setBlock(pos, fill, 2 | 16);
                }
            }
        }
    }

    /**
     * True if the position is inside (or just outside) one of the mega dungeons' footprints, in the Spirit Realm.
     * Natural spawns are not allowed there, so the halls stay as empty as they were built: only the guards and the
     * Echo are in them.
     */
    public static boolean inside(Level level, BlockPos pos) {
        if (!level.dimension().equals(SpiritRealm.DIMENSION)) return false;
        for (Site site : SITES) {
            boolean turned = site.rotation() == Rotation.CLOCKWISE_90 || site.rotation() == Rotation.COUNTERCLOCKWISE_90;
            int halfX = (turned ? SIZE_L : SIZE_W) / 2 + APRON + 3, halfZ = (turned ? SIZE_W : SIZE_L) / 2 + APRON + 3;
            if (Math.abs(pos.getX() - site.x()) <= halfX && Math.abs(pos.getZ() - site.z()) <= halfZ) return true;
        }
        return false;
    }

    private static void place(ServerLevel realm, ResourceLocation id, BlockPos corner, Rotation rot) {
        Optional<StructureTemplate> found = realm.getStructureManager().get(id);
        if (found.isEmpty()) {
            KorraForge.LOGGER.error("[Korra Forge] Missing mega dungeon tile {}", id);
            return;
        }
        StructureTemplate template = found.get();
        BlockPos origin = template.getZeroPositionWithTransform(corner, Mirror.NONE, rot);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE)
                .setIgnoreEntities(false).setKeepLiquids(false);
        template.placeInWorld(realm, origin, origin, settings, realm.getRandom(), 2);
    }

    private static void finish(ServerLevel realm, Job job) {
        // seeds, flowers and the like that came loose while it was set down
        for (ItemEntity item : realm.getEntitiesOfClass(ItemEntity.class, job.box())) item.discard();
        KorraForge.LOGGER.info("[Korra Forge] Built {}", job.site().name());
    }

    /** Where a dungeon was built (its middle, at ground level), or null if nobody has been near it yet. */
    public static BlockPos builtAt(ServerLevel realm, Theme theme) {
        BlockPos p = data(realm).built.get(theme);
        return p == null || p.equals(BlockPos.ZERO) ? null : p;
    }

    private static Data data(ServerLevel realm) {
        // "_v2": dungeons recorded by 2.4.x (the old, single-piece ones) don't stop the new ones being built.
        return realm.getDataStorage().computeIfAbsent(Data::load, Data::new, "korraforge_megas_v2");
    }

    static final class Data extends SavedData {
        final Map<Theme, BlockPos> built = new EnumMap<>(Theme.class);

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (Theme t : Theme.values()) if (tag.contains(t.getSerializedName())) d.built.put(t, BlockPos.of(tag.getLong(t.getSerializedName())));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            built.forEach((t, p) -> tag.putLong(t.getSerializedName(), p.asLong()));
            return tag;
        }
    }
}
