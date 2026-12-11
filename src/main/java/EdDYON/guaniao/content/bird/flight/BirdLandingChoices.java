package EdDYON.guaniao.content.bird.flight;

import EdDYON.guaniao.content.effect.QuietObservationEffect;

import EdDYON.guaniao.content.bird.BirdNaturalBehavior;
import EdDYON.guaniao.content.bird.BirdScanBudget;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Changes an approach only for a concrete obstruction or threat, with remembered choices and a go-around. */
final class BirdLandingChoices {
    record Decision(@Nullable Vec3 contact, boolean goingAround, boolean retry) { }
    private record Search(@Nullable Vec3 target, boolean searched) { }
    private static final Map<Mob, Choice> CHOICES = new WeakHashMap<>();

    private BirdLandingChoices() { }

    static void clear(Mob bird) { CHOICES.remove(bird); }

    static void obstructed(Mob bird) {
        Choice choice = CHOICES.get(bird);
        if (choice != null) { choice.blocked = true; choice.nextScan = 0; }
    }

    static Decision resolve(Mob bird, Vec3 requested, @Nullable Vec3 support) {
        long now = bird.tickCount;
        Choice choice = CHOICES.get(bird);
        if (choice != null && choice.selected != null && now - choice.lastTick <= 20
                && choice.selected.distanceToSqr(requested) < .36) choice.original = requested;
        if (choice == null || choice.original.distanceToSqr(requested) > .36 || now - choice.lastTick > 20) {
            choice = new Choice(requested, support, now);
            CHOICES.put(bird, choice);
        }
        choice.lastTick = now;
        if (now >= choice.nextScan) {
            choice.nextScan = now + 10 + Math.floorMod(bird.getId(), 7);
            Vec3 current = choice.selected;
            Vec3 contact = current == null ? null : BirdLandingApproach.contactPoint(bird, current);
            boolean occupied = contact != null && occupied(bird, contact);
            boolean threatened = contact != null && threatened(bird, contact);
            LivingEntity owner = BirdNaturalBehavior.nearbyMode(bird) && bird instanceof TamableAnimal tame ? tame.getOwner() : null;
            boolean ownerMoved = owner != null && (contact == null || owner.position().distanceToSqr(contact) > 24 * 24);
            if (contact == null || occupied || threatened || ownerMoved || choice.blocked) {
                // Physical occupancy and missing support remain urgent even during the normal decision cooldown.
                if (now >= choice.changeAfter || contact == null || occupied || ownerMoved || choice.blocked
                        || threatened && bird.position().distanceToSqr(contact) < 36) {
                    Vec3 center = ownerMoved ? owner.position() : current == null ? requested : current;
                    Search search = alternative(bird, center);
                    Vec3 replacement = search.target();
                    if (replacement != null) {
                        choice.selected = replacement;
                        choice.changeAfter = now + 70;
                        choice.goAroundUntil = now + 20 + Math.floorMod(bird.getId(), 9);
                        choice.failedSearches = 0;
                        choice.blocked = false;
                    } else {
                        if (search.searched()) ++choice.failedSearches;
                        choice.goAroundUntil = Math.max(choice.goAroundUntil, now + 12);
                        // Never descend into an occupied contact while waiting for a bounded search.
                        choice.selected = null;
                    }
                }
            }
        }
        Vec3 contact = choice.selected == null ? null : BirdLandingApproach.contactPoint(bird, choice.selected);
        return new Decision(contact, now < choice.goAroundUntil || contact == null, choice.failedSearches >= 5);
    }

    private static Search alternative(Mob bird, Vec3 center) {
        if (!(bird.level() instanceof ServerLevel level) || !BirdScanBudget.tryAcquire(level, bird, 2)) return new Search(null, false);
        Vec3 forward = BirdFlightTargeting.normalizeHorizontal(bird.getDeltaMovement(), bird.getLookAngle());
        double heading = Math.atan2(forward.z, forward.x);
        int plans = 0;
        // Keep alternatives local and predominantly ahead, so abandoning an approach does not snap the heading back.
        for (int sample = 0; sample < 16; ++sample) {
            double angle = heading + (sample % 2 == 0 ? 1 : -1) * (.45 + (sample / 2 % 4) * .55);
            double radius = 4 + (sample / 8) * 3;
            int x = (int)Math.floor(center.x + Math.cos(angle) * radius);
            int z = (int)Math.floor(center.z + Math.sin(angle) * radius);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            int top = Math.min(level.getMaxBuildHeight() - 2, (int)Math.floor(center.y) + 4);
            int bottom = Math.max(level.getMinBuildHeight() + 1, (int)Math.floor(center.y) - 6);
            for (int y = top; y >= bottom; --y) {
                Vec3 nominal = new Vec3(x + .5, y, z + .5);
                Vec3 contact = BirdLandingApproach.contactPoint(bird, nominal);
                if (contact == null || occupied(bird, contact) || threatened(bird, contact)
                        || !BirdNaturalBehavior.safeStand(bird, contact)) continue;
                if (++plans > 4) return new Search(null, true);
                if (BirdLandingApproach.canPlan(bird, nominal)) return new Search(nominal, true);
            }
        }
        return new Search(null, true);
    }

    private static boolean occupied(Mob bird, Vec3 contact) {
        AABB box = bird.getBoundingBox().move(contact.subtract(bird.position())).deflate(.015).inflate(.25, .1, .25);
        for (LivingEntity other : bird.level().getEntitiesOfClass(LivingEntity.class, box.inflate(3),
                entity -> entity != bird && entity.isAlive() && !entity.isSpectator())) {
            if (other.getBoundingBox().intersects(box)) return true;
            // The bird with the later UUID yields a contested approach; both birds cannot yield to each other.
            if (other instanceof Mob mob && other instanceof BirdFlightAware flying && flying.isBirdLanding()
                    && other.getUUID().compareTo(bird.getUUID()) < 0) {
                Vec3 reserved = BirdLandingApproach.reservedContact(mob);
                if (reserved != null && reserved.distanceToSqr(contact) < 2.25) return true;
            }
        }
        return false;
    }

    private static boolean threatened(Mob bird, Vec3 contact) {
        for (Player player : bird.level().getEntitiesOfClass(Player.class, new AABB(contact, contact).inflate(3.5, 2, 3.5),
                player -> player.isAlive() && !player.isSpectator() && !player.isCreative())) {
            if (bird instanceof TamableAnimal tame && tame.isTame() && tame.isOwnedBy(player)) continue;
            double radius = player.isCrouching() ? 1.4 : bird instanceof TamableAnimal tame && tame.isTame() ? 1.8 : 3.0;
            radius = QuietObservationEffect.scareDistance(player, radius);
            if (player.position().distanceToSqr(contact) < radius * radius && bird.hasLineOfSight(player)) return true;
        }
        return false;
    }

    private static final class Choice {
        Vec3 original;
        Vec3 selected;
        long lastTick, nextScan, changeAfter, goAroundUntil;
        int failedSearches;
        boolean blocked;
        Choice(Vec3 original, @Nullable Vec3 support, long now) {
            this.original = original; this.selected = support == null ? null : original; this.lastTick = now;
        }
    }
}
