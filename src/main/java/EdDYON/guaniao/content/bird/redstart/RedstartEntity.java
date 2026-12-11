package EdDYON.guaniao.content.bird.redstart;

import EdDYON.guaniao.content.effect.QuietObservationEffect;
import EdDYON.guaniao.content.bird.BirdFlockSoundLimiter;
import EdDYON.guaniao.registry.GuaniaoSoundEvents;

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
import EdDYON.guaniao.content.bird.scale.BirdModelScaleProfile;
import EdDYON.guaniao.content.bird.sparrow.SparrowBehaviorState;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.bird.species.RedstartProfile;
import EdDYON.guaniao.content.earthworm.EarthwormEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.object.PlayState;

/** A resident shore insect eater. Existing pet commands and emergency flight remain shared. */
public final class RedstartEntity extends SparrowEntity implements BirdSleepWakeable {
    // Keep the complete authored clips after their four-tick entry blend.
    private static final int EAT_TICKS = 84, LOOK_TICKS_LENGTH = 58;
    private static final EntityDataAccessor<Boolean> SLEEPING = SynchedEntityData.defineId(RedstartEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> EATING = SynchedEntityData.defineId(RedstartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POUNCE_AGE = SynchedEntityData.defineId(RedstartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOK_TICKS = SynchedEntityData.defineId(RedstartEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation LOOK = RawAnimation.begin().then("animation.idle_diff_1", Animation.LoopType.PLAY_ONCE).thenLoop("animation.idle");
    private static final RawAnimation POUNCE = RawAnimation.begin().thenPlay("animation.idle_diff_2");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.fly");
    private static final RawAnimation EAT = RawAnimation.begin().thenPlay("animation.eat").thenLoop("animation.idle");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenPlay("animation.sleep").thenLoop("animation.sleep_loop");
    private boolean fieldsReady, previewSleep;
    // The supplied first call is 0.920 s. Wait for it to finish, then leave eight silent ticks.
    private static final int CALL_01_TICKS=19, CALL_GAP_TICKS=8;
    private int callsRemaining;
    private long nextCallTick, nextSongTick;
    private int wakeCooldown, trustTicks;
    private long nextLookTick, nextNaturalCatch, nextOfferCatch;
    @Nullable private BlockPos shoreWater;
    @Nullable private Vec3 shoreHome, catchOrigin, catchBackward;
    @Nullable private UUID feeder;
    private InteractionHand offeredHand = InteractionHand.MAIN_HAND;
    private ItemStack offer = ItemStack.EMPTY;
    private float catchYaw;
    private boolean caught;
    private int clientPounceAge = -1, previousClientPounceAge = -1;

    public RedstartEntity(EntityType<? extends RedstartEntity> type, Level level) {
        super(type, level, RedstartProfile.INSTANCE);
        this.fieldsReady = true;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return SparrowEntity.createAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, 0.20D);
    }
    public static boolean canRedstartSpawn(EntityType<RedstartEntity> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) { return RedstartHabitat.canSpawn(level, reason, pos); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SLEEPING, false);
        this.entityData.define(EATING, 0);
        this.entityData.define(POUNCE_AGE, -1);
        this.entityData.define(LOOK_TICKS, 0);
    }
    @Override protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new CatchGoal());
        this.goalSelector.addGoal(1, new EatingPauseGoal());
        this.goalSelector.addGoal(2, new SleepGoal(false));
        this.goalSelector.addGoal(2, new SleepGoal(true));
        this.goalSelector.addGoal(5, new GroundFoodGoal());
        this.goalSelector.addGoal(6, new ShoreHomeGoal());
    }
    @Override protected TagKey<Item> foodTag() { return BirdTags.PLUMBEOUS_WATER_REDSTART_FOODS; }
    @Override protected boolean usesSparrowBreadcrumbGoal() { return false; }
    @Override protected boolean usesSparrowBreedGoal() { return false; }
    @Override protected boolean usesSparrowFlockGoal() { return false; }
    @Override protected boolean usesSparrowSettlementHome() { return false; }
    @Override protected boolean usesSparrowMigrationGoal() { return false; }
    @Override protected boolean usesSparrowBirdBathGoal() { return false; }
    @Override protected boolean prefersShortFlights() { return true; }
    @Override protected float ownerFollowStartDistance() { return 3.0F; }
    @Override protected float ownerFollowStopDistance() { return 2.0F; }
    @Override protected boolean blocksSparrowDecorativeBehavior() { return isActionPoseActive() || isRestTime(); }
    @Override public BirdModelScaleProfile modelScaleProfile() { return BirdModelScaleProfile.PLUMBEOUS_WATER_REDSTART; }
    @Override public double getBoneResetTime() { return 4; }
    @Override public boolean isBirdSleeping() { return this.entityData.get(SLEEPING); }
    public boolean isEating() { return this.entityData.get(EATING) > 0; }
    public boolean isPouncing() { return this.fieldsReady && this.entityData.get(POUNCE_AGE) >= 0; }
    public int getPounceAge() { return this.entityData.get(POUNCE_AGE); }
    public boolean isActionPoseActive() { return isBirdSleeping() || isEating() || isPouncing() || this.entityData.get(LOOK_TICKS) > 0; }
    public void setGuideSleepPreview(boolean value) { this.previewSleep = value; }
    @Override public boolean isBirdFlightActive() { return isPouncing() || super.isBirdFlightActive(); }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return isPouncing() ? EntityDimensions.scalable(0.40F, 0.56F) : super.getDimensions(pose);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (this.fieldsReady && POUNCE_AGE.equals(key)
                && (this.entityData.get(POUNCE_AGE) <= 0)) this.refreshDimensions();
    }
    @Override public void travel(Vec3 input) {
        // The catch path moves the entity as well as its hitbox. Gravity/navigation must not add a second jump.
        if (isPouncing()) { setDeltaMovement(Vec3.ZERO); return; }
        super.travel(input);
    }
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // Position and action metadata arrive each tick. Avoid a three-tick position delay under a one-tick pose.
        super.lerpTo(x, y, z, yaw, pitch, isPouncing() ? 1 : steps, teleport);
    }

    @Override protected SoundEvent getAmbientSound() { return GuaniaoSoundEvents.REDSTART_CALL_01.get(); }
    @Override public void playAmbientSound() {
        long now=level().getGameTime();
        if(!canSing()||callsRemaining>0||now<nextSongTick||!BirdFlockSoundLimiter.allowAmbient(this))return;
        if(random.nextInt(5)==0){
            boolean shortCall=random.nextBoolean();
            playSound((shortCall?GuaniaoSoundEvents.REDSTART_CALL_03:GuaniaoSoundEvents.REDSTART_CALL_04).get(),getSoundVolume(),1);
            nextSongTick=now+(shortCall?37:54)+CALL_GAP_TICKS+getAmbientSoundInterval();
        }else{
            callsRemaining=4+random.nextInt(4);nextCallTick=now;tickSong();
        }
    }
    private boolean canSing(){
        return fieldsReady&&!level().isClientSide&&isAlive()&&!isSilent()&&!isNoAi()
                &&!isBirdSleeping()&&!isRestTime()&&!isEating()&&!isPouncing()&&hurtTime==0
                &&birdBrain().motivation().fear()<0.65F;
    }
    private void tickSong(){
        if(callsRemaining==0)return;
        if(!canSing()){callsRemaining=0;nextSongTick=level().getGameTime()+getAmbientSoundInterval();return;}
        long now=level().getGameTime();if(now<nextCallTick)return;
        playSound(GuaniaoSoundEvents.REDSTART_CALL_01.get(),getSoundVolume(),1);
        callsRemaining--;nextCallTick=now+CALL_01_TICKS+CALL_GAP_TICKS;
        if(callsRemaining==0)nextSongTick=nextCallTick+getAmbientSoundInterval();
    }
    @Nullable @Override protected SoundEvent getHurtSound(DamageSource source) { return null; }
    @Nullable @Override protected SoundEvent getDeathSound() { return null; }
    @Nullable @Override public RedstartEntity getBreedOffspring(ServerLevel level, AgeableMob mate) { return null; }

    public void noteShoreWater(@Nullable BlockPos water) {
        this.shoreWater = water;
        if (water != null && this.shoreHome == null && onGround() && !isBirdFlightActive()
                && supported(this.position()) && (!isTame() || getBirdCommandMode() == BirdCommandMode.FREE))
            this.shoreHome = this.position();
    }
    @Override public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        float score = super.getWalkTargetValue(pos, level);
        if (RedstartHabitat.rock(level.getBlockState(pos.below()))) score += 8;
        if (this.shoreWater != null) score += (float)Math.max(0, 8 - Math.sqrt(pos.distSqr(this.shoreWater)));
        return score;
    }
    @Override protected boolean isPreferredPerchBase(BlockState state) {
        return RedstartHabitat.rock(state) || super.isPreferredPerchBase(state);
    }
    @Override protected double speciesPerchPreferenceScore(BlockPos pos, BlockState floor, boolean roosting) {
        double score = RedstartHabitat.rock(floor) ? (roosting ? 10 : 24) : 0;
        if (this.shoreWater != null) score += Math.max(0, 20 - Math.sqrt(pos.distSqr(this.shoreWater)) * 2);
        if (roosting && !this.level().canSeeSky(pos)) score += 24;
        return score;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isOwnedBy(player) && player.isShiftKeyDown() && isFood(stack)) {
            if (!this.level().isClientSide) {
                if (this.level().getGameTime() < this.nextOfferCatch)
                    player.displayClientMessage(Component.translatable("message.guaniao.redstart.catch_cooldown"), true);
                else if (!startCatch(player, hand))
                    player.displayClientMessage(Component.translatable("message.guaniao.redstart.catch_unavailable"), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (isFood(stack) && (isPouncing() || isEating() || isBirdFlightActive()))
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        boolean food = isFood(stack);
        InteractionResult result = super.mobInteract(player, hand);
        if (!this.level().isClientSide && result.consumesAction()) {
            wakeFor(100);
            if (food) {
                this.trustTicks = 3600;
                this.acceptFlockTrust(3600, 600);
                this.entityData.set(EATING, EAT_TICKS);
                this.getNavigation().stop();
            }
        }
        return result;
    }
    private boolean isOwnedBy(Player player) { return isTame() && player.getUUID().equals(getOwnerUUID()); }

    @Override public void acceptFlockTrust(int familiarTicks, int calmTicks) {
        super.acceptFlockTrust(familiarTicks, calmTicks);
        this.trustTicks = Math.max(this.trustTicks, familiarTicks);
    }

    @Nullable public Player findNearestThreatPlayer(double radius) {
        Player nearest = null;
        double closest = radius * radius;
        for (Player player : this.level().players()) {
            if (!player.isAlive() || player.isSpectator() || player.isCreative() || isOwnedBy(player)
                    || this.trustTicks > 0 && !player.isSprinting()) continue;
            double distance = QuietObservationEffect.perceivedDistanceSqr(this, player);
            if (distance < closest) { closest = distance; nearest = player; }
        }
        return nearest;
    }

    @Override public void aiStep() {
        if (!this.level().isClientSide && isPouncing() && (this.hurtTime > 0 || isInWaterOrBubble()
                || isOnFire() || isPassenger() || isLeashed() || !isAlive())) finishCatch(false);
        super.aiStep();
        if (this.level().isClientSide) {
            // Metadata can arrive between render frames. Advance its pose only after this tick has lerped the position.
            this.previousClientPounceAge = this.clientPounceAge;
            this.clientPounceAge = getPounceAge();
            return;
        }
        tickSong();
        if (this.wakeCooldown > 0) --this.wakeCooldown;
        if (this.trustTicks > 0) --this.trustTicks;
        if (isPouncing()) tickCatch();
        else {
            if (isEating()) this.entityData.set(EATING, this.entityData.get(EATING) - 1);
            int look = this.entityData.get(LOOK_TICKS);
            if (look > 0) this.entityData.set(LOOK_TICKS,
                    getDeltaMovement().horizontalDistanceSqr() > 0.001D || isBirdFlightActive() ? 0 : look - 1);
            long now = this.level().getGameTime();
            if (this.nextLookTick == 0) this.nextLookTick = now + 200 + random.nextInt(300);
            if (this.nextNaturalCatch == 0) this.nextNaturalCatch = now + 600 + random.nextInt(600);
            if (now >= this.nextLookTick && calmlyStanding()) {
                this.nextLookTick = now + 200 + random.nextInt(300);
                this.entityData.set(LOOK_TICKS, LOOK_TICKS_LENGTH);
            }
            if (now >= this.nextNaturalCatch && this.shoreWater != null && !isRestTime()
                    && (!isTame() || getBirdCommandMode() == BirdCommandMode.FREE || getBirdCommandMode() == BirdCommandMode.STAY)) {
                this.nextNaturalCatch = now + 80;
                startCatch(null, InteractionHand.MAIN_HAND);
            }
        }
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide) {
            if (isPouncing()) finishCatch(false);
            this.trustTicks = 0;
            wakeFor(200);
        }
        return super.hurt(source, amount);
    }
    @Override public boolean fleeFromFlockThreat(Vec3 source) {
        if (!this.level().isClientSide) { if (isPouncing()) finishCatch(false); wakeFor(200); }
        return super.fleeFromFlockThreat(source);
    }
    @Override public void wakeFromLoudSound(Vec3 source) {
        if (!this.level().isClientSide && isBirdSleeping()) fleeFromFlockThreat(source);
    }
    private void wakeFor(int ticks) {
        this.entityData.set(SLEEPING, false);
        this.entityData.set(EATING, 0);
        this.entityData.set(LOOK_TICKS, 0);
        this.wakeCooldown = Math.max(this.wakeCooldown, ticks);
    }
    private boolean isRestTime() { return BirdActivitySchedule.DIURNAL.isRestTime(this.level().getDayTime()); }
    private boolean stationaryCommand() {
        return isTame() && (getBirdCommandMode() == BirdCommandMode.STAY || getBirdCommandMode() == BirdCommandMode.ROOST);
    }
    private boolean calmlyStanding() {
        return onGround() && !super.isBirdFlightActive() && !isPouncing() && !isBirdSleeping() && !isEating()
                && !isInWaterOrBubble() && !isPassenger() && !isLeashed() && !isOnFire() && hurtTime == 0
                && this.wakeCooldown == 0 && getTarget() == null && getNavigation().isDone()
                && getDeltaMovement().horizontalDistanceSqr() < 0.001D && birdBrain().motivation().fear() < 0.55F;
    }
    private boolean canSleepHere() {
        return isRestTime() && this.wakeCooldown == 0 && onGround() && !isPouncing() && !isEating()
                && !super.isBirdFlightActive() && !isInWaterOrBubble() && !isPassenger() && !isLeashed()
                && !isOnFire() && getTarget() == null && getNavigation().isDone()
                && hurtTime == 0 && birdBrain().motivation().fear() < 0.55F
                && (!isTame() || getBirdCommandMode() != BirdCommandMode.FOLLOW);
    }
    private boolean supported(Vec3 point) {
        BlockPos floor = BlockPos.containing(point.x, point.y - 0.02D, point.z);
        if (!RedstartHabitat.loaded(this.level(), floor)) return false;
        BlockState state = this.level().getBlockState(floor);
        if (!state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.POWDER_SNOW)) return false;
        AABB feet = new AABB(point.x - 0.09D, point.y - 0.025D, point.z - 0.09D,
                point.x + 0.09D, point.y + 0.005D, point.z + 0.09D);
        return this.level().getBlockCollisions(this, feet).iterator().hasNext();
    }
    private boolean clearCatchPath(Vec3 anchor, Vec3 backward) {
        if (!supported(anchor)) return false;
        AABB body = new AABB(anchor.x - 0.46D, anchor.y + 0.01D, anchor.z - 0.46D,
                anchor.x + 0.46D, anchor.y + 0.78D, anchor.z + 0.46D);
        for (int tick = 0; tick <= 30; tick += 2) {
            Vec3 path = RedstartPounceMotion.offset(tick / 20.0D, getModelRenderScale());
            Vec3 delta = backward.scale(path.z).add(0, path.y, 0);
            AABB sweep = body.expandTowards(delta);
            if (!RedstartHabitat.loaded(this.level(), BlockPos.containing(sweep.minX, sweep.maxY, sweep.minZ))
                    || !RedstartHabitat.loaded(this.level(), BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ))
                    || !this.level().noCollision(this, sweep)) return false;
        }
        return true;
    }
    private boolean startCatch(@Nullable Player player, InteractionHand hand) {
        if (this.level().isClientSide || !calmlyStanding() || isRestTime() || this.entityData.get(LOOK_TICKS) > 0) return false;
        Vec3 backward = Vec3.directionFromRotation(0, this.getYRot()).scale(-1);
        if (!clearCatchPath(this.position(), backward)) return false;
        if (player != null && (!isOwnedBy(player) || !isFood(player.getItemInHand(hand))
                || this.distanceToSqr(player) > 16 || !hasLineOfSight(player))) return false;
        this.catchOrigin = this.position(); this.catchBackward = backward; this.catchYaw = getYRot();
        this.feeder = player == null ? null : player.getUUID(); this.offeredHand = hand;
        this.offer = player == null ? ItemStack.EMPTY : player.getItemInHand(hand).copyWithCount(1);
        this.caught = false;
        this.entityData.set(POUNCE_AGE, 0);
        this.entityData.set(LOOK_TICKS, 0);
        this.getNavigation().stop(); this.setDeltaMovement(Vec3.ZERO); this.setOnGround(false);
        long now = this.level().getGameTime();
        this.nextNaturalCatch = now + 600 + random.nextInt(600);
        if (player != null) this.nextOfferCatch = now + 300;
        return true;
    }
    private void tickCatch() {
        if (this.catchOrigin == null || this.catchBackward == null || !supported(this.catchOrigin)
                || birdBrain().motivation().fear() >= 0.65F) { finishCatch(false); return; }
        int age = getPounceAge() + 1;
        Vec3 offset = RedstartPounceMotion.offset(age / 20.0D, getModelRenderScale());
        Vec3 target = this.catchOrigin.add(this.catchBackward.scale(offset.z)).add(0, offset.y, 0);
        Vec3 movement = target.subtract(this.position());
        if (!this.level().noCollision(this, this.getBoundingBox().expandTowards(movement))) { finishCatch(false); return; }
        this.move(MoverType.SELF, movement);
        this.setDeltaMovement(Vec3.ZERO); this.fallDistance = 0;
        this.setYRot(this.catchYaw); this.setYBodyRot(this.catchYaw); this.setYHeadRot(this.catchYaw);
        if (age == 10) catchFood();
        if (age >= 25) this.setOnGround(true);
        if (age >= 30) finishCatch(true); else this.entityData.set(POUNCE_AGE, age);
    }
    private void catchFood() {
        if (!(this.level() instanceof ServerLevel server)) return;
        Player player = this.feeder == null ? null : server.getPlayerByUUID(this.feeder);
        if (this.feeder != null) {
            if (player == null || !player.isAlive() || player.isSpectator() || distanceToSqr(player) > 25
                    || !isOwnedBy(player) || !hasLineOfSight(player)
                    || !ItemStack.isSameItemSameTags(player.getItemInHand(this.offeredHand), this.offer)
                    || !isFood(player.getItemInHand(this.offeredHand))) return;
            if (!player.getAbilities().instabuild) player.getItemInHand(this.offeredHand).shrink(1);
            this.heal(2); this.trustTicks = 3600; this.acceptFlockTrust(3600, 600);
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.offer), getX(),
                    getY() + 0.36D * getIndividualModelScale(), getZ(), 3, 0.04D, 0.03D, 0.04D, 0.01D);
        } else {
            server.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.36D * getIndividualModelScale(), getZ(),
                    2, 0.03D, 0.03D, 0.03D, 0.01D);
        }
        this.birdBrain().onEat(player == null ? 0.12F : 0.25F);
        this.caught = true;
    }
    private void finishCatch(boolean completed) {
        boolean eat = completed && this.caught;
        this.entityData.set(POUNCE_AGE, -1);
        this.catchOrigin = null; this.catchBackward = null; this.feeder = null; this.offer = ItemStack.EMPTY;
        this.caught = false; this.fallDistance = 0;
        if (eat) this.entityData.set(EATING, EAT_TICKS);
    }

    @Override public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        data.putInt("RedstartTrustTicks", this.trustTicks);
        data.putInt("RedstartOfferCooldown", (int)Math.max(0, this.nextOfferCatch - this.level().getGameTime()));
        if (this.shoreHome != null) {
            data.putDouble("RedstartHomeX", this.shoreHome.x);
            data.putDouble("RedstartHomeY", this.shoreHome.y);
            data.putDouble("RedstartHomeZ", this.shoreHome.z);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        this.trustTicks = Math.max(0, Math.min(3600, data.getInt("RedstartTrustTicks")));
        if (this.trustTicks > 0) acceptFlockTrust(this.trustTicks, Math.min(600, this.trustTicks));
        this.nextOfferCatch = this.level().getGameTime() + Math.max(0, Math.min(300, data.getInt("RedstartOfferCooldown")));
        if (data.contains("RedstartHomeX", Tag.TAG_DOUBLE)) {
            Vec3 home = new Vec3(data.getDouble("RedstartHomeX"), data.getDouble("RedstartHomeY"), data.getDouble("RedstartHomeZ"));
            this.shoreHome = Double.isFinite(home.x) && Double.isFinite(home.y) && Double.isFinite(home.z) ? home : null;
        }
        this.entityData.set(SLEEPING, false); this.entityData.set(EATING, 0); this.entityData.set(LOOK_TICKS, 0);
        finishCatch(false); this.setNoGravity(false); this.wakeCooldown = 0;
        this.nextNaturalCatch = this.level().getGameTime() + 600 + random.nextInt(600);
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new MovementController());
    }
    private final class MovementController extends BirdMovementAnimationController<RedstartEntity> {
        private float partial;
        private MovementController() { super(RedstartEntity.this, "movement", 4, RedstartEntity.this::animate); }
        @Override public void process(CoreGeoModel<RedstartEntity> model, AnimationState<RedstartEntity> state,
                Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots, double seekTime,
                boolean crashWhenCantFindBone) {
            this.partial = state.getPartialTick();
            super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
        }
        @Override protected double adjustTick(double tick) {
            double ordinary = super.adjustTick(tick);
            if (!isPouncing()) return ordinary;
            int current = Math.max(0, clientPounceAge);
            int previous = Math.max(0, Math.min(current, previousClientPounceAge));
            return previous + (current - previous) * this.partial;
        }
    }
    private PlayState animate(AnimationState<RedstartEntity> state) {
        state.getController().setAnimationSpeed(1);
        // Apply the folded-wing pose immediately on first render; a catch also starts on its physical phase.
        state.getController().transitionLength(isPouncing() || state.getController().getCurrentAnimation() == null ? 0 : 4);
        if (this.previewSleep) return state.setAndContinue(SLEEP);
        GuidePreviewAnimation preview = getGuidePreviewAnimation();
        if (preview == GuidePreviewAnimation.WALK) state.getController().setAnimationSpeed(0.65D);
        if (preview != GuidePreviewAnimation.NONE) return state.setAndContinue(switch (preview) {
            case WALK -> WALK; case FLY -> FLY; case PECK -> EAT;
            case TAIL -> LOOK; case LOOK_AROUND -> POUNCE; default -> IDLE;
        });
        if (isPouncing()) return state.setAndContinue(POUNCE);
        if (BirdFlightController.shouldPlayFlyAnimation(this, super.isBirdFlightActive(), onGround(),
                isNoGravity(), getDeltaMovement(), 0)) return BirdFlightAnimation.play(state, FLY);
        if (state.getController().getCurrentAnimation() != null
                && state.getController().getCurrentAnimation().animation().name().equals("animation.fly"))
            state.getController().transitionLength(0);
        if (isBirdSleeping()) return state.setAndContinue(SLEEP);
        if (isEating()) return state.setAndContinue(EAT);
        if (BirdGroundAnimation.hasWalkMotion(this, state.isMoving()))
            return BirdGroundAnimation.play(state, this, WALK, BirdWalkStride.Gait.HOP);
        return state.setAndContinue(this.entityData.get(LOOK_TICKS) > 0 ? LOOK : IDLE);
    }

    private final class CatchGoal extends Goal {
        private CatchGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return isPouncing(); }
        @Override public boolean canContinueToUse() { return isPouncing(); }
        @Override public void tick() { getNavigation().stop(); }
    }
    private final class EatingPauseGoal extends Goal {
        private EatingPauseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return isEating() && onGround() && !superFlying() && hurtTime == 0 && birdBrain().motivation().fear() < 0.55F; }
        @Override public void tick() { getNavigation().stop(); }
    }
    private boolean superFlying() { return super.isBirdFlightActive(); }
    private final class SleepGoal extends Goal {
        private final boolean commanded;
        private SleepGoal(boolean commanded) {
            this.commanded = commanded;
            setFlags(commanded ? EnumSet.of(Flag.LOOK, Flag.JUMP) : EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }
        @Override public boolean canUse() {
            if (commanded != stationaryCommand() || !canSleepHere()) return false;
            BlockState floor = getBlockStateOn();
            return stationaryCommand() || getBehaviorState() == SparrowBehaviorState.ROOSTING
                    || RedstartHabitat.rock(floor) || floor.is(BlockTags.LOGS) || floor.is(BlockTags.LEAVES)
                    || !level().canSeeSky(blockPosition());
        }
        @Override public boolean canContinueToUse() { return commanded == stationaryCommand() && canSleepHere(); }
        @Override public void start() { entityData.set(SLEEPING, true); entityData.set(LOOK_TICKS, 0); getNavigation().stop(); }
        @Override public void tick() { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
        @Override public void stop() { entityData.set(SLEEPING, false); }
    }
    private final class GroundFoodGoal extends Goal {
        private final EdDYON.guaniao.content.bird.BirdWormForaging wormForaging = new EdDYON.guaniao.content.bird.BirdWormForaging(RedstartEntity.this);
        private Entity food;
        private long nextScan;
        private int remaining;
        private GroundFoodGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean edible(Entity candidate) {
            if (candidate instanceof EarthwormEntity worm)
                return worm.availableTo(RedstartEntity.this);
            return candidate instanceof ItemEntity item && item.isAlive() && item.onGround()
                    && !item.getItem().isEmpty() && BirdFoodSafety.matchesClean(foodTag(), item.getItem());
        }
        @Override public boolean canUse() {
            long now = level().getGameTime();
            if (now < nextScan || isRestTime() || isActionPoseActive() || !onGround() || isBirdFlightActive()
                    || isTame() && getBirdCommandMode() != BirdCommandMode.FREE || birdBrain().motivation().fear() >= 0.55F) return false;
            nextScan = now + Math.max(20, BirdConfigManager.foodScanInterval(BirdSpecies.PLUMBEOUS_WATER_REDSTART));
            if (!(level() instanceof ServerLevel server) || !BirdScanBudget.tryAcquire(server, RedstartEntity.this, 2)) return false;
            var area = getBoundingBox().inflate(7, 2, 7);
            var candidates = new ArrayList<Entity>(server.getEntitiesOfClass(ItemEntity.class, area, this::edible));
            candidates.addAll(server.getEntitiesOfClass(EarthwormEntity.class, area, this::edible));
            candidates.sort(Comparator.comparingDouble(RedstartEntity.this::distanceToSqr));
            for (int i = 0; i < Math.min(4, candidates.size()); ++i) {
                Entity candidate = candidates.get(i);
                if (!hasLineOfSight(candidate)) continue;
                var path = getNavigation().createPath(candidate.blockPosition(), 0);
                if (distanceToSqr(candidate) <= 0.65D || path != null && path.canReach()) {
                    food = candidate;
                    return true;
                }
            }
            return false;
        }
        @Override public void start() { remaining = 160; }
        @Override public boolean canContinueToUse() { return food != null && edible(food) && --remaining > 0
                && !isRestTime() && !isActionPoseActive() && !isBirdFlightActive() && birdBrain().motivation().fear() < 0.55F; }
        @Override public void tick() {
            getLookControl().setLookAt(food, 25, 25);
            if (distanceToSqr(food) > 0.65D || !hasLineOfSight(food)) {
                if (remaining % 12 == 0) getNavigation().moveTo(food, 0.72D);
                return;
            }
            boolean trusted = false;
            if (food instanceof EarthwormEntity worm) {
                var result = wormForaging.tick(worm);
                if (result == EdDYON.guaniao.content.bird.BirdWormForaging.Result.WORKING) return;
                if (result == EdDYON.guaniao.content.bird.BirdWormForaging.Result.LOST) { remaining = 0; return; }
            } else if (food instanceof ItemEntity item) {
                trusted = item.getOwner() instanceof Player;
                ItemStack rest = item.getItem().copy(); rest.shrink(1);
                if (rest.isEmpty()) item.discard(); else item.setItem(rest);
            }
            birdBrain().onEat(0.25F); heal(1);
            if (trusted) { trustTicks = 2400; acceptFlockTrust(2400, 600); }
            entityData.set(EATING, EAT_TICKS); getNavigation().stop(); nextScan = level().getGameTime() + 400; remaining = 0;
        }
        @Override public void stop() { wormForaging.stop(); food = null; getNavigation().stop(); }
    }
    private final class ShoreHomeGoal extends Goal {
        private long nextAttempt;
        private int remaining;
        private ShoreHomeGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        private boolean permitted() { return !isTame() || getBirdCommandMode() == BirdCommandMode.FREE; }
        @Override public boolean canUse() {
            long now = level().getGameTime();
            if (now < nextAttempt || shoreHome == null || !permitted() || isActionPoseActive()
                    || isBirdFlightActive() || birdBrain().motivation().fear() >= 0.55F
                    || distanceToSqr(shoreHome) < 16 || distanceToSqr(shoreHome) > 2304) return false;
            nextAttempt = now + 100;
            if (!RedstartHabitat.loaded(level(), BlockPos.containing(shoreHome))) return false;
            if (!supported(shoreHome)) { shoreHome = null; return false; }
            return true;
        }
        @Override public void start() {
            remaining = 160;
            if (distanceToSqr(shoreHome) > 36 && startFlybyFlight(shoreHome)) return;
            getNavigation().moveTo(shoreHome.x, shoreHome.y, shoreHome.z, 0.72D);
        }
        @Override public boolean canContinueToUse() { return shoreHome != null && permitted() && --remaining > 0
                && distanceToSqr(shoreHome) > 4 && !isActionPoseActive() && !isBirdEscaping(); }
        @Override public void stop() { getNavigation().stop(); }
    }
}
