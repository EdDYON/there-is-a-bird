package EdDYON.guaniao.content.bird.ostrich;

import EdDYON.guaniao.config.BirdConfigManager;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdScanBudget;
import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.flock.BirdFlockManager;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

final class OstrichGoals {
    private OstrichGoals() { }

    static final class Ridden extends Goal {
        private final OstrichEntity bird;
        Ridden(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }
        @Override public boolean canUse() { return this.bird.getControllingPassenger() != null; }
        @Override public boolean canContinueToUse() { return this.canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            this.bird.setActivity(OstrichEntity.Activity.IDLE);
            this.bird.getNavigation().stop();
        }
        @Override public void tick() { this.bird.getNavigation().stop(); }
        @Override public void stop() { this.bird.getNavigation().stop(); }
    }

    static final class Wake extends Goal {
        private final OstrichEntity bird;
        Wake(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }
        @Override public boolean canUse() { return this.bird.isWakingUp(); }
        @Override public boolean canContinueToUse() { return this.bird.isWakingUp(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.tick(); }
        @Override public void tick() {
            this.bird.getNavigation().stop();
            this.bird.setDeltaMovement(this.bird.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
        }
    }

    static final class Panic extends PanicGoal {
        private final OstrichEntity bird;
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private Path escapePath;
        private int retryCooldown;
        private int repath;
        private int failedPaths;
        Panic(OstrichEntity bird) {
            super(bird, OstrichDefinition.PANIC_SPEED);
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override protected boolean shouldPanic() { return this.bird.wasRecentlyHurt() || super.shouldPanic(); }
        @Override public boolean canUse() {
            if (!this.shouldPanic() || this.bird.isWakingUp()) return false;
            if (this.bird.isResting()) { this.bird.wakeImmediately(); return false; }
            if (--this.retryCooldown > 0 || !super.canUse()) return false;
            this.escapePath = OstrichNavigation.pathTo(this.bird, new Vec3(this.posX, this.posY, this.posZ));
            if (this.escapePath == null) this.retryCooldown = 20;
            return this.escapePath != null;
        }
        @Override protected boolean findRandomPosition() {
            Vec3 source = this.bird.frightSource();
            if (source == null && this.bird.getLastHurtByMob() != null) source = this.bird.getLastHurtByMob().position();
            this.escapePath = OstrichNavigation.escapePath(this.bird, source);
            if (this.escapePath == null) return false;
            var target = this.escapePath.getTarget();
            this.posX = target.getX() + 0.5D;
            this.posY = target.getY();
            this.posZ = target.getZ() + 0.5D;
            return true;
        }
        @Override public void start() {
            this.repath = 5;
            this.failedPaths = 0;
            this.progress.reset(this.bird);
            this.bird.beginFleeing();
            this.isRunning = true;
            this.bird.getNavigation().moveTo(this.escapePath, OstrichDefinition.PANIC_SPEED);
        }
        @Override public boolean canContinueToUse() {
            return !this.bird.isWakingUp() && this.failedPaths < 3 && this.shouldPanic();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            boolean stalled = this.progress.stalled(this.bird, 30);
            boolean nearingEnd = !this.bird.isOnFire() && OstrichNavigation.nearEscapePathEnd(this.bird);
            if (--this.repath <= 0 && (stalled || nearingEnd || this.bird.getNavigation().isDone())) {
                this.repath = 5;
                if (this.findRandomPosition()
                        && this.bird.getNavigation().moveTo(this.escapePath, OstrichDefinition.PANIC_SPEED)) {
                    this.failedPaths = 0;
                    this.progress.reset(this.bird);
                } else {
                    ++this.failedPaths;
                    this.repath = 10;
                }
            }
        }
        @Override public void stop() {
            super.stop();
            this.bird.getNavigation().stop();
            if (!this.bird.isWakingUp()) this.bird.wakeUp();
            this.retryCooldown = this.failedPaths > 0 ? 20 : 5;
            this.escapePath = null;
        }
    }

    static final class StartledEscape extends Goal {
        private final OstrichEntity bird;
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private Player threat;
        private Path escapePath;
        private int scanCooldown;
        private int ticks;
        private int repath;
        private int calmTicks;
        private int failedPaths;
        StartledEscape(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            if (this.bird.isWakingUp() || this.bird.wasRecentlyHurt() || this.bird.isInWaterOrBubble()
                    || this.bird.isOnFire() || --this.scanCooldown > 0 || !(this.bird.level() instanceof ServerLevel server)
                    || !BirdScanBudget.tryAcquire(server, this.bird)) return false;
            this.scanCooldown = Math.max(10, BirdConfigManager.threatScanInterval(BirdSpecies.OSTRICH));
            this.threat = this.bird.level().getEntitiesOfClass(Player.class, this.bird.getBoundingBox().inflate(6.0D),
                    player -> player.isAlive() && !player.isCreative() && !player.isSpectator() && player.isSprinting()
                            && !this.bird.isTrusted(player) && !OstrichEntity.holdsFood(player)
                            && this.bird.distanceToSqr(player) <= 36.0D && this.bird.hasLineOfSight(player))
                    .stream().min(Comparator.comparingDouble(this.bird::distanceToSqr)).orElse(null);
            if (this.threat == null) return false;
            if (this.bird.isResting()) {
                this.bird.frightenFrom(this.threat.position(), 60);
                this.bird.wakeImmediately();
                return false;
            }
            this.escapePath = OstrichNavigation.escapePath(this.bird, this.threat.position());
            return this.escapePath != null;
        }
        @Override public void start() {
            this.ticks = 0;
            this.repath = 20;
            this.calmTicks = 0;
            this.failedPaths = 0;
            this.progress.reset(this.bird);
            this.bird.beginFleeing();
            this.move();
        }
        @Override public boolean canContinueToUse() {
            return !this.bird.isWakingUp() && this.ticks < 100 && this.failedPaths < 3 && this.calmTicks < 20
                    && this.threat != null && this.threat.isAlive() && !this.threat.isCreative() && !this.threat.isSpectator()
                    && !this.bird.isTrusted(this.threat) && !OstrichEntity.holdsFood(this.threat)
                    && this.bird.distanceToSqr(this.threat) < 18.0D * 18.0D
                    && (this.ticks < 20 || this.bird.distanceToSqr(this.threat) < 12.0D * 12.0D);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ++this.ticks;
            this.calmTicks = !this.threat.isSprinting() || !this.bird.hasLineOfSight(this.threat) ? this.calmTicks + 1 : 0;
            boolean stalled = this.progress.stalled(this.bird, 30);
            if (--this.repath <= 0) {
                this.repath = 20;
                if (stalled || this.bird.getNavigation().isDone() || this.ticks % 40 == 0) {
                    Path next = OstrichNavigation.escapePath(this.bird, this.threat.position());
                    if (next != null) {
                        this.escapePath = next;
                        if (this.move()) { this.failedPaths = 0; this.progress.reset(this.bird); }
                        else ++this.failedPaths;
                    } else ++this.failedPaths;
                }
            }
        }
        private boolean move() { return this.bird.getNavigation().moveTo(this.escapePath, OstrichDefinition.PANIC_SPEED); }
        @Override public void stop() {
            this.bird.getNavigation().stop();
            if (!this.bird.isWakingUp()) this.bird.wakeUp();
            this.threat = null;
            this.escapePath = null;
            this.scanCooldown = 40;
        }
    }

    static final class Tempt extends Goal {
        private final OstrichEntity bird;
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private Player player;
        private Path path;
        private int scanCooldown;
        private int retryCooldown;
        private int repath;
        private boolean failed;
        Tempt(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        private boolean eligible(Player candidate) {
            return candidate.isAlive() && !candidate.isSpectator() && OstrichEntity.holdsFood(candidate)
                    && this.bird.hasLineOfSight(candidate);
        }
        @Override public boolean canUse() {
            if (!this.bird.canSeekFood() || this.bird.isResting() || this.bird.isWakingUp()
                    || --this.retryCooldown > 0 || --this.scanCooldown > 0
                    || !(this.bird.level() instanceof ServerLevel server)
                    || !BirdScanBudget.tryAcquire(server, this.bird)) return false;
            this.scanCooldown = 20;
            this.player = null;
            this.path = null;
            var candidates = server.getEntitiesOfClass(Player.class, this.bird.getBoundingBox().inflate(10.0D),
                    candidate -> this.eligible(candidate) && this.bird.distanceToSqr(candidate) <= 100.0D)
                    .stream().sorted(Comparator.comparingDouble(this.bird::distanceToSqr)).limit(4).toList();
            for (Player candidate : candidates) {
                Path candidatePath = OstrichNavigation.pathTo(this.bird, candidate.position());
                if (candidatePath != null) {
                    this.player = candidate;
                    this.path = candidatePath;
                    return true;
                }
            }
            if (!candidates.isEmpty()) this.retryCooldown = 40;
            return false;
        }
        @Override public boolean canContinueToUse() {
            return !this.failed && this.player != null && this.bird.canSeekFood() && !this.bird.isResting()
                    && !this.bird.isWakingUp() && this.eligible(this.player)
                    && this.bird.distanceToSqr(this.player) <= 144.0D;
        }
        @Override public void start() {
            this.failed = false;
            this.repath = 0;
            this.progress.reset(this.bird);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            this.bird.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if (this.bird.distanceToSqr(this.player) <= 2.5D * 2.5D) {
                this.bird.getNavigation().stop();
                this.progress.reset(this.bird);
                return;
            }
            if (this.progress.stalled(this.bird, 40)) { this.failed = true; return; }
            if (--this.repath <= 0) {
                this.repath = 20;
                this.path = OstrichNavigation.pathTo(this.bird, this.player.position());
                this.failed = this.path == null || !this.bird.getNavigation().moveTo(this.path, 0.675D);
            }
        }
        @Override public void stop() {
            this.bird.getNavigation().stop();
            this.player = null;
            this.path = null;
            this.retryCooldown = this.failed ? 60 : 20;
        }
    }

    static final class FollowFeeder extends Goal {
        private final OstrichEntity bird;
        private Player player;
        private Path path;
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private int repath;
        private int retryCooldown;
        private boolean failed;
        FollowFeeder(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            if (!this.bird.canSeekFood() || this.bird.isResting() || this.bird.isWakingUp() || --this.retryCooldown > 0) return false;
            this.player = this.bird.trustedFeeder();
            if (this.player == null || this.bird.distanceToSqr(this.player) <= 3.5D * 3.5D) return false;
            this.path = this.bird.getNavigation().createPath(this.player, 2);
            if (this.path == null || !this.path.canReach()) { this.retryCooldown = 60; return false; }
            return true;
        }
        @Override public boolean canContinueToUse() {
            return !this.failed && !this.bird.isResting() && !this.bird.isWakingUp()
                    && this.player != null && this.player == this.bird.trustedFeeder() && this.bird.canSeekFood()
                    && this.bird.distanceToSqr(this.player) > 2.5D * 2.5D;
        }
        @Override public void start() {
            this.repath = 20;
            this.failed = !this.bird.getNavigation().moveTo(this.path, 0.675D);
            this.progress.reset(this.bird);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            this.bird.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if (this.progress.stalled(this.bird, 40)) { this.failed = true; return; }
            if (--this.repath <= 0) {
                this.repath = 20;
                this.path = this.bird.getNavigation().createPath(this.player, 2);
                this.failed = this.path == null || !this.path.canReach() || !this.bird.getNavigation().moveTo(this.path, 0.675D);
            }
        }
        @Override public void stop() {
            this.bird.getNavigation().stop();
            this.player = null;
            this.path = null;
            this.retryCooldown = this.failed ? 60 : 20;
        }
    }

    static final class Forage extends Goal {
        private final OstrichEntity bird;
        private final Map<UUID, Long> unreachableUntil = new LinkedHashMap<>();
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private ItemEntity food;
        private Path path;
        private int scanCooldown;
        private int ticks;
        private int eatingTicks;
        private boolean eating;
        private boolean abandoned;
        Forage(OstrichEntity bird) {
            this.bird = bird;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            if (!this.bird.canSeekFood() || !this.bird.canEat() || this.bird.isResting() || this.bird.isWakingUp() || --this.scanCooldown > 0
                    || !(this.bird.level() instanceof ServerLevel server) || !BirdScanBudget.tryAcquire(server, this.bird)) return false;
            this.scanCooldown = Math.max(20, BirdConfigManager.foodScanInterval(BirdSpecies.OSTRICH));
            long now = server.getGameTime();
            this.unreachableUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
            this.food = null;
            this.path = null;
            var candidates = this.bird.level().getEntitiesOfClass(ItemEntity.class, this.bird.getBoundingBox().inflate(10.0D, 3.0D, 10.0D),
                    item -> item.isAlive() && item.onGround() && BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, item.getItem())
                            && !this.unreachableUntil.containsKey(item.getUUID()))
                    .stream().sorted(Comparator.comparingDouble(this.bird::distanceToSqr)).limit(4).toList();
            for (ItemEntity candidate : candidates) {
                Path candidatePath = OstrichNavigation.pathTo(this.bird, candidate.position());
                if (candidatePath != null || this.canPeck(candidate, 1.8D)) {
                    this.food = candidate;
                    this.path = candidatePath;
                    return true;
                }
                this.rememberUnreachable(candidate);
            }
            return false;
        }
        @Override public boolean canContinueToUse() {
            if (this.abandoned || !this.bird.canSeekFood() || this.bird.isResting() || this.bird.isWakingUp()) return false;
            if (this.eating) return this.eatingTicks < 80 && this.bird.getActivity() == OstrichEntity.Activity.FORAGING
                    && (this.eatingTicks >= 40 || this.bird.canEat() && this.canPeck(this.food, 2.5D));
            return this.ticks < 200 && this.bird.canEat() && this.food != null && this.food.isAlive()
                    && this.bird.distanceToSqr(this.food) < 12.0D * 12.0D
                    && BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, this.food.getItem());
        }
        @Override public void start() {
            this.ticks = 0;
            this.eatingTicks = 0;
            this.eating = false;
            this.abandoned = false;
            this.progress.reset(this.bird);
            if (this.path != null && !this.bird.getNavigation().moveTo(this.path, 0.65D)) this.abandon();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ++this.ticks;
            if (this.eating) {
                if (++this.eatingTicks == 40) {
                    if (this.bird.canEat() && this.canPeck(this.food, 2.5D)) this.bird.consumeDroppedFood(this.food);
                    else this.abandon();
                }
                return;
            }
            this.bird.getLookControl().setLookAt(this.food, 30.0F, 30.0F);
            if (this.canPeck(this.food, 1.8D)) {
                this.bird.getNavigation().stop();
                this.bird.setActivity(OstrichEntity.Activity.FORAGING);
                this.eating = true;
            } else if (this.progress.stalled(this.bird, 30)) this.abandon();
            else if (this.ticks % 20 == 0) {
                this.path = OstrichNavigation.pathTo(this.bird, this.food.position());
                if (this.path == null || !this.bird.getNavigation().moveTo(this.path, 0.65D)) this.abandon();
            }
        }
        private boolean canPeck(ItemEntity item, double distance) {
            return OstrichNavigation.canPeck(this.bird, item, distance);
        }
        private void abandon() {
            this.abandoned = true;
            if (this.food != null) this.rememberUnreachable(this.food);
            this.bird.getNavigation().stop();
        }
        private void rememberUnreachable(ItemEntity item) {
            this.unreachableUntil.put(item.getUUID(), this.bird.level().getGameTime() + 200);
            while (this.unreachableUntil.size() > 16) this.unreachableUntil.remove(this.unreachableUntil.keySet().iterator().next());
        }
        @Override public void stop() {
            this.bird.getNavigation().stop();
            if (this.ticks >= 200 && !this.eating && this.food != null) this.rememberUnreachable(this.food);
            if (this.bird.getActivity() == OstrichEntity.Activity.FORAGING) this.bird.wakeUp();
            this.food = null;
            this.path = null;
            this.scanCooldown = this.abandoned ? 10 : 80;
        }
    }

    static final class Social extends Goal {
        private final OstrichEntity bird;
        private final OstrichNavigation.Progress progress = new OstrichNavigation.Progress();
        private OstrichEntity neighbor;
        private Path path;
        private long nextScanTick;
        private int ticks;
        private boolean separating;
        private boolean failed;
        Social(OstrichEntity bird) {
            this.bird = bird;
            this.nextScanTick = bird.level().getGameTime() + 20 + Math.floorMod(bird.getId(), 40);
            this.setFlags(EnumSet.of(Flag.MOVE));
        }
        @Override public boolean canUse() {
            long now = this.bird.level().getGameTime();
            if (!this.bird.canMoveNormally() || !this.bird.getNavigation().isDone() || now < this.nextScanTick) return false;
            // canUse runs less often than world ticks; the social interval is measured in real game ticks.
            this.nextScanTick = now + 40;
            this.neighbor = BirdFlockManager.nearby(this.bird, OstrichEntity.class, 12.0D).stream()
                    .filter(other -> other != this.bird && other.isAlive() && other.canMoveNormally()
                            && other.getId() < this.bird.getId())
                    .min(Comparator.comparingDouble(this.bird::distanceToSqr)).orElse(null);
            if (this.neighbor == null) return false;
            double distance = this.bird.distanceToSqr(this.neighbor);
            this.separating = distance < 2.8D * 2.8D;
            if (!this.separating && distance <= 7.0D * 7.0D) return false;
            this.path = this.socialPath();
            return this.path != null;
        }
        @Override public void start() {
            this.ticks = 0;
            this.progress.reset(this.bird);
            this.failed = !this.bird.getNavigation().moveTo(this.path, 0.65D);
        }
        @Override public boolean canContinueToUse() {
            if (this.failed || !this.bird.canMoveNormally() || this.ticks >= 100 || this.neighbor == null
                    || !this.neighbor.isAlive() || !this.neighbor.canMoveNormally()) return false;
            double distance = this.bird.distanceToSqr(this.neighbor);
            return this.separating ? distance < 3.5D * 3.5D : distance > 5.5D * 5.5D && distance < 14.0D * 14.0D;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ++this.ticks;
            if (this.progress.stalled(this.bird, 30)) { this.failed = true; return; }
            if (this.ticks % 20 == 0) {
                this.path = this.socialPath();
                this.failed = this.path == null || !this.bird.getNavigation().moveTo(this.path, 0.65D);
            }
        }
        private Path socialPath() {
            if (this.separating) {
                for (int attempt = 0; attempt < 3; ++attempt) {
                    Vec3 target = LandRandomPos.getPosAway(this.bird, 4, 2, this.neighbor.position());
                    if (target == null || target.distanceToSqr(this.neighbor.position()) < 3.0D * 3.0D
                            || target.distanceToSqr(this.neighbor.position()) > 7.0D * 7.0D) continue;
                    Path result = OstrichNavigation.pathTo(this.bird, target);
                    if (result != null) return result;
                }
                return null;
            }
            Vec3 offset = this.bird.position().subtract(this.neighbor.position()).multiply(1, 0, 1);
            if (offset.lengthSqr() < 0.01D) return null;
            Vec3 target = this.neighbor.position().add(offset.normalize().scale(5.0D));
            return OstrichNavigation.pathTo(this.bird, target);
        }
        @Override public void stop() {
            this.bird.getNavigation().stop();
            this.neighbor = null;
            this.path = null;
            this.nextScanTick = this.bird.level().getGameTime() + 80 + this.bird.getRandom().nextInt(80);
        }
    }

    static final class Rest extends Goal {
        private final OstrichEntity bird;
        private int cooldown;
        private int ticks;
        private int duration;
        private boolean sleeping;
        Rest(OstrichEntity bird) {
            this.bird = bird;
            this.cooldown = 200 + bird.getRandom().nextInt(300);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }
        @Override public boolean canUse() {
            if (!this.bird.canRest() || !this.bird.getNavigation().isDone()) return false;
            this.sleeping = !this.bird.isDayActivityTime();
            return this.sleeping || --this.cooldown <= 0;
        }
        @Override public void start() {
            this.ticks = 0;
            this.duration = 200 + this.bird.getRandom().nextInt(201);
            this.bird.getNavigation().stop();
            this.bird.setActivity(this.sleeping ? OstrichEntity.Activity.SLEEPING : OstrichEntity.Activity.SITTING);
        }
        @Override public boolean canContinueToUse() {
            return this.bird.canRest() && this.bird.isResting()
                    && (this.sleeping ? !this.bird.isDayActivityTime() : this.bird.isDayActivityTime() && this.ticks < this.duration);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { ++this.ticks; this.bird.getNavigation().stop(); }
        @Override public void stop() {
            if (this.bird.isResting()) this.bird.wakeUp();
            this.cooldown = 600 + this.bird.getRandom().nextInt(600);
        }
    }

    static final class IdleDisplay extends Goal {
        private final OstrichEntity bird;
        private int cooldown;
        private int ticks;
        private int duration;
        IdleDisplay(OstrichEntity bird) {
            this.bird = bird;
            this.cooldown = 80 + bird.getRandom().nextInt(160);
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            return this.bird.canMoveNormally() && this.bird.getNavigation().isDone() && --this.cooldown <= 0;
        }
        @Override public void start() {
            this.ticks = 0;
            boolean foraging = this.bird.getRandom().nextInt(3) == 0;
            this.duration = foraging ? 80 : 30;
            this.bird.getNavigation().stop();
            this.bird.setActivity(foraging ? OstrichEntity.Activity.FORAGING : OstrichEntity.Activity.LOOKING);
        }
        @Override public boolean canContinueToUse() {
            return this.ticks < this.duration && this.bird.isDayActivityTime() && !this.bird.isFrightened()
                    && this.bird.onGround() && !this.bird.isInWaterOrBubble() && !this.bird.isOnFire();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { ++this.ticks; }
        @Override public void stop() {
            if (this.bird.getActivity() == OstrichEntity.Activity.FORAGING || this.bird.getActivity() == OstrichEntity.Activity.LOOKING)
                this.bird.setActivity(OstrichEntity.Activity.IDLE);
            this.cooldown = 100 + this.bird.getRandom().nextInt(240);
        }
    }
}
