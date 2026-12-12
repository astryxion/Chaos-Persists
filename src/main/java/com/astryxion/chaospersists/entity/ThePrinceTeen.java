package com.astryxion.chaospersists.entity;

import com.astryxion.chaospersists.loot.DatapackLoot;
import com.astryxion.chaospersists.core.ChaosPersists;
import com.astryxion.chaospersists.core.ChaosSounds;
import com.astryxion.chaospersists.item.BetterFireball;
import com.astryxion.chaospersists.item.IceBall;
import com.astryxion.chaospersists.item.ThunderBolt;
import com.astryxion.chaospersists.entity.RenderInfo;
import com.astryxion.chaospersists.util.GenericTargetSorter;
import com.astryxion.chaospersists.util.MyEntityAIFollowOwner;
import com.astryxion.chaospersists.util.MyEntityAIWander;
import com.astryxion.chaospersists.util.MyUtils;
import com.astryxion.chaospersists.util.PetCombatHelper;
import com.astryxion.chaospersists.util.PetOrderInteract;
import com.astryxion.chaospersists.entity.util.ChaosFlyingMount;
import com.astryxion.chaospersists.entity.util.ChaosMountFlight;
import com.astryxion.chaospersists.util.RoyalPetFollowHelper;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import com.astryxion.chaospersists.util.ChaosHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.player.LocalPlayer;

public class ThePrinceTeen extends TamableAnimal implements ChaosFlyingMount {
    @Override
    public boolean isFood(net.minecraft.world.item.ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.WHEAT);
    }

    private static final EntityDataAccessor<Integer> ATTACKING =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTIVITY =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEAD1_EXT =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEAD2_EXT =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> THE_PRINCE_TEEN_FIRE =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEAD3_EXT =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> CONTROL_STATE =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HOVERING =
            SynchedEntityData.defineId(ThePrinceTeen.class, EntityDataSerializers.BOOLEAN);
    private final ChaosMountFlight mountFlight = new ChaosMountFlight(this);
    private int boatPosRotationIncrements;
    private double boatX;
    private double boatY;
    private double boatZ;
    private double boatYaw;
    private double boatPitch;
    private double boatYawHead;
    private final GenericTargetSorter targetSorter;
    private RenderInfo renderdata = new RenderInfo();
    private int hurt_timer = 0;
    private int wing_sound = 0;
    private BlockPos currentFlightTarget = null;
    private boolean target_in_sight = false;
    private int owner_flying = 0;
    private int flyaway = 0;
    private float moveSpeed = 0.32f;
    private float deltasmooth = 0.0f;
    private int which_attack = 0;
    private int fireballticker = 0;
    private int head1ext = 0;
    private int head2ext = 0;
    private int head3ext = 0;
    private int head1dir = 1;
    private int head2dir = 1;
    private int head3dir = 1;
    private int ok_to_grow = 0;
    private int kill_count = 0;
    private int day_count = 0;
    private int is_day = 0;
    private int dismountCooldown = 0;
    private long diamondFeedTick = -1L;

    public ThePrinceTeen(EntityType<? extends ThePrinceTeen> type, Level level) {
        super(type, level);
        this.setActivity(0);
        this.setAttacking(0);
        this.setThePrinceTeenFire(1);
        this.setTame(false, true);
        this.fireImmune();
        this.xpReward = 300;
        this.moveSpeed = 0.32f;
        this.setOrderedToSit(false);
        this.targetSorter = new GenericTargetSorter(this);
        this.renderdata = new RenderInfo();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MyEntityAIFollowOwner(this, 1.15f, 12.0f, 2.0f));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.25, Ingredient.of(Items.BEEF), false));
        this.goalSelector.addGoal(3, new MyEntityAIWander(this, 0.75f));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, LivingEntity.class, 9.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(6, new OpenDoorGoal(this, true));
        if (ChaosPersists.PlayNicely == 0) {
            this.targetSelector.addGoal(
                    1,
                    new NearestAttackableTargetGoal<>(
                            this, Mob.class, 10, true, false, PetCombatHelper::isNearestHostileGoalTarget) {
                        @Override
                        public boolean canUse() {
                            return PetCombatHelper.canUseNearestHostileGoal(ThePrinceTeen.this)
                                    && super.canUse();
                        }
                    });
        }
        this.targetSelector.addGoal(2, new ChaosHurtByTargetGoal(this));
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1500.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 50.0);
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return EntityDimensions.scalable(3.25f, 4.25f);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        this.refreshDimensions();
    }

    public boolean shouldRiderSit() {
        return true;
    }

    @Override
    public void setOrderedToSit(boolean orderedToSit) {
        super.setOrderedToSit(orderedToSit);
        this.setInSittingPose(orderedToSit);
        if (!this.level().isClientSide) {
            if (orderedToSit) {
                this.setActivity(0);
                this.setAttacking(0);
                PetCombatHelper.onPetSit(this);
                MyUtils.clearChaosFlight(this);
                this.setNoGravity(false);
                this.noPhysics = false;
                if (this.getNavigation() != null) {
                    this.getNavigation().stop();
                }
                Vec3 dm = this.getDeltaMovement();
                this.setDeltaMovement(0.0, Math.min(dm.y, 0.0), 0.0);
            }
        }
    }

    public int getTrackingRange() {
        return 64;
    }

    public int getUpdateFrequency() {
        return 10;
    }

    public boolean sendsVelocityUpdates() {
        return true;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        Entity rider = this.getFirstPassenger();
        return rider instanceof LivingEntity living ? living : null;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(Entity passenger,
            net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        var attachment = super.getPassengerAttachmentPoint(passenger, dimensions, scale);
        return new net.minecraft.world.phys.Vec3(attachment.x, getPassengersRidingOffset(), attachment.z);
    }

    public double getPassengersRidingOffset() {
        return 2.55;
    }

    public double getMountedYOffset() {
        return 2.55;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        if (this.hasPassenger(passenger)) {
            this.copyRiderRotation(passenger);
            float f = 0.65f;
            double x = this.getX() - (double) f * Math.sin(Math.toRadians(this.getYRot()));
            double y = this.getY() + this.getPassengersRidingOffset() + -passenger.getVehicleAttachmentPoint(this).y;
            double z = this.getZ() + (double) f * Math.cos(Math.toRadians(this.getYRot()));
            moveFunction.accept(passenger, x, y, z);
        } else {
            super.positionRider(passenger, moveFunction);
        }
    }

    public boolean canBeSteered() {
        return true;
    }

    public boolean canPassengerSteer() {
        return true;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.mountFlight.handleTravel(travelVector, super::travel)) {
            return;
        }
        if (this.getActivity() != 0
                && this.getPassengers().isEmpty()
                && !RoyalPetFollowHelper.isStayingPut(this)) {
            this.setNoGravity(true);
            return;
        }
        if (this.getActivity() == 0 && this.lacksGroundSupport()) {
            this.setOnGround(false);
        }
        this.setNoGravity(false);
        super.travel(travelVector);
    }

    private void resetClientInterpolation() {
        this.boatPosRotationIncrements = 0;
        this.boatX = this.getX();
        this.boatY = this.getY();
        this.boatZ = this.getZ();
        this.boatYaw = this.getYRot();
        this.boatPitch = this.getXRot();
        this.boatYawHead = this.getYRot();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        this.resetClientInterpolation();
        if (this.getPassengers().isEmpty()) {
            this.mountFlight.onDismount();
        }
        if (!this.level().isClientSide && this.getPassengers().isEmpty()) {
            this.finishDismountLanding();
        }
    }

    private void finishDismountLanding() {
        this.dismountCooldown = 80;
        this.setActivity(0);
        this.owner_flying = 0;
        this.setNoGravity(false);
        this.noPhysics = false;
        this.setOnGround(false);
        MyUtils.clearChaosFlight(this);
        if (this.getNavigation() != null) {
            this.getNavigation().stop();
        }
        Vec3 dm = this.getDeltaMovement();
        if (this.lacksGroundSupport()) {
            this.setDeltaMovement(dm.x * 0.5, -0.55, dm.z * 0.5);
        } else {
            this.setDeltaMovement(dm.x, Math.min(dm.y, -0.25), dm.z);
            MyUtils.enforceDragonMountGroundSafety(this);
        }
    }

    /** True when no solid block is under the hitbox. Do not trust onGround() after noPhysics flight. */
    private boolean lacksGroundSupport() {
        if (this.level() == null) {
            return !this.onGround();
        }
        double minY = this.getBoundingBox().minY - 0.05;
        double half = this.getBbWidth() * 0.35;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double xOff : new double[] {0.0, half, -half}) {
            for (double zOff : new double[] {0.0, half, -half}) {
                pos.set(this.getX() + xOff, minY, this.getZ() + zOff);
                if (!this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Activity 0 / sit must actually drop. Do not call enforceDragonMountGroundSafety here:
     * these princes are 4+ blocks tall, so isInWall() is true as they touch the ground and
     * that helper kept shoving them back up (~2 blocks hover, legs snap, wings keep flapping).
     */
    private void applyLandingFallIfNeeded() {
        if (this.level().isClientSide || !this.getPassengers().isEmpty()) {
            return;
        }
        if (this.getActivity() != 0 && !RoyalPetFollowHelper.isStayingPut(this)) {
            return;
        }
        this.setNoGravity(false);
        this.noPhysics = false;
        MyUtils.clearChaosFlight(this);
        if (!this.lacksGroundSupport()) {
            return;
        }
        this.setOnGround(false);
        Vec3 motion = this.getDeltaMovement();
        double vy = Math.min(motion.y - 0.08, -0.22);
        this.setDeltaMovement(motion.x * 0.98, vy, motion.z * 0.98);
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    @Override
    public void applyRiderProjectileInput(Player pp) {
        if (pp == null || this.level().isClientSide) {
            return;
        }
        if (this.fireballticker > 0) {
            --this.fireballticker;
            return;
        }
        if (!this.isAttackingControl() && !this.isStrikingControl()) {
            return;
        }
        Vec3 dm = this.getDeltaMovement();
        this.princeTeenRiderStrafeAttack(pp, dm.x, dm.y, dm.z);
    }

    private void princeTeenRiderStrafeAttack(Player pp, double mx, double my, double mz) {
        double cx;
        double cz;
        double yoff = 1.5;
        double xzoff = 7.5;
        ++this.which_attack;
        if (this.which_attack > 2) {
            this.which_attack = 0;
        }
        if (this.which_attack == 0) {
            cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot() - 10.0f));
            cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot() - 10.0f));
            BetterFireball bf = new BetterFireball(this.level(), this, 0.0, 0.0, 0.0);
            bf.setNotMe();
            yoff += (double) ((float) this.getHead1Ext() * 0.04f);
            bf.moveTo(cx, this.getY() + yoff, cz);
            cx = Math.cos(Math.toRadians(pp.getYHeadRot() + 90.0f));
            cz = Math.sin(Math.toRadians(pp.getYHeadRot() + 90.0f));
            double cy = -Math.sin(Math.toRadians(pp.getXRot()));
            double d3 = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (d3 > 0.0) {
                bf.accelerationX = cx / d3 * 0.1;
                bf.accelerationY = cy / d3 * 0.1;
                bf.accelerationZ = cz / d3 * 0.1;
            }
            bf.setDeltaMovement(mx, my, mz);
            bf.setPos(bf.getX() - mx * 3.0, bf.getY() - my * 3.0, bf.getZ() - mz * 3.0);
            this.level()
                    .playSound(
                            null,
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            SoundEvents.TNT_PRIMED,
                            this.getSoundSource(),
                            1.0f,
                            1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
            this.level().addFreshEntity(bf);
        }
        if (this.which_attack == 1) {
            cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot() + 10.0f));
            cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot() + 10.0f));
            yoff += (double) ((float) this.getHead3Ext() * 0.04f);
            IceBall var2 =
                    new IceBall(
                            ChaosPersists.ENTITY_TYPE_ICE_BALL.get(), cx, this.getY() + yoff, cz, this.level());
            var2.moveTo(cx, this.getY() + yoff, cz, pp.getYRot() + 90.0f, pp.getXRot());
            var2.setIceMaker(1);
            double var3 = Math.cos(Math.toRadians(pp.getYRot() + 90.0f));
            double var5 = -Math.sin(Math.toRadians(pp.getXRot()));
            double var77 = Math.sin(Math.toRadians(pp.getYRot() + 90.0f));
            float var9 = Mth.sqrt((float) (var3 * var3 + var77 * var77)) * 0.2f;
            var2.shoot(var3, var5 + (double) var9, var77, 1.4f, 5.0f);
            var2.setPos(var2.getX() - mx * 3.0, var2.getY() - my * 3.0, var2.getZ() - mz * 3.0);
            Vec3 ibdm = var2.getDeltaMovement();
            var2.setDeltaMovement(ibdm.x * 2.0, ibdm.y * 2.0, ibdm.z * 2.0);
            this.level()
                    .playSound(
                            null,
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            SoundEvents.FIREWORK_ROCKET_LAUNCH,
                            this.getSoundSource(),
                            0.75f,
                            1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
            this.level().addFreshEntity(var2);
        }
        if (this.which_attack == 2) {
            cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot()));
            cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot()));
            yoff += (double) ((float) this.getHead2Ext() * 0.04f);
            ThunderBolt lb =
                    new ThunderBolt(
                            ChaosPersists.ENTITY_TYPE_THUNDER_BOLT.get(), pp, this.level());
            lb.moveTo(cx, this.getY() + yoff, cz, pp.getYRot() + 90.0f, pp.getXRot());
            double aimX = Math.cos(Math.toRadians(pp.getYRot() + 90.0f));
            double aimY = -Math.sin(Math.toRadians(pp.getXRot()));
            double aimZ = Math.sin(Math.toRadians(pp.getYRot() + 90.0f));
            float aimScale = Mth.sqrt((float) (aimX * aimX + aimZ * aimZ)) * 0.2f;
            lb.shoot(aimX, aimY + (double) aimScale, aimZ, 1.4f, 5.0f);
            Vec3 lbdm = lb.getDeltaMovement();
            lb.setDeltaMovement(lbdm.x * 3.0, lbdm.y * 3.0, lbdm.z * 3.0);
            this.level()
                    .playSound(
                            null,
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            SoundEvents.ARROW_SHOOT,
                            this.getSoundSource(),
                            0.75f,
                            1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
            this.level().addFreshEntity(lb);
        }
        this.fireballticker = 10;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        this.fallDistance = 0.0f;
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, motionMultiplier);
        }
    }

    protected boolean canTriggerWalking() {
        return true;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACKING, 0);
        builder.define(ACTIVITY, 0);
        builder.define(THE_PRINCE_TEEN_FIRE, 1);
        builder.define(HEAD1_EXT, 0);
        builder.define(HEAD2_EXT, 0);
        builder.define(HEAD3_EXT, 0);
        builder.define(CONTROL_STATE, (byte) 0);
        builder.define(FLYING, false);
        builder.define(HOVERING, false);
        this.noPhysics = false;
        if (this.renderdata == null) {
            this.renderdata = new RenderInfo();
        }
        this.renderdata.rf1 = 0.0f;
        this.renderdata.rf2 = 0.0f;
        this.renderdata.rf3 = 0.0f;
        this.renderdata.rf4 = 0.0f;
        this.renderdata.ri1 = 0;
        this.renderdata.ri2 = 0;
        this.renderdata.ri3 = 0;
        this.renderdata.ri4 = 0;
    }

    public int mygetMaxHealth() {
        return 1500;
    }

    @Override
    public byte getControlState() {
        return this.entityData.get(CONTROL_STATE);
    }

    @Override
    public void setControlState(byte state) {
        this.entityData.set(CONTROL_STATE, state);
    }

    @Override
    public boolean isFlying() {
        return this.entityData.get(FLYING);
    }

    @Override
    public void setFlying(boolean flying) {
        this.entityData.set(FLYING, flying);
    }

    @Override
    public boolean isHovering() {
        return this.entityData.get(HOVERING);
    }

    @Override
    public void setHovering(boolean hovering) {
        this.entityData.set(HOVERING, hovering);
    }

    @Override
    public void syncRiderFlightActivity(boolean airborne) {
        if (this.level().isClientSide) {
            this.entityData.set(ACTIVITY, airborne ? 1 : 0);
            return;
        }
        this.setActivity(airborne ? 1 : 0);
    }

    @Override
    public void move(net.minecraft.world.entity.MoverType type, Vec3 pos) {
        super.move(type, this.mountFlight.prepareRiddenMove(pos));
        this.mountFlight.finishRiddenMove();
    }

    public int getThePrinceTeenHealth() {
        return (int) this.getHealth();
    }

    public int getHead1Ext() {
        return this.entityData.get(HEAD1_EXT);
    }

    public int getHead2Ext() {
        return this.entityData.get(HEAD2_EXT);
    }

    public int getHead3Ext() {
        return this.entityData.get(HEAD3_EXT);
    }

    public void setHead1Ext(int par1) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(HEAD1_EXT, par1);
    }

    public void setHead2Ext(int par1) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(HEAD2_EXT, par1);
    }

    public void setHead3Ext(int par1) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(HEAD3_EXT, par1);
    }

    public int getThePrinceTeenFire() {
        return this.entityData.get(THE_PRINCE_TEEN_FIRE);
    }

    public void setThePrinceTeenFire(int par1) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(THE_PRINCE_TEEN_FIRE, par1);
    }

    public RenderInfo getRenderInfo() {
        return this.renderdata;
    }

    public void setRenderInfo(RenderInfo r) {
        this.renderdata.rf1 = r.rf1;
        this.renderdata.rf2 = r.rf2;
        this.renderdata.rf3 = r.rf3;
        this.renderdata.rf4 = r.rf4;
        this.renderdata.ri1 = r.ri1;
        this.renderdata.ri2 = r.ri2;
        this.renderdata.ri3 = r.ri3;
        this.renderdata.ri4 = r.ri4;
    }

    @Override
    public void jumpFromGround() {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.25, 0.0));
        super.jumpFromGround();
    }

    @Override
    protected int decreaseAirSupply(int airSupply) {
        return airSupply;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (RoyalPetFollowHelper.isStayingPut(this)) {
            return null;
        }
        if (this.getActivity() == 1 && !this.onGround() && this.getPassengers().isEmpty()) {
            return ChaosSounds.ROAR;
        }
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return ChaosSounds.ALO_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ChaosSounds.ALO_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    @Override
    public float getVoicePitch() {
        return 0.75f;
    }

    @Override
    public boolean isPushable() {
        // 1.7.10 canBePushed was false, but collideWithNearbyEntities still shoved the mount.
        // 1.20 skips !isPushable in EntitySelector.pushableBy, so they become immovable walls.
        // Ice and Fire dragons keep vanilla push; block it only while ridden.
        return !this.isVehicle() && super.isPushable();
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public int getArmorValue() {
        return 18;
    }

    private ItemStack dropItemRand(Item index, int par1) {
        ItemStack is = new ItemStack(index, par1);
        ItemEntity var3 =
                new ItemEntity(
                        this.level(),
                        this.getX()
                                + (double) ChaosPersists.ChaosRand.nextInt(2)
                                - (double) ChaosPersists.ChaosRand.nextInt(2),
                        this.getY() + 1.0,
                        this.getZ()
                                + (double) ChaosPersists.ChaosRand.nextInt(2)
                                - (double) ChaosPersists.ChaosRand.nextInt(2),
                        is);
        this.level().addFreshEntity(var3);
        return is;
    }

    @Override
    protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel serverLevel, DamageSource source, boolean recentlyHit) {
        if (DatapackLoot.useEntityTable(this)) {
            return;
        }
        super.dropCustomDeathLoot(serverLevel, source, recentlyHit);
        if (ChaosPersists.ThePrinceEgg != null) {
            this.dropItemRand(ChaosPersists.ThePrinceEgg, 1);
        }
    }

    @Override
    public boolean doHurtTarget(Entity par1Entity) {
        double ks = 1.75;
        double inair = 0.1;
        float iskraken = 1.0f;
        if (par1Entity instanceof LivingEntity living) {
            if (par1Entity instanceof Kraken) {
                iskraken = 2.0f;
            }
            living.hurt(this.damageSources().mobAttack(this), iskraken * 45.0f);
            float f3 = (float) Math.atan2(living.getZ() - this.getZ(), living.getX() - this.getX());
            if (!living.isAlive() || par1Entity instanceof Player) {
                inair *= 2.0;
            }
            living.push(Math.cos(f3) * ks, inair, Math.sin(f3) * ks);
            if (living.getHealth() <= 0.0f) {
                ++this.kill_count;
            }
        }
        return true;
    }

    @Override
    public boolean hurt(DamageSource par1DamageSource, float par2) {
        boolean ret = false;
        Entity e;
        if (this.hurt_timer > 0) {
            return false;
        }
        if (par1DamageSource.is(DamageTypes.CACTUS)) {
            return ret;
        }
        if (par1DamageSource.is(DamageTypes.IN_FIRE)) {
            return ret;
        }
        if (par1DamageSource.is(DamageTypes.ON_FIRE)) {
            return ret;
        }
        if (par1DamageSource.is(DamageTypes.LAVA)) {
            return ret;
        }
        if (par1DamageSource.is(DamageTypes.IN_WALL)) {
            return ret;
        }
        e = par1DamageSource.getEntity();
        if (e instanceof BetterFireball bf && bf.shootingEntity == this) {
            return false;
        }
        if (par1DamageSource.getDirectEntity() instanceof BetterFireball bf2 && bf2.shootingEntity == this) {
            return false;
        }
        if (!this.level().isClientSide) {
            this.setOrderedToSit(false);
            this.setActivity(1);
        }
        e = par1DamageSource.getEntity();
        if (e instanceof BetterFireball) {
            e.discard();
            return ret;
        }
        if (e instanceof SmallFireball) {
            e.discard();
            return ret;
        }
        // 1.7.10 only ignored same-stage teens; isSuitableTarget rejects all royalty, so ignore
        // the whole family here to prevent regal family feuds from collateral / retaliation.
        if (MyUtils.isRoyalty(e) || e instanceof Spyro) {
            return false;
        }
        ret = super.hurt(par1DamageSource, par2);
        this.hurt_timer = 20;
        if (e instanceof LivingEntity living
                && !this.level().isClientSide
                && MyUtils.isValidAggroTarget(living)
                && !MyUtils.isRoyalty(living)) {
            if (this.isTame() && e instanceof Player) {
                return false;
            }
            this.setTarget(living);
            this.getNavigation().moveTo(living, 1.2);
            ret = true;
        }
        return ret;
    }

    @Override
    protected void customServerAiStep() {
        if (this.isTame()
                && !RoyalPetFollowHelper.isStayingPut(this)
                && this.getPassengers().isEmpty()
                && this.dismountCooldown == 0) {
            this.setActivity(1);
        }
        PetCombatHelper.tickPetCombat(this);
        if (this.isTame() && !RoyalPetFollowHelper.isStayingPut(this)) {
            RoyalPetFollowHelper.syncRoyalFollow(this);
        }
        LivingEntity e;
        if (this.getActivity() == 0 && this.getPassengers().isEmpty() && !this.lacksGroundSupport()) {
            super.customServerAiStep();
        }
        if (!RoyalPetFollowHelper.isStayingPut(this)
                && this.dismountCooldown == 0
                && this.getActivity() == 0
                && this.getPassengers().isEmpty()
                && this.level().getDifficulty() != Difficulty.PEACEFUL
                && this.getRandom().nextInt(10) == 1) {
            LivingEntity prior = this.getTarget();
            e = PetCombatHelper.resolveCombatTarget(this, prior, this::findSomethingToAttack);
            if (e != prior) {
                this.setTarget(e);
            }
            if (e != null) {
                this.setActivity(1);
            } else {
                this.setAttacking(0);
            }
        }
        if ((ChaosPersists.PrinceAutoGrow != 0 || this.ok_to_grow != 0)
                && this.kill_count > 25
                && this.day_count > 10) {
            Entity ent =
                    spawnCreature(
                            this.level(),
                            "The Young Adult Prince",
                            this.getX(),
                            this.getY(),
                            this.getZ());
            if (ent != null) {
                transferTameToAdult(ent, this.isTame() ? this.getOwnerUUID() : null);
                this.discard();
            }
        }
        if (this.is_day == 0) {
            this.is_day = 1;
            if (!this.level().isDay()) {
                this.is_day = -1;
            }
        } else {
            if (this.is_day == -1 && this.level().isDay()) {
                ++this.day_count;
            }
            this.is_day = 1;
            if (!this.level().isDay()) {
                this.is_day = -1;
            }
        }
    }

    public void always_do() {
        if (this.getRandom().nextInt(250) == 1 && this.getHealth() < (float) this.mygetMaxHealth()) {
            this.heal(2.0f);
        }
        if (this.getRandom().nextInt(250) == 0) {
            this.setTarget(null);
        }
        if (RoyalPetFollowHelper.isStayingPut(this)) {
            if (!this.level().isClientSide) {
                this.setNoGravity(false);
                this.noPhysics = false;
                if (this.getNavigation() != null) {
                    this.getNavigation().stop();
                }
            }
            return;
        }
        if (this.dismountCooldown > 0) {
            return;
        }
        this.owner_flying = 0;
        if (this.isTame()
                && this.getOwner() instanceof Player owner
                && owner.getAbilities().flying
                && this.getPassengers().isEmpty()) {
            this.owner_flying = 1;
        }
        if (this.isTame() && this.getPassengers().isEmpty()) {
            this.setActivity(1);
        } else if (this.getRandom().nextInt(50) == 1
                && !this.target_in_sight
                && this.getPassengers().isEmpty()) {
            if (this.getRandom().nextInt(15) == 1) {
                this.setActivity(1);
            } else {
                this.setActivity(0);
            }
        }
    }

    public void fly_with_rider() {
        LivingEntity e;
        if (this.isDeadOrDying()) {
            return;
        }
        if (RoyalPetFollowHelper.isStayingPut(this)) {
            return;
        }
        if (this.level().isClientSide) {
            return;
        }
        if (this.getRandom().nextInt(5) == 1 && this.level().getDifficulty() != Difficulty.PEACEFUL) {
            LivingEntity prior = this.getTarget();
            e = PetCombatHelper.resolveCombatTarget(this, prior, this::findSomethingToAttack);
            if (e != prior) {
                this.setTarget(e);
            }
            if (e != null) {
                this.setAttacking(1);
                if (this.distanceToSqr(e)
                        < (double) ((8.0f + e.getBbWidth() / 2.0f) * (8.0f + e.getBbWidth() / 2.0f))) {
                    this.doHurtTarget(e);
                } else if (this.distanceToSqr(e) > 100.0
                        && this.distanceToSqr(e) < 625.0
                        && !this.isInWater()
                        && this.getThePrinceTeenFire() != 0) {
                    this.shoot_something(e.getX(), e.getY(), e.getZ());
                }
            } else {
                this.setAttacking(0);
            }
        }
    }

    private boolean isSuitableTarget(LivingEntity par1EntityLiving, boolean par2) {
        if (this.level().getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (par1EntityLiving == null) {
            return false;
        }
        if (par1EntityLiving == this) {
            return false;
        }
        if (MyUtils.shouldSkipCombatTarget(this, par1EntityLiving)) {
            return false;
        }
        if (!par1EntityLiving.isAlive()) {
            return false;
        }
        if (!this.hasLineOfSight(par1EntityLiving)) {
            return false;
        }
        if (MyUtils.isRoyalty(par1EntityLiving)) {
            return false;
        }
        if (this.isTame() && !PetCombatHelper.wantsPetToAttack(this, par1EntityLiving)) {
            return false;
        }
        if (PetCombatHelper.isAutoHostileTarget(par1EntityLiving)) {
            return true;
        }
        if (par1EntityLiving instanceof Kraken) {
            return true;
        }
        if (par1EntityLiving instanceof Leon l) {
            if (l.isTame()) {
                return false;
            }
            return true;
        }
        if (par1EntityLiving instanceof WaterDragon l) {
            if (l.isTame()) {
                return false;
            }
            return true;
        }
        if (par1EntityLiving instanceof GammaMetroid l) {
            if (l.isTame()) {
                return false;
            }
            return true;
        }
        return false;
    }

    private LivingEntity findSomethingToAttack() {
        if (ChaosPersists.PlayNicely != 0) {
            return null;
        }
        List<LivingEntity> var5 =
                this.level()
                        .getEntitiesOfClass(
                                LivingEntity.class, this.getBoundingBox().inflate(25.0, 20.0, 25.0));
        Collections.sort(var5, this.targetSorter);
        for (LivingEntity var4 : var5) {
            if (!this.isSuitableTarget(var4, false)) {
                continue;
            }
            return var4;
        }
        return null;
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType spawnReason) {
        return false;
    }

    public boolean doesEntityNotTriggerPressurePlate() {
        return false;
    }


    public boolean canSeeTarget(double pX, double pY, double pZ) {
        HitResult hit =
                this.level()
                        .clip(
                                new ClipContext(
                                        new Vec3(this.getX(), this.getY() + 0.75, this.getZ()),
                                        new Vec3(pX, pY, pZ),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        this));
        return hit.getType() == HitResult.Type.MISS;
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void lerpTo(
            double par1, double par3, double par5, float par7, float par8, int par9) {
        if (this.isControlledByLocalInstance()) {
            return;
        }
        super.lerpTo(par1, par3, par5, par7, par8, par9);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void lerpMotion(double par1, double par3, double par5) {
        if (!this.isControlledByLocalInstance()) {
            super.lerpMotion(par1, par3, par5);
        }
    }

    @Override
    public void tick() {
        LivingEntity e;
        if (this.isDeadOrDying()) {
            this.noPhysics = false;
            if (!this.level().isClientSide) {
                this.setNoGravity(false);
            }
            MyUtils.clearChaosFlight(this);
            super.tick();
            return;
        }
        if (this.dismountCooldown > 0) {
            --this.dismountCooldown;
        }
        if (!this.level().isClientSide && this.getRemainingFireTicks() > 0) {
            this.clearFire();
        }
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue((double) this.moveSpeed);
        this.mountFlight.tick();
        if (!this.level().isClientSide
                && this.getPassengers().isEmpty()
                && this.getActivity() == 0) {
            this.setNoGravity(false);
            this.noPhysics = false;
        }
        super.tick();
        if (RoyalPetFollowHelper.isStayingPut(this) && this.getPassengers().isEmpty()) {
            this.noPhysics = false;
            if (!this.level().isClientSide) {
                this.setNoGravity(false);
            }
        } else if (this.getRidingPlayer() != null) {
            this.noPhysics = false;
        } else {
            this.noPhysics = this.getActivity() != 0;
            if (!this.level().isClientSide && this.getActivity() != 0 && this.getPassengers().isEmpty()) {
                this.setNoGravity(true);
            }
        }
        if (!this.level().isClientSide) {
            int i;
            if (this.getRandom().nextInt(10) == 1) {
                i = this.getRandom().nextInt(3);
                if (i == 0) {
                    this.head1dir = 2;
                }
                if (i == 1) {
                    this.head1dir = -2;
                }
                if (i == 2) {
                    this.head1dir = 0;
                }
            }
            if (this.getRandom().nextInt(10) == 1) {
                i = this.getRandom().nextInt(3);
                if (i == 0) {
                    this.head2dir = 2;
                }
                if (i == 1) {
                    this.head2dir = -2;
                }
                if (i == 2) {
                    this.head2dir = 0;
                }
            }
            if (this.getRandom().nextInt(10) == 1) {
                i = this.getRandom().nextInt(3);
                if (i == 0) {
                    this.head3dir = 2;
                }
                if (i == 1) {
                    this.head3dir = -2;
                }
                if (i == 2) {
                    this.head3dir = 0;
                }
            }
            this.head1ext += this.head1dir;
            if (this.head1ext < 0) {
                this.head1ext = 0;
            }
            if (this.head1ext > 60) {
                this.head1ext = 60;
            }
            this.head2ext += this.head2dir;
            if (this.head2ext < 0) {
                this.head2ext = 0;
            }
            if (this.head2ext > 60) {
                this.head2ext = 60;
            }
            this.head3ext += this.head3dir;
            if (this.head3ext < 0) {
                this.head3ext = 0;
            }
            if (this.head3ext > 60) {
                this.head3ext = 60;
            }
            this.setHead1Ext(this.head1ext);
            this.setHead2Ext(this.head2ext);
            this.setHead3Ext(this.head3ext);
        }
        if (this.hurt_timer > 0) {
            --this.hurt_timer;
        }
        if (this.getActivity() == 1 && this.isAirborneForWingSound()) {
            ++this.wing_sound;
            if (this.wing_sound > 20) {
                if (!this.level().isClientSide && ChaosSounds.MOTHRA_WINGS != null) {
                    this.level()
                            .playSound(
                                    null,
                                    this.getX(),
                                    this.getY(),
                                    this.getZ(),
                                    ChaosSounds.MOTHRA_WINGS,
                                    SoundSource.NEUTRAL,
                                    0.5f,
                                    1.0f);
                }
                this.wing_sound = 0;
            }
        }
        if (this.isInWater()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.07, 0.0));
        }
        if (!this.level().isClientSide
                && this.getActivity() == 0
                && this.isTame()
                && this.getOwner() != null
                && !RoyalPetFollowHelper.isStayingPut(this)
                && this.getPassengers().isEmpty()
                && this.dismountCooldown == 0
                && this.distanceToSqr((e = this.getOwner())) > 400.0) {
            this.setActivity(1);
        }
        this.applyLandingFallIfNeeded();
    }

    private boolean isAirborneForWingSound() {
        return this.level()
                .getBlockState(
                        BlockPos.containing(this.getX(), this.getBoundingBox().minY - 0.4, this.getZ()))
                .isAir();
    }

    private void fly_without_rider() {
        if (this.getNavigation() != null) {
            this.getNavigation().stop();
        }
        Vec3 dm = this.getDeltaMovement();
        double mx = dm.x;
        double my = dm.y;
        double mz = dm.z;
        Block bid;
        int xdir = 1;
        int zdir = 1;
        int keep_trying = 10;
        boolean do_new = false;
        double ox = 0.0;
        double oy = 0.0;
        double oz = 0.0;
        boolean has_owner = false;
        LivingEntity e = null;
        double speed_factor = 0.5;
        double var1 = 0.0;
        double var3 = 0.0;
        double var5 = 0.0;
        double obstruction_factor = 0.0;
        boolean toofar = false;
        if (this.currentFlightTarget == null) {
            do_new = true;
            this.currentFlightTarget = new BlockPos((int) this.getX(), (int) this.getY(), (int) this.getZ());
        }
        if (!this.getPassengers().isEmpty()) {
            return;
        }
        if (RoyalPetFollowHelper.isStayingPut(this)) {
            return;
        }
        if (this.getY() < (double) this.currentFlightTarget.getY() + 2.0) {
            my *= 0.7;
        } else if (this.getY() > (double) this.currentFlightTarget.getY() - 2.0) {
            my *= 0.5;
        } else {
            my *= 0.61;
        }
        if (this.getRandom().nextInt(300) == 1) {
            do_new = true;
        }
        if (this.isTame() && this.getOwner() != null) {
            e = this.getOwner();
            has_owner = true;
            ox = e.getX();
            oy = e.getY();
            oz = e.getZ();
            if (this.distanceToSqr(e) > 400.0 && !RoyalPetFollowHelper.isStayingPut(this)) {
                toofar = true;
                this.target_in_sight = false;
                this.setAttacking(0);
                this.setOrderedToSit(false);
                this.flyaway = 0;
                do_new = true;
            }
        }
        if (this.flyaway > 0) {
            --this.flyaway;
        }
        if (this.isTame() && this.getHealth() / (float) this.mygetMaxHealth() < 0.25f) {
            this.setAttacking(0);
            this.target_in_sight = false;
            this.setTarget(null);
            if (has_owner) {
                do_new = true;
            }
        }
        if (!toofar
                && this.flyaway == 0
                && this.level().getDifficulty() != Difficulty.PEACEFUL
                && this.getRandom().nextInt(7) == 1) {
            LivingEntity prior = this.getTarget();
            e = PetCombatHelper.resolveCombatTarget(this, prior, this::findSomethingToAttack);
            if (e != prior) {
                this.setTarget(e);
            }
            if (e != null) {
                if (this.isTame() && this.getHealth() / (float) this.mygetMaxHealth() < 0.25f) {
                    this.setActivity(1);
                    this.setAttacking(0);
                    this.target_in_sight = false;
                    do_new = has_owner;
                    if (!has_owner) {
                        this.currentFlightTarget =
                                new BlockPos(
                                        (int) (this.getX() + (this.getX() - e.getX())),
                                        (int) (this.getY() + 1.0),
                                        (int) (this.getZ() + (this.getZ() - e.getZ())));
                    }
                } else {
                    this.setActivity(1);
                    this.setAttacking(1);
                    this.target_in_sight = true;
                    this.currentFlightTarget =
                            new BlockPos((int) e.getX(), (int) (e.getY() + 1.0), (int) e.getZ());
                    do_new = false;
                    if (this.distanceToSqr(e)
                            < (double) ((8.0f + e.getBbWidth() / 2.0f) * (8.0f + e.getBbWidth() / 2.0f))) {
                        this.doHurtTarget(e);
                        this.flyaway = 5 + this.getRandom().nextInt(15);
                        do_new = true;
                    } else if (this.distanceToSqr(e) < 400.0
                            && !this.isInWater()
                            && this.getThePrinceTeenFire() != 0
                            && this.getRandom().nextInt(2) == 1) {
                        this.shoot_something(e.getX(), e.getY(), e.getZ());
                    }
                }
            } else {
                this.target_in_sight = false;
                this.flyaway = 0;
                this.setAttacking(0);
            }
        }
        if (this.currentFlightTarget.distToCenterSqr(this.getX(), this.getY(), this.getZ()) < 2.1) {
            do_new = true;
        }
        if (do_new && !this.target_in_sight || do_new && this.flyaway != 0) {
            bid = Blocks.STONE;
            while (bid != Blocks.AIR && keep_trying != 0) {
                int gox = (int)this.getX();
                int goy = (int)this.getY();
                int goz = (int)this.getZ();
                if (has_owner) {
                    gox = (int) ox;
                    goy = (int) oy;
                    goz = (int) oz;
                    if (this.owner_flying == 0) {
                        zdir = this.getRandom().nextInt(14) + 5;
                        xdir = this.getRandom().nextInt(14) + 5;
                    } else {
                        zdir = this.getRandom().nextInt(6);
                        xdir = this.getRandom().nextInt(6);
                    }
                } else {
                    zdir = this.getRandom().nextInt(10) + 16;
                    xdir = this.getRandom().nextInt(10) + 16;
                }
                if (this.getRandom().nextInt(2) == 1) {
                    zdir = - zdir;
                }
                if (this.getRandom().nextInt(2) == 1) {
                    xdir = - xdir;
                }
                this.currentFlightTarget = new BlockPos(gox + xdir, goy + this.getRandom().nextInt(9 + this.owner_flying * 2) - 4, goz + zdir);
                bid = this.level().getBlockState(this.currentFlightTarget).getBlock();
                if (bid == Blocks.AIR && !this.canSeeTarget((double)this.currentFlightTarget.getX(), (double)this.currentFlightTarget.getY(), (double)this.currentFlightTarget.getZ())) {
                    bid = Blocks.STONE;
                }
                --keep_trying;
            }
        }
        obstruction_factor = 0.0;
        // Match ThePrinceTeen: horizontal speed for kMax after targeting/damping, not at method entry.
        double velocity = Math.sqrt(mx * mx + mz * mz);
        // Match ThePrinceTeen: small inner loop only — large scanDist*2 loops stacked huge Y boosts (random "rocket up").
        int kMax = 2 + (int)(Math.max(0.0, velocity) * 4.0);
        if (kMax < 2) {
            kMax = 2;
        }
        if (kMax > 24) {
            kMax = 24;
        }
        for (int k = 1; k < kMax; ++k) {
            for (int i = 1; i < 4; ++i) {
                double dz;
                double dx = (double)i * Math.cos(Math.toRadians(this.getYRot() + 90.0f));
                bid = this.level().getBlockState(new BlockPos((int)(this.getX() + dx), (int)this.getY() - k, (int)(this.getZ() + (dz = (double)i * Math.sin(Math.toRadians(this.getYRot() + 90.0f)))))).getBlock();
                if (bid == Blocks.AIR) continue;
                obstruction_factor += 0.05;
            }
        }
        my += obstruction_factor * 0.05;
        this.setPos(this.getX(), this.getY() + obstruction_factor * 0.05, this.getZ());
        speed_factor = 0.5;
        if (this.owner_flying != 0) {
            speed_factor = 1.75;
            if (this.isTame() && this.getOwner() != null && this.distanceToSqr(this.getOwner()) > 64.0) {
                speed_factor = 3.5;
            }
        }
        MyUtils.applyOreSpawnPrinceFlight(
                this,
                (double) this.currentFlightTarget.getX() + 0.5,
                (double) this.currentFlightTarget.getY() + 0.1,
                (double) this.currentFlightTarget.getZ() + 0.5,
                1.0,
                1.0,
                speed_factor);
        MyUtils.applyChaosFlightMovement(this);
    }

    @Override
    public void aiStep() {
        if (this.isDeadOrDying()) {
            super.aiStep();
            return;
        }
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue((double) this.moveSpeed);
        if (this.currentFlightTarget == null) {
            this.currentFlightTarget = BlockPos.containing(this.getX(), this.getY(), this.getZ());
        }
        super.aiStep();
        if (this.isInWater()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.07, 0.0));
        }
        if (!this.level().isClientSide) {
            if (this.getActivity() != 0) {
                if (!this.getPassengers().isEmpty()) {
                    this.fly_with_rider();
                    Entity rider = this.getFirstPassenger();
                    if (rider != null && !rider.isAlive()) {
                        this.ejectPassengers();
                    }
                } else if (!RoyalPetFollowHelper.isStayingPut(this)) {
                    this.fly_without_rider();
                }
            }
            this.always_do();
        }
    }

    private boolean isPlayerWithinPrinceReach(Player player, double maxCenterDistSq, double inflate) {
        if (player.distanceToSqr(this) <= maxCenterDistSq) {
            return true;
        }
        return this.getBoundingBox().inflate(inflate, inflate, inflate).contains(player.position());
    }

    private InteractionResult toggleSitStay(Player player) {
        if (!this.level().isClientSide) {
            PetOrderInteract.toggleSit(player, this);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    public boolean feedDiamondBlock(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PetOrderInteract.isDiamondBlock(stack)) {
            return false;
        }
        if (!this.level().isClientSide) {
            this.setTame(true, true);
            this.setOwnerUUID(player.getUUID());
            spawnTamingParticles(true);
            this.level().broadcastEntityEvent(this, (byte) 7);
            this.heal((float) this.mygetMaxHealth() - this.getHealth());
            this.ok_to_grow = 1;
            this.kill_count = 1000;
            this.day_count = 1000;
            this.setOrderedToSit(false);
            this.setActivity(1);
            this.diamondFeedTick = this.level().getGameTime();
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (stack.isEmpty()) {
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
        }
        return true;
    }

    @Override
    public InteractionResult mobInteract(Player par1EntityPlayer, InteractionHand hand) {
        ItemStack var2 = par1EntityPlayer.getItemInHand(hand);
        if (!this.level().isClientSide && this.level().getGameTime() == this.diamondFeedTick) {
            return InteractionResult.SUCCESS;
        }
        if (var2.isEmpty()) {
            var2 = ItemStack.EMPTY;
        } else if (var2.getCount() <= 0) {
            par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
            var2 = ItemStack.EMPTY;
        }
        if (par1EntityPlayer.getVehicle() == this) {
            if (!var2.isEmpty() && var2.is(Items.STICK) && this.isOwnedBy(par1EntityPlayer)) {
                return this.toggleSitStay(par1EntityPlayer);
            }
            return InteractionResult.PASS;
        }
        if (this.feedDiamondBlock(par1EntityPlayer, hand)) {
            return InteractionResult.SUCCESS;
        }
        if (this.isTame()) {
            if (!this.isOwnedBy(par1EntityPlayer)) {
                return super.mobInteract(par1EntityPlayer, hand);
            }
            if (PetOrderInteract.isSitOrder(var2, par1EntityPlayer, false)
                    && this.isPlayerWithinPrinceReach(par1EntityPlayer, 64.0, 3.0)) {
                return this.toggleSitStay(par1EntityPlayer);
            }
            if (var2.isEmpty()) {
                if (!this.level().isClientSide) {
                    this.setOrderedToSit(false);
                    this.setActivity(1);
                    par1EntityPlayer.startRiding(this);
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
            if (!var2.isEmpty() && var2.is(Items.BEEF) && par1EntityPlayer.distanceToSqr(this) < 25.0) {
                if (this.level().isClientSide) {
                    spawnTamingParticles(true);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                }
                if ((float) this.mygetMaxHealth() > this.getHealth()) {
                    this.heal((float) this.mygetMaxHealth() - this.getHealth());
                }
                if (!par1EntityPlayer.getAbilities().instabuild) {
                    var2.shrink(1);
                    if (var2.isEmpty()) {
                        par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (!var2.isEmpty() && par1EntityPlayer.distanceToSqr(this) < 25.0) {
                FoodProperties var3 = MyUtils.getMeatFood(var2, this);
                if (var3 != null) {
                    if (!this.level().isClientSide) {
                        if ((float) this.mygetMaxHealth() > this.getHealth()) {
                            this.heal((float) (var3.nutrition() * 10));
                        }
                        spawnTamingParticles(true);
                        this.level().broadcastEntityEvent(this, (byte) 7);
                    }
                    if (!par1EntityPlayer.getAbilities().instabuild) {
                        var2.shrink(1);
                        if (var2.isEmpty()) {
                            par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                        }
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            if (!var2.isEmpty()
                    && var2.is(Blocks.ICE.asItem())
                    && par1EntityPlayer.distanceToSqr(this) < 25.0) {
                if (this.getThePrinceTeenFire() == 0) {
                    return InteractionResult.SUCCESS;
                }
                if (!this.level().isClientSide) {
                    spawnTamingParticles(true);
                    this.level().broadcastEntityEvent(this, (byte) 6);
                    this.setThePrinceTeenFire(0);
                    par1EntityPlayer.displayClientMessage(
                            Component.literal("Fireballs extinguished."), true);
                }
                if (!par1EntityPlayer.getAbilities().instabuild) {
                    var2.shrink(1);
                    if (var2.isEmpty()) {
                        par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (!var2.isEmpty()
                    && var2.is(Items.FLINT_AND_STEEL)
                    && par1EntityPlayer.distanceToSqr(this) < 25.0) {
                if (!this.level().isClientSide) {
                    spawnTamingParticles(true);
                    this.level().broadcastEntityEvent(this, (byte) 6);
                    this.setThePrinceTeenFire(1);
                    par1EntityPlayer.displayClientMessage(
                            Component.literal("Fireballs lit!"), true);
                }
                if (!par1EntityPlayer.getAbilities().instabuild) {
                    var2.shrink(1);
                    if (var2.isEmpty()) {
                        par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (!var2.isEmpty()
                    && var2.is(Items.DIAMOND)
                    && par1EntityPlayer.distanceToSqr(this) < 25.0
                    && !this.level().isClientSide) {
                Entity ent =
                        spawnCreature(
                                this.level(),
                                "The Prince",
                                this.getX(),
                                this.getY(),
                                this.getZ());
                if (ent != null) {
                    transferTameToPrince(ent, par1EntityPlayer.getUUID(), this.isTame());
                    this.discard();
                }
                if (!par1EntityPlayer.getAbilities().instabuild) {
                    var2.shrink(1);
                    if (var2.isEmpty()) {
                        par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (this.isTame()
                    && !var2.isEmpty()
                    && var2.is(Items.NAME_TAG)
                    && par1EntityPlayer.distanceToSqr(this) < 25.0
                    && this.isOwnedBy(par1EntityPlayer)) {
                this.setCustomName(var2.getHoverName());
                if (!par1EntityPlayer.getAbilities().instabuild) {
                    var2.shrink(1);
                    if (var2.isEmpty()) {
                        par1EntityPlayer.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(par1EntityPlayer, hand);
    }

    public boolean isWheat(ItemStack par1ItemStack) {
        return !par1ItemStack.isEmpty() && par1ItemStack.is(Items.BEEF);
    }

    public int getAttacking() {
        return this.entityData.get(ATTACKING);
    }

    public void setAttacking(int par1) {
        if (this.level() != null && this.level().isClientSide) {
            return;
        }
        this.entityData.set(ATTACKING, par1);
    }

    public int getActivity() {
        return this.entityData.get(ACTIVITY);
    }

    public void setActivity(int par1) {
        if (this.level() != null && this.level().isClientSide) {
            return;
        }
        if (par1 != 0 && this.getNavigation() != null) {
            this.getNavigation().stop();
        }
        this.entityData.set(ACTIVITY, par1);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        if (!this.getPassengers().isEmpty()) {
            return false;
        }
        if (this.isTame()) {
            return false;
        }
        return true;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ThePrinceTeenAttacking", this.getAttacking());
        tag.putInt("ThePrinceTeenActivity", this.getActivity());
        tag.putInt("ThePrinceTeenFire", this.getThePrinceTeenFire());
        tag.putInt("SpyroGrow", this.ok_to_grow);
        tag.putInt("SpyroKill", this.kill_count);
        tag.putInt("SpyroDay", this.day_count);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setAttacking(tag.getInt("ThePrinceTeenAttacking"));
        this.setActivity(tag.getInt("ThePrinceTeenActivity"));
        this.setThePrinceTeenFire(tag.getInt("ThePrinceTeenFire"));
        this.ok_to_grow = tag.getInt("SpyroGrow");
        this.kill_count = tag.getInt("SpyroKill");
        this.day_count = tag.getInt("SpyroDay");
        this.refreshDimensions();
    }

    public int getPrinceKillCount() {
        return this.kill_count;
    }

    public int getPrinceDayCount() {
        return this.day_count;
    }

    public boolean isPrinceGrowthItemFed() {
        return this.ok_to_grow != 0;
    }

    public static Entity spawnCreature(Level level, String par1, double par2, double par4, double par6) {
        ResourceLocation res =
                par1.contains(":")
                        ? ResourceLocation.parse(par1)
                        : ResourceLocation.fromNamespaceAndPath(
                                "chaospersists", par1.toLowerCase(Locale.ROOT).replace(' ', '_'));
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(res);
        if (type == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Entity entity = type.create(serverLevel);
        if (entity == null) {
            return null;
        }
        entity.moveTo(par2, par4, par6, level.getRandom().nextFloat() * 360.0f, 0.0f);
        if (!serverLevel.addFreshEntity(entity)) {
            return null;
        }
        return entity;
    }

    private void transferTameToPrince(Entity ent, UUID ownerUuid, boolean fromTeenTamed) {
        if (ent instanceof ThePrince prince) {
            if (fromTeenTamed) {
                prince.setTame(true, true);
                if (ownerUuid != null) {
                    prince.setOwnerUUID(ownerUuid);
                }
            }
            prince.set_ok_to_grow();
        } else if ("ThePrince".equals(ent.getClass().getSimpleName())) {
            try {
                if (fromTeenTamed) {
                    ent.getClass().getMethod("setTame", boolean.class).invoke(ent, Boolean.TRUE);
                    if (ownerUuid != null) {
                        ent.getClass().getMethod("setOwnerUUID", UUID.class).invoke(ent, ownerUuid);
                    }
                }
                ent.getClass().getMethod("set_ok_to_grow").invoke(ent);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        ThePrince.copyPrinceControlState(ent, this);
    }

    private void transferTameToAdult(Entity ent, UUID ownerUuid) {
        if (ent instanceof TamableAnimal tame) {
            tame.setTame(true, true);
            if (ownerUuid != null) {
                tame.setOwnerUUID(ownerUuid);
            }
        }
        ThePrince.copyPrinceControlState(ent, this);
    }

    private void shoot_something(double x, double y, double z) {
        double rr;
        double rhdir;
        double rdd;
        double pi = 3.1415926545;
        int which = this.getRandom().nextInt(3);
        if (which == 0) {
            rr = Math.atan2(z - this.getZ(), x - this.getX());
            rdd =
                    Math.abs(
                                    rr
                                            - (rhdir =
                                                    Math.toRadians((this.getYRot() + 90.0f) % 360.0f)))
                            % (pi * 2.0);
            if (rdd > pi) {
                rdd -= pi * 2.0;
            }
            if ((rdd = Math.abs(rdd)) < 0.5) {
                this.firecanon(x, y, z);
            }
        } else if (which == 1) {
            rr = Math.atan2(z - this.getZ(), x - this.getX());
            rdd =
                    Math.abs(
                                    rr
                                            - (rhdir =
                                                    Math.toRadians((this.getYRot() + 90.0f) % 360.0f)))
                            % (pi * 2.0);
            if (rdd > pi) {
                rdd -= pi * 2.0;
            }
            if ((rdd = Math.abs(rdd)) < 0.5) {
                this.firecanonl(x, y, z);
            }
        } else {
            rr = Math.atan2(z - this.getZ(), x - this.getX());
            rdd =
                    Math.abs(
                                    rr
                                            - (rhdir =
                                                    Math.toRadians((this.getYRot() + 90.0f) % 360.0f)))
                            % (pi * 2.0);
            if (rdd > pi) {
                rdd -= pi * 2.0;
            }
            if ((rdd = Math.abs(rdd)) < 0.5) {
                this.firecanoni(x, y, z);
            }
        }
    }

    private void firecanon(double x, double y, double z) {
        double yoff = 3.5;
        double xzoff = 6.0;
        double cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot()));
        double cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot()));
        float r1 = 5.0f * (this.getRandom().nextFloat() - this.getRandom().nextFloat());
        float r2 = 3.0f * (this.getRandom().nextFloat() - this.getRandom().nextFloat());
        float r3 = 5.0f * (this.getRandom().nextFloat() - this.getRandom().nextFloat());
        BetterFireball bf =
                new BetterFireball(
                        this.level(),
                        this,
                        x - cx + (double) r1,
                        y + 0.25 - (this.getY() + yoff) + (double) r2,
                        z - cz + (double) r3);
        bf.moveTo(cx, this.getY() + yoff, cz, this.getYRot(), 0.0f);
        bf.setBig();
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.ARROW_SHOOT,
                        this.getSoundSource(),
                        1.0f,
                        1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
        this.level().addFreshEntity(bf);
    }

    private void firecanonl(double x, double y, double z) {
        double yoff = 3.5;
        double xzoff = 6.0;
        double cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot()));
        double cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot()));
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.ARROW_SHOOT,
                        this.getSoundSource(),
                        1.0f,
                        1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
        ThunderBolt lb =
                new ThunderBolt(
                        ChaosPersists.ENTITY_TYPE_THUNDER_BOLT.get(), cx, this.getY() + yoff, cz, this.level());
        lb.moveTo(cx, this.getY() + yoff, cz, 0.0f, 0.0f);
        double var3 = x - lb.getX();
        double var5 = y + 0.25 - lb.getY();
        double var7 = z - lb.getZ();
        float var9 = Mth.sqrt((float) (var3 * var3 + var7 * var7)) * 0.2f;
        lb.shoot(var3, var5 + (double) var9, var7, 1.4f, 4.0f);
        Vec3 lbdm = lb.getDeltaMovement();
        lb.setDeltaMovement(lbdm.x * 3.0, lbdm.y * 3.0, lbdm.z * 3.0);
        this.level().addFreshEntity(lb);
    }

    private void firecanoni(double x, double y, double z) {
        double yoff = 3.5;
        double xzoff = 6.0;
        double cx = this.getX() - xzoff * Math.sin(Math.toRadians(this.getYRot()));
        double cz = this.getZ() + xzoff * Math.cos(Math.toRadians(this.getYRot()));
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.ARROW_SHOOT,
                        this.getSoundSource(),
                        1.0f,
                        1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
        IceBall lb =
                new IceBall(
                        ChaosPersists.ENTITY_TYPE_ICE_BALL.get(), cx, this.getY() + yoff, cz, this.level());
        lb.setIceMaker(1);
        lb.moveTo(cx, this.getY() + yoff, cz, 0.0f, 0.0f);
        double var3 = x - lb.getX();
        double var5 = y + 0.25 - lb.getY();
        double var7 = z - lb.getZ();
        float var9 = Mth.sqrt((float) (var3 * var3 + var7 * var7)) * 0.2f;
        lb.shoot(var3, var5 + (double) var9, var7, 1.4f, 4.0f);
        Vec3 lbdm = lb.getDeltaMovement();
        lb.setDeltaMovement(lbdm.x * 3.0, lbdm.y * 3.0, lbdm.z * 3.0);
        this.level().addFreshEntity(lb);
    }
}

