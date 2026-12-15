package com.avatarawakens.korraforge.relic;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Worn relics: what a player is wearing (Curios slots, if Curios is installed, plus the offhand), the boosts from
 * relic necklaces, and the powers of the special relics.
 */
public final class Relics {
    private Relics() {}

    // ---- what's worn ----

    private record Worn(int tick, List<ItemStack> stacks) {}

    private static final Map<LivingEntity, Worn> CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean curiosBroken;
    private static Method newGetInventory, newGetEquipped, oldGetHelper, oldGetEquipped;

    /** Everything worn in Curios slots plus the offhand item (looked up once per tick per entity). */
    public static List<ItemStack> worn(LivingEntity e) {
        Worn w = CACHE.get(e);
        if (w != null && w.tick == e.tickCount) return w.stacks;
        List<ItemStack> out = new ArrayList<>();
        ItemStack off = e.getOffhandItem();
        if (!off.isEmpty()) out.add(off);
        curios(e, out);
        CACHE.put(e, new Worn(e.tickCount, out));
        return out;
    }

    /** Only what's in Curios slots (no offhand). */
    public static List<ItemStack> inCurios(LivingEntity e) {
        List<ItemStack> out = new ArrayList<>();
        curios(e, out);
        return out;
    }

    /** Read Curios without depending on it at compile time (works with Curios 5.x; no Curios = nothing extra). */
    private static void curios(LivingEntity e, List<ItemStack> out) {
        if (curiosBroken || !ModList.get().isLoaded("curios")) return;
        try {
            if (newGetInventory == null && oldGetHelper == null) {
                Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                try {
                    newGetInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
                    newGetEquipped = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                            .getMethod("getEquippedCurios");
                } catch (NoSuchMethodException old) {
                    oldGetHelper = api.getMethod("getCuriosHelper");
                    oldGetEquipped = Class.forName("top.theillusivec4.curios.api.type.util.ICuriosHelper")
                            .getMethod("getEquippedCurios", LivingEntity.class);
                }
            }
            IItemHandler items = null;
            if (newGetInventory != null) {
                Optional<?> handler = ((LazyOptional<?>) newGetInventory.invoke(null, e)).resolve();
                if (handler.isPresent()) items = (IItemHandler) newGetEquipped.invoke(handler.get());
            } else {
                Object helper = oldGetHelper.invoke(null);
                Optional<?> handler = ((LazyOptional<?>) oldGetEquipped.invoke(helper, e)).resolve();
                if (handler.isPresent()) items = (IItemHandler) handler.get();
            }
            if (items == null) return;
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Throwable t) {
            curiosBroken = true;
            KorraForge.LOGGER.warn("Korra Forge couldn't read Curios slots; relics will only work from the offhand.", t);
        }
    }

    public static ItemStack wearing(LivingEntity e, SpecialRelic kind) {
        for (ItemStack s : worn(e)) if (s.getItem() instanceof SpecialRelicItem && SpecialRelicItem.hasPower(s, kind)) return s;
        return ItemStack.EMPTY;
    }

    /** 2.16.2: the highest tier of this power among the relics worn (0 = none). */
    public static int level(LivingEntity e, SpecialRelic kind) {
        int best = 0;
        for (ItemStack s : worn(e)) if (s.getItem() instanceof SpecialRelicItem) best = Math.max(best, SpecialRelicItem.level(s, kind));
        return best;
    }

    public static boolean has(LivingEntity e, SpecialRelic kind) {
        return !wearing(e, kind).isEmpty();
    }

    // ---- necklace boosts ----

    /** The best amount of each aspect from the necklaces of this element that the player wears. */
    public static Map<SkillTree.Boost, Double> aspects(LivingEntity e, Element element) {
        Map<SkillTree.Boost, Double> best = new EnumMap<>(SkillTree.Boost.class);
        for (ItemStack s : worn(e)) {
            if (!(s.getItem() instanceof NecklaceItem n)) continue;
            // 2.18.1: every aspect boosts all of your bending, whatever element it came from
            for (NecklaceItem.Aspect a : NecklaceItem.allAspects(s)) best.merge(a.boost(), n.amount(a.boost()), Math::max);
        }
        return best;
    }

    /** Multiplier from worn relics for one attribute of a player's move (necklaces, Moon Charm, Sun Bracelet). */
    public static double factor(ServerPlayer player, BendingPlayer bp, Ability ability, String attribute) {
        if (player == null || bp == null || ability == null) return 1.0;
        Element el = ability.element;
        double f = 1.0;
        if (bp.hasElement(el)) {
            Map<SkillTree.Boost, Double> a = aspects(player, el);
            if (!a.isEmpty()) {
                boolean healing = SkillTree.HEALING_MOVES.contains(ability.name.toLowerCase(Locale.ROOT));
                f *= switch (attribute) {
                    case "Damage" -> 1 + a.getOrDefault(SkillTree.Boost.DAMAGE, 0.0)
                            + (healing ? a.getOrDefault(SkillTree.Boost.HEALING, 0.0) : 0);
                    case "Cooldown" -> 1 - a.getOrDefault(SkillTree.Boost.COOLDOWN, 0.0);
                    case "ChargeTime" -> 1 - a.getOrDefault(SkillTree.Boost.CHARGE, 0.0);
                    case "Range" -> 1 + a.getOrDefault(SkillTree.Boost.RANGE, 0.0);
                    case "Radius", "Height", "Width" -> 1 + a.getOrDefault(SkillTree.Boost.RADIUS, 0.0);
                    case "Duration" -> 1 + a.getOrDefault(SkillTree.Boost.DURATION, 0.0) + a.getOrDefault(SkillTree.Boost.CONTROL, 0.0);
                    case "Speed" -> 1 + a.getOrDefault(SkillTree.Boost.SPEED, 0.0);
                    case "Knockback" -> 1 + a.getOrDefault(SkillTree.Boost.KNOCKBACK, 0.0);
                    default -> 1.0;
                };
            }
        }
        if (attribute.equals("Damage")) {
            ServerLevel level = player.serverLevel();
            int moon = level(player, SpecialRelic.MOON_CHARM), sun = level(player, SpecialRelic.SUN_BRACELET);
            if (el == Element.WATER && level.isNight() && moon > 0) f *= 1 + moon * (level.getMoonPhase() == 0 ? 0.25 : 0.15);
            if (el == Element.FIRE && level.isDay() && sun > 0) f *= 1 + 0.15 * sun;
        }
        return f;
    }

    /** Extra blocks of water reach from Tide Pearls with the Water Reach aspect. */
    public static int waterReach(ServerPlayer player) {
        return (int) Math.round(aspects(player, Element.WATER).getOrDefault(SkillTree.Boost.REACH, 0.0));
    }

    // ---- special relic powers ----

    private static final Map<Player, Float> LAST_EXHAUSTION = new WeakHashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || !p.isAlive()) return;
        List<ItemStack> worn = worn(p);
        boolean any = false;
        for (ItemStack s : worn) if (s.getItem() instanceof SpecialRelicItem) { any = true; break; }
        if (!any) { LAST_EXHAUSTION.remove(p); return; }

        // Hearth Belt, every tick: never freezes, and hunger drains at half speed.
        int hearth = level(p, SpecialRelic.HEARTH_BELT);
        if (hearth > 0) {
            p.setTicksFrozen(0);
            float now = p.getFoodData().getExhaustionLevel();
            Float last = LAST_EXHAUSTION.get(p);
            if (last != null && now > last) {
                p.getFoodData().addExhaustion(-(now - last) * hearth / (hearth + 1f));
                now = p.getFoodData().getExhaustionLevel();
            }
            LAST_EXHAUSTION.put(p, now);
        }
        if (p.tickCount % 20 != 0) return;
        boolean onEarth = Util.isEarthGround(p.level().getBlockState(p.blockPosition().below()));
        for (SpecialRelic power : SpecialRelic.values()) {
            int tier = level(p, power);
            if (tier == 0) continue;
            int amp = tier - 1;
            switch (power) {
                case RING_OF_THE_DEEP -> effect(p, MobEffects.WATER_BREATHING, 0, 60);
                case CURRENT_BRACELET -> effect(p, MobEffects.DOLPHINS_GRACE, 0, 60);
                case RAIN_SASH -> { if (p.isInWaterOrRain() && p.tickCount % 60 == 0) p.heal(tier); }
                case RING_OF_EMBERS -> effect(p, MobEffects.FIRE_RESISTANCE, 0, 60);
                case RING_OF_STONE -> { if (onEarth) effect(p, MobEffects.DAMAGE_RESISTANCE, amp, 30); }
                case MINERS_BRACELET -> effect(p, MobEffects.DIG_SPEED, amp, 60);
                case DEEPSIGHT_BELT -> effect(p, MobEffects.NIGHT_VISION, 0, 260);
                case TREMOR_CHARM -> {
                    if (p.onGround()) for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8 + 8 * tier),
                            m -> m instanceof Enemy && m.isAlive())) {
                        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
                    }
                }
                case GALE_BRACELET -> effect(p, MobEffects.MOVEMENT_SPEED, amp, 60);
                case CLOUD_BELT -> effect(p, MobEffects.JUMP, amp, 60);
                default -> {}
            }
        }
    }

    private static void effect(Player p, MobEffect effect, int amp, int ticks) {
        MobEffectInstance cur = p.getEffect(effect);
        if (cur != null && (cur.getAmplifier() > amp || cur.getDuration() > ticks)) return;
        p.addEffect(new MobEffectInstance(effect, ticks, amp, true, false, true));
    }

    /** Feather Ring: no fall damage. */
    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player p && has(p, SpecialRelic.FEATHER_RING)) event.setCanceled(true);
    }

    /**
     * Phoenix Charm: cheat death once, then it recharges for 10 minutes. 2.18.6: runs early (HIGH), before soulbinding
     * takes your bound items aside for respawning, so a saved death can't leave them stuck there.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack charm = wearing(p, SpecialRelic.PHOENIX_CHARM);
        if (charm.isEmpty() || !SpecialRelicItem.phoenixReady(charm, p.level().getGameTime())) return;
        event.setCanceled(true);
        p.setHealth(4f + 4f * SpecialRelicItem.level(charm, SpecialRelic.PHOENIX_CHARM));
        p.removeAllEffects();
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        SpecialRelicItem.usePhoenix(charm, p.level().getGameTime());   // 2.16.1: fused or not, it recharges
        ServerLevel level = p.serverLevel();
        Vec3 c = p.position().add(0, 1, 0);
        Util.particles(level, ParticleTypes.FLAME, c, 120, 1.2, 0.15);
        Util.particles(level, ParticleTypes.LAVA, c, 20, 0.8, 0.0);
        Util.sound(level, c, SoundEvents.TOTEM_USE, 1.0f, 0.8f);
        for (LivingEntity e : Util.livingAround(level, c, 5, p)) {
            Vec3 away = e.position().subtract(p.position()).normalize();
            Util.setVelocity(e, away.scale(1.2).add(0, 0.5, 0));
            e.setSecondsOnFire(4);
        }
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Your Phoenix Charm saves you from death! It recharges in "
                        + (SpecialRelicItem.level(charm, SpecialRelic.PHOENIX_CHARM) >= 3 ? 5 : SpecialRelicItem.level(charm, SpecialRelic.PHOENIX_CHARM) == 2 ? 7 : 10) + " minutes.")
                .withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }
}
