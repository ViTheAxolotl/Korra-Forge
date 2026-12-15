package com.avatarawakens.korraforge.boss;

import com.avatarawakens.korraforge.artifact.ArtifactItems;
import com.avatarawakens.korraforge.core.Element;
import com.avatarawakens.korraforge.mob.MobRegistry;
import com.avatarawakens.korraforge.mob.MobSpell;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** The Tide Matron (Icy Ruins boss): Torrent, Tidal Surge, Ice Spike Field, Frost Prison, Healing Waters. */
public class TideMatron extends BossMob {
    public TideMatron(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 340).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.BLUE; }

    @Override protected Element element() { return Element.WATER; }

    @Override protected Item artifactPiece() { return ArtifactItems.INCOMPLETE.get(Element.WATER).get(); }

    @Override
    protected int movePhase(String move) {
        return switch (move) {
            case "IceSpikeField", "FrostPrison" -> 2;
            case "HealingWaters" -> 3;
            default -> 1;
        };
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void addMoves() {
        addMove("Torrent", 2, 18, 5000, 14, t -> {
            Vec3 from = hands();
            addSpell(new MobSpell.Bolt(this, from, aimAt(t, from), 1.3, 20, 0, 0.7, 0, ParticleTypes.SPLASH, 6)
                    .onHit(e -> addSpell(new BossSpells.Whirl(this, e, 5))));
            playBendingSound(from, SoundEvents.PLAYER_SPLASH, 1.0f, 0.8f);
        });
        addMove("TidalSurge", 0, 14, 7000, 14, t -> {
            Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            Set<Entity> hit = new HashSet<>();
            for (int i = -4; i <= 4; i++) {
                Vec3 from = position().add(side.scale(i)).add(0, 0.6, 0).add(dir);
                addSpell(new MobSpell.Bolt(this, from, dir, 0.7, 18, 3, 0.6, 1.8, ParticleTypes.SPLASH, 3).sharing(hit));
            }
            playBendingSound(position(), SoundEvents.GENERIC_SPLASH, 1.4f, 0.6f);
        });
        addMove("IceSpikeField", 0, 22, 10000, 12, t -> {
            for (Player p : foes(22)) {
                addSpell(new BossSpells.Burst(this, p.position(), 22, 5, 1.0, ParticleTypes.SNOWFLAKE, ParticleTypes.ITEM_SNOWBALL,
                        SoundEvents.GLASS_BREAK, e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1))));
            }
        });
        addMove("FrostPrison", 0, 14, 14000, 14, t -> {
            addSpell(new BossSpells.Hold(this, t, 100, 2, ParticleTypes.SNOWFLAKE));
            t.setTicksFrozen(Math.max(t.getTicksFrozen(), 120));
            playBendingSound(t.position(), SoundEvents.POWDER_SNOW_STEP, 1.2f, 0.6f);
        });
        addMove("HealingWaters", 0, 30, 18000, 10, t -> {
            if (getHealth() > getMaxHealth() * 0.6f) return;
            addSpell(new BossSpells.Channel(this, 60, 4));
            playBendingSound(position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.8f);
        });
    }

    @Override protected ParticleOptions castParticle() { return ParticleTypes.SPLASH; }

    @Override protected SoundEvent castSound() { return SoundEvents.PLAYER_SPLASH; }

    @Override protected double keepMin() { return 5; }

    @Override protected double keepMax() { return 11; }

    @Override protected Item essence() { return MobRegistry.WATER_ESSENCE.get(); }
}
