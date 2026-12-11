package EdDYON.guaniao.content.village;

import EdDYON.guaniao.content.bird.BirdNaturalBehavior;
import EdDYON.guaniao.content.bird.BirdSleepWakeable;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.behavior.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A native walk with a real leash. Neither actor is positioned by an animation clock. */
public final class GuardianBirdLeading extends Behavior<Villager> {
    private static final Map<UUID, Trip> TRIPS = new HashMap<>();
    private final float speed;
    private Trip trip;
    private long next;

    public GuardianBirdLeading(float speed) {
        super(Map.of(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
                MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED), 800);
        this.speed = Math.min(.40F, speed);
    }
    public static boolean busy(Entity actor) {
        if (actor.level().isClientSide) return false;
        if (TRIPS.containsKey(actor.getUUID())) return true;
        Villager keeper = actor instanceof Mob bird ? GuardianCivilizationBirds.owner(bird) : null;
        return keeper != null && TRIPS.containsKey(keeper.getUUID());
    }
    public static boolean keeperLeash(Mob bird) {
        return GuardianSocialScene.large(bird) && bird.getLeashHolder() instanceof Villager keeper
                && (bird.level().isClientSide || GuardianCivilizationBirds.bonded(bird, keeper));
    }
    private static boolean calm(Villager keeper, Mob bird) {
        return GuardianCivilizationBirds.bonded(bird, keeper) && GuardianSocialScene.large(bird)
                && keeper.isAlive() && bird.isAlive() && !keeper.isRemoved() && !bird.isRemoved()
                && !keeper.isBaby() && !bird.isBaby() && !keeper.isNoAi() && !bird.isNoAi()
                && !keeper.isSleeping() && !keeper.isTrading() && keeper.hurtTime == 0
                && !keeper.isOnFire() && !keeper.isInWaterOrBubble() && !BirdNaturalBehavior.urgent(bird)
                && !bird.isOnFire() && !keeper.isPassenger() && !keeper.isVehicle()
                && !bird.isPassenger() && !bird.isVehicle()
                && (!(bird instanceof BirdSleepWakeable sleeper) || !sleeper.isBirdSleeping())
                && !keeper.getBrain().hasMemoryValue(MemoryModuleType.BREED_TARGET)
                && !keeper.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE);
    }
    @Override protected boolean checkExtraStartConditions(ServerLevel level, Villager keeper) {
        if (!keeper.getTags().contains("guaniao.guardian") || busy(keeper) || GuardianSocialScene.active(keeper)
                || !keeper.getPersistentData().hasUUID(GuardianBirdBehavior.BIRD)) return false;
        var data = keeper.getPersistentData();
        if (!data.contains("GuardianNextLead")) {
            data.putLong("GuardianNextLead", level.getGameTime() + 100 + Math.floorMod(keeper.getUUID().hashCode(), 240));
            return false;
        }
        if (level.getGameTime() < Math.max(next, data.getLong("GuardianNextLead"))) return false;
        next = level.getGameTime() + 160;
        if (!(level.getEntity(data.getUUID(GuardianBirdBehavior.BIRD)) instanceof Mob bird)
                || !calm(keeper, bird) || keeper.distanceToSqr(bird) > 16 * 16
                || bird.isLeashed() && bird.getLeashHolder() != keeper) return false;
        var path = keeper.getNavigation().createPath(bird, 2);
        if (path == null || !path.canReach()) return false;
        trip = new Trip(keeper, bird, level.getGameTime());
        return true;
    }
    @Override protected void start(ServerLevel level, Villager keeper, long time) {
        TRIPS.put(keeper.getUUID(), trip);
        trip.walk = new WalkTarget(trip.bird, speed, 2);
        keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET, trip.walk);
        keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(trip.bird, true));
    }
    @Override protected boolean canStillUse(ServerLevel level, Villager keeper, long time) {
        return trip != null && TRIPS.get(keeper.getUUID()) == trip && !trip.finished
                && calm(keeper, trip.bird) && keeper.distanceToSqr(trip.bird) < (trip.attached ? 8 * 8 : 16 * 16)
                && (!trip.attached || trip.bird.getLeashHolder() == keeper)
                && (trip.attached || !trip.bird.isLeashed() || trip.bird.getLeashHolder() == keeper)
                && time - trip.started < (trip.attached ? 720 : 280);
    }
    @Override protected void tick(ServerLevel level, Villager keeper, long time) {
        Mob bird = trip.bird;
        if (!trip.attached) {
            keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(bird, true));
            keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET, trip.walk);
            if (keeper.distanceToSqr(bird) > 3.2 * 3.2) return;
            Vec3 destination = destination(keeper, bird);
            if (destination == null) { trip.finished = true; return; }
            bird.setLeashedTo(keeper, true);
            trip.attached = true; trip.destination = destination; trip.walkStarted = time;
            trip.walk = new WalkTarget(destination, speed, 1);
            trip.startWalk = keeper.position();
            count(keeper, "GuardianLeadAttachActions");
        }
        double gap = keeper.distanceToSqr(bird);
        if (gap > 4.5 * 4.5) trip.waiting = true;
        if (gap < 4.0 * 4.0) trip.waiting = false;
        if (trip.waiting) {
            keeper.getNavigation().stop();
            keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(keeper.blockPosition(), speed, 0));
            keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(bird, true));
        } else {
            keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET, trip.walk);
            keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(net.minecraft.core.BlockPos.containing(trip.destination)));
        }
        if (keeper.distanceToSqr(trip.destination) < 3 && gap < 4.1 * 4.1) {
            if (++trip.settled > 15) {
                trip.complete = keeper.position().distanceToSqr(trip.startWalk) > 16;
                trip.finished = true;
            }
        } else trip.settled = 0;
        if (time - trip.walkStarted > 360) trip.finished = true;
    }
    private static Vec3 destination(Villager keeper, Mob bird) {
        for (int i = 0; i < 16; i++) {
            Vec3 point = DefaultRandomPos.getPos(keeper, 12, 3);
            if (point == null || keeper.position().subtract(point).horizontalDistanceSqr() < 7 * 7
                    || !keeper.level().hasChunkAt(net.minecraft.core.BlockPos.containing(point))) continue;
            var path = keeper.getNavigation().createPath(net.minecraft.core.BlockPos.containing(point), 1);
            var birdPath = bird.getNavigation().createPath(net.minecraft.core.BlockPos.containing(point), 1);
            if (path != null && path.canReach() && path.getEndNode() != null && birdPath != null && birdPath.canReach()) {
                // Ground navigation lowers air candidates onto the real floor. Use
                // that reachable node for the Brain and arrival test as well.
                var node = path.getEndNode();
                return new Vec3(node.x + .5, node.y, node.z + .5);
            }
        }
        return null;
    }
    private static void count(Villager keeper, String key) {
        var data = keeper.getPersistentData(); data.putInt(key, data.getInt(key) + 1);
    }
    @Override protected void stop(ServerLevel level, Villager keeper, long time) {
        if (trip != null) release(trip);
        trip = null;
    }
    private static void release(Trip trip) {
        if (TRIPS.remove(trip.keeper.getUUID()) != trip) return;
        if (trip.bird.getLeashHolder() == trip.keeper) trip.bird.dropLeash(true, false);
        trip.bird.restrictTo(trip.keeper.blockPosition(), 32);
        trip.bird.getNavigation().stop(); trip.keeper.getNavigation().stop();
        var brain = trip.keeper.getBrain();
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
        long now = trip.keeper.level().getGameTime();
        long nextTrip = now + 1200 + trip.keeper.getRandom().nextInt(1201);
        trip.keeper.getPersistentData().putLong("GuardianNextLead", nextTrip);
        trip.bird.getPersistentData().putLong("GuardianNextRide", nextTrip);
        trip.keeper.getPersistentData().putLong("GuardianNextChore", now + 80);
        if (trip.complete) count(trip.keeper, "GuardianLeadWalkActions");
    }
    public static void removed(Entity actor) {
        for (Trip trip : List.copyOf(TRIPS.values())) if (trip.keeper == actor || trip.bird == actor) release(trip);
    }
    public static void unload(Level level) {
        if (!level.isClientSide)
            for (Trip trip : List.copyOf(TRIPS.values())) if (trip.keeper.level() == level) release(trip);
    }
    /** Keeps idle/foraging goals from sitting down midway through the ordinary leash walk. */
    public static final class FollowGoal extends Goal {
        private final Mob bird;
        private int repath;
        public FollowGoal(Mob bird) { this.bird = bird; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            return !bird.isNoAi() && !BirdNaturalBehavior.urgent(bird) && !bird.isPassenger() && !bird.isVehicle()
                    && (keeperLeash(bird) || busy(bird));
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { bird.getNavigation().stop(); repath = 0; }
        @Override public void tick() {
            Villager keeper = GuardianCivilizationBirds.owner(bird);
            if (keeper == null) return;
            bird.getLookControl().setLookAt(keeper, 25, 20);
            if (!bird.isLeashed()) { bird.getNavigation().stop(); return; }
            double gap = bird.distanceToSqr(keeper);
            if (gap < 2.4 * 2.4) { bird.getNavigation().stop(); repath = 0; }
            else if (--repath <= 0 || bird.getNavigation().isDone()) {
                repath = 10;
                bird.getNavigation().moveTo(keeper, .72);
            }
            // Use a real path to the keeper. The vanilla two-block projected
            // waypoint can end too far away for a large bird's path tolerance.
        }
        @Override public void stop() { bird.getNavigation().stop(); }
    }
    private static final class Trip {
        final Villager keeper; final Mob bird; final long started;
        WalkTarget walk; Vec3 destination, startWalk; long walkStarted;
        boolean attached, waiting, finished, complete; int settled;
        Trip(Villager keeper, Mob bird, long started) { this.keeper = keeper; this.bird = bird; this.started = started; }
    }
}
