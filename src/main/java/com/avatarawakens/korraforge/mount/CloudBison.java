package com.avatarawakens.korraforge.mount;

import com.avatarawakens.korraforge.core.Passives;
import com.avatarawakens.korraforge.core.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cloud Bison (air): flies like a Happy Ghast (look where you want to go and move forward; jump to rise, look down to
 * sink) and carries its owner plus 3 friends. No fall damage. Tail Gust: a wide push in front of it.
 * Armor: flies 25% faster, and its riders take no fall damage after getting off.
 * Like a Happy Ghast, when you get off in the air it stays where it is (hovering), and you're put on its back.
 */
public class CloudBison extends BendingMount {
    /** Hovering in place: its rider got off in the air. Ends when someone rides it again or it touches the ground. */
    private boolean hovering;

    public CloudBison(EntityType<? extends AbstractChestedHorse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.17)
                .add(Attributes.JUMP_STRENGTH, 0.5).add(Attributes.ARMOR, 2).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override public Item food() { return Items.HAY_BLOCK; }

    @Override public Item armorItem() { return MountRegistry.CLOUD_BISON_ARMOR.get(); }

    @Override public String abilityName() { return "Flying"; }

    @Override protected int moveCooldown() { return 120; }

    @Override protected double moveRange() { return 7; }

    /** Tail Gust: throws back everything in a wide cone in front of it. */
    @Override
    protected void defenseMove(Vec3 at, LivingEntity target) {
        Vec3 dir = dirTo(at);
        cone(dir, 8, 35, e -> {
            hit(e, 2);
            Util.setVelocity(e, e.getDeltaMovement().add(dir.scale(1.6 * stat("Knockback"))).add(0, 0.45, 0));
        });
        Vec3 from = position().add(0, getBbHeight() * 0.6, 0);
        for (int i = -2; i <= 2; i++) line(from, Util.rotateY(dir, i * 15), 8, ParticleTypes.CLOUD);
        sound(SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 0.7f);
    }

    // ---- flying ----

    /** No horse jump while it can fly: the jump key makes it rise instead. */
    @Override
    public boolean canJump() {
        return !(abilityOn() && !isBaby()) && super.canJump();
    }

    private boolean flying() {
        return abilityOn() && !isBaby() && getControllingPassenger() instanceof Player
                && isControlledByLocalInstance() && (!onGround() || clientAscend);
    }

    private boolean canHover() {
        return abilityOn() && !isBaby() && !isInWater() && !isInLava();
    }

    @Override
    protected boolean canFlyToOwner() {
        return canHover();
    }

    /** Called to the Mount Whistle: it stops waiting in mid-air. */
    public void stopHovering() {
        hovering = false;
    }

    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || hovering || flyingToCall();
    }

    /** Answering the Mount Whistle by air (when it can fly). */
    private boolean flyingToCall() {
        return isCalled() && canHover() && !level().isClientSide;
    }

    /** It flies to the whistler: up over the land, straight across, then down beside them. */
    @Override
    protected void callMove(ServerPlayer owner) {
        if (!canHover()) {
            super.callMove(owner);
            return;
        }
        hovering = false;
        getNavigation().stop();
        Vec3 to = owner.position().subtract(position());
        double flat = to.horizontalDistance();
        // cruise well above the ground on the way; come down near the player
        int ground = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                (int) Math.floor(getX() + to.x / Math.max(1, flat) * 6), (int) Math.floor(getZ() + to.z / Math.max(1, flat) * 6));
        double wantY = flat > 20 ? Math.max(owner.getY() + 6, ground + 4) : owner.getY() + 0.5;
        Vec3 aim = new Vec3(to.x, wantY - getY(), to.z);
        double speed = 0.6 * (hasArmor() ? 1.25 : 1.0);
        Vec3 v = aim.lengthSqr() < 1.0e-4 ? Vec3.ZERO : aim.normalize().scale(Math.min(speed, aim.length() * 0.2));
        setDeltaMovement(getDeltaMovement().scale(0.7).add(v.scale(0.3)));
        float yaw = (float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    public void travel(Vec3 input) {
        if (flyingToCall()) {
            Vec3 v = getDeltaMovement();
            move(MoverType.SELF, v);
            fallDistance = 0;
            calculateEntityAnimation(false);
            return;
        }
        if (getControllingPassenger() != null || onGround() || !canHover()) hovering = false;
        if (hovering) {
            // Stay put in the air: no falling, no wandering off.
            getNavigation().stop();
            Vec3 v = getDeltaMovement().multiply(0.5, 0, 0.5);
            setDeltaMovement(v);
            move(MoverType.SELF, v);
            fallDistance = 0;
            calculateEntityAnimation(false);
            return;
        }
        if (!flying()) {
            super.travel(input);
            return;
        }
        Player p = (Player) getControllingPassenger();
        double speed = 0.55 * (hasArmor() ? 1.25 : 1.0);
        Vec3 look = p.getLookAngle();
        Vec3 want = look.scale(input.z * speed);
        Vec3 left = new Vec3(look.z, 0, -look.x);
        if (left.lengthSqr() > 1.0e-4) want = want.add(left.normalize().scale(input.x * speed * 0.6));
        if (clientAscend) want = want.add(0, 0.35, 0);
        Vec3 v = getDeltaMovement().scale(0.85).add(want.scale(0.15));
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        fallDistance = 0;
        calculateEntityAnimation(false);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---- standing on its back ----

    /**
     * Its back is a moving platform: whoever stands on it is carried along as it flies, turns and rises, so friends
     * who got off while the owner keeps flying don't slide off. Done on each player's own game (players move
     * themselves), using how far the bison moved this tick.
     */
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide || isBaby()) return;
        Vec3 moved = position().subtract(xo, yo, zo);
        if (moved.lengthSqr() < 1.0e-6) return;
        AABB back = getBoundingBox();
        for (Player p : level().getEntitiesOfClass(Player.class, back.inflate(0.3, 1.0, 0.3))) {
            if (!p.isLocalPlayer() || p.isPassenger() || p.getAbilities().flying) continue;
            AABB pb = p.getBoundingBox();
            boolean onTop = pb.minY >= back.maxY - moved.y - 0.35 && pb.minY <= back.maxY - moved.y + 0.35
                    && pb.maxX > back.minX && pb.minX < back.maxX && pb.maxZ > back.minZ && pb.minZ < back.maxZ;
            if (!onTop) continue;
            p.setPos(p.getX() + moved.x, Math.max(p.getY() + moved.y, back.maxY + 0.001), p.getZ() + moved.z);
            if (moved.y > 0) p.setDeltaMovement(p.getDeltaMovement().x, Math.max(0, p.getDeltaMovement().y), p.getDeltaMovement().z);
            p.fallDistance = 0;
        }
    }

    /** Like a Happy Ghast, a grown bison is solid: players can stand on its back (its riders pass through it). */
    @Override
    public boolean canBeCollidedWith() {
        return isAlive() && !isBaby();
    }

        // ---- four seats ----

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 4;
    }

    @Override
    public double getPassengersRidingOffset() {
        // Riders sit right on its back (feet just under the top of its hitbox, a player's own riding offset is
        // -0.35), so getting off with Shift steps them up onto the back instead of dropping them through it.
        return getBbHeight() + 0.25;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        int i = getPassengers().indexOf(passenger);
        if (i < 0) return;
        // Owner up front by the head, friends behind (two side by side at the back). Every seat is within 2 blocks of
        // its middle, so it stays over its (square, unturning) hitbox whichever way it faces: get off anywhere and
        // you land on its back.
        double[][] seats = {{0, 1.6}, {0, 0.2}, {-1.0, -1.5}, {1.0, -1.5}};
        double[] s = seats[Math.min(i, 3)];
        Vec3 off = new Vec3(s[0], 0, s[1]).yRot(-yBodyRot * ((float) Math.PI / 180f));
        move.accept(passenger, getX() + off.x, getY() + getPassengersRidingOffset() + passenger.getMyRidingOffset(), getZ() + off.z);
    }

    @Override
    protected void tickRiders() {
        if (hasArmor()) for (Entity e : getPassengers()) e.fallDistance = 0;
    }

    /** With its armor on, riders who get off in the air land safely. Getting off in the air leaves it hovering. */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // On the rider's own game, put them straight onto its back too. Players move themselves, so without this the
        // game lets go of them inside the bison's body and they drop through it before the server's spot arrives.
        if (level().isClientSide && passenger instanceof Player p && p.isLocalPlayer() && !isBaby() && !onGround() && canHover()) {
            AABB me = getBoundingBox();
            p.setPos(Math.max(me.minX + 0.5, Math.min(me.maxX - 0.5, p.getX())), me.maxY + 0.01,
                    Math.max(me.minZ + 0.5, Math.min(me.maxZ - 0.5, p.getZ())));
            p.setDeltaMovement(p.getDeltaMovement().x, 0, p.getDeltaMovement().z);
            p.fallDistance = 0;
            return;
        }
        if (passenger instanceof Player && !onGround() && canHover() && !(getControllingPassenger() instanceof Player)) {
            hovering = true;
            setDeltaMovement(getDeltaMovement().multiply(0.3, 0, 0.3));
        }
        if (hasArmor() && passenger instanceof ServerPlayer sp) Passives.safeLanding(sp, 10_000);
    }

    /** Getting off a grown bison in the air puts you on its back (where you sat), so you can stand and build there. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (!onGround() && canHover()) {
            AABB me = getBoundingBox();
            // Where they sat, pulled in so they're well over its back.
            Vec3 top = new Vec3(Math.max(me.minX + 0.5, Math.min(me.maxX - 0.5, passenger.getX())), me.maxY + 0.01,
                    Math.max(me.minZ + 0.5, Math.min(me.maxZ - 0.5, passenger.getZ())));
            AABB box = passenger.getDimensions(Pose.STANDING).makeBoundingBox(top);
            if (level().noCollision(passenger, box)) return top;
            top = new Vec3(getX(), getBoundingBox().maxY + 0.01, getZ());
            if (level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(top))) return top;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Hovering", hovering);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hovering = tag.getBoolean("Hovering");
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.COW_AMBIENT; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.COW_HURT; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.COW_DEATH; }

    @Override public float getVoicePitch() { return 0.55f; }
}
