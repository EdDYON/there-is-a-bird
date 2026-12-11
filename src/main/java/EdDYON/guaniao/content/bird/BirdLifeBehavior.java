package EdDYON.guaniao.content.bird;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bath.BirdBathBlockEntity;
import EdDYON.guaniao.content.bath.BirdBathCleanliness;
import EdDYON.guaniao.content.bath.BirdBathContentType;
import EdDYON.guaniao.content.bird.command.BirdCommandMode;
import EdDYON.guaniao.content.bird.command.CommandableBird;
import EdDYON.guaniao.content.bird.flight.BirdFlightController;
import EdDYON.guaniao.content.bird.flight.BirdFlightLock;
import EdDYON.guaniao.content.bird.flight.BirdFlightMotion;
import EdDYON.guaniao.content.bird.flight.BirdLandingApproach;
import EdDYON.guaniao.content.bird.kestrel.KestrelEntity;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.content.camera.PhotographEntity;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

/** Small bounded scenes. Only tickFlight writes velocity, inside the sparrow's existing motor. */
public final class BirdLifeBehavior {
    private static final Map<Mob, Memory> MEMORIES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Sheep, Long> SHEEP_COOLDOWNS = Collections.synchronizedMap(new WeakHashMap<>());
    private static Memory memory(Mob bird) { return MEMORIES.computeIfAbsent(bird, ignored -> new Memory()); }
    private static long now(Mob bird) { return bird.level().getGameTime(); }
    private BirdLifeBehavior() { }

    public static boolean permitted(Mob bird) {
        return bird.isAlive() && !bird.isNoAi() && !bird.isPassenger() && !bird.isLeashed()
                && !BirdNaturalBehavior.urgent(bird) && !bird.isOnFire()
                && (!(bird instanceof Animal animal) || !animal.isInLove())
                && (!(bird instanceof BirdSleepWakeable sleeper) || !sleeper.isBirdSleeping())
                && (!(bird instanceof TamableAnimal tame) || !tame.isTame()
                    || bird instanceof CommandableBird command && (command.isBirdCommandMode(BirdCommandMode.FREE)
                        || command.isBirdCommandMode(BirdCommandMode.NEARBY) && tame.getOwner() != null
                            && bird.distanceToSqr(tame.getOwner()) < 14 * 14));
    }

    public static boolean mayBathe(Mob bird, BirdBathBlockEntity bath) {
        return permitted(bird) && bath.getContentType() == BirdBathContentType.WATER
                && bath.getCleanliness() == BirdBathCleanliness.CLEAN && bath.hasUsableWater()
                && bird.getBbWidth() <= .95 && bird.getBbHeight() <= 1.4
                && now(bird) >= memory(bird).nextBath;
    }

    public static void afterBath(Mob bird, BlockPos bath) {
        Memory s = memory(bird);
        s.nextBath = now(bird) + 2400 + bird.getRandom().nextInt(2401);
        s.dryUntil = now(bird) + 360;
        s.bath = bath.immutable();
        BirdLifeSignals.wet(bird);
        BirdLifeSignals.clear(bird);
    }

    public static void tick(Mob bird) {
        BirdLifeSignals.tick(bird);
        Memory s = MEMORIES.get(bird);
        if (s != null && s.airMode == 3 && now(bird) - s.started > 140) s.airMode = 0;
        if (bird.level() instanceof ServerLevel server) waterParticles(bird, server);
    }

    private static void waterParticles(Mob bird, ServerLevel server) {
        BirdLifeSignals.Phase phase = BirdLifeSignals.phase(bird);
        if (phase != BirdLifeSignals.Phase.SPLASH && phase != BirdLifeSignals.Phase.SHAKE) return;
        int age = (int)BirdLifeSignals.age(bird, 0);
        double width = Mth.clamp(bird.getBbWidth() * .6, .12, .45);
        if (phase == BirdLifeSignals.Phase.SPLASH && age % 6 == 0) {
            server.sendParticles(ParticleTypes.SPLASH, bird.getX(), bird.getY() + .10,
                    bird.getZ(), 4, width, .04, width, .05);
            server.sendParticles(ParticleTypes.FALLING_WATER, bird.getX(), bird.getY() + bird.getBbHeight() * .6,
                    bird.getZ(), 1, width, .05, width, 0);
        } else if (phase == BirdLifeSignals.Phase.SHAKE && BirdLifeSignals.wetness(bird) > 0 && age % 3 == 0) {
            double yaw = bird.yBodyRot * Mth.DEG_TO_RAD;
            double sideX = Math.cos(yaw), sideZ = Math.sin(yaw);
            double height = bird.getY() + bird.getBbHeight() * .6;
            double speed = age < 12 ? .12 : .075;
            for (int side = -1; side <= 1; side += 2) {
                int drops = age < 12 ? 2 : 1;
                for (int i = 0; i < drops; i++) {
                    double along = (i - (drops - 1) * .5) * .12;
                    // SplashParticle accepts explicit horizontal speed when Y speed is zero.
                    server.sendParticles(ParticleTypes.SPLASH,
                            bird.getX() + sideX * width * side - sideZ * along, height,
                            bird.getZ() + sideZ * width * side + sideX * along,
                            0, sideX * speed * side, 0, sideZ * speed * side, 1);
                }
            }
            if (age % 6 == 0) {
                server.sendParticles(ParticleTypes.SPLASH, bird.getX(), height, bird.getZ(),
                        4, width, bird.getBbHeight() * .15, width, .04);
                server.sendParticles(ParticleTypes.FALLING_WATER, bird.getX(), height, bird.getZ(),
                        2, width, .06, width, 0);
            }
        }
    }

    private static boolean littleDefender(Mob bird) {
        BirdSpecies type = BirdSpecies.from(bird);
        return bird instanceof SparrowEntity && (type == BirdSpecies.SPARROW || type == BirdSpecies.LONG_TAILED_TIT
                || type == BirdSpecies.JAVA_SPARROW || type == BirdSpecies.MYNA);
    }

    /** Called before the kestrel emits its ordinary prey alarm. */
    public static boolean rallyAgainst(KestrelEntity raptor) {
        Memory threat = memory(raptor);
        long time = now(raptor);
        if (time < threat.mobbedUntil) return true;
        if (!permitted(raptor) || raptor.isTame() || time < threat.nextMobbing || raptor.hurtTime > 0 || raptor.getTarget() != null
                || !(raptor.level() instanceof ServerLevel server)) return false;
        switch (raptor.getKestrelBehaviorState()) {
            case DIVE_ATTACK, TARGET_LOCKED, CARRY_PREY, ASSIST_ATTACK, SLEEP, FLEE -> { return false; }
            default -> { }
        }
        if (!BirdScanBudget.tryAcquire(server, raptor, 2)) return false;
        var defenders = server.getEntitiesOfClass(SparrowEntity.class, raptor.getBoundingBox().inflate(10, 5, 10),
                bird -> littleDefender(bird) && !bird.isTame() && !bird.isBaby() && permitted(bird)
                        && bird.onGround() && !bird.isBirdFlightActive() && BirdHeadLookRules.canTrack(bird)
                        && bird.getHealth() > bird.getMaxHealth() * .75 && !BirdFlightLock.isFlightDisabled(bird)
                        && time >= memory(bird).nextMobbing && memory(bird).airMode == 0
                        && raptor.hasLineOfSight(bird));
        defenders.sort(Comparator.comparingDouble(raptor::distanceToSqr));
        if (defenders.size() < 3) return false;
        // Reservations precede the alarm: these birds do not immediately scare one another away.
        for (int i = 0; i < Math.min(4, defenders.size()); i++) {
            SparrowEntity bird = defenders.get(i);
            Memory s = memory(bird);
            s.target = raptor.getUUID(); s.airMode = 3; s.started = time;
            s.origin = bird.position(); s.slot = i; s.nextMobbing = time + 1800;
            if (i < 2) bird.playAmbientSound();
        }
        threat.mobbedUntil = time + 120;
        threat.nextMobbing = time + 2400;
        raptor.retreatFromMobbing(defenders.get(0).position());
        return true;
    }

    public static boolean perchedOnSheep(Mob bird) { return memory(bird).airMode == 2; }

    /** One velocity owner, invoked by SparrowEntity.tickControlledFlight after vanilla travel. */
    public static boolean tickFlight(SparrowEntity bird) {
        Memory s = memory(bird);
        if (s.airMode == 0) return false;
        if (!permitted(bird) || BirdFlightLock.isFlightDisabled(bird) || !(bird.level() instanceof ServerLevel server)) {
            s.airMode = 0; return false;
        }
        Entity target = s.target == null ? null : server.getEntity(s.target);
        if (target == null || !target.isAlive() || now(bird) - s.started > 180
                || bird.distanceToSqr(target) > 22 * 22) { s.airMode = 0; return false; }
        bird.getNavigation().stop();
        bird.setNoGravity(true);
        if (s.airMode == 3) {
            if (!(target instanceof KestrelEntity raptor) || raptor.isTame() || bird.hurtTime > 0 || raptor.hurtTime > 0
                    || raptor.getKestrelBehaviorState() == EdDYON.guaniao.content.bird.kestrel.KestrelBehaviorState.DIVE_ATTACK
                    || now(bird) - s.started > 100) { s.airMode = 0; return false; }
            BirdLifeSignals.play(bird, BirdLifeSignals.Phase.MOBBING);
            double age = now(bird) - s.started;
            double angle = s.slot * Math.PI * .5 + age * .065;
            double radius = 2.1 + .8 * Math.sin(age * .08 + s.slot);
            Vec3 targetPoint = target.position().add(Math.cos(angle) * radius, .7 + s.slot * .22, Math.sin(angle) * radius);
            Vec3 desired = targetPoint.subtract(bird.position());
            if (desired.lengthSqr() > .001) desired = desired.normalize().scale(.38);
            Vec3 move = BirdFlightMotion.advance(bird.getDeltaMovement(), desired, .035, 10, bird.getYRot());
            if (!BirdFlightMotion.clear(bird, move.scale(3), 1, .10)) { s.airMode = 0; return false; }
            bird.setDeltaMovement(move);
            BirdFlightController.faceMovement(bird, move, bird.birdFlightProfile().maxPitchDegrees());
            bird.fallDistance = 0; bird.hasImpulse = true;
            return true;
        }
        if (!(target instanceof Sheep sheep) || sheep.isSheared() || sheep.isBaby()
                || sheep.hurtTime > 0 || sheep.getDeltaMovement().horizontalDistance() > .20
                || !server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) { s.airMode = 0; return false; }
        Vec3 perch = new Vec3(sheep.getX(), sheep.getBoundingBox().maxY + .025, sheep.getZ());
        if (!BirdFlightMotion.clear(bird, perch.subtract(bird.position()), 1, .025)) { s.airMode = 0; return false; }
        Vec3 velocity = BirdLandingApproach.movingPerchVelocity(bird, sheep);
        if (s.airMode == 1) {
            BirdLifeSignals.play(bird, BirdLifeSignals.Phase.WOOL_APPROACH);
            Vec3 move = BirdLandingApproach.stepMoving(bird, perch, velocity, .30).movement();
            bird.setDeltaMovement(move);
            BirdFlightController.faceMovement(bird, move, bird.birdFlightProfile().maxPitchDegrees());
            if (bird.position().distanceToSqr(perch) < .035
                    && bird.getDeltaMovement().subtract(velocity).lengthSqr() < .018) {
                s.airMode = 2; s.perchedAt = now(bird);
                BirdLandingApproach.clear(bird);
                BirdLifeSignals.play(bird, BirdLifeSignals.Phase.WOOL_PLUCK);
            }
        } else {
            BirdLifeSignals.play(bird, BirdLifeSignals.Phase.WOOL_PLUCK);
            Vec3 move = perch.subtract(bird.position()).scale(.6).add(velocity);
            if (move.lengthSqr() > .12 || !BirdFlightMotion.clear(bird, move, 1, .025)) { s.airMode = 0; return false; }
            bird.setDeltaMovement(move);
            // The sheep's rendered head is forward of its entity origin: look back over its shoulder.
            double sheepYaw = sheep.yBodyRot * Mth.DEG_TO_RAD;
            double lookX = bird.getX() + Math.sin(sheepYaw) * .45;
            double lookZ = bird.getZ() - Math.cos(sheepYaw) * .45;
            sheep.getLookControl().setLookAt(lookX, bird.getEyeY(), lookZ, 35, 30);
            float towardBird = (float)(Mth.atan2(lookZ - sheep.getZ(), lookX - sheep.getX()) * Mth.RAD_TO_DEG) - 90;
            float shoulderYaw = sheep.yBodyRot + Mth.clamp(Mth.wrapDegrees(towardBird - sheep.yBodyRot), -75, 75);
            sheep.setYHeadRot(Mth.approachDegrees(sheep.getYHeadRot(), shoulderYaw, 12));
        }
        bird.setOnGround(false); bird.fallDistance = 0; bird.hasImpulse = true;
        return true;
    }

    private static boolean woolBird(Mob bird) {
        BirdSpecies type = BirdSpecies.from(bird);
        return bird instanceof SparrowEntity sparrow && !sparrow.isBaby()
                && (type == BirdSpecies.SPARROW || type == BirdSpecies.LONG_TAILED_TIT);
    }

    private static void endFlight(PathfinderMob bird, Memory s) {
        s.airMode = 0;
        BirdLandingApproach.clear(bird);
        if (bird instanceof SparrowEntity sparrow && (sparrow.isNoGravity() || sparrow.isBirdFlightActive())
                && !sparrow.isBirdEscaping()) {
            Vec3 landing = BirdNaturalBehavior.findStand(bird, bird.position(), 2, 7);
            if (landing == null && s.origin != null && BirdNaturalBehavior.safeStand(bird, s.origin)) landing = s.origin;
            sparrow.finishLifeFlight(BirdNaturalBehavior.urgent(bird) ? null : landing);
        }
    }

    public static final class SceneGoal extends Goal {
        private final PathfinderMob bird;
        private int kind, age, settled;
        private Entity subject;
        private Vec3 stand;
        private boolean launched;
        public SceneGoal(PathfinderMob bird) {
            this.bird = bird;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() {
            Memory s = memory(bird);
            if (!permitted(bird)) return false;
            if (s.airMode == 3 && s.target != null && bird.level() instanceof ServerLevel server) {
                if (now(bird) < s.started + s.slot * 4L) return false;
                subject = server.getEntity(s.target); kind = 3; return subject != null;
            }
            if (!bird.onGround() || BirdNaturalBehavior.flying(bird) || !BirdHeadLookRules.canTrack(bird)) return false;
            if (s.dryUntil > now(bird)) { kind = 1; return true; }
            if (now(bird) < s.nextScan || !(bird.level() instanceof ServerLevel server)) return false;
            s.nextScan = now(bird) + 100 + bird.getRandom().nextInt(101);
            if (!BirdScanBudget.tryAcquire(server, bird, 2)) return false;
            if (now(bird) >= s.nextPhoto) {
                var photos = server.getEntitiesOfClass(PhotographEntity.class, bird.getBoundingBox().inflate(7, 3, 7),
                        photo -> PhotographData.containsBird(photo.getItem(), bird.getType()) && bird.hasLineOfSight(photo));
                photos.sort(Comparator.comparingDouble(bird::distanceToSqr));
                for (int i = 0; i < Math.min(3, photos.size()); i++) {
                    PhotographEntity photo = photos.get(i);
                    Vec3 front = photo.position().add(Vec3.atLowerCornerOf(photo.getDirection().getNormal()).scale(.9));
                    Vec3 place = BirdNaturalBehavior.findStand(bird, front, 0, 1.4);
                    if (place == null || place.subtract(photo.position()).dot(Vec3.atLowerCornerOf(photo.getDirection().getNormal())) < .3) continue;
                    Vec3 close = photo.position().add(Vec3.atLowerCornerOf(photo.getDirection().getNormal()).scale(.42));
                    close = new Vec3(close.x, place.y, close.z);
                    if (BirdNaturalBehavior.safeStand(bird, close)) place = close;
                    var path = bird.getNavigation().createPath(BlockPos.containing(place), 0);
                    if (path == null || !path.canReach()) continue;
                    subject = photo; stand = place; kind = 2; return true;
                }
            }
            if (woolBird(bird) && now(bird) >= s.nextWool && !BirdFlightLock.isFlightDisabled(bird)
                    && server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    && bird.getRandom().nextInt(5) == 0) {
                var sheep = server.getEntitiesOfClass(Sheep.class, bird.getBoundingBox().inflate(6, 2, 6),
                        animal -> animal.isAlive() && !animal.isBaby() && !animal.isSheared() && animal.getColor() == DyeColor.WHITE
                                && animal.hurtTime == 0 && animal.onGround() && bird.hasLineOfSight(animal)
                                && now(bird) >= SHEEP_COOLDOWNS.getOrDefault(animal, 0L));
                sheep.sort(Comparator.comparingDouble(bird::distanceToSqr));
                for (int i = 0; i < Math.min(4, sheep.size()); i++) {
                    Sheep animal = sheep.get(i);
                    Vec3 perch = new Vec3(animal.getX(), animal.getBoundingBox().maxY + .025, animal.getZ());
                    if (!BirdFlightMotion.clear(bird, perch.subtract(bird.position()), 1, .025)) continue;
                    subject = animal; kind = 4; return true;
                }
            }
            return false;
        }
        @Override public void start() {
            age = settled = 0; launched = false;
            Memory s = memory(bird);
            if (kind == 1) {
                stand = BirdNaturalBehavior.findStand(bird, bird.position(), 2, 4);
                if (stand != null) launched = BirdNaturalBehavior.startActivityFlight(bird, stand);
                if (!launched && stand != null) bird.getNavigation().moveTo(stand.x, stand.y, stand.z, .7);
            } else if (kind == 2) {
                s.nextPhoto = now(bird) + 1800 + bird.getRandom().nextInt(1201);
                bird.getNavigation().moveTo(stand.x, stand.y, stand.z, .7);
            } else if (bird instanceof SparrowEntity sparrow && subject != null) {
                s.origin = bird.position(); s.target = subject.getUUID(); s.started = now(bird);
                if (kind == 4) {
                    s.airMode = 1;
                    s.nextWool = now(bird) + 6000 + bird.getRandom().nextInt(6001);
                    SHEEP_COOLDOWNS.put((Sheep)subject, now(bird) + 6000);
                }
                Vec3 destination = kind == 4 ? new Vec3(subject.getX(), subject.getBoundingBox().maxY + .025, subject.getZ())
                        : subject.position().add(0, .7, 0);
                launched = sparrow.startLifeFlight(destination);
                if (!launched) s.airMode = 0;
            }
        }
        @Override public boolean canContinueToUse() {
            if (!permitted(bird) || age >= 260) return false;
            Memory s = memory(bird);
            if (kind == 1) return s.dryUntil > now(bird) && settled < 105;
            if (kind == 2) return subject != null && subject.isAlive() && age < 230 && settled < 145 && bird.distanceToSqr(subject) < 100;
            return launched && s.airMode != 0 && subject != null && subject.isAlive()
                    && (kind != 4 || s.airMode != 2 || now(bird) - s.perchedAt < 32);
        }
        @Override public void tick() {
            ++age;
            Memory s = memory(bird);
            if (kind == 1) {
                if (BirdNaturalBehavior.flying(bird) || !bird.onGround()) return;
                if (stand != null && bird.position().distanceToSqr(stand) > 1.8 && age < 100) {
                    if (age % 20 == 0) bird.getNavigation().moveTo(stand.x, stand.y, stand.z, .7);
                    return;
                }
                bird.getNavigation().stop();
                // Never shake while still standing inside the bowl.
                if (s.bath != null && bird.position().subtract(Vec3.atCenterOf(s.bath)).horizontalDistanceSqr() < 1.4) {
                    if (age >= 100) s.dryUntil = 0;
                    return;
                }
                BirdLifeSignals.play(bird, ++settled < 30 ? BirdLifeSignals.Phase.SHAKE : BirdLifeSignals.Phase.PREEN);
            } else if (kind == 2 && subject != null) {
                Vec3 toward = subject.position().subtract(bird.position());
                bird.getLookControl().setLookAt(subject.getX(), subject.getY(), subject.getZ(), 25, 25);
                if (settled == 0 && bird.position().distanceToSqr(stand) > .09 && age < 100) {
                    if (bird.getNavigation().isDone()) bird.getMoveControl().setWantedPosition(stand.x, stand.y, stand.z, .5);
                    return;
                }
                float yaw = (float)(Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90;
                bird.setYRot(Mth.approachDegrees(bird.getYRot(), yaw, 10));
                bird.yBodyRot = bird.getYRot();
                if (settled < 72 || settled >= 140) bird.getNavigation().stop();
                ++settled;
                boolean reachableBill = Math.abs(subject.getY() - (bird.getY() + bird.getBbHeight() * .7)) < .5
                        && toward.horizontalDistanceSqr() < 1;
                BirdLifeSignals.play(bird, reachableBill && settled >= 42 && settled < 62 ? BirdLifeSignals.Phase.PHOTO_PECK : BirdLifeSignals.Phase.PHOTO_LOOK);
                if (settled == 72) {
                    // Peek from one side. A wall behind a frame is never treated as a route.
                    Vec3 normal = Vec3.atLowerCornerOf(((PhotographEntity)subject).getDirection().getNormal());
                    Vec3 side = stand.add(normal.z * .65, 0, -normal.x * .65);
                    if (BirdNaturalBehavior.safeStand(bird, side) && BirdFlightMotion.clear(bird, side.subtract(bird.position()), 1, .025)) {
                        var path = bird.getNavigation().createPath(BlockPos.containing(side), 0);
                        if (path != null && path.canReach()) { stand = side; bird.getNavigation().moveTo(path, .65); }
                    }
                }
                if (settled > 72 && settled < 100 && age % 10 == 0) bird.getNavigation().moveTo(stand.x, stand.y, stand.z, .65);
                if (settled == 100 && bird instanceof SparrowEntity) {
                    Vec3 normal = Vec3.atLowerCornerOf(((PhotographEntity)subject).getDirection().getNormal());
                    Vec3 behind = BirdNaturalBehavior.findStand(bird, subject.position().subtract(normal.scale(.9)), 0, 1.2);
                    if (behind != null && behind.subtract(subject.position()).dot(normal) < -.4) {
                        var path = bird.getNavigation().createPath(BlockPos.containing(behind), 0);
                        if (path != null && path.canReach() && path.getNodeCount() <= 7) {
                            stand = behind; bird.getNavigation().moveTo(path, .7);
                        }
                    }
                }
                if (settled >= 100 && settled < 135 && age % 10 == 0) bird.getNavigation().moveTo(stand.x, stand.y, stand.z, .7);
            }
        }
        @Override public void stop() {
            Memory s = memory(bird);
            boolean wool = kind == 4 && s.airMode == 2 && now(bird) - s.perchedAt >= 30 && permitted(bird)
                    && subject instanceof Sheep sheep && sheep.isAlive() && !sheep.isSheared() && sheep.hurtTime == 0
                    && bird.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            if (kind == 1) s.dryUntil = 0;
            if (kind == 3 || kind == 4) {
                if (BirdFlightLock.isFlightDisabled(bird) && bird instanceof SparrowEntity sparrow) {
                    s.airMode = 0; sparrow.finishLifeFlight(null);
                } else endFlight(bird, s);
            }
            bird.getNavigation().stop();
            if (wool) BirdLifeSignals.play(bird, BirdLifeSignals.Phase.CARRY_WOOL);
            else BirdLifeSignals.clear(bird);
            subject = null; stand = null;
        }
    }

    private static final class Memory {
        long nextBath, dryUntil, nextScan, nextPhoto, nextWool, nextMobbing, mobbedUntil, started, perchedAt;
        int airMode, slot;
        UUID target;
        Vec3 origin;
        BlockPos bath;
    }
}
