package EdDYON.guaniao.content.bird;

import EdDYON.guaniao.content.earthworm.EarthwormEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** An interruptible transaction: the live worm is consumed only at the final swallow. */
public final class BirdWormForaging {
    public enum Result { WORKING, EATEN, LOST }
    private final Mob bird;
    private EarthwormEntity worm;
    private long started;
    private Vec3 handlingPlace;
    private boolean escaped;

    public BirdWormForaging(Mob bird) { this.bird = bird; }
    public boolean carryingToSide() {
        long age = bird.level().getGameTime() - started;
        return worm != null && handlingPlace != null && age >= 60 && age < 82;
    }
    public Result tick(EarthwormEntity target) {
        if (!bird.isAlive() || bird.isNoAi() || bird.isPassenger() || BirdNaturalBehavior.urgent(bird)
                || BirdNaturalBehavior.flying(bird)) {
            stop();
            return Result.LOST;
        }
        long now = bird.level().getGameTime();
        if (worm == null) {
            if (!target.claim(bird)) return Result.LOST;
            worm = target; started = now;
            // A visible pause gives a burrowing worm an occasional chance to get away.
            escaped = bird.getRandom().nextInt(8) == 0;
        }
        if (worm != target || !worm.isAlive() || !worm.claim(bird)) return Result.LOST;
        int age = (int)(now - started);
        bird.getNavigation().stop();
        if (age < 16) BirdLifeSignals.play(bird, BirdLifeSignals.Phase.SEARCH);
        else if (age < 30) BirdLifeSignals.play(bird, BirdLifeSignals.Phase.PECK);
        else if (age < 60) {
            BirdLifeSignals.play(bird, BirdLifeSignals.Phase.TUG);
            if (escaped && age >= 38) {
                escaped = false;
                if (worm.escapeIntoSoil(bird)) return Result.LOST;
            }
            worm.pull(bird, (age - 30) / 30F, false);
        } else {
            BirdLifeSignals.play(bird, BirdLifeSignals.Phase.HANDLE_FOOD);
            worm.pull(bird, 1, true);
            if (age == 60 || handlingPlace == null && age < 65) {
                // Some birds move a few paces before handling; navigation must be reachable.
                if (bird.getRandom().nextBoolean()) handlingPlace = BirdNaturalBehavior.findStand(bird, bird.position(), 1, 3);
                if (handlingPlace != null) bird.getNavigation().moveTo(handlingPlace.x, handlingPlace.y, handlingPlace.z, .65);
            }
            if (handlingPlace != null && age < 82)
                bird.getNavigation().moveTo(handlingPlace.x, handlingPlace.y, handlingPlace.z, .65);
            if (age >= 102) return worm.tryEatBy(bird) ? Result.EATEN : Result.LOST;
        }
        return Result.WORKING;
    }
    public void stop() {
        if (worm != null) worm.release(bird);
        worm = null; handlingPlace = null;
        BirdLifeSignals.clear(bird);
    }
}
