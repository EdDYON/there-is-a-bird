package EdDYON.guaniao.content.bird.columbid;

import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.BirdGroundAnimation;
import EdDYON.guaniao.content.bird.BirdMovementAnimationController;
import EdDYON.guaniao.content.bird.BirdWalkStride;
import EdDYON.guaniao.content.bird.scale.BirdModelScaleProfile;
import EdDYON.guaniao.registry.GuaniaoEntityTypes;
import EdDYON.guaniao.registry.GuaniaoSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ServerLevelData;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.core.object.PlayState;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

public class SpottedDoveEntity extends AbstractColumbidEntity {
    private static final EntityDataAccessor<Integer> WEATHER_SENSE_STATE = SynchedEntityData.defineId(SpottedDoveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PLAYER_COURTSHIP = SynchedEntityData.defineId(SpottedDoveEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation COURTSHIP_FOLLOW = RawAnimation.begin().thenLoop("idle_diff_5");
    private static final RawAnimation COURTSHIP_BOW = RawAnimation.begin().thenLoop("idle_diff_6");
    private static final RawAnimation COURTSHIP_STEPS = RawAnimation.begin().thenPlay("courtship_step_in").thenLoop("courtship_walk");
    private static final RawAnimation COURTSHIP_FEET = RawAnimation.begin().thenLoop("courtship_stand");
    private static final int PRE_RAIN_WINDOW_TICKS = 1200;

    private WeatherSenseState weatherSenseState = WeatherSenseState.NORMAL;
    private int weatherWarningCooldown;
    private UUID courtshipPlayer;
    private long playerCourtshipEndsAt;
    private long playerCourtshipBowUntil;
    private long playerCourtshipCooldownUntil;
    private int lastClientCourtshipTick = Integer.MIN_VALUE;
    private int lastClientCourtshipTravelTick = Integer.MIN_VALUE;

    public SpottedDoveEntity(EntityType<? extends SpottedDoveEntity> entityType, Level level) {
        super(entityType, level, SpottedDoveProfile.INSTANCE);
    }

    @Override
    public double getBoneResetTime() {
        // Unkeyed display bones must return with the four-tick movement blend.
        return 4.0D;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createColumbidAttributes(
                SpottedDoveDefinition.MAX_HEALTH,
                SpottedDoveDefinition.WALK_SPEED,
                SpottedDoveDefinition.FLYING_SPEED,
                SpottedDoveDefinition.FOLLOW_RANGE);
    }

    public static boolean canSpawn(EntityType<SpottedDoveEntity> entityType, ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        return canColumbidSpawn(level, pos, random, false);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WEATHER_SENSE_STATE, WeatherSenseState.NORMAL.ordinal());
        this.entityData.define(PLAYER_COURTSHIP, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new PlayerCourtshipGoal());
    }

    public boolean isCourtingPlayer() {
        return this.entityData.get(PLAYER_COURTSHIP) != 0;
    }

    public boolean hasCourtshipFootPose() {
        return !this.isBirdFlightActive() && (this.isCourtingPlayer()
                || this.lastClientCourtshipTick != Integer.MIN_VALUE && this.tickCount - this.lastClientCourtshipTick <= 4);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        controllers.add(new CourtshipFeetController());
    }

    private final class CourtshipFeetController extends BirdMovementAnimationController<SpottedDoveEntity> {
        private CourtshipFeetController() { super(SpottedDoveEntity.this, "courtship_feet", 4, SpottedDoveEntity.this::animateCourtshipFeet); }

        @Override
        public void process(CoreGeoModel<SpottedDoveEntity> model, AnimationState<SpottedDoveEntity> state,
                Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots, double seekTime,
                boolean crashWhenCantFindBone) {
            if (hasCourtshipFootPose()) {
                float partial = state.getPartialTick();
                // A ground-display step must retain its distance phase across brief client onGround changes.
                sampleTravel(seekTime, Mth.lerp(partial, xo, getX()), Mth.lerp(partial, zo, getZ()), true, getModelRenderScale());
            }
            super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
        }
    }

    private PlayState animateCourtshipFeet(AnimationState<SpottedDoveEntity> state) {
        if (!this.hasCourtshipFootPose()) return PlayState.STOP;
        state.getController().setAnimationSpeed(1);
        boolean moving = this.lastClientCourtshipTravelTick != Integer.MIN_VALUE
                && this.tickCount - this.lastClientCourtshipTravelTick <= 2;
        if (this.entityData.get(PLAYER_COURTSHIP) == 2 && moving) {
            // The entry starts at the planted stand pose, so it needs no sliding cross-fade.
            state.getController().transitionLength(0);
            return BirdGroundAnimation.play(state, this, COURTSHIP_STEPS, BirdWalkStride.Gait.COURTSHIP);
        }
        state.getController().transitionLength(4);
        return state.setAndContinue(COURTSHIP_FEET);
    }

    public boolean canCourtPlayer(Player player) {
        ColumbidBehaviorState state = this.getBehaviorState();
        return !this.level().isClientSide && player.level() == this.level()
                && player.isAlive() && !player.isSpectator() && !player.isPassenger()
                && this.isAlive() && !this.isBaby() && !this.isCourtingPlayer()
                && this.level().getGameTime() >= this.playerCourtshipCooldownUntil
                && this.onGround() && !this.isBirdFlightActive()
                && !this.isInWaterOrBubble() && !this.isOnFire()
                && !this.isPassenger() && !this.isVehicle() && this.hurtTime == 0
                && this.getTarget() == null && this.eatingTicks <= 0
                && state != ColumbidBehaviorState.SLEEPING && state != ColumbidBehaviorState.ROOSTING
                && state != ColumbidBehaviorState.EATING && state != ColumbidBehaviorState.ALERT
                && !state.isAirborne();
    }

    public boolean tryStartPlayerCourtship(Player player) {
        if (!this.canCourtPlayer(player) || this.distanceToSqr(player) > 36.0D
                || !player.hasLineOfSight(this)) return false;
        this.courtshipPlayer = player.getUUID();
        this.playerCourtshipEndsAt = this.level().getGameTime() + 240L;
        this.playerCourtshipBowUntil = this.level().getGameTime() + 30L;
        this.entityData.set(PLAYER_COURTSHIP, 1);
        this.getNavigation().stop();
        this.setBehaviorStateFor(ColumbidBehaviorState.COURTING, 2);
        this.playSound(GuaniaoSoundEvents.SPOTTED_DOVE_MATE.get(), 0.5F, 1.0F);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.4D,
                    this.getZ(), 3, 0.15D, 0.1D, 0.15D, 0.0D);
        }
        return true;
    }

    @Override
    protected RawAnimation groundDisplayAnimation() {
        return switch (this.entityData.get(PLAYER_COURTSHIP)) {
            case 1 -> COURTSHIP_BOW;
            case 2 -> COURTSHIP_FOLLOW;
            default -> null;
        };
    }

    private void stopPlayerCourtship() {
        if (!this.isCourtingPlayer()) return;
        this.entityData.set(PLAYER_COURTSHIP, 0);
        this.courtshipPlayer = null;
        this.playerCourtshipCooldownUntil = this.level().getGameTime() + 200L;
        this.getNavigation().stop();
        if (this.getBehaviorState() == ColumbidBehaviorState.COURTING) {
            this.behaviorStateLockTicks = 0;
            this.setBehaviorState(ColumbidBehaviorState.IDLE);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide) this.stopPlayerCourtship();
        return hurt;
    }

    private final class PlayerCourtshipGoal extends Goal {
        private int repathTicks;

        private PlayerCourtshipGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        private Player player() {
            return courtshipPlayer == null ? null : level().getPlayerByUUID(courtshipPlayer);
        }

        @Override public boolean canUse() { return this.canContinueToUse(); }

        @Override public boolean canContinueToUse() {
            if (!isCourtingPlayer()) return false;
            Player player = this.player();
            boolean valid = player != null && player.isAlive() && !player.isSpectator()
                    && !player.isPassenger() && player.level() == level()
                    && isAlive() && !isOnFire() && !isInWaterOrBubble()
                    && !isPassenger() && !isVehicle() && hurtTime == 0 && getTarget() == null
                    && !isBirdFlightActive() && !getBehaviorState().isEscape()
                    && distanceToSqr(player) <= 256.0D && level().getGameTime() < playerCourtshipEndsAt;
            if (!valid) stopPlayerCourtship();
            return valid;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.repathTicks = 0; getNavigation().stop(); }
        @Override public void stop() { stopPlayerCourtship(); }

        @Override public void tick() {
            Player player = this.player();
            if (player == null) return;
            setBehaviorStateFor(ColumbidBehaviorState.COURTING, 2);
            double distance = position().subtract(player.position()).horizontalDistanceSqr();
            boolean following = entityData.get(PLAYER_COURTSHIP) == 2;
            boolean approach = level().getGameTime() >= playerCourtshipBowUntil
                    && distance > (following ? 2.0D * 2.0D : 2.4D * 2.4D);
            if (approach) {
                entityData.set(PLAYER_COURTSHIP, 2);
                if (--this.repathTicks <= 0) {
                    this.repathTicks = 8;
                    // A small navigation gain over the species' 0.70 casual walk.
                    getNavigation().moveTo(player, 0.73D);
                }
                Vec3 movement = getDeltaMovement();
                if (movement.horizontalDistanceSqr() > 1.0E-5D) {
                    float yaw = (float)(Math.atan2(movement.z, movement.x) * 180.0D / Math.PI) - 90.0F;
                    setYRot(Mth.rotLerp(0.3F, getYRot(), yaw));
                    yBodyRot = getYRot();
                }
            } else {
                if (following) playerCourtshipBowUntil = level().getGameTime() + 30L;
                entityData.set(PLAYER_COURTSHIP, 1);
                getNavigation().stop();
                setDeltaMovement(0.0D, getDeltaMovement().y, 0.0D);
                this.repathTicks = 0;
                Vec3 towardPlayer = player.position().subtract(position());
                float yaw = (float)(Math.atan2(towardPlayer.z, towardPlayer.x) * 180.0D / Math.PI) - 90.0F;
                setYRot(Mth.rotLerp(0.2F, getYRot(), yaw));
                yBodyRot = getYRot();
            }
            getLookControl().setLookAt(player, 20.0F, 20.0F);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (WEATHER_SENSE_STATE.equals(key)) {
            this.weatherSenseState = WeatherSenseState.byId(this.entityData.get(WEATHER_SENSE_STATE));
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            if (this.isCourtingPlayer()) {
                this.lastClientCourtshipTick = this.tickCount;
                if (BirdGroundAnimation.horizontalSpeed(this) > 0.0001D)
                    this.lastClientCourtshipTravelTick = this.tickCount;
            }
            return;
        }
        if (this.weatherWarningCooldown > 0) {
            --this.weatherWarningCooldown;
        }
        if (this.tickCount % 100 == 0) {
            this.updateWeatherSenseState();
        }
    }

    public WeatherSenseState getWeatherSenseState() {
        if (this.entityData != null) {
            return WeatherSenseState.byId(this.entityData.get(WEATHER_SENSE_STATE));
        }
        return this.weatherSenseState;
    }

    private void updateWeatherSenseState() {
        WeatherSenseState next = WeatherSenseState.NORMAL;
        if (this.level().isThundering()) {
            next = WeatherSenseState.THUNDER;
        } else if (this.level().isRaining()) {
            next = WeatherSenseState.RAIN;
        } else if (this.level() instanceof ServerLevel serverLevel
                && serverLevel.getLevelData() instanceof ServerLevelData weatherData) {
            int rainTime = weatherData.getRainTime();
            if (weatherData.getClearWeatherTime() <= 0
                    && rainTime > 0
                    && rainTime <= PRE_RAIN_WINDOW_TICKS) {
                next = WeatherSenseState.PRE_RAIN;
            }
        }
        WeatherSenseState previous = this.getWeatherSenseState();
        this.weatherSenseState = next;
        this.entityData.set(WEATHER_SENSE_STATE, next.ordinal());
        if (next == WeatherSenseState.PRE_RAIN
                && previous != WeatherSenseState.PRE_RAIN
                && this.weatherWarningCooldown <= 0) {
            this.weatherWarningCooldown = 600;
            this.playSound(GuaniaoSoundEvents.SPOTTED_DOVE_AMBIENT.get(), 0.34F, 0.78F + this.getRandom().nextFloat() * 0.08F);
        }
    }

    @Override
    public boolean sensesIncomingBadWeather() {
        return this.getWeatherSenseState() != WeatherSenseState.NORMAL;
    }

    @Override
    public ColumbidVariant getColumbidVariant() {
        return ColumbidVariant.SPOTTED_DOVE;
    }

    @Override
    public BirdModelScaleProfile modelScaleProfile() {
        return BirdModelScaleProfile.SPOTTED_DOVE;
    }

    @Override
    protected boolean usesWeatherSense() {
        return true;
    }

    @Override
    protected boolean supportsPairBond() {
        return true;
    }

    @Override
    protected boolean supportsChasing() {
        return true;
    }

    @Override
    protected TagKey<Item> foodTag() {
        return BirdTags.SPOTTED_DOVE_FOODS;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return GuaniaoSoundEvents.SPOTTED_DOVE_AMBIENT.get();
    }

    @Override
    protected SoundEvent getInteractionSound() {
        return GuaniaoSoundEvents.SPOTTED_DOVE_MATE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return GuaniaoSoundEvents.SPOTTED_DOVE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return GuaniaoSoundEvents.SPOTTED_DOVE_DEATH.get();
    }

    @Override
    protected AbstractColumbidEntity createChildEntity(ServerLevel level) {
        return GuaniaoEntityTypes.SPOTTED_DOVE.get().create(level);
    }
}
