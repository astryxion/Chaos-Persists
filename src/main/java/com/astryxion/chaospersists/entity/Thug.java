package com.astryxion.chaospersists.entity;

import com.astryxion.chaospersists.core.ChaosPersists;
import com.astryxion.chaospersists.loot.DatapackLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import javax.annotation.Nullable;

/**
 * Legends prisoner AI and Chaos world spawn, using five OreSpawn criminal skins.
 * Separate from OreSpawn {@code BandP} criminals.
 */
public class Thug extends Monster {
    /** Legends 1.7.10 {@code EntityPrisoner.maxHealth}. */
    private static final float LEGENDS_MAX_HEALTH = 40.0F;
    /** Legends 1.7.10 {@code EntityPrisoner.attackDamage}. */
    private static final float LEGENDS_ATTACK_DAMAGE = 2.0F;
    private static final int SKIN_COUNT = 5;
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[SKIN_COUNT];

    static {
        for (int i = 0; i < TEXTURES.length; ++i) {
            TEXTURES[i] =
                    ResourceLocation.fromNamespaceAndPath(
                            "chaospersists", "textures/entity/thug/thug" + i + ".png");
        }
    }

    private static final EntityDataAccessor<Integer> SKIN_TYPE =
            SynchedEntityData.defineId(Thug.class, EntityDataSerializers.INT);

    private boolean typeInitialized = false;

    public Thug(EntityType<? extends Thug> type, Level level) {
        super(type, level);
        this.xpReward = 10;
        if (this.getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanFloat(true);
        }
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(
                1,
                new AvoidEntityGoal<>(this, Player.class, 16.0F, 1.5, 1.5) {
                    @Override
                    public boolean canUse() {
                        return Thug.this.isFleeing() && super.canUse();
                    }

                    @Override
                    public boolean canContinueToUse() {
                        return Thug.this.isFleeing() && super.canContinueToUse();
                    }
                });
        this.goalSelector.addGoal(
                2,
                new MeleeAttackGoal(this, 1.5, false) {
                    @Override
                    public boolean canUse() {
                        return !Thug.this.isFleeing() && super.canUse();
                    }

                    @Override
                    public boolean canContinueToUse() {
                        return !Thug.this.isFleeing() && super.canContinueToUse();
                    }
                });
        this.goalSelector.addGoal(
                3,
                new WaterAvoidingRandomStrollGoal(this, 1.0) {
                    @Override
                    public boolean canUse() {
                        return !Thug.this.isFleeing() && super.canUse();
                    }
                });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, LEGENDS_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, LEGENDS_ATTACK_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN_TYPE, 0);
    }

    public int getSkinType() {
        return this.entityData.get(SKIN_TYPE);
    }

    public void setSkinType(int type) {
        int clamped = type;
        if (clamped < 0) {
            clamped = 0;
        } else if (clamped >= TEXTURES.length) {
            clamped = TEXTURES.length - 1;
        }
        this.entityData.set(SKIN_TYPE, clamped);
        this.typeInitialized = true;
    }

    public ResourceLocation getTexture() {
        int type = this.getSkinType();
        if (type < 0 || type >= TEXTURES.length) {
            return TEXTURES[0];
        }
        return TEXTURES[type];
    }

    private boolean isFleeing() {
        return this.getHealth() < this.getMaxHealth() / 3.0F;
    }

    private void ensureTypeInitialized() {
        if (this.typeInitialized) {
            return;
        }
        this.setSkinType(this.random.nextInt(SKIN_COUNT));
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            @Nullable SpawnGroupData spawnData) {
        this.ensureTypeInitialized();
        this.applyLegendsCombatStats();
        this.setHealth(this.getMaxHealth());
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Type", this.getSkinType());
        tag.putBoolean("ThugTypeInitialized", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Type")) {
            this.setSkinType(tag.getInt("Type"));
        }
        this.typeInitialized = tag.getBoolean("ThugTypeInitialized") || tag.contains("Type");
    }

    @Override
    public void tick() {
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.25);
        this.applyLegendsCombatStats();
        super.tick();
        if (!this.level().isClientSide && this.level().getDifficulty() == Difficulty.PEACEFUL) {
            this.discard();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.fallDistance = 0.0F;
        if (this.tickCount % 10 == 0) {
            this.heal(1.0F);
        }
        if (!this.level().isClientSide) {
            this.ensureTypeInitialized();
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof LivingEntity living) {
            this.setTarget(living);
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof Thug) {
            return false;
        }
        if (!(target instanceof LivingEntity living) || !this.canAttack(living)) {
            return false;
        }
        return target.hurt(this.damageSources().mobAttack(this), LEGENDS_ATTACK_DAMAGE);
    }

    private void applyLegendsCombatStats() {
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(LEGENDS_MAX_HEALTH);
        }
        var attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(LEGENDS_ATTACK_DAMAGE);
        }
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof Thug) {
            return false;
        }
        return super.canAttack(target) && this.hasLineOfSight(target);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.8F;
    }

    private void dropItemRand(Item item, int count) {
        if (item == null || count <= 0) {
            return;
        }
        ItemStack stack = new ItemStack(item, count);
        ItemEntity drop =
                new ItemEntity(
                        this.level(),
                        this.getX() + (double) ChaosPersists.ChaosRand.nextInt(2)
                                - (double) ChaosPersists.ChaosRand.nextInt(2),
                        this.getY() + 1.0,
                        this.getZ() + (double) ChaosPersists.ChaosRand.nextInt(2)
                                - (double) ChaosPersists.ChaosRand.nextInt(2),
                        stack);
        this.level().addFreshEntity(drop);
    }

    @Override
    protected void dropCustomDeathLoot(
            net.minecraft.server.level.ServerLevel serverLevel, DamageSource source, boolean recentlyHit) {
        int looting = com.astryxion.chaospersists.util.ChaosEnchantments.looting(source);
        if (DatapackLoot.useEntityTable(this)) {
            return;
        }
        int goldBonus = looting > 0 ? this.random.nextInt(looting + 1) : 0;
        int ironBonus = looting > 0 ? this.random.nextInt(looting + 1) : 0;
        if (this.random.nextInt(2) == 0) {
            this.dropItemRand(Items.GOLD_INGOT, 1 + this.random.nextInt(2) + goldBonus);
        }
        if (this.random.nextInt(3) == 0) {
            this.dropItemRand(Items.IRON_INGOT, 1 + this.random.nextInt(3) + ironBonus);
        }
        if (this.random.nextInt(5) == 0) {
            this.dropItemRand(Items.DIAMOND, 1);
        }
        if (this.random.nextInt(12) == 0) {
            int rare = this.random.nextInt(3);
            if (rare == 0) {
                this.dropItemRand(ChaosPersists.TitaniumNugget, 1);
            } else if (rare == 1) {
                this.dropItemRand(ChaosPersists.UraniumNugget, 1);
            } else {
                this.dropItemRand(ChaosPersists.MyRuby, 1);
            }
        }
    }

    public static boolean checkThugSpawnRules(
            EntityType<Thug> type,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return Mob.checkMobSpawnRules(type, level, spawnType, pos, random);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType spawnReason) {
        if (!(level instanceof ServerLevelAccessor serverLevel)) {
            return false;
        }
        return checkThugSpawnRules(
                (EntityType<Thug>) this.getType(),
                serverLevel,
                spawnReason,
                this.blockPosition(),
                this.getRandom());
    }
}
