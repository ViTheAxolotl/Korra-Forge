package com.avatarawakens.korraforge.spirit;

import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.relic.NecklaceItem;
import com.avatarawakens.korraforge.relic.RelicItems;
import com.avatarawakens.korraforge.relic.ScrollItem;
import com.avatarawakens.korraforge.relic.SpecialRelic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Moss Elder (2.1.0): an old, slow, friendly spirit of the Spirit Wilds that trades. It takes Bending Essence (and a
 * little amethyst) for scrolls and relics: each elder offers five trades, picked when it first appears, and restocks
 * once a day. One you've traded with stays in the world.
 */
public class MossElder extends AbstractVillager {
    private static final Element[] ELEMENTS = {Element.AIR, Element.WATER, Element.EARTH, Element.FIRE};
    private long restockedAt;
    private boolean met;

    public MossElder(EntityType<? extends AbstractVillager> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.35);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new PanicGoal(this, 0.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.4));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading() || isBaby()) return super.mobInteract(player, hand);
        if (hand == InteractionHand.MAIN_HAND && !level().isClientSide && !getOffers().isEmpty()) {
            met = true;
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private static Item essence(Element e) {
        return switch (e) {
            case WATER -> MobRegistry.WATER_ESSENCE.get();
            case FIRE -> MobRegistry.FIRE_ESSENCE.get();
            case EARTH -> MobRegistry.EARTH_ESSENCE.get();
            default -> MobRegistry.AIR_ESSENCE.get();
        };
    }

    /** Five trades from the list below, each for one element picked at random. */
    @Override
    protected void updateTrades() {
        List<MerchantOffer> all = new ArrayList<>();
        for (Element e : ELEMENTS) {
            Item ess = essence(e);
            ItemStack novice = new ItemStack(RelicItems.NOVICE_SCROLL.get());
            ScrollItem.roll(novice, random, e);
            all.add(new MerchantOffer(new ItemStack(ess, 6), novice, 3, 5, 0f));
            ItemStack master = new ItemStack(RelicItems.MASTER_SCROLL.get());
            ScrollItem.roll(master, random, e);
            all.add(new MerchantOffer(new ItemStack(ess, 16), new ItemStack(Items.AMETHYST_SHARD, 8), master, 1, 15, 0f));
            ItemStack necklace = new ItemStack(RelicItems.NECKLACES.get(e).get(0).get());
            NecklaceItem.roll(necklace, random);
            all.add(new MerchantOffer(new ItemStack(ess, 10), necklace, 2, 8, 0f));
        }
        SpecialRelic[] specials = SpecialRelic.values();
        for (int i = 0; i < 3; i++) {
            SpecialRelic r = specials[random.nextInt(specials.length)];
            all.add(new MerchantOffer(new ItemStack(essence(r.element), 24), new ItemStack(Items.AMETHYST_SHARD, 16),
                    new ItemStack(RelicItems.SPECIALS.get(r).get()), 1, 20, 0f));
        }
        Collections.shuffle(all, new java.util.Random(random.nextLong()));
        MerchantOffers offers = getOffers();
        for (int i = 0; i < 5 && i < all.size(); i++) offers.add(all.get(i));
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (offer.shouldRewardExp() && level() instanceof ServerLevel sl) {
            sl.addFreshEntity(new ExperienceOrb(sl, getX(), getY() + 0.5, getZ(), 3 + random.nextInt(4)));
        }
    }

    /** Restocks once a day (the realm's sky never moves, so it counts the world's ticks). */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        long now = level().getGameTime();
        if (restockedAt == 0) restockedAt = now;
        if (now - restockedAt >= 24000 && !isTrading()) {
            restockedAt = now;
            for (MerchantOffer o : getOffers()) o.resetUses();
        }
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    /** Wild elders come and go; one someone has traded with stays. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return !met;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("RestockedAt", restockedAt);
        tag.putBoolean("Met", met);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        restockedAt = tag.getLong("RestockedAt");
        met = tag.getBoolean("Met");
    }

    @Override
    protected SoundEvent getAmbientSound() { return isTrading() ? SoundEvents.WANDERING_TRADER_TRADE : SoundEvents.WANDERING_TRADER_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WANDERING_TRADER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WANDERING_TRADER_DEATH; }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) { return yes ? SoundEvents.WANDERING_TRADER_YES : SoundEvents.WANDERING_TRADER_NO; }

    @Override
    public SoundEvent getNotifyTradeSound() { return SoundEvents.WANDERING_TRADER_YES; }
}
