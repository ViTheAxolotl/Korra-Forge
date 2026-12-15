package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.core.Element;

/** The special relics: one Ring, Bracelet, Belt and Charm per element. Anyone can wear them. */
public enum SpecialRelic {
    RING_OF_THE_DEEP("ring_of_the_deep", Element.WATER, "ring", "Water Breathing."),
    CURRENT_BRACELET("current_bracelet", Element.WATER, "bracelet", "Swim fast (Dolphin's Grace)."),
    RAIN_SASH("rain_sash", Element.WATER, "belt", "Heals you slowly while you're in water or rain."),
    MOON_CHARM("moon_charm", Element.WATER, "charm", "Waterbending does +15% damage at night, +25% on a full moon."),
    RING_OF_EMBERS("ring_of_embers", Element.FIRE, "ring", "Fire Resistance."),
    SUN_BRACELET("sun_bracelet", Element.FIRE, "bracelet", "Firebending does +15% damage in the daytime."),
    HEARTH_BELT("hearth_belt", Element.FIRE, "belt", "You never freeze, and hunger drains half as fast."),
    PHOENIX_CHARM("phoenix_charm", Element.FIRE, "charm", "Cheats death once: back at 4 hearts in a burst of fire. Recharges in 10 minutes."),
    RING_OF_STONE("ring_of_stone", Element.EARTH, "ring", "Resistance I while you stand on earth (dirt, stone, sand...)."),
    MINERS_BRACELET("miners_bracelet", Element.EARTH, "bracelet", "Haste I."),
    DEEPSIGHT_BELT("deepsight_belt", Element.EARTH, "belt", "Night Vision."),
    TREMOR_CHARM("tremor_charm", Element.EARTH, "charm", "While you stand on the ground, hostile mobs within 16 blocks glow through walls."),
    FEATHER_RING("feather_ring", Element.AIR, "ring", "No fall damage."),
    GALE_BRACELET("gale_bracelet", Element.AIR, "bracelet", "Speed I."),
    CLOUD_BELT("cloud_belt", Element.AIR, "belt", "Jump Boost I."),
    SKY_CHARM("sky_charm", Element.AIR, "charm", "Double jump: press jump again in mid-air.");

    public final String id;
    public final Element element;
    /** Its Curios slot. */
    public final String slot;
    public final String power;

    SpecialRelic(String id, Element element, String slot, String power) {
        this.id = id;
        this.element = element;
        this.slot = slot;
        this.power = power;
    }
}
