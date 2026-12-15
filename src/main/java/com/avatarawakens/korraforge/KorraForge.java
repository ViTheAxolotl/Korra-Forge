package com.avatarawakens.korraforge;

import com.avatarawakens.korraforge.core.BendingEvents;
import com.mojang.logging.LogUtils;
import com.avatarawakens.korraforge.rpg.RpgConfig;
import com.avatarawakens.korraforge.rpg.RpgEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Korra Forge: a Forge port of ProjectKorra (https://github.com/ProjectKorra/ProjectKorra),
 * licensed under the Apache License 2.0. See LICENSE-ProjectKorra.txt.
 */
@Mod(KorraForge.MODID)
public class KorraForge {
    public static final String MODID = "korraforge";
    public static final Logger LOGGER = LogUtils.getLogger();

    public KorraForge() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RpgConfig.SPEC, "korraforge-rpg.toml");
        com.avatarawakens.korraforge.core.MoveIcons.init();
        // Bending mobs (1.1.0): entity types, essences and spawn eggs (their items join BendingItem.ITEMS).
        // Temple bosses and their artifacts (1.4.0): their entity types join MobRegistry's, items join BendingItem.ITEMS.
        com.avatarawakens.korraforge.boss.BossRegistry.init(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.artifact.ArtifactItems.init();
        com.avatarawakens.korraforge.core.GuideBookItem.init();
        com.avatarawakens.korraforge.mob.MobRegistry.init(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.spirit.SpiritMobs.init(FMLJavaModLoadingContext.get().getModEventBus());
        // Bending mounts (1.2.0), their armor, and the Korra Forge creative tab.
        com.avatarawakens.korraforge.mount.MountRegistry.init(FMLJavaModLoadingContext.get().getModEventBus());
        // Dungeons (1.3.0): their blocks, and the loot (scrolls, relics, the Spirit Anvil's menu).
        com.avatarawakens.korraforge.dungeon.DungeonBlocks.init(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.worldgen.DungeonStructures.init(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.relic.RelicItems.init(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.core.BendingItem.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        com.avatarawakens.korraforge.net.Network.register();
        MinecraftForge.EVENT_BUS.register(new BendingEvents());
        MinecraftForge.EVENT_BUS.register(new com.avatarawakens.korraforge.core.ItemEvents());
        MinecraftForge.EVENT_BUS.register(new RpgEvents());
        MinecraftForge.EVENT_BUS.register(com.avatarawakens.korraforge.team.Teams.class);
    }
}
