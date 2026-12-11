package EdDYON.guaniao.content.bird.javasparrow;

import EdDYON.guaniao.config.BirdConfigManager;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdActivitySchedule;
import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdGroundAnimation;
import EdDYON.guaniao.content.bird.BirdMovementAnimationController;
import EdDYON.guaniao.content.bird.BirdScanBudget;
import EdDYON.guaniao.content.bird.BirdSleepWakeable;
import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.BirdWalkStride;
import EdDYON.guaniao.content.bird.command.BirdCommandMode;
import EdDYON.guaniao.content.bird.flight.BirdFlightAnimation;
import EdDYON.guaniao.content.bird.flight.BirdFlightController;
import EdDYON.guaniao.content.bird.scale.BirdModelScale;
import EdDYON.guaniao.content.bird.scale.BirdModelScaleProfile;
import EdDYON.guaniao.content.bird.sparrow.SparrowBehaviorState;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.bird.sparrow.SparrowDefinition;
import EdDYON.guaniao.content.bird.species.JavaSparrowProfile;
import EdDYON.guaniao.registry.GuaniaoEntityTypes;
import EdDYON.guaniao.registry.GuaniaoSoundEvents;
import java.util.Comparator;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

public final class JavaSparrowEntity extends SparrowEntity implements BirdSleepWakeable {
    private static final double WALK_SPEED = 0.20D;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(JavaSparrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SLEEPING = SynchedEntityData.defineId(JavaSparrowEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> EATING = SynchedEntityData.defineId(JavaSparrowEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation IDLE_ONE = RawAnimation.begin().then("animation.idle_diff_1", Animation.LoopType.PLAY_ONCE).thenLoop("animation.idle");
    private static final RawAnimation IDLE_TWO = RawAnimation.begin().then("animation.idle_diff_2", Animation.LoopType.PLAY_ONCE).thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.fly");
    private static final RawAnimation EAT = RawAnimation.begin().then("animation.eat", Animation.LoopType.PLAY_ONCE).thenLoop("animation.idle");
    private static final RawAnimation SLEEP = RawAnimation.begin().then("animation.sleep", Animation.LoopType.PLAY_ONCE).thenLoop("animation.sleep_loop");
    private int wakeCooldown;
    private long nextIdleTick;
    private RawAnimation idleChoice = IDLE;
    private boolean previewSleep;
    private long nextInteractionCall;

    public JavaSparrowEntity(EntityType<? extends JavaSparrowEntity> type, Level level) {
        super(type, level, JavaSparrowProfile.INSTANCE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return SparrowEntity.createAttributes().add(Attributes.MOVEMENT_SPEED, WALK_SPEED);
    }

    public static boolean canJavaSparrowSpawn(EntityType<JavaSparrowEntity> type, ServerLevelAccessor level,
                                             MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.DIRT))
                && level.getRawBrightness(pos, 0) > 8 && level.getFluidState(pos).isEmpty();
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(SLEEPING, false);
        this.entityData.define(EATING, 0);
    }

    public int getVariant() { return Mth.clamp(this.entityData.get(VARIANT), 0, 2); }
    public void setVariant(int variant) { this.entityData.set(VARIANT, Mth.clamp(variant, 0, 2)); }
    @Override public boolean isBirdSleeping() { return this.entityData.get(SLEEPING); }
    public boolean isEating() { return this.entityData.get(EATING) > 0; }
    public void setGuideSleepPreview(boolean value) { this.previewSleep = value; }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, SpawnGroupData group, @Nullable CompoundTag data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group, data);
        if (data == null || !data.contains("JavaSparrowVariant", 3)) {
            // Wild birds retain the wild plumage; the supplied domestic colours remain available to eggs.
            setVariant(reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND ? random.nextInt(3) : 0);
        }
        return result;
    }

    @Override public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        data.putInt("JavaSparrowVariant", getVariant());
    }
    @Override public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        // Existing birds saved the old shared sparrow default. Preserve custom speeds.
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null && Math.abs(movement.getBaseValue() - SparrowDefinition.WALK_SPEED) < 1.0E-7D)
            movement.setBaseValue(WALK_SPEED);
        setVariant(data.getInt("JavaSparrowVariant"));
        this.entityData.set(SLEEPING, false);
        this.entityData.set(EATING, 0);
        this.wakeCooldown = 0;
        this.nextInteractionCall = 0;
    }

    @Override protected void registerGoals() {
        this.goalSelector.addGoal(2, new SleepGoal(false));
        this.goalSelector.addGoal(2, new SleepGoal(true));
        this.goalSelector.addGoal(3, new EatingPauseGoal());
        super.registerGoals();
        this.goalSelector.addGoal(5, new EatSeedsGoal());
    }
    @Override protected TagKey<Item> foodTag() { return BirdTags.JAVA_SPARROW_FOODS; }
    @Override protected boolean usesSparrowBreadcrumbGoal() { return false; }
    @Override protected boolean usesSparrowSettlementHome() { return false; }
    @Override protected boolean usesSparrowMigrationGoal() { return false; }
    @Override protected boolean prefersShortFlights() { return true; }
    @Override protected boolean blocksSparrowDecorativeBehavior() {
        return this.isBirdSleeping() || this.isEating() || this.isRestTime();
    }
    @Override public BirdModelScaleProfile modelScaleProfile() { return BirdModelScaleProfile.JAVA_SPARROW; }
    @Override protected double speciesPerchPreferenceScore(BlockPos pos, BlockState below, boolean roosting) {
        return below.is(BlockTags.LEAVES) ? (roosting ? 35.0D : 8.0D) : 0.0D;
    }
    @Nullable @Override protected SoundEvent getAmbientSound() {
        return !this.isRestTime() && !this.isBirdSleeping() && !this.isEating()
                && !this.isBirdFlightActive() && this.wakeCooldown == 0
                && this.birdBrain().motivation().fear() < 0.55F && !this.previewSleep
                && this.getGuidePreviewAnimation() == GuidePreviewAnimation.NONE
                ? GuaniaoSoundEvents.JAVA_SPARROW_AMBIENT.get() : null;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return GuaniaoSoundEvents.JAVA_SPARROW_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return GuaniaoSoundEvents.JAVA_SPARROW_DEATH.get(); }

    @Override public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            if (this.wakeCooldown > 0) --this.wakeCooldown;
            int eating = this.entityData.get(EATING);
            if (eating > 0) this.entityData.set(EATING, eating - 1);
        }
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        boolean food = this.isFood(player.getItemInHand(hand));
        InteractionResult result = super.mobInteract(player, hand);
        if (!this.level().isClientSide && result.consumesAction()) {
            this.wakeFor(100);
            if (food && !this.isBirdFlightActive()) this.entityData.set(EATING, 80);
            long now = this.level().getGameTime();
            if (now >= this.nextInteractionCall) {
                this.playSound(GuaniaoSoundEvents.JAVA_SPARROW_INTERACT.get(), this.getSoundVolume(), this.getVoicePitch());
                this.nextInteractionCall = now + 12;
            }
        }
        return result;
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide) this.wakeFor(200);
        return hurt;
    }
    @Override public boolean fleeFromFlockThreat(Vec3 source) {
        if (!this.level().isClientSide) this.wakeFor(200);
        return super.fleeFromFlockThreat(source);
    }
    @Override public void wakeFromLoudSound(Vec3 source) {
        if (!this.level().isClientSide && this.isBirdSleeping()) this.fleeFromFlockThreat(source);
    }
    private void wakeFor(int ticks) {
        this.entityData.set(SLEEPING, false);
        this.entityData.set(EATING, 0);
        this.wakeCooldown = Math.max(this.wakeCooldown, ticks);
    }
    private boolean isRestTime() { return BirdActivitySchedule.DIURNAL.isRestTime(this.level().getDayTime()); }
    private boolean hasStationaryCommand() {
        return this.isTame() && (this.getBirdCommandMode() == BirdCommandMode.STAY
                || this.getBirdCommandMode() == BirdCommandMode.ROOST);
    }
    private boolean canSleepHere() {
        return this.isRestTime() && this.wakeCooldown == 0 && this.onGround() && !this.isBirdFlightActive()
                && !this.isInWaterOrBubble() && !this.isOnFire() && !this.isPassenger() && !this.isLeashed()
                && !this.isEating() && this.getNavigation().isDone() && this.getTarget() == null
                && this.getLastHurtByMob() == null && this.birdBrain().motivation().fear() < 0.55F
                && (!this.isTame() || this.getBirdCommandMode() != BirdCommandMode.FOLLOW);
    }

    @Nullable @Override public JavaSparrowEntity getBreedOffspring(ServerLevel level, AgeableMob mate) {
        JavaSparrowEntity child = GuaniaoEntityTypes.JAVA_SPARROW.get().create(level);
        if (child != null) {
            JavaSparrowEntity other = mate instanceof JavaSparrowEntity bird ? bird : this;
            child.setVariant(this.random.nextBoolean() ? this.getVariant() : other.getVariant());
            child.setIndividualModelScale(BirdModelScale.inheritIndividualScale(this.random,
                    this.getIndividualModelScale(), other.getIndividualModelScale(), child.modelScaleProfile()));
            if (this.isTame()) { child.setOwnerUUID(this.getOwnerUUID()); child.setTame(true); }
        }
        return child;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new BirdMovementAnimationController<>(this, "movement", 4, this::animate));
    }
    private PlayState animate(AnimationState<JavaSparrowEntity> state) {
        state.getController().setAnimationSpeed(1);
        state.getController().transitionLength(4);
        if (this.previewSleep) return state.setAndContinue(SLEEP);
        GuidePreviewAnimation preview = this.getGuidePreviewAnimation();
        if (preview == GuidePreviewAnimation.WALK) state.getController().setAnimationSpeed(0.65D);
        if (preview != GuidePreviewAnimation.NONE) return state.setAndContinue(switch (preview) {
            case WALK -> WALK;
            case FLY -> FLY;
            case PECK -> EAT;
            case TAIL -> IDLE_ONE;
            case LOOK_AROUND -> IDLE_TWO;
            default -> IDLE;
        });
        if (BirdFlightController.shouldPlayFlyAnimation(this, this.getBehaviorState().isAirborne(),
                this.onGround(), this.isNoGravity(), this.getDeltaMovement(), 0)) return BirdFlightAnimation.play(state, FLY);
        if (this.isBirdSleeping()) return state.setAndContinue(SLEEP);
        if (BirdGroundAnimation.hasWalkMotion(this, state.isMoving()))
            return BirdGroundAnimation.play(state, this, WALK, BirdWalkStride.Gait.HOP);
        if (this.isEating() || this.getBehaviorState() == SparrowBehaviorState.PECKING) return state.setAndContinue(EAT);
        if (this.level().getGameTime() >= this.nextIdleTick) {
            this.nextIdleTick = this.level().getGameTime() + 100 + this.random.nextInt(140);
            this.idleChoice = switch (this.random.nextInt(5)) { case 0 -> IDLE_ONE; case 1 -> IDLE_TWO; default -> IDLE; };
        }
        return state.setAndContinue(this.idleChoice);
    }

    private final class SleepGoal extends Goal {
        private final boolean commanded;
        private SleepGoal(boolean commanded) {
            this.commanded = commanded;
            // STAY/ROOST already own movement. Let them retain it while a settled bird sleeps.
            setFlags(commanded ? EnumSet.of(Flag.LOOK, Flag.JUMP) : EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }
        @Override public boolean canUse() {
            if (commanded != hasStationaryCommand() || !canSleepHere()) return false;
            // Small birds perch partly inside leaf collision shapes, rather than on a full cube.
            BlockState below = level().getBlockState(BlockPos.containing(getX(), getY() - 0.01D, getZ()));
            return getBehaviorState() == SparrowBehaviorState.ROOSTING || below.is(BlockTags.LEAVES)
                    || below.is(BlockTags.LOGS) || isTame() && getBirdCommandMode() == BirdCommandMode.STAY;
        }
        @Override public boolean canContinueToUse() { return commanded == hasStationaryCommand() && canSleepHere(); }
        @Override public void start() { entityData.set(SLEEPING, true); getNavigation().stop(); }
        @Override public void tick() {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        @Override public void stop() { entityData.set(SLEEPING, false); }
    }

    private final class EatSeedsGoal extends Goal {
        private ItemEntity food;
        private long nextScan;
        private int ticks;
        private EatSeedsGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            long now = level().getGameTime();
            if (now < nextScan || isRestTime() || isBirdSleeping() || isEating() || !onGround()
                    || isBirdFlightActive() || isInWaterOrBubble() || isTame() && getBirdCommandMode() != BirdCommandMode.FREE
                    || birdBrain().motivation().fear() > 0.5F) return false;
            nextScan = now + Math.max(20, BirdConfigManager.foodScanInterval(BirdSpecies.JAVA_SPARROW));
            if (!(level() instanceof ServerLevel server) || !BirdScanBudget.tryAcquire(server, JavaSparrowEntity.this)) return false;
            food = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(7, 2, 7), this::edible)
                    .stream().min(Comparator.comparingDouble(JavaSparrowEntity.this::distanceToSqr)).orElse(null);
            return food != null;
        }
        private boolean edible(ItemEntity item) {
            return item.isAlive() && item.onGround() && item.getItem().getCount() > 0
                    && BirdFoodSafety.matchesClean(foodTag(), item.getItem());
        }
        @Override public void start() { ticks = 160; }
        @Override public boolean canContinueToUse() {
            return food != null && edible(food) && --ticks > 0 && !isRestTime() && !isBirdFlightActive()
                    && !isBirdSleeping() && birdBrain().motivation().fear() < 0.55F;
        }
        @Override public void tick() {
            getLookControl().setLookAt(food, 25, 25);
            if (distanceToSqr(food) > 0.85D || !hasLineOfSight(food)) {
                if (ticks % 12 == 0) getNavigation().moveTo(food, 0.8D);
                return;
            }
            ItemStack remaining = food.getItem().copy();
            remaining.shrink(1);
            if (remaining.isEmpty()) food.discard(); else food.setItem(remaining);
            birdBrain().onEat(0.25F);
            heal(1);
            if (food.getOwner() instanceof Player) acceptFlockTrust(1200, 200);
            getNavigation().stop();
            entityData.set(EATING, 80);
            playSound(SoundEvents.GENERIC_EAT, 0.18F, 1.4F);
            nextScan = level().getGameTime() + 400;
            ticks = 0;
        }
        @Override public void stop() { food = null; getNavigation().stop(); }
    }

    private final class EatingPauseGoal extends Goal {
        private EatingPauseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            return isEating() && onGround() && !isBirdFlightActive() && !isRestTime()
                    && birdBrain().motivation().fear() < 0.55F;
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void start() { getNavigation().stop(); }
        @Override public void tick() { getNavigation().stop(); }
    }
}
