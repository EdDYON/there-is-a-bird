package EdDYON.guaniao.content.bird.ostrich;

import EdDYON.guaniao.content.bird.BirdActivitySchedule;
import EdDYON.guaniao.content.bird.BirdBodyRotationControl;
import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdFlockSoundLimiter;
import EdDYON.guaniao.content.bird.BirdGroundAnimation;
import EdDYON.guaniao.content.bird.BirdMovementAnimationController;
import EdDYON.guaniao.content.bird.BirdSleepWakeable;
import EdDYON.guaniao.content.bird.BirdSoundVolume;
import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.BirdVisibility;
import EdDYON.guaniao.content.bird.BirdWalkStride;
import EdDYON.guaniao.content.bird.mutation.BirdMutation;
import EdDYON.guaniao.content.bird.mutation.BirdMutationHolder;
import EdDYON.guaniao.content.bird.scale.BirdModelPicking;
import EdDYON.guaniao.content.bird.scale.BirdModelScale;
import EdDYON.guaniao.content.bird.scale.BirdModelScaleProfile;
import EdDYON.guaniao.content.bird.scale.ScalableBirdModel;
import EdDYON.guaniao.registry.GuaniaoSoundEvents;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A ground-only bird of savannas and deserts. Hand-fed crops earn a saddle-free ride. */
public class OstrichEntity extends PathfinderMob implements GeoEntity, ScalableBirdModel, BirdMutationHolder, BirdSleepWakeable {
    private static final EntityDataAccessor<Integer> ACTIVITY = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> MODEL_SCALE = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MUTATION = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WAKE_STYLE = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GAZE_TARGET = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RIDEABLE = SynchedEntityData.defineId(OstrichEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int TRUST_TICKS = 20 * 30;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation LOOK = RawAnimation.begin().thenPlay("animation.idle_diff_1").thenLoop("animation.idle");
    private static final RawAnimation FORAGE = RawAnimation.begin().thenPlay("animation.idle_diff_2").thenLoop("animation.idle");
    private static final RawAnimation SIT = RawAnimation.begin().thenPlay("animation.sit").thenLoop("animation.sit_loop");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenPlay("animation.sit")
            .thenPlay("animation.sleep").thenLoop("animation.sleep_loop");
    private static final RawAnimation[] WAKE = {
            RawAnimation.begin().thenPlay("animation.wake_sit"),
            RawAnimation.begin().thenPlay("animation.wake_sleep"),
            RawAnimation.begin().thenPlay("animation.wake_sit_fast"),
            RawAnimation.begin().thenPlay("animation.wake_sleep_fast")
    };
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private GuidePreviewAnimation guidePreviewAnimation = GuidePreviewAnimation.NONE;
    @Nullable private UUID trustedPlayer;
    private long trustUntil;
    private int frightenedTicks;
    private int restInterruptionTicks;
    private int feedingCooldown;
    private int lastFootstepTick = -1;
    private long nextAllowedCallTick;
    private long nightFeedingUntil;
    private int wakeTicksRemaining;
    @Nullable private Vec3 frightSource;
    private float clientGazeYaw, clientGazeYawO;
    private float clientGazePitch, clientGazePitchO;
    private float clientGazeWeight, clientGazeWeightO;

    public enum Activity { IDLE, LOOKING, FORAGING, SITTING, SLEEPING, FLEEING, WAKING }

    public OstrichEntity(EntityType<? extends OstrichEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(BlockPathTypes.WATER, 8.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 16.0F);
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, OstrichDefinition.MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, OstrichDefinition.WALK_SPEED)
                .add(Attributes.FOLLOW_RANGE, 24.0D).add(Attributes.KNOCKBACK_RESISTANCE, 0.25D);
    }

    public static boolean canSpawn(EntityType<OstrichEntity> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!(ground.is(BlockTags.ANIMALS_SPAWNABLE_ON) || ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND))) return false;
        for (int y = 0; y < 3; y++) {
            BlockPos check = pos.above(y);
            if (!level.getFluidState(check).isEmpty()
                    || !level.getBlockState(check).getCollisionShape(level, check).isEmpty()) return false;
        }
        return level.getRawBrightness(pos, 0) > 8;
    }

    @Override protected void registerGoals() {
        this.goalSelector.addGoal(0, new OstrichGoals.Ridden(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OstrichGoals.Wake(this));
        this.goalSelector.addGoal(2, new OstrichGoals.Panic(this));
        this.goalSelector.addGoal(3, new OstrichGoals.StartledEscape(this));
        this.goalSelector.addGoal(4, new OstrichGoals.Tempt(this));
        this.goalSelector.addGoal(4, new OstrichGoals.FollowFeeder(this));
        this.goalSelector.addGoal(5, new OstrichGoals.Forage(this));
        this.goalSelector.addGoal(6, new OstrichGoals.Rest(this));
        this.goalSelector.addGoal(7, new OstrichGoals.Social(this));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.65D, 0.0F) {
            @Override public boolean canUse() { return canMoveNormally() && super.canUse(); }
            @Override public boolean canContinueToUse() { return canMoveNormally() && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(9, new OstrichGoals.IdleDisplay(this));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation navigation = new GroundPathNavigation(this, level);
        navigation.setCanFloat(false);
        navigation.setCanOpenDoors(false);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    @Override protected BodyRotationControl createBodyControl() { return new BirdBodyRotationControl(this, bird -> bird.isVehicle()); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTIVITY, Activity.IDLE.ordinal());
        this.entityData.define(MODEL_SCALE, BirdModelScale.DEFAULT_INDIVIDUAL_SCALE);
        this.entityData.define(MUTATION, BirdMutation.NONE.ordinal());
        this.entityData.define(WAKE_STYLE, 0);
        this.entityData.define(GAZE_TARGET, false);
        this.entityData.define(RIDEABLE, false);
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        if (tag == null || !tag.contains(BirdModelScale.NBT_KEY, Tag.TAG_FLOAT))
            this.setIndividualModelScale(BirdModelScale.randomIndividualScale(this.random, this.modelScaleProfile()));
        if (tag == null || !tag.contains("BirdMutation", Tag.TAG_INT)) this.setBirdMutation(BirdMutation.randomMutation(this.random));
        return result;
    }

    @Override public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            this.tickClientGaze();
            return;
        }
        this.entityData.set(GAZE_TARGET, this.getActivity() == Activity.IDLE && this.getLookControl().isLookingAtTarget());
        if (this.frightenedTicks > 0 && --this.frightenedTicks == 0) {
            this.frightSource = null;
            this.setLastHurtByMob(null);
        }
        if (this.restInterruptionTicks > 0) --this.restInterruptionTicks;
        if (this.feedingCooldown > 0) --this.feedingCooldown;
        if (this.trustedPlayer != null && this.trustUntil <= this.level().getGameTime()) {
            this.trustedPlayer = null;
            this.trustUntil = 0;
        }
        if ((this.isInWaterOrBubble() || this.isOnFire()) && (this.isResting() || this.isWakingUp())) this.wakeImmediately();
        if (this.isWakingUp()) {
            this.getNavigation().stop();
            if (this.wakeTicksRemaining > 0) --this.wakeTicksRemaining;
            if (this.wakeTicksRemaining == 0) this.setActivity(Activity.IDLE);
        }
    }

    @Override protected double followLeashSpeed() {
        return EdDYON.guaniao.content.village.GuardianBirdLeading.keeperLeash(this) ? .72 : super.followLeashSpeed();
    }
    @Override protected boolean shouldStayCloseToLeashHolder() {
        return !EdDYON.guaniao.content.village.GuardianBirdLeading.keeperLeash(this) && super.shouldStayCloseToLeashHolder();
    }
    @Override public Vec3 getLeashOffset() {
        if (!EdDYON.guaniao.content.village.GuardianBirdLeading.keeperLeash(this)) return super.getLeashOffset();
        double scale = this.getModelRenderScale();
        return new Vec3(0, 24.94 / 16 * scale, 8.05 / 16 * scale);
    }

    @Override public void travel(Vec3 input) {
        if (this.isResting() || this.isWakingUp()) {
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(0, motion.y, 0);
            super.travel(Vec3.ZERO);
        } else super.travel(input);
    }

    public boolean isRideable() { return this.entityData.get(RIDEABLE); }

    @Nullable @Override public Player getControllingPassenger() {
        return this.isRideable() && this.isAlive() && this.getFirstPassenger() instanceof Player player
                && player.isAlive() && !player.isSpectator() ? player : null;
    }

    @Override protected boolean canAddPassenger(Entity passenger) {
        return (this.isRideable() && passenger instanceof Player
                || EdDYON.guaniao.content.village.GuardianCivilizationBirds.ridingKeeper(passenger,this)) && super.canAddPassenger(passenger);
    }

    @Override public boolean canSprint() { return true; }

    @Override protected Vec3 getRiddenInput(Player player, Vec3 input) {
        float forward = player.zza;
        if (forward <= 0.0F) forward *= 0.5F;
        return new Vec3(player.xxa * 0.5F, 0, forward);
    }

    @Override protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        this.setRot(player.getYRot(), player.getXRot() * 0.35F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override protected float getRiddenSpeed(Player player) {
        // Native ground travel accumulates momentum: on ordinary ground the
        // steady speed is about 2.2 times this acceleration parameter.
        float scale = this.modelScaleProfile().baseRenderScale() * this.getIndividualModelScale();
        float speed = (float)this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return speed * (player.isSprinting() && player.zza > 0 ? 0.46F : 0.07866667F) * scale;
    }

    @Override public double getPassengersRidingOffset() { return 1.55D * this.getModelRenderScale(); }

    @Override protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!this.hasPassenger(passenger)) return;
        double offset = 0.12D * this.getModelRenderScale();
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        move.accept(passenger, this.getX() + Mth.sin(yaw) * offset,
                this.getY() + this.getPassengersRidingOffset() + passenger.getMyRidingOffset(),
                this.getZ() - Mth.cos(yaw) * offset);
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (float side : new float[] {90.0F, -90.0F}) {
            Vec3 direction = getCollisionHorizontalEscapeVector(this.getBbWidth(), passenger.getBbWidth(), this.getYRot() + side);
            double x = this.getX() + direction.x;
            double z = this.getZ() + direction.z;
            double ceiling = this.getBoundingBox().maxY + 0.75D;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (Pose pose : passenger.getDismountPoses()) {
                pos.set(x, this.getBoundingBox().minY, z);
                AABB bounds = passenger.getLocalBoundsForPose(pose);
                while (pos.getY() < ceiling) {
                    double floor = this.level().getBlockFloorHeight(pos);
                    Vec3 candidate = new Vec3(x, pos.getY() + floor, z);
                    if (candidate.y > ceiling) break;
                    if (DismountHelper.isBlockFloorValid(floor)
                            && DismountHelper.canDismountTo(this.level(), passenger, bounds.move(candidate))) {
                        passenger.setPose(pose);
                        return candidate;
                    }
                    pos.move(Direction.UP);
                }
            }
        }
        // Like a horse, stay at floor level when both sides are blocked; the
        // generic entity fallback lifts the rider onto this tall bird's head.
        return this.position();
    }

    private void tickClientGaze() {
        this.clientGazeYawO = this.clientGazeYaw;
        this.clientGazePitchO = this.clientGazePitch;
        this.clientGazeWeightO = this.clientGazeWeight;
        boolean watching = this.entityData.get(GAZE_TARGET) && this.getActivity() == Activity.IDLE && !this.isGuidePreviewActive()
                && !this.isInWaterOrBubble() && !this.isOnFire();
        float yaw = Mth.clamp(Mth.wrapDegrees(this.yHeadRot - this.yBodyRot), -50.0F, 50.0F);
        float pitch = Mth.clamp(this.getXRot(), -20.0F, 20.0F);
        this.clientGazeYaw = Mth.lerp(0.18F, this.clientGazeYaw, watching ? yaw : 0);
        this.clientGazePitch = Mth.lerp(0.18F, this.clientGazePitch, watching ? pitch : 0);
        this.clientGazeWeight = Mth.lerp(0.15F, this.clientGazeWeight, watching ? 1.0F : 0.0F);
    }

    public float getClientGazeYaw(float partialTick) { return Mth.lerp(partialTick, this.clientGazeYawO, this.clientGazeYaw); }
    public float getClientGazePitch(float partialTick) { return Mth.lerp(partialTick, this.clientGazePitchO, this.clientGazePitch); }
    public float getClientGazeWeight(float partialTick) { return Mth.lerp(partialTick, this.clientGazeWeightO, this.clientGazeWeight); }

    public Activity getActivity() {
        int value = this.entityData.get(ACTIVITY);
        return value >= 0 && value < Activity.values().length ? Activity.values()[value] : Activity.IDLE;
    }

    void setActivity(Activity activity) { this.entityData.set(ACTIVITY, activity.ordinal()); }
    @Override public boolean isBirdSleeping() { return this.getActivity() == Activity.SLEEPING; }
    public boolean isResting() { return this.getActivity() == Activity.SITTING || this.isBirdSleeping(); }
    public boolean isWakingUp() { return this.getActivity() == Activity.WAKING; }
    public int getWakeStyle() { return Mth.clamp(this.entityData.get(WAKE_STYLE), 0, 3); }
    public boolean isDayActivityTime() { return BirdActivitySchedule.DIURNAL.isActiveTime(this.level().getDayTime()); }
    boolean wasRecentlyHurt() { return this.frightenedTicks > 0; }
    boolean isFrightened() { return this.frightenedTicks > 0 || this.getActivity() == Activity.FLEEING; }
    boolean canRest() { return !this.isVehicle() && !this.isWakingUp() && !this.isFrightened() && this.restInterruptionTicks == 0 && this.onGround()
            && !this.isInWaterOrBubble() && !this.isOnFire() && !this.isPassenger() && !this.isLeashed(); }
    boolean canSeekFood() { return !this.isVehicle() && !this.isWakingUp() && !this.isResting() && !this.isFrightened()
            && !this.isOnFire() && !this.isInWaterOrBubble()
            && (this.isDayActivityTime() || this.nightFeedingUntil > this.level().getGameTime()); }
    boolean canMoveNormally() { return !this.isVehicle() && this.getActivity() == Activity.IDLE && this.isDayActivityTime()
            && this.onGround() && !this.isFrightened() && this.feedingCooldown == 0
            && !this.isOnFire() && !this.isInWaterOrBubble(); }
    boolean canEat() { return this.feedingCooldown == 0 && !this.isFrightened(); }

    void wakeUp() {
        this.beginWake(false);
    }

    void wakeImmediately() {
        this.beginWake(true);
    }

    private void beginWake(boolean emergency) {
        this.restInterruptionTicks = Math.max(this.restInterruptionTicks, emergency ? 240 : 100);
        if (this.isWakingUp()) {
            if (emergency && this.getWakeStyle() < 2) {
                int style = this.getWakeStyle() + 2;
                this.entityData.set(WAKE_STYLE, style);
                this.wakeTicksRemaining = style == 2 ? 10 : 12;
            }
            return;
        }
        if (this.isResting()) {
            boolean fromSleep = this.isBirdSleeping();
            this.entityData.set(WAKE_STYLE, (fromSleep ? 1 : 0) + (emergency ? 2 : 0));
            // Two ticks blend from the current rest pose before the authored rise starts.
            this.wakeTicksRemaining = emergency ? (fromSleep ? 12 : 10) : (fromSleep ? 34 : 22);
            this.setActivity(Activity.WAKING);
            this.getNavigation().stop();
        } else this.setActivity(Activity.IDLE);
    }

    @Nullable Vec3 frightSource() { return this.frightSource; }

    void frightenFrom(@Nullable Vec3 source, int ticks) {
        this.frightenedTicks = Math.max(this.frightenedTicks, ticks);
        if (source != null) this.frightSource = source;
        this.wakeImmediately();
    }

    @Override public void wakeFromLoudSound(Vec3 soundPosition) {
        if (!this.level().isClientSide && this.isBirdSleeping()) this.frightenFrom(soundPosition, 100);
    }

    void beginFleeing() {
        this.restInterruptionTicks = Math.max(this.restInterruptionTicks, 240);
        if (this.isResting() || this.isWakingUp()) { this.wakeImmediately(); return; }
        this.setActivity(Activity.FLEEING);
    }

    @Nullable Player trustedFeeder() {
        if (this.trustedPlayer == null || this.trustUntil <= this.level().getGameTime()) return null;
        Player player = this.level().getPlayerByUUID(this.trustedPlayer);
        return player != null && player.isAlive() && !player.isSpectator() && this.distanceToSqr(player) <= 24.0D * 24.0D ? player : null;
    }

    boolean isTrusted(Player player) {
        return player.getUUID().equals(this.trustedPlayer) && this.trustUntil > this.level().getGameTime();
    }

    static boolean holdsFood(Player player) {
        return BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, player.getMainHandItem())
                || BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, player.getOffhandItem());
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && this.isRideable()
                && !player.isSecondaryUseActive() && !player.isSpectator() && this.isAlive()
                && !this.isVehicle() && !this.isPassenger() && !this.isFrightened()
                && !this.isResting() && !this.isWakingUp() && !this.isInWaterOrBubble() && !this.isOnFire()) {
            if (!this.level().isClientSide) {
                this.getNavigation().stop();
                this.setActivity(Activity.IDLE);
                return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
            }
            return InteractionResult.SUCCESS;
        }
        if (!BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, stack) || !this.canEat()
                || this.isVehicle() || this.isInWaterOrBubble() || this.isOnFire()) return super.mobInteract(player, hand);
        if (!this.level().isClientSide) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            this.nightFeedingUntil = this.level().getGameTime() + 100;
            this.wakeUp();
            this.getNavigation().stop();
            this.acceptFood(player);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    void consumeDroppedFood(ItemEntity item) {
        if (!this.canSeekFood() || !this.canEat() || !OstrichNavigation.canPeck(this, item, 2.5D)) return;
        ItemStack stack = item.getItem().copy();
        stack.shrink(1);
        if (stack.isEmpty()) item.discard(); else item.setItem(stack);
        this.acceptFood(item.getOwner() instanceof Player player ? player : null);
    }

    private void acceptFood(@Nullable Player player) {
        this.heal(2.0F);
        this.feedingCooldown = 80;
        if (player != null) {
            this.entityData.set(RIDEABLE, true);
            this.setPersistenceRequired();
            this.trustedPlayer = player.getUUID();
            this.trustUntil = this.level().getGameTime() + TRUST_TICKS;
        }
        this.playSound(SoundEvents.GENERIC_EAT, 0.4F, 0.8F + this.random.nextFloat() * 0.15F);
        if (this.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                this.getX(), this.getY() + 1.5D, this.getZ(), 4, 0.3D, 0.25D, 0.3D, 0.01D);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide) {
            this.ejectPassengers();
            this.trustedPlayer = null;
            this.trustUntil = 0;
            this.nightFeedingUntil = 0;
            this.frightenFrom(source.getSourcePosition(), 200);
        }
        return result;
    }

    @Override protected float nextStep() {
        // Entity.move measures distance in 0.6-block units; a running footfall is about 0.76 blocks.
        return this.isRunningStep() ? this.moveDist + 0.6F * 0.76F * this.getModelRenderScale() : super.nextStep();
    }

    private boolean isRunningStep() {
        double speed = BirdGroundAnimation.horizontalSpeed(this);
        return speed > 0.26D || this.getActivity() == Activity.FLEEING && speed > 0.20D;
    }

    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.level().isClientSide || !this.isAlive() || this.isSilent() || this.isPassenger()
                || !this.onGround() || this.isInWaterOrBubble() || this.isInLava()
                || this.isResting() || this.isWakingUp() || this.isGuidePreviewActive()
                || this.lastFootstepTick == this.tickCount || BirdGroundAnimation.horizontalSpeed(this) <= 0.0001D) return;
        var sound = state.getSoundType(this.level(), pos, this);
        boolean running = this.isRunningStep();
        float volume = sound.getVolume() * (running ? 0.48F : 0.22F);
        if (BirdSoundVolume.apply(this, volume) <= 0.0F) return;
        this.lastFootstepTick = this.tickCount;
        float pitch = sound.getPitch() * (running ? 0.82F : 0.75F) * (0.96F + this.random.nextFloat() * 0.08F);
        this.playSound(sound.getStepSound(), volume, pitch);
    }

    @Nullable @Override protected SoundEvent getAmbientSound() {
        Activity activity = this.getActivity();
        return !this.isGuidePreviewActive() && this.isDayActivityTime() && !this.isFrightened()
                && this.feedingCooldown == 0 && !this.isInWaterOrBubble() && !this.isOnFire()
                && (activity == Activity.IDLE || activity == Activity.LOOKING)
                ? GuaniaoSoundEvents.OSTRICH_AMBIENT.get() : null;
    }

    @Override public int getAmbientSoundInterval() {
        // Let the 1.94-second call finish even at the fastest configured rate.
        return Math.max(44, BirdFlockSoundLimiter.scaledAmbientInterval(this, 400));
    }

    @Override public float getSoundVolume() { return 0.65F; }

    @Override public void playAmbientSound() {
        if (!(this.level() instanceof ServerLevel server) || !this.isAlive() || this.isSilent()) return;
        SoundEvent sound = this.getAmbientSound();
        float volume = this.getSoundVolume();
        long now = server.getGameTime();
        if (sound == null || BirdSoundVolume.apply(this, volume) <= 0 || now < this.nextAllowedCallTick
                || !BirdFlockSoundLimiter.allowAmbient(this)) return;
        this.nextAllowedCallTick = now + this.getAmbientSoundInterval();
        this.playSound(sound, volume, 1.0F);
    }

    @Override public void playSound(SoundEvent sound, float volume, float pitch) {
        super.playSound(sound, BirdSoundVolume.apply(this, volume), pitch);
    }

    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) { return BirdVisibility.shouldRender(distanceSquared, getViewScale()); }
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        // The sleeping neck reaches beyond the standing body's collision box.
        return super.getBoundingBoxForCulling().inflate(1.15D, 0.2D, 1.15D);
    }
    @Override public float getPickRadius() { return BirdModelPicking.pickRadius(this, this, super.getPickRadius()); }
    @Override public boolean removeWhenFarAway(double distanceSquared) { return distanceSquared > BirdVisibility.TRACKING_DISTANCE_SQUARED && super.removeWhenFarAway(distanceSquared); }
    @Override public BirdModelScaleProfile modelScaleProfile() { return BirdModelScaleProfile.OSTRICH; }
    @Override public float getIndividualModelScale() { return BirdModelScale.sanitize(this.entityData.get(MODEL_SCALE), this.modelScaleProfile()); }
    @Override public void setIndividualModelScale(float scale) { this.entityData.set(MODEL_SCALE, BirdModelScale.sanitize(scale, this.modelScaleProfile())); }
    @Override public BirdMutation getBirdMutation() { return BirdMutation.byId(this.entityData.get(MUTATION)); }
    @Override public void setBirdMutation(BirdMutation mutation) { this.entityData.set(MUTATION, (mutation == null ? BirdMutation.NONE : mutation).ordinal()); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        BirdModelScale.save(tag, this.getIndividualModelScale(), this.modelScaleProfile());
        tag.putInt("BirdMutation", this.getBirdMutation().ordinal());
        tag.putBoolean("OstrichRideable", this.isRideable());
        if (this.trustedPlayer != null && this.trustUntil > this.level().getGameTime()) {
            tag.putUUID("OstrichTrustedPlayer", this.trustedPlayer);
            tag.putLong("OstrichTrustUntil", this.trustUntil);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setIndividualModelScale(BirdModelScale.load(tag, this.modelScaleProfile()));
        this.setBirdMutation(BirdMutation.byId(tag.getInt("BirdMutation")));
        this.entityData.set(RIDEABLE, tag.getBoolean("OstrichRideable"));
        if (this.isRideable()) this.setPersistenceRequired();
        this.trustedPlayer = tag.hasUUID("OstrichTrustedPlayer") ? tag.getUUID("OstrichTrustedPlayer") : null;
        this.trustUntil = Math.min(tag.getLong("OstrichTrustUntil"), this.level().getGameTime() + TRUST_TICKS);
        this.nightFeedingUntil = 0;
        this.wakeTicksRemaining = 0;
        this.setActivity(Activity.IDLE);
    }

    public void setGuidePreviewAnimation(GuidePreviewAnimation animation) {
        this.guidePreviewAnimation = animation == null ? GuidePreviewAnimation.NONE : animation;
    }

    public boolean isGuidePreviewActive() { return this.guidePreviewAnimation != GuidePreviewAnimation.NONE; }

    public enum GuidePreviewAnimation {
        NONE(null), IDLE(OstrichEntity.IDLE), WALK(OstrichEntity.WALK), RUN(OstrichEntity.RUN),
        LOOK_1(RawAnimation.begin().thenLoop("animation.idle_diff_1")),
        LOOK_2(RawAnimation.begin().thenLoop("animation.idle_diff_2")),
        SIT(RawAnimation.begin().thenLoop("animation.sit_loop")), SLEEP(RawAnimation.begin().thenLoop("animation.sleep_loop"));
        private final RawAnimation animation;
        GuidePreviewAnimation(RawAnimation animation) { this.animation = animation; }
    }

    private PlayState movementController(AnimationState<OstrichEntity> state) {
        state.getController().setAnimationSpeed(1.0D);
        state.getController().transitionLength(this.isWakingUp() ? 2 : 4);
        if (this.isGuidePreviewActive()) return state.setAndContinue(this.guidePreviewAnimation.animation);
        if (this.isWakingUp()) return state.setAndContinue(WAKE[this.getWakeStyle()]);
        if (this.getActivity() == Activity.SLEEPING) return state.setAndContinue(SLEEP);
        if (this.getActivity() == Activity.SITTING) return state.setAndContinue(SIT);
        if (this.getActivity() == Activity.FORAGING) return state.setAndContinue(FORAGE);
        if (this.getActivity() == Activity.LOOKING) return state.setAndContinue(LOOK);
        if (BirdGroundAnimation.hasWalkMotion(this, state.isMoving())) {
            boolean running = this.getActivity() == Activity.FLEEING
                    || BirdGroundAnimation.horizontalSpeed(this) > (state.isCurrentAnimation(RUN) ? 0.20D : 0.26D);
            return BirdGroundAnimation.play(state, this, running ? RUN : WALK, running ? BirdWalkStride.Gait.RUN : BirdWalkStride.Gait.WALK);
        }
        return state.setAndContinue(IDLE);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new BirdMovementAnimationController<>(this, "movement", 4, this::movementController));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.animationCache; }
}
