package EdDYON.guaniao.content.bird;

import EdDYON.guaniao.content.bird.command.BirdCommandMode;
import EdDYON.guaniao.content.bird.command.CommandableBird;
import EdDYON.guaniao.content.bird.flock.BirdFlockManager;
import EdDYON.guaniao.content.bird.flock.FlockCompatibleBird;
import EdDYON.guaniao.content.bird.flight.BirdFlightAware;
import EdDYON.guaniao.content.bird.flight.BirdFlightLock;
import EdDYON.guaniao.content.bird.flight.BirdFlightMotion;
import EdDYON.guaniao.content.bird.flight.BirdFlightTargeting;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.bird.budgerigar.BudgerigarEntity;
import EdDYON.guaniao.content.bird.columbid.AbstractColumbidEntity;
import EdDYON.guaniao.content.bird.crow.CrowEntity;
import EdDYON.guaniao.content.bird.seagull.SeagullEntity;
import EdDYON.guaniao.content.bird.nightheron.NightHeronEntity;
import EdDYON.guaniao.content.bird.kestrel.KestrelEntity;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Small server-side memories shared by existing movement owners; this class never writes flight velocity. */
public final class BirdNaturalBehavior {
    public static final double NEARBY_RADIUS = 12;
    public static final double RETURN_DISTANCE = 18;
    public static final double RETURN_STOP_DISTANCE = 9;
    private static final Map<Mob, Memory> MEMORIES = new WeakHashMap<>();

    private BirdNaturalBehavior() { }

    private static Memory memory(Mob bird) { return MEMORIES.computeIfAbsent(bird, ignored -> new Memory()); }
    private static long now(Mob bird) { return bird.level().getGameTime(); }

    public static boolean flying(Mob bird) {
        return !bird.onGround() && !bird.isPassenger()
                && bird instanceof BirdFlightAware flight && flight.isBirdFlightActive();
    }

    public static boolean urgent(Mob bird) {
        return bird.hurtTime > 0 || bird.getTarget() != null || bird.isInWaterOrBubble()
                || bird instanceof CommandableBird command && command.isBirdEmergencyOverrideActive()
                || bird instanceof BirdFlightAware flight && flight.isBirdEscaping();
    }

    public static boolean nearbyMode(Mob bird) {
        return bird instanceof TamableAnimal tame && tame.isTame()
                && bird instanceof CommandableBird command && command.isBirdCommandMode(BirdCommandMode.NEARBY);
    }

    /** Existing feeding, preening and ground social goals may run while a nearby pet is close to its owner. */
    public static boolean mayLoiter(Mob bird) {
        return nearbyMode(bird) && bird instanceof TamableAnimal tame && tame.getOwner() != null
                && tame.getOwner().isAlive() && !tame.getOwner().isSpectator()
                && bird.distanceToSqr(tame.getOwner()) <= RETURN_DISTANCE * RETURN_DISTANCE
                && bird.onGround() && !bird.isNoAi() && !bird.isPassenger() && !bird.isLeashed() && !urgent(bird)
                && (!(bird instanceof BirdFlightAware flying) || !flying.isBirdFlightActive());
    }

    private static boolean independent(Mob bird) {
        return !(bird instanceof TamableAnimal tame) || !tame.isTame()
                || bird instanceof CommandableBird command && command.isBirdCommandMode(BirdCommandMode.FREE);
    }

    private static boolean canIdle(Mob bird) {
        return bird.isAlive() && !bird.isNoAi() && bird.onGround() && !bird.isPassenger()
                && !bird.isLeashed() && !urgent(bird) && BirdHeadLookRules.canTrack(bird)
                && (!(bird instanceof Animal animal) || !animal.isInLove());
    }

    /** Called once per server living tick, including flights started by the original species goals. */
    public static void observe(Mob bird) {
        Memory state = memory(bird);
        long time = now(bird);
        BirdCommandMode mode = bird instanceof CommandableBird command ? command.getBirdCommandMode() : BirdCommandMode.FREE;
        if (state.mode != mode || urgent(bird)) {
            state.quietUntil = state.prepareUntil = 0;
            state.preparing = false;
            state.leader = null;
            state.pendingDeparture = null;
            state.preferredLanding = null;
            state.returning = false;
            state.nextActivity = 0;
            state.mode = mode;
        }
        boolean airborne = flying(bird);
        if (airborne && !state.wasFlying) {
            state.departureTick = time;
            state.departureOrigin = bird.position();
            state.preparing = false;
            state.quietUntil = 0;
            state.signalled = false;
        } else if (!airborne && state.wasFlying && bird.onGround()) {
            state.quietUntil = time + 40 + bird.getRandom().nextInt(81);
            state.preferredLanding = null;
            state.leader = null;
            state.pendingDeparture = null;
        }
        state.wasFlying = airborne;
        if (airborne && !state.signalled && time - state.departureTick <= 20) signalDeparture(bird, state);
        if (state.leader != null && time >= state.followUntil) state.leader = null;
        if (nearbyMode(bird) && bird instanceof TamableAnimal tame && tame.getOwner() != null) {
            double distance = bird.distanceToSqr(tame.getOwner());
            if (distance > RETURN_DISTANCE * RETURN_DISTANCE && !state.returning) {
                state.returning = true;
                state.returnStarted = time;
                state.nextActivity = Math.min(state.nextActivity, time);
            }
            else if (distance < RETURN_STOP_DISTANCE * RETURN_STOP_DISTANCE) state.returning = false;
        }
    }

    private static boolean socialParticipant(Mob bird) {
        return independent(bird) && !urgent(bird)
                && !(bird instanceof SparrowEntity small && small.isSparrowTideParticipant())
                && !(bird instanceof CrowEntity crow && !crow.getHeldFoodForRendering().isEmpty())
                && !(bird instanceof NightHeronEntity heron && heron.hasHeldFishForRendering());
    }

    private static void signalDeparture(Mob bird, Memory state) {
        if (!(bird instanceof PathfinderMob pathfinder) || !(bird instanceof FlockCompatibleBird)
                || state.leader != null || !socialParticipant(bird)) { state.signalled = true; return; }
        var neighbors = BirdFlockManager.nearby(pathfinder, PathfinderMob.class, 18, 16);
        if (neighbors.size() <= 1) return;
        Departure departure = new Departure(bird.getUUID(), state.departureOrigin, state.departureAim,
                BirdFlightTargeting.normalizeHorizontal(bird.getDeltaMovement(), bird.getLookAngle()), state.departureTick);
        for (PathfinderMob other : neighbors) {
            if (other == bird || flying(other) || !socialParticipant(other)) continue;
            Memory listener = memory(other);
            if (listener.lastReaction < departure.tick) listener.pendingDeparture = departure;
        }
        state.signalled = true;
    }

    private static int waveChoice(Mob bird, Departure departure) {
        int seed = bird.getUUID().hashCode() ^ departure.leader.hashCode() ^ Long.hashCode(departure.tick);
        seed ^= seed >>> 16; seed *= 0x7feb352d; seed ^= seed >>> 15; seed *= 0x846ca68b; seed ^= seed >>> 16;
        return Math.floorMod(seed, 100);
    }

    /** Ordinary departures prepare once. Escape, water safety and explicit owner commands bypass the pause. */
    public static boolean readyToDepart(Mob bird, @Nullable Vec3 destination) {
        if (!bird.onGround() || urgent(bird) || !independent(bird) && !nearbyMode(bird)) return true;
        Memory state = memory(bird);
        long time = now(bird);
        if (time < state.quietUntil) return false;
        if (!state.preparing) {
            state.preparing = true;
            state.prepareUntil = time + 6 + bird.getRandom().nextInt(13);
            state.departureAim = destination == null ? bird.position().add(bird.getLookAngle().scale(6)) : destination;
        }
        return time >= state.prepareUntil;
    }

    @Nullable
    public static Vec3 preferredLanding(Mob bird) {
        Vec3 preferred = memory(bird).preferredLanding;
        return preferred != null && safeStand(bird, preferred) ? preferred : null;
    }

    /** Weak group attraction expires independently for every participant. */
    public static Vec3 socialHeading(PathfinderMob bird, Vec3 normal) {
        LivingEntity leader = leader(bird);
        if (leader == null) return normal;
        Vec3 forward = BirdFlightTargeting.normalizeHorizontal(leader.getDeltaMovement(), leader.getLookAngle());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        int seed = bird.getUUID().hashCode();
        Vec3 station = leader.position().add(forward.scale(-4 - Math.floorMod(seed, 6)))
                .add(right.scale(Math.floorMod(seed / 7, 9) - 4));
        Vec3 toward = BirdFlightTargeting.normalizeHorizontal(station.subtract(bird.position()), forward);
        return normal.add(toward.scale(.20));
    }

    public static double socialLift(Mob bird) {
        LivingEntity leader = leader(bird);
        if (leader == null) return 0;
        double offset = .5 + Math.floorMod(bird.getUUID().hashCode(), 7) * .25;
        return Mth.clamp((leader.getY() + offset - bird.getY()) * .025, -.04, .04);
    }

    @Nullable
    private static LivingEntity leader(Mob bird) {
        Memory state = MEMORIES.get(bird);
        if (state == null || state.leader == null || now(bird) >= state.followUntil
                || !(bird.level() instanceof ServerLevel level) || urgent(bird)) return null;
        var entity = level.getEntity(state.leader);
        if (!(entity instanceof Mob other) || !other.isAlive() || !flying(other)
                || urgent(other) || other.distanceToSqr(bird) > 32 * 32) {
            state.leader = null;
            return null;
        }
        return other;
    }

    public static boolean safeStand(Mob bird, Vec3 point) {
        if (!(bird instanceof PathfinderMob pathfinder) || !(bird.level() instanceof ServerLevel level)) return false;
        BlockPos pos = BlockPos.containing(point.add(0, .02, 0));
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                || !level.getWorldBorder().isWithinBounds(pos)
                || !BirdFlightTargeting.isSafeDryLanding(pathfinder, pos)) return false;
        var feet = level.getBlockState(pos);
        var below = level.getBlockState(pos.below());
        if (feet.is(Blocks.FIRE) || feet.is(Blocks.SOUL_FIRE) || feet.is(Blocks.POWDER_SNOW)
                || feet.is(Blocks.WITHER_ROSE) || feet.is(Blocks.SWEET_BERRY_BUSH)
                || below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE)) return false;
        var box = bird.getBoundingBox().move(point.subtract(bird.position())).deflate(.015);
        return BirdFlightMotion.clearBox(bird, box)
                && level.getEntitiesOfClass(LivingEntity.class, box.inflate(.35),
                        other -> other != bird && other.isAlive() && !other.isSpectator()).isEmpty();
    }

    /** Bounded, budgeted samples in loaded columns; no chunk is requested by an activity search. */
    @Nullable
    public static Vec3 findStand(Mob bird, Vec3 center, double minRadius, double maxRadius) {
        if (!(bird.level() instanceof ServerLevel level) || !BirdScanBudget.tryAcquire(level, bird, 2)) return null;
        double phase = bird.getRandom().nextDouble() * Math.PI * 2;
        for (int sample = 0; sample < 16; ++sample) {
            double angle = phase + sample * 2.399963229728653;
            double radius = minRadius + (maxRadius - minRadius) * ((sample % 4 + .5) / 4);
            int x = Mth.floor(center.x + Math.cos(angle) * radius);
            int z = Mth.floor(center.z + Math.sin(angle) * radius);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(surface - center.y) <= 9) {
                Vec3 point = new Vec3(x + .5, surface, z + .5);
                if (safeStand(bird, point)) return point;
            }
            // Indoor floors and the space below a canopy can be below the column's top surface.
            int top = Math.min(level.getMaxBuildHeight() - 2, Mth.floor(center.y) + 4);
            int bottom = Math.max(level.getMinBuildHeight() + 1, Mth.floor(center.y) - 5);
            for (int y = top; y >= bottom; --y) {
                Vec3 point = new Vec3(x + .5, y, z + .5);
                if (safeStand(bird, point)) return point;
            }
        }
        return null;
    }

    public static boolean startActivityFlight(Mob bird, Vec3 destination) {
        return launch(bird, destination);
    }

    private static boolean launch(Mob bird, Vec3 destination) {
        if (BirdFlightLock.isFlightDisabled(bird)) return false;
        if (bird instanceof SparrowEntity small) return small.startFlybyFlight(destination);
        if (bird instanceof BudgerigarEntity parrot) return parrot.startNaturalFlight(destination);
        if (bird instanceof AbstractColumbidEntity dove) return dove.startNaturalFlight(destination);
        if (bird instanceof CrowEntity crow) return crow.startNaturalFlight(destination);
        if (bird instanceof SeagullEntity gull) return gull.startNaturalFlight(destination);
        if (bird instanceof NightHeronEntity heron) return heron.startNaturalFlight(destination);
        if (bird instanceof KestrelEntity kestrel) return kestrel.startNaturalFlight(destination);
        return false;
    }

    public static final class QuietGoal extends Goal {
        private final Mob bird;
        private long nextLook;
        public QuietGoal(Mob bird) { this.bird = bird; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            Memory state = memory(bird);
            return canIdle(bird) && (independent(bird) || nearbyMode(bird))
                    && (now(bird) < state.quietUntil || state.preparing && now(bird) < state.prepareUntil);
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void tick() {
            bird.getNavigation().stop();
            Memory state = memory(bird);
            if (now(bird) < nextLook) return;
            nextLook = now(bird) + 22 + bird.getRandom().nextInt(25);
            Vec3 look = state.preparing && state.departureAim != null ? state.departureAim
                    : bird.position().add(bird.getLookAngle().yRot((bird.getRandom().nextFloat() - .5F) * .8F).scale(5));
            bird.getLookControl().setLookAt(look.x, bird.getEyeY() + .1, look.z, 12, 12);
        }
    }

    public static final class SocialDepartureGoal extends Goal {
        private final PathfinderMob bird;
        private Vec3 destination;
        private long departAt;
        private boolean departed;
        public SocialDepartureGoal(PathfinderMob bird) { this.bird = bird; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            Memory state = memory(bird);
            long time = now(bird);
            if (!(bird instanceof FlockCompatibleBird) || !socialParticipant(bird) || !canIdle(bird)
                    || !bird.getNavigation().isDone() || time < state.quietUntil
                    || time < state.socialCooldown || Math.floorMod(time + bird.getId(), 10) != 0) return false;
            Departure departure = state.pendingDeparture;
            if (departure == null || time - departure.tick > 80 || departure.tick <= state.lastReaction
                    || departure.origin.distanceToSqr(bird.position()) > 18 * 18) return false;
            if (!(bird.level() instanceof ServerLevel level)
                    || !(level.getEntity(departure.leader) instanceof Mob source) || !flying(source) || !socialParticipant(source)) return false;
            // Staying is decided once per departure. A deferred search does not consume that departure.
            if (waveChoice(bird, departure) >= 68) {
                state.lastReaction = departure.tick;
                state.pendingDeparture = null;
                state.socialCooldown = time + 80;
                return false;
            }
            Vec3 center = departure.aim != null && safeStand(bird, departure.aim)
                    ? departure.aim : departure.origin.add(departure.direction.scale(16));
            destination = findStand(bird, center, 3, 8);
            if (destination == null) { state.socialCooldown = time + 5 + Math.floorMod(bird.getId(), 5); return false; }
            state.lastReaction = departure.tick;
            state.pendingDeparture = null;
            state.leader = departure.leader;
            state.followUntil = time + 160 + bird.getRandom().nextInt(81);
            departAt = time + 8 + Math.floorMod(bird.getUUID().hashCode(), 29);
            state.preparing = true;
            state.prepareUntil = departAt;
            state.departureAim = destination;
            departed = false;
            return true;
        }
        @Override public boolean canContinueToUse() {
            return !departed && destination != null && canIdle(bird) && independent(bird) && now(bird) <= departAt + 20;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            bird.getNavigation().stop();
            bird.getLookControl().setLookAt(destination.x, bird.getEyeY(), destination.z, 15, 15);
            if (now(bird) < departAt) return;
            Memory state = memory(bird);
            state.preferredLanding = destination;
            departed = launch(bird, destination);
            if (!departed) state.preferredLanding = null;
        }
        @Override public void stop() {
            Memory state = memory(bird);
            state.socialCooldown = now(bird) + 240 + bird.getRandom().nextInt(161);
            if (!departed) { state.leader = null; state.preparing = false; }
            destination = null;
        }
    }

    public static final class NearbyActivityGoal extends Goal {
        private final TamableAnimal bird;
        private Vec3 destination;
        private long started, departAt;
        private int repath;
        private boolean departed, waitingForOwner;
        public NearbyActivityGoal(TamableAnimal bird) { this.bird = bird; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            Memory state = memory(bird);
            LivingEntity owner = bird.getOwner();
            if (!nearbyMode(bird) || !canIdle(bird)) return false;
            if (owner == null || !owner.isAlive() || owner.isSpectator()) return true;
            if (now(bird) < state.nextActivity) return false;
            return state.returning || now(bird) >= state.quietUntil;
        }
        @Override public boolean canContinueToUse() {
            if (!nearbyMode(bird) || !canIdle(bird)) return false;
            LivingEntity owner = bird.getOwner();
            if (owner == null || !owner.isAlive() || owner.isSpectator()) return true;
            return !waitingForOwner && !departed && destination != null && now(bird) - started < 180;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            Memory state = memory(bird);
            started = now(bird);
            departed = false;
            repath = 0;
            LivingEntity owner = bird.getOwner();
            waitingForOwner = owner == null || !owner.isAlive() || owner.isSpectator();
            destination = waitingForOwner ? null : findStand(bird, owner.position(), state.returning ? 3 : 5,
                    state.returning ? 7 : NEARBY_RADIUS);
            departAt = started + (state.returning ? 4 : 8 + bird.getRandom().nextInt(15));
            state.preparing = !waitingForOwner;
            state.prepareUntil = departAt;
            state.departureAim = destination;
        }
        @Override public void tick() {
            Memory state = memory(bird);
            LivingEntity owner = bird.getOwner();
            if (owner == null || !owner.isAlive() || owner.isSpectator()) { bird.getNavigation().stop(); return; }
            if (destination == null) return;
            bird.getLookControl().setLookAt(destination.x, bird.getEyeY(), destination.z, 14, 14);
            if (now(bird) < departAt) { bird.getNavigation().stop(); return; }
            if (owner.position().distanceToSqr(destination) > RETURN_DISTANCE * RETURN_DISTANCE && repath <= 0) {
                destination = findStand(bird, owner.position(), 3, 7);
                repath = 20;
                if (destination == null) return;
            }
            if (bird.position().distanceToSqr(destination) < 1) { destination = null; return; }
            if (--repath > 0) return;
            repath = 20;
            state.preferredLanding = destination;
            if (bird.distanceToSqr(owner) > 64 * 64 && state.returning && now(bird) - state.returnStarted > 160
                    && safeStand(bird, destination)) {
                bird.teleportTo(destination.x, destination.y, destination.z);
                bird.getNavigation().stop();
                destination = null;
                return;
            }
            if (bird.position().subtract(destination).horizontalDistanceSqr() > 36 || Math.abs(bird.getY() - destination.y) > 1.2) {
                departed = launch(bird, destination);
                if (departed) return;
            }
            bird.getNavigation().moveTo(destination.x, destination.y, destination.z, .76);
        }
        @Override public void stop() {
            Memory state = memory(bird);
            state.nextActivity = waitingForOwner ? now(bird) : now(bird) + (state.returning ? 20 : 160 + bird.getRandom().nextInt(241));
            if (!state.returning) state.returnStarted = now(bird);
            if (!departed) { bird.getNavigation().stop(); state.preferredLanding = null; state.preparing = false; }
            destination = null;
        }
    }

    private static final class Memory {
        boolean wasFlying, preparing, returning, signalled;
        BirdCommandMode mode = BirdCommandMode.FREE;
        long quietUntil, prepareUntil, departureTick = Long.MIN_VALUE / 2, followUntil,
                lastReaction = Long.MIN_VALUE / 2, socialCooldown, nextActivity, returnStarted;
        Vec3 departureOrigin, departureAim, preferredLanding;
        UUID leader;
        Departure pendingDeparture;
    }

    private record Departure(UUID leader, Vec3 origin, @Nullable Vec3 aim, Vec3 direction, long tick) { }
}
