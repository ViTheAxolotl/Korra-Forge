package com.avatarawakens.korraforge.artifact;

import com.avatarawakens.korraforge.KorraForge;
import com.avatarawakens.korraforge.core.Ability;
import com.avatarawakens.korraforge.core.BendingData;
import com.avatarawakens.korraforge.core.BendingPlayer;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.SkillTree;
import com.avatarawakens.korraforge.core.Util;
import com.avatarawakens.korraforge.relic.Relics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;
import java.util.UUID;

/** What the bending artifacts do (see {@link ArtifactItem}). */
public final class Artifacts {
    private static final UUID GLIDE_ID = UUID.fromString("6e0f2b0c-6a5e-4b8a-9d5c-4b7f9a3c1e21");

    private Artifacts() {}

    // ---- who may use one ----

    /** True if this entity is a bender of the element (server: their bending data; client: their wheel's element). */
    public static boolean mayUse(LivingEntity e, Element el) {
        if (!(e instanceof Player p)) return false;
        if (p instanceof ServerPlayer sp) return BendingData.get(sp).hasElement(el);
        return clientElement(el);
    }

    private static boolean clientElement(Element el) {
        try {
            return com.avatarawakens.korraforge.client.ClientWheel.element.equalsIgnoreCase(el.name());
        } catch (Throwable t) {
            return false;
        }
    }

    /** The artifact this entity wears (Artifact slot, offhand, or the Glider on its chest), usable by them, or EMPTY. */
    public static ItemStack worn(LivingEntity e) {
        for (ItemStack s : Relics.worn(e)) {
            if (s.getItem() instanceof ArtifactItem a && mayUse(e, a.element())) return s;
        }
        ItemStack chest = e.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof ArtifactItem a && mayUse(e, a.element())) return chest;
        return ItemStack.EMPTY;
    }

    public static boolean wearing(LivingEntity e, ArtifactItem.Kind kind) {
        ItemStack s = worn(e);
        return s.getItem() instanceof ArtifactItem a && a.kind == kind;
    }

    /** The artifact in the main hand, if this player may use it (for bending). */
    public static ArtifactItem held(Player p) {
        return p.getMainHandItem().getItem() instanceof ArtifactItem a && mayUse(p, a.element()) ? a : null;
    }

    // ---- +20% to every aspect of your element's moves while you have your artifact with you ----

    /** Per player: the tick it was last checked, and whether they had their own artifact then (checked once a tick). */
    private static final java.util.Map<ServerPlayer, long[]> POSSESSION = new java.util.WeakHashMap<>();

    /**
     * 1.4.33: the bonus no longer needs the artifact in hand. It counts whenever the player has their own element's
     * artifact anywhere on them (inventory, Artifact slot, offhand, chest), also when they bend with the focus.
     */
    public static double factor(ServerPlayer player, BendingPlayer bp, Ability ability, String attribute) {
        if (player == null || ability == null || bp == null) return 1.0;
        if (!bp.hasElement(ability.element)) return 1.0;
        long now = player.level().getGameTime();
        long[] seen = POSSESSION.get(player);
        if (seen == null || seen[0] != now) {
            seen = new long[]{now, com.avatarawakens.korraforge.core.BendingItem.hasOwnArtifact(player, bp) ? 1 : 0};
            POSSESSION.put(player, seen);
        }
        if (seen[1] == 0) return 1.0;
        int k = avatarKills(bp);
        return SkillTree.lowerIsBetter(attribute) ? 0.8 - 0.05 * k : 1.0 + bonus(k);
    }

    // ---- 2.15.1: artifacts grow with each Avatar spirit beaten ----

    /** How many Avatar spirits this player has beaten (each one grants an element pick; at most 4). */
    public static int avatarKills(BendingPlayer bp) {
        return bp == null ? 0 : Math.max(0, Math.min(4, bp.getBonusElements()));
    }

    /** The artifact bonus: +20%, and +10% more per Avatar spirit beaten (up to +60%). Cooldowns, charge times etc.: -20%, and -5% more per spirit (up to -40%). */
    public static double bonus(int kills) {
        return 0.2 + 0.1 * Math.max(0, Math.min(4, kills));
    }

    /** Artifact movement duration (Water Jet water, Fire Jet heat, Glider boost length): +50% per Avatar spirit beaten. */
    public static double moveFuel(int kills) {
        return 1.0 + 0.5 * Math.max(0, Math.min(4, kills));
    }

    // ---- the Gourd ----

    public static boolean hasGourd(ServerPlayer p) {
        return wearing(p, ArtifactItem.Kind.GOURD) || p.getMainHandItem().getItem() instanceof ArtifactItem a && a.kind == ArtifactItem.Kind.GOURD
                && mayUse(p, Element.WATER);
    }

    /** The player is flying on Fire Jet / surfing / boosting: no fall damage for a moment. */
    static void moving(ServerPlayer p) {
        if (!worn(p).isEmpty()) {
            p.fallDistance = 0;
            Passives.safeLanding(p, 1500);
        }
    }

    // ---- soulbound artifacts (2.13.0) ----

    private static final String BOUND = "KorraSoulbound";
    private static final String BOUND_NAME = "KorraSoulboundName";
    /** Where bound artifacts wait between a death and the respawn (Forge keeps this tag across death). */
    private static final String WAITING = "KorraSoulboundWaiting";

    public static boolean isBound(ItemStack s) {
        return !s.isEmpty() && s.hasTag() && s.getTag().hasUUID(BOUND);
    }

    /** 2.18.0: any of Korra Forge's own one-per-slot items can be soulbound (artifacts, relics, necklaces, pouch...). */
    public static boolean bindable(ItemStack s) {
        if (s.isEmpty() || s.getMaxStackSize() != 1 || s.getItem() instanceof SoulThread) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id != null && id.getNamespace().equals(KorraForge.MODID)) return true;
        // 2.18.2: any tool, weapon or armor piece (anything with durability, or worn as armor), from any mod
        if (s.isDamageableItem() || s.getItem() instanceof net.minecraft.world.item.ArmorItem) return true;
        return isCurio(s);   // 2.18.1: anything that goes in a Curios slot, from any mod (Toolbelt's belt, rings...)
    }

    /** True if the item can be worn in a Curios slot: it's tagged for one, or it gives Curios a curio capability. */
    public static boolean isCurio(ItemStack s) {
        if (!ModList.get().isLoaded("curios")) return false;
        if (s.getTags().anyMatch(t -> t.location().getNamespace().equals("curios"))) return true;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object lazy;
            try {
                lazy = api.getMethod("getCurio", ItemStack.class).invoke(null, s);
            } catch (NoSuchMethodException old) {
                Object helper = api.getMethod("getCuriosHelper").invoke(null);
                lazy = helper.getClass().getMethod("getCurio", ItemStack.class).invoke(helper, s);
            }
            return lazy instanceof LazyOptional<?> l && l.isPresent();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Soulbound items other than artifacts (which say it themselves) show it in their tooltip. */
    @SubscribeEvent
    public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        ItemStack s = event.getItemStack();
        if (s.getItem() instanceof ArtifactItem || !isBound(s)) return;
        String who = boundName(s);
        event.getToolTip().add(Component.literal("Soulbound" + (who.isEmpty() ? "" : " to " + who)).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** A soulbind crafted in a grid is bound to whoever takes it out. */
    @SubscribeEvent
    public static void crafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack s = event.getCrafting();
        if (s.hasTag() && s.getTag().getBoolean(PENDING) && event.getEntity() != null) {
            s.getTag().remove(PENDING);
            bind(s, event.getEntity());
        }
    }

    static final String PENDING = "KorraSoulbindPending";

    /** Catches any soulbind still waiting for its owner (e.g. shift-click crafting): bound to whoever carries it. */
    @SubscribeEvent
    public static void pendingCheck(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide || event.player.tickCount % 20 != 0) return;
        // 2.18.7: soulbound items set aside for a respawn while you're still alive (a death something else cancelled,
        // like the Phoenix Charm before 2.18.6) come straight back, instead of waiting for your next death or login.
        if (event.player instanceof ServerPlayer sp && sp.isAlive() && !sp.isDeadOrDying()) {
            net.minecraft.nbt.ListTag waiting = persisted(sp).getList(WAITING, 10);
            if (!waiting.isEmpty()) {
                persisted(sp).remove(WAITING);
                giveBack(sp, waiting);
            }
        }
        for (ItemStack s : event.player.getInventory().items) {
            if (s.hasTag() && s.getTag().getBoolean(PENDING)) {
                s.getTag().remove(PENDING);
                bind(s, event.player);
            }
        }
    }

    /** The crafting result before it's taken: bound, owner filled in when crafted. */
    public static void bindPending(ItemStack s) {
        s.getOrCreateTag().putBoolean(PENDING, true);
        s.getTag().putUUID(BOUND, new UUID(0, 0));
        s.getTag().putString(BOUND_NAME, "");
    }

    public static boolean isBoundTo(ItemStack s, Player p) {
        return isBound(s) && s.getTag().getUUID(BOUND).equals(p.getUUID());
    }

    public static String boundName(ItemStack s) {
        return s.hasTag() ? s.getTag().getString(BOUND_NAME) : "";
    }

    public static void bind(ItemStack s, Player p) {
        s.getOrCreateTag().putUUID(BOUND, p.getUUID());
        s.getTag().putString(BOUND_NAME, p.getGameProfile().getName());
    }

    /** Dying: your soulbound artifacts (carried or in the Artifact slot) are set aside instead of dropping. */
    /** 2.18.6: last of all, so anything that cancels the death (the Phoenix Charm, other mods' totems) goes first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) return;
        net.minecraft.nbt.ListTag saved = new net.minecraft.nbt.ListTag();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (isBoundTo(s, p)) {
                saved.add(s.save(new net.minecraft.nbt.CompoundTag()));
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        for (IItemHandlerModifiable slot : allCurioSlots(p)) {   // 2.18.0: every Curios slot, not just the Artifact one
            for (int i = 0; i < slot.getSlots(); i++) {
                ItemStack s = slot.getStackInSlot(i);
                if (isBoundTo(s, p)) {
                    saved.add(s.save(new net.minecraft.nbt.CompoundTag()));
                    slot.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
        if (saved.isEmpty()) return;
        net.minecraft.nbt.CompoundTag persisted = persisted(p);
        net.minecraft.nbt.ListTag waiting = persisted.getList(WAITING, 10);
        waiting.addAll(saved);
        persisted.put(WAITING, waiting);
    }

    private static net.minecraft.nbt.CompoundTag persisted(Player p) {
        net.minecraft.nbt.CompoundTag data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, 10)) data.put(Player.PERSISTED_NBT_TAG, new net.minecraft.nbt.CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Back from the dead: the soulbound artifacts come back to you. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer p)) return;
        net.minecraft.nbt.ListTag waiting = persisted(event.getOriginal()).getList(WAITING, 10);
        if (waiting.isEmpty()) return;
        persisted(event.getOriginal()).remove(WAITING);
        persisted(p).remove(WAITING);
        giveBack(p, waiting);
    }

    /** If the server stopped between the death and the respawn, they are still waiting when you log in. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        net.minecraft.nbt.ListTag waiting = persisted(p).getList(WAITING, 10);
        if (waiting.isEmpty()) return;
        persisted(p).remove(WAITING);
        giveBack(p, waiting);
    }

    private static void giveBack(ServerPlayer p, net.minecraft.nbt.ListTag waiting) {
        for (int i = 0; i < waiting.size(); i++) {
            ItemStack s = ItemStack.of(waiting.getCompound(i));
            if (s.isEmpty()) continue;
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        p.displayClientMessage(Component.literal("Your soulbound items find their way back to you.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    // ---- Ctrl + right-click: into the Artifact slot ----

    static void equip(ServerPlayer p, InteractionHand hand) {
        ItemStack held = p.getItemInHand(hand);
        if (!(held.getItem() instanceof ArtifactItem a)) return;
        if (!mayUse(p, a.element())) {
            p.displayClientMessage(Component.literal("Only " + a.element().displayName.toLowerCase() + "benders can use this.")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        IItemHandlerModifiable slot = artifactSlot(p);
        if (slot == null) {
            p.displayClientMessage(Component.literal("The Artifact slot needs Curios 5.3 or newer.").withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack old = slot.getStackInSlot(0).copy();
        slot.setStackInSlot(0, held.copy());
        p.setItemInHand(hand, old);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA, SoundSource.PLAYERS, 1.0f, 1.0f);
        p.displayClientMessage(Component.literal(held.getHoverName().getString() + " is in your Artifact slot.").withStyle(a.element().color), true);
    }

    /** Every Curios slot's items (via reflection; empty without Curios). */
    private static java.util.List<IItemHandlerModifiable> allCurioSlots(Player p) {
        java.util.List<IItemHandlerModifiable> out = new java.util.ArrayList<>();
        if (!ModList.get().isLoaded("curios")) return out;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object lazy = api.getMethod("getCuriosInventory", LivingEntity.class).invoke(null, p);
            Optional<?> inv = ((LazyOptional<?>) lazy).resolve();
            if (inv.isEmpty()) return out;
            Class<?> handlerType = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            java.util.Map<?, ?> curios = (java.util.Map<?, ?>) handlerType.getMethod("getCurios").invoke(inv.get());
            Class<?> stacksType = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            for (Object handler : curios.values()) {
                out.add((IItemHandlerModifiable) stacksType.getMethod("getStacks").invoke(handler));
            }
        } catch (Throwable t) {
            KorraForge.LOGGER.warn("Korra Forge couldn't read the Curios slots for soulbound items", t);
        }
        return out;
    }

    /** The Curios "artifact" slot's items, via reflection (no compile-time Curios dependency); null without it. */
    private static IItemHandlerModifiable artifactSlot(Player p) {
        if (!ModList.get().isLoaded("curios")) return null;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object lazy = api.getMethod("getCuriosInventory", LivingEntity.class).invoke(null, p);
            Optional<?> inv = ((LazyOptional<?>) lazy).resolve();
            if (inv.isEmpty()) return null;
            Class<?> handlerType = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Optional<?> stacks = (Optional<?>) handlerType.getMethod("getStacksHandler", String.class).invoke(inv.get(), "artifact");
            if (stacks.isEmpty()) return null;
            Class<?> stacksType = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            return (IItemHandlerModifiable) stacksType.getMethod("getStacks").invoke(stacks.get());
        } catch (Throwable t) {
            KorraForge.LOGGER.warn("Korra Forge couldn't reach the Curios Artifact slot", t);
            return null;
        }
    }

    // ---- worn powers ----

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        ItemStack w = worn(p);
        ArtifactItem.Kind kind = w.getItem() instanceof ArtifactItem a ? a.kind : null;
        glide(p, kind == ArtifactItem.Kind.GLIDER && w != p.getItemBySlot(EquipmentSlot.CHEST));
        if (kind == null || p.tickCount % 20 != 0) return;
        switch (kind) {
            case GOURD -> p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
            case GAUNTLETS -> {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
                if (p.isInLava()) p.clearFire();
            }
            default -> {}
        }
    }

    /** The Glider in the Artifact slot: Caelus's "fall flying" attribute lets you glide without an elytra on. */
    private static void glide(ServerPlayer p, boolean on) {
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("caelus", "fall_flying"));
        if (attr == null) return;
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        boolean has = inst.getModifier(GLIDE_ID) != null;
        if (on && !has) inst.addTransientModifier(new AttributeModifier(GLIDE_ID, "Air Glider", 1.0, AttributeModifier.Operation.ADDITION));
        else if (!on && has) inst.removeModifier(GLIDE_ID);
    }

    /** Earthshaker Totem: no fall damage landing on earth. */
    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && wearing(p, ArtifactItem.Kind.TOTEM)
                && Util.isEarthGround(p.level().getBlockState(p.blockPosition().below()))) {
            event.setCanceled(true);
        }
    }

    /** Sun Gauntlets: whoever hits you catches fire. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != p && wearing(p, ArtifactItem.Kind.GAUNTLETS)) {
            attacker.setSecondsOnFire(4);
        }
    }
}
