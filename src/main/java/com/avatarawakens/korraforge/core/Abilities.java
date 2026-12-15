package com.avatarawakens.korraforge.core;

import com.avatarawakens.korraforge.ability.air.AirBlast;
import com.avatarawakens.korraforge.ability.air.AirBurst;
import com.avatarawakens.korraforge.ability.air.AirScooter;
import com.avatarawakens.korraforge.ability.air.AirShield;
import com.avatarawakens.korraforge.ability.air.AirSpout;
import com.avatarawakens.korraforge.ability.air.AirSuction;
import com.avatarawakens.korraforge.ability.air.AirSwipe;
import com.avatarawakens.korraforge.ability.air.Suffocate;
import com.avatarawakens.korraforge.ability.air.Tornado;
import com.avatarawakens.korraforge.ability.chi.AcrobatStance;
import com.avatarawakens.korraforge.ability.chi.Movement;
import com.avatarawakens.korraforge.ability.chi.Strikes;
import com.avatarawakens.korraforge.ability.chi.WarriorStance;
import com.avatarawakens.korraforge.ability.earth.Catapult;
import com.avatarawakens.korraforge.ability.earth.Collapse;
import com.avatarawakens.korraforge.ability.earth.EarthArmor;
import com.avatarawakens.korraforge.ability.earth.EarthBlast;
import com.avatarawakens.korraforge.ability.earth.EarthGrab;
import com.avatarawakens.korraforge.ability.earth.EarthSmash;
import com.avatarawakens.korraforge.ability.earth.EarthTunnel;
import com.avatarawakens.korraforge.ability.earth.Extraction;
import com.avatarawakens.korraforge.ability.earth.LavaFlow;
import com.avatarawakens.korraforge.ability.earth.MetalClips;
import com.avatarawakens.korraforge.ability.earth.RaiseEarth;
import com.avatarawakens.korraforge.ability.earth.Shockwave;
import com.avatarawakens.korraforge.ability.earth.Tremorsense;
import com.avatarawakens.korraforge.ability.fire.Blaze;
import com.avatarawakens.korraforge.ability.fire.Combustion;
import com.avatarawakens.korraforge.ability.fire.Lightning;
import com.avatarawakens.korraforge.ability.fire.FireBlast;
import com.avatarawakens.korraforge.ability.fire.FireBurst;
import com.avatarawakens.korraforge.ability.fire.FireJet;
import com.avatarawakens.korraforge.ability.fire.FireShield;
import com.avatarawakens.korraforge.ability.fire.HeatControl;
import com.avatarawakens.korraforge.ability.fire.Illumination;
import com.avatarawakens.korraforge.ability.fire.WallOfFire;
import com.avatarawakens.korraforge.ability.water.Bloodbending;
import com.avatarawakens.korraforge.ability.water.HealingWaters;
import com.avatarawakens.korraforge.ability.water.OctopusForm;
import com.avatarawakens.korraforge.ability.water.ice.FrostBreath;
import com.avatarawakens.korraforge.ability.water.ice.IceBlast;
import com.avatarawakens.korraforge.ability.water.ice.IceSpike;
import com.avatarawakens.korraforge.ability.water.PhaseChange;
import com.avatarawakens.korraforge.ability.water.Surge;
import com.avatarawakens.korraforge.ability.water.Torrent;
import com.avatarawakens.korraforge.ability.water.WaterBubble;
import com.avatarawakens.korraforge.ability.water.WaterManipulation;
import com.avatarawakens.korraforge.ability.water.WaterSpout;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Registry of every ported ability, looked up case-insensitively by name. */
public final class Abilities {
    private static final Map<String, Ability> BY_NAME = new LinkedHashMap<>();

    static {
        // Air
        register(new AirBlast.Def());
        register(new AirBurst.Def());
        register(new AirScooter.Def());
        register(new AirShield.Def());
        register(new AirSpout.Def());
        register(new AirSuction.Def());
        register(new AirSwipe.Def());
        register(new Suffocate.Def());
        register(new Tornado.Def());
        register(new com.avatarawakens.korraforge.ability.air.AirPalm.Def());
        register(new com.avatarawakens.korraforge.ability.air.GaleDarts.Def());
        register(new com.avatarawakens.korraforge.ability.air.Downdraft.Def());
        register(new com.avatarawakens.korraforge.ability.air.AirLantern.Def());
        register(new com.avatarawakens.korraforge.ability.air.CloudStep.Def());
        register(new com.avatarawakens.korraforge.ability.air.Breeze.Def());
        register(new com.avatarawakens.korraforge.ability.air.AirPocket.Def());
        register(new com.avatarawakens.korraforge.ability.air.Soar.Def());
        register(new com.avatarawakens.korraforge.ability.air.DiveBomb.Def());
        register(new com.avatarawakens.korraforge.ability.air.SpiritProjection.Def());
        register(new com.avatarawakens.korraforge.ability.air.CalmingAura.Def());
        // Water
        register(new OctopusForm.Def());
        register(new PhaseChange.Def());
        register(new Surge.Def());
        register(new Torrent.Def());
        register(new WaterBubble.Def());
        register(new WaterManipulation.Def());
        register(new WaterSpout.Def());
        register(new com.avatarawakens.korraforge.ability.water.WaterLash.Def());
        register(new com.avatarawakens.korraforge.ability.water.Undertow.Def());
        register(new com.avatarawakens.korraforge.ability.water.Glowwater.Def());
        register(new com.avatarawakens.korraforge.ability.water.Riptide.Def());
        register(new com.avatarawakens.korraforge.ability.water.GlacierSteps.Def());
        register(new com.avatarawakens.korraforge.ability.water.Irrigate.Def());
        // Water sub-elements
        register(new Bloodbending.Def());
        register(new FrostBreath.Def());
        register(new HealingWaters.Def());
        register(new IceBlast.Def());
        register(new IceSpike.Def());
        register(new com.avatarawakens.korraforge.ability.water.ice.FrostDagger.Def());
        register(new com.avatarawakens.korraforge.ability.water.healing.RestoringMist.Def());
        register(new com.avatarawakens.korraforge.ability.water.healing.Purify.Def());
        register(new com.avatarawakens.korraforge.ability.water.healing.AquaWard.Def());
        register(new com.avatarawakens.korraforge.ability.water.healing.MendingWave.Def());
        register(new com.avatarawakens.korraforge.ability.water.plant.VineWhip.Def());
        register(new com.avatarawakens.korraforge.ability.water.plant.BrambleField.Def());
        register(new com.avatarawakens.korraforge.ability.water.plant.RootSnare.Def());
        register(new com.avatarawakens.korraforge.ability.water.plant.LeafStorm.Def());
        // Earth
        register(new Catapult.Def());
        register(new Collapse.Def());
        register(new EarthArmor.Def());
        register(new EarthBlast.Def());
        register(new EarthGrab.Def());
        register(new EarthSmash.Def());
        register(new EarthTunnel.Def());
        register(new RaiseEarth.Def());
        register(new Shockwave.Def());
        register(new Tremorsense.Def());
        register(new com.avatarawakens.korraforge.ability.earth.RockShard.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Fissure.Def());
        register(new com.avatarawakens.korraforge.ability.earth.StoneFists.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Geode.Def());
        register(new com.avatarawakens.korraforge.ability.earth.EarthSurf.Def());
        register(new com.avatarawakens.korraforge.ability.earth.EarthBridge.Def());
        register(new com.avatarawakens.korraforge.ability.earth.OreSense.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Eruption.Def());
        register(new com.avatarawakens.korraforge.ability.earth.MoltenShot.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Shrapnel.Def());
        register(new com.avatarawakens.korraforge.ability.earth.MetalCable.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Sandstorm.Def());
        register(new com.avatarawakens.korraforge.ability.earth.Quicksand.Def());
        // Earth sub-elements
        register(new Extraction.Def());
        register(new LavaFlow.Def());
        register(new MetalClips.Def());
        // Fire
        register(new Blaze.Def());
        register(new FireBlast.Def());
        register(new FireBurst.Def());
        register(new FireJet.Def());
        register(new FireShield.Def());
        register(new HeatControl.Def());
        register(new Illumination.Def());
        register(new WallOfFire.Def());
        register(new com.avatarawakens.korraforge.ability.fire.FireJab.Def());
        register(new com.avatarawakens.korraforge.ability.fire.Flamethrower.Def());
        register(new com.avatarawakens.korraforge.ability.fire.EmberTrap.Def());
        register(new com.avatarawakens.korraforge.ability.fire.Flare.Def());
        register(new com.avatarawakens.korraforge.ability.fire.FlameHop.Def());
        register(new com.avatarawakens.korraforge.ability.fire.Kiln.Def());
        register(new com.avatarawakens.korraforge.ability.fire.Evaporate.Def());
        register(new com.avatarawakens.korraforge.ability.fire.StormCall.Def());
        register(new com.avatarawakens.korraforge.ability.fire.StaticCharge.Def());
        register(new com.avatarawakens.korraforge.ability.fire.ChainReaction.Def());
        register(new com.avatarawakens.korraforge.ability.fire.BlastJump.Def());
        register(new com.avatarawakens.korraforge.ability.fire.AzureWave.Def());
        register(new com.avatarawakens.korraforge.ability.fire.BlueComet.Def());
        // Fire sub-elements
        register(new Combustion.Def());
        register(new Lightning.Def());
        // Dual (2.12.0): moves that mix two elements
        register(new com.avatarawakens.korraforge.ability.dual.MudSling.Def());
        register(new com.avatarawakens.korraforge.ability.dual.Mire.Def());
        register(new com.avatarawakens.korraforge.ability.dual.SteamBurst.Def());
        register(new com.avatarawakens.korraforge.ability.dual.ScaldingCloud.Def());
        register(new com.avatarawakens.korraforge.ability.dual.FogBank.Def());
        register(new com.avatarawakens.korraforge.ability.dual.WeatherControl.Def());
        register(new com.avatarawakens.korraforge.ability.dual.ClayTrap.Def());
        register(new com.avatarawakens.korraforge.ability.dual.BrickArmor.Def());
        register(new com.avatarawakens.korraforge.ability.dual.EarthenScream.Def());
        register(new com.avatarawakens.korraforge.ability.dual.TremorTaunt.Def());
        register(new com.avatarawakens.korraforge.ability.dual.SmokeBomb.Def());
        register(new com.avatarawakens.korraforge.ability.dual.SmokeStep.Def());
        // Chi
        register(new AcrobatStance.Def());
        register(new Movement.HighJump());
        register(new Strikes.Paralyze());
        register(new Strikes.QuickStrike());
        register(new Strikes.RapidPunch());
        register(new Movement.Smokescreen());
        register(new Strikes.SwiftKick());
        register(new WarriorStance.Def());
        register(new com.avatarawakens.korraforge.ability.chi.Stiletto.Def());
        register(new com.avatarawakens.korraforge.ability.chi.LegSweep.Def());
        register(new com.avatarawakens.korraforge.ability.chi.Counter.Def());
        register(new com.avatarawakens.korraforge.ability.chi.Glowstick.Def());
        register(new com.avatarawakens.korraforge.ability.chi.Grapple.Def());
        register(new com.avatarawakens.korraforge.ability.chi.WallClimb.Def());
        register(new com.avatarawakens.korraforge.ability.chi.Meditate.Def());
    }

    private Abilities() {}

    private static void register(Ability a) {
        BY_NAME.put(a.name.toLowerCase(Locale.ROOT), a);
    }

    public static Ability get(String name) {
        return name == null ? null : BY_NAME.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * The ability a cooldown or instance key belongs to: the exact name, or the longest ability name the key
     * starts with (e.g. "IceSpikeField" belongs to IceSpike). Null if none.
     */
    public static Ability forKey(String key) {
        if (key == null) return null;
        Ability exact = get(key);
        if (exact != null) return exact;
        String k = key.toLowerCase(Locale.ROOT);
        Ability best = null;
        for (Map.Entry<String, Ability> e : BY_NAME.entrySet()) {
            if (k.startsWith(e.getKey()) && (best == null || e.getKey().length() > best.name.length())) best = e.getValue();
        }
        return best;
    }

    public static Collection<Ability> all() {
        return BY_NAME.values();
    }

    /** Every ability of an element, base abilities first and then each sub-element's. */
    public static List<Ability> byElement(Element e) {
        List<Ability> out = new ArrayList<>();
        for (Ability a : BY_NAME.values()) if (a.element == e && a.subElement == null) out.add(a);
        for (SubElement s : SubElement.of(e)) out.addAll(bySubElement(s));
        return out;
    }

    public static List<Ability> bySubElement(SubElement s) {
        List<Ability> out = new ArrayList<>();
        for (Ability a : BY_NAME.values()) if (a.subElement == s) out.add(a);
        return out;
    }
}
