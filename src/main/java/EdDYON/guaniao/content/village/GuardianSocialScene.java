package EdDYON.guaniao.content.village;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdLifeSignals;
import EdDYON.guaniao.content.bird.BirdSleepWakeable;
import EdDYON.guaniao.content.bird.BirdNaturalBehavior;
import EdDYON.guaniao.network.GuardianSocialPacket;
import EdDYON.guaniao.network.GuaniaoNetwork;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.PacketDistributor;
import static EdDYON.guaniao.content.village.GuardianSocialTimeline.Kind;

/** Short, interruptible social choreography. Inventory and motion remain server authoritative. */
public final class GuardianSocialScene {
    private static final Map<Level, Map<UUID, GuardianSocialTimeline>> VIEWS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Set<BirdSpecies> PERCHERS = EnumSet.of(BirdSpecies.SPARROW, BirdSpecies.COCKATIEL,
            BirdSpecies.BUDGERIGAR, BirdSpecies.LONG_TAILED_TIT, BirdSpecies.JAVA_SPARROW);
    private GuardianSocialScene() { }

    public static GuardianSocialTimeline timeline(Entity actor) {
        var map = VIEWS.get(actor.level());
        var view = map == null ? null : map.get(actor.getUUID());
        return view != null && (!view.expired(actor.level().getGameTime())
                || !actor.level().isClientSide && SESSIONS.containsKey(view.bird())) ? view : null;
    }
    public static boolean active(Entity actor) { return timeline(actor) != null; }
    public static boolean percher(Mob bird) { return PERCHERS.contains(BirdSpecies.from(bird)) && GuardianCivilizationBirds.small(bird); }
    public static boolean large(Mob bird) { return BirdSpecies.from(bird) == BirdSpecies.OSTRICH || BirdSpecies.from(bird) == BirdSpecies.CASSOWARY; }
    public static boolean supported(Mob bird) { return percher(bird); }
    public static void receive(Level level, GuardianSocialTimeline view, boolean end) {
        var map = VIEWS.computeIfAbsent(level, ignored -> new HashMap<>());
        // A client may stop tracking either actor before the end packet is sent.
        // Retire those expired views when the next scene arrives, without disturbing live server sessions.
        map.values().removeIf(old -> old.expired(level.getGameTime())
                && (level.isClientSide || !SESSIONS.containsKey(old.bird())));
        if (end) {
            // A late end for an earlier scene must not clear a new scene on the same actors.
            map.computeIfPresent(view.keeper(), (id, old) -> old.started() == view.started() ? null : old);
            map.computeIfPresent(view.bird(), (id, old) -> old.started() == view.started() ? null : old);
        } else if (!view.expired(level.getGameTime())) {
            map.put(view.keeper(), view); map.put(view.bird(), view);
        }
    }
    private static void broadcast(Session s, boolean end) {
        var packet = new GuardianSocialPacket(s.view, end);
        GuaniaoNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> s.keeper), packet);
        GuaniaoNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> s.bird), packet);
    }
    public static void snapshot(Entity actor, ServerPlayer viewer) {
        var view = timeline(actor);
        if (view != null) GuaniaoNetwork.sendToPlayer(new GuardianSocialPacket(view, false), viewer);
    }
    private static boolean calm(Villager keeper, Mob bird) {
        return keeper.isAlive() && bird.isAlive() && GuardianCivilizationBirds.bonded(bird, keeper)
                && !keeper.isBaby() && !bird.isBaby() && !keeper.isNoAi() && !bird.isNoAi()
                && !keeper.isSleeping() && !keeper.isTrading() && keeper.hurtTime == 0 && bird.hurtTime == 0
                && (!(bird instanceof BirdSleepWakeable sleeper) || !sleeper.isBirdSleeping())
                && !keeper.isOnFire() && !bird.isOnFire() && !keeper.isInWaterOrBubble() && !BirdNaturalBehavior.urgent(bird)
                && !bird.isLeashed() && !keeper.getBrain().hasMemoryValue(MemoryModuleType.BREED_TARGET)
                && !keeper.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE);
    }
    public static boolean begin(Villager keeper, Mob bird, Kind kind) {
        if (!(bird.level() instanceof ServerLevel level) || keeper.level() != level || !calm(keeper, bird)
                || !supported(bird) || active(keeper) || active(bird) || keeper.isPassenger() || keeper.isVehicle() || bird.isPassenger() || bird.isVehicle()
                || !keeper.onGround() || !bird.onGround() || keeper.distanceToSqr(bird) > 10
                || keeper.getDeltaMovement().horizontalDistance() > .04) return false;
        if ((kind == Kind.ARMS || kind == Kind.HEAD) && !percher(bird)
                || kind == Kind.FEED && (!supported(bird) || GuardianCivilizationBirds.foodSlot(keeper, bird) < 0)) return false;
        float yaw = (float)Math.toDegrees(Math.atan2(keeper.getX() - bird.getX(), bird.getZ() - keeper.getZ()));
        if (kind == Kind.HEAD) yaw = keeper.getYRot();
        int variant = bird.getRandom().nextInt(3);
        var provisional = new GuardianSocialTimeline(keeper.getUUID(), bird.getUUID(), kind, variant, level.getGameTime(),
                keeper.position(), bird.position(), bird.position(), yaw);
        Vec3 landing = provisional.keeperPosition(160).add(provisional.local(kind == Kind.FEED ? .42 : kind == Kind.HEAD ? 1.05 : .75, 0, kind == Kind.FEED ? 1.15 : 1.55));
        Vec3 floor = ground(level, bird, landing);
        if (floor == null) return false;
        var view = new GuardianSocialTimeline(keeper.getUUID(), bird.getUUID(), kind, variant, level.getGameTime(),
                keeper.position(), bird.position(), floor, yaw);
        // Check the entire short route before committing, including the tall head and both wings' margin.
        for (int t = 0; t <= 160; t += 2) {
            Vec3 kp = view.keeperPosition(t), bp = view.birdPosition(t);
            if (!room(keeper, kp, .015) || !room(bird, bp, view.airborne(t) ? .28 : .025)) return false;
            if (!flatFloor(level, keeper, kp) || !view.airborne(t) && !view.perched(t) && !flatFloor(level, bird, bp)) return false;
        }
        keeper.getNavigation().stop(); bird.getNavigation().stop();
        keeper.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        keeper.setDeltaMovement(Vec3.ZERO); bird.setDeltaMovement(Vec3.ZERO);
        BirdLifeSignals.clear(bird);
        Session session = new Session(keeper, bird, view);
        receive(level, view, false); SESSIONS.put(bird.getUUID(), session);
        if ((kind == Kind.ARMS || kind == Kind.HEAD) && !bird.startRiding(keeper, true)) {
            receive(level, view, true); SESSIONS.remove(bird.getUUID()); return false;
        }
        face(keeper, yaw); face(bird, view.birdYaw(0));
        broadcast(session, false);
        return true;
    }
    private static boolean room(Mob actor, Vec3 feet, double margin) {
        if (!actor.level().hasChunkAt(BlockPos.containing(feet))) return false;
        var box = actor.getBoundingBox().move(feet.subtract(actor.position())).deflate(.006).inflate(margin, 0, margin);
        for (var collision : actor.level().getBlockCollisions(actor, box)) if (!collision.isEmpty()) return false;
        return !actor.level().containsAnyLiquid(box);
    }
    private static Vec3 ground(ServerLevel level, Mob bird, Vec3 point) {
        if (!level.hasChunkAt(BlockPos.containing(point))) return null;
        var hit = level.clip(new ClipContext(point.add(0, .7, 0), point.add(0, -1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bird));
        if (hit.getType() != HitResult.Type.BLOCK || Math.abs(hit.getLocation().y - point.y) > .13) return null;
        return hit.getLocation();
    }
    private static boolean flatFloor(ServerLevel level, Mob actor, Vec3 position) {
        return ground(level, actor, position) != null;
    }
    private static void face(Mob actor, float yaw) {
        actor.setYRot(yaw); actor.setYBodyRot(yaw); actor.setYHeadRot(yaw); actor.setXRot(0);
        actor.setSpeed(0); actor.xxa = actor.yya = actor.zza = 0;
    }
    private static boolean place(Mob actor, Vec3 destination) {
        if (!room(actor, destination, .01) || destination.distanceToSqr(actor.position()) > 1) return false;
        actor.move(MoverType.SELF, destination.subtract(actor.position()));
        actor.setDeltaMovement(Vec3.ZERO); actor.fallDistance = 0;
        return actor.position().distanceToSqr(destination) < .01;
    }
    public static void tick(ServerLevel level) {
        for (var s : List.copyOf(SESSIONS.values())) {
            if (s.bird.level() != level) continue;
            if (!calm(s.keeper, s.bird) || s.keeper.isRemoved() || s.bird.isRemoved()
                    || s.keeper.isPassenger() || s.bird.isPassenger() && s.bird.getVehicle() != s.keeper) { finish(s, false); continue; }
            float t = s.view.age(level.getGameTime(), 0);
            if (t >= 160) { finish(s, true); continue; }
            if (!place(s.keeper, s.view.keeperPosition(t))) { finish(s, false); continue; }
            face(s.keeper, s.view.yaw());
            Vec3 target = s.view.birdPosition(t);
            if (!room(s.bird, target, .02)) { finish(s, false); continue; }
            if (s.bird.getVehicle() == s.keeper) {
                s.bird.setPos(target); s.bird.setDeltaMovement(Vec3.ZERO); s.bird.fallDistance = 0;
                s.bird.setOnGround(!s.view.airborne(t));
                if (t >= 143) { s.bird.stopRiding(); s.bird.setPos(target); s.bird.setOnGround(true); }
            } else if (!place(s.bird, target)) { finish(s, false); continue; }
            float targetYaw = s.view.birdYaw(t);
            face(s.bird, Mth.rotLerp(.25F, s.bird.getYRot(), targetYaw));
            if (s.view.kind() == Kind.FEED) feed(s, t, level);
            if (!s.called && (s.view.kind() == Kind.ARMS || s.view.kind() == Kind.HEAD) && t > 77) {
                s.called = true; s.bird.playAmbientSound();
            }
        }
    }
    private static void feed(Session s, float t, ServerLevel level) {
        if (!s.thrown && t >= 26) {
            s.thrown = true;
            int slot = GuardianCivilizationBirds.foodSlot(s.keeper, s.bird);
            if (slot < 0) { finish(s, false); return; }
            ItemStack food = s.keeper.getInventory().removeItem(slot, 1);
            if (food.isEmpty()) { finish(s, false); return; }
            Vec3 from = s.keeper.position().add(s.view.local(.32, 1.02, .28));
            s.food = new ItemEntity(level, from.x, from.y, from.z, food);
            s.food.setThrower(s.keeper.getUUID()); s.food.setPickUpDelay(200);
            s.food.getPersistentData().putUUID("GuaniaoSocialFood", s.bird.getUUID());
            Vec3 delta = s.view.landing().subtract(from);
            s.food.setDeltaMovement(delta.x / 13, .16, delta.z / 13);
            if (!level.addFreshEntity(s.food)) {
                ItemStack rest = s.keeper.getInventory().addItem(food);
                if (!rest.isEmpty()) s.keeper.spawnAtLocation(rest);
                s.food = null; finish(s, false);
            }
        }
        if (s.food != null && !s.food.isAlive() && !s.eaten) { finish(s, false); return; }
        if (!s.eaten && t >= 94 && s.food != null && s.food.isAlive()
                && s.bird.distanceToSqr(s.food) < .85) {
            s.eaten = true;
            var stack = s.food.getItem().copy(); stack.setCount(1);
            s.food.getItem().shrink(1); if (s.food.getItem().isEmpty()) s.food.discard();
            s.bird.heal(1);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack), s.bird.getX(), s.bird.getEyeY(), s.bird.getZ(), 4, .04, .03, .04, .01);
            level.playSound(null, s.bird.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, .35F, 1.45F);
            count(s.keeper, "Feed");
        }
    }
    private static void count(Villager keeper, String action) {
        var data = keeper.getPersistentData(); String key = "Guardian" + action + "Actions";
        data.putInt(key, data.getInt(key) + 1);
    }
    private static void finish(Session s, boolean complete) {
        if (SESSIONS.remove(s.bird.getUUID()) != s) return;
        if (s.bird.getVehicle() == s.keeper) GuardianCivilizationBirds.leaveHead(s.keeper, s.bird);
        s.keeper.getNavigation().stop(); s.bird.getNavigation().stop();
        s.keeper.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        s.keeper.setDeltaMovement(Vec3.ZERO); s.bird.setDeltaMovement(Vec3.ZERO);
        long next = s.bird.level().getGameTime() + 1200 + s.bird.getRandom().nextInt(1201);
        s.bird.getPersistentData().putLong("GuardianNextSocial", next);
        s.bird.getPersistentData().putLong("GuardianNextPerch", next);
        s.bird.getPersistentData().putLong("GuardianNextFeed", next);
        s.keeper.getPersistentData().putLong("GuardianNextChore", s.bird.level().getGameTime() + 80);
        if (complete) {
            count(s.keeper, "Social" + s.view.kind().name());
            if (s.view.kind() == Kind.ARMS || s.view.kind() == Kind.HEAD) count(s.keeper, "Perch");
        }
        if (s.food != null && s.food.isAlive()) { s.food.getPersistentData().remove("GuaniaoSocialFood"); s.food.setNoPickUpDelay(); }
        receive(s.bird.level(), s.view, true); broadcast(s, true);
    }
    public static void unload(Level level) {
        if (!level.isClientSide)
            for (var s : List.copyOf(SESSIONS.values())) if (s.bird.level() == level) finish(s, false);
        VIEWS.remove(level);
    }
    public static void removed(Entity actor) {
        for (var s : List.copyOf(SESSIONS.values())) if (s.bird == actor || s.keeper == actor) finish(s, false);
    }
    public static final class SocialGoal extends Goal {
        private final Mob bird;
        private Villager keeper;
        private Kind kind;
        private long next;
        public SocialGoal(Mob bird) {
            this.bird = bird; next = bird.level().getGameTime() + 100 + Math.floorMod(bird.getUUID().hashCode(), 300);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            long now = bird.level().getGameTime();
            if (now < Math.max(next, bird.getPersistentData().getLong("GuardianNextSocial"))) return false;
            next = now + 160 + bird.getRandom().nextInt(161);
            keeper = GuardianCivilizationBirds.owner(bird);
            if (keeper == null || active(bird) || !calm(keeper, bird) || bird.distanceToSqr(keeper) > 9 || bird.isPassenger()) return false;
            var choices = new ArrayList<Kind>();
            if (GuardianCivilizationBirds.foodSlot(keeper, bird) >= 0) choices.add(Kind.FEED);
            if (percher(bird)) { choices.add(Kind.ARMS); choices.add(Kind.HEAD); }
            if (choices.isEmpty()) return false;
            kind = choices.get(bird.getRandom().nextInt(choices.size())); return true;
        }
        @Override public void start() { if (!begin(keeper, bird, kind)) next = bird.level().getGameTime() + 200; }
        @Override public boolean canContinueToUse() { return active(bird); }
    }
    private static final class Session {
        final Villager keeper; final Mob bird; final GuardianSocialTimeline view;
        ItemEntity food; boolean thrown, eaten, called;
        Session(Villager keeper, Mob bird, GuardianSocialTimeline view) { this.keeper = keeper; this.bird = bird; this.view = view; }
    }
}
