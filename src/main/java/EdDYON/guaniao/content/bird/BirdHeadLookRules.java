package EdDYON.guaniao.content.bird;

import EdDYON.guaniao.content.bird.budgerigar.BudgerigarEntity;
import EdDYON.guaniao.content.bird.columbid.AbstractColumbidEntity;
import EdDYON.guaniao.content.bird.crow.CrowEntity;
import EdDYON.guaniao.content.bird.flight.BirdFlightAware;
import EdDYON.guaniao.content.bird.hummingbird.HummingbirdEntity;
import EdDYON.guaniao.content.bird.javasparrow.JavaSparrowEntity;
import EdDYON.guaniao.content.bird.redstart.RedstartEntity;
import EdDYON.guaniao.content.bird.kestrel.KestrelEntity;
import EdDYON.guaniao.content.bird.kingfisher.KingfisherEntity;
import EdDYON.guaniao.content.bird.kiwi.KiwiEntity;
import EdDYON.guaniao.content.bird.myna.MynaActionState;
import EdDYON.guaniao.content.bird.myna.MynaEntity;
import EdDYON.guaniao.content.bird.nightheron.NightHeronEntity;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.bird.seagull.SeagullEntity;
import EdDYON.guaniao.content.bird.umbrellacockatoo.UmbrellaCockatooEntity;
import EdDYON.guaniao.content.bird.woodcock.WoodcockEntity;
import net.minecraft.world.entity.Mob;

/** Shared behavior gate; head watching never takes ownership of flight or feeding poses. */
public final class BirdHeadLookRules {
    private BirdHeadLookRules() { }

    public static boolean canTrack(Mob bird) {
        if (BirdLifeSignals.phase(bird) != BirdLifeSignals.Phase.NONE) return false;
        if (!bird.isAlive() || bird.isRemoved() || bird.isPassenger() || bird.isVehicle()
                || bird.isInWaterOrBubble() || bird.isOnFire() || bird.hurtTime > 0 || bird.getTarget() != null)
            return false;
        if (bird instanceof BirdFlightAware flying && flying.isBirdFlightActive()) return false;
        if (bird instanceof BirdSleepWakeable sleeping && sleeping.isBirdSleeping()) return false;
        if (bird instanceof JavaSparrowEntity javaSparrow && javaSparrow.isEating()) return false;
        if (bird instanceof RedstartEntity redstart && redstart.isActionPoseActive()) return false;
        if (bird instanceof MynaEntity myna && myna.getActionState() != MynaActionState.NONE) return false;
        if (bird instanceof UmbrellaCockatooEntity cockatoo && cockatoo.isSpecialPerformanceActive()) return false;
        // Woodcock owns feeding/stillness states in addition to its sparrow superclass state.
        if (bird instanceof WoodcockEntity woodcock) return !woodcock.isSpontaneouslyStill()
                && switch (woodcock.getWoodcockBehaviorState()) {
                    case IDLE, NORMAL_WALK, ALERT, SEEK_COVER -> true;
                    default -> false;
                };

        if (bird instanceof SparrowEntity sparrow) return switch (sparrow.getBehaviorState()) {
            case IDLE, LOOK_AROUND, ALERT, PERCHING, FOLLOWING_OWNER -> true;
            default -> false;
        };
        if (bird instanceof BudgerigarEntity parrot) return switch (parrot.getBehaviorState()) {
            case IDLE, CURIOUS, WALKING, ALERT, FOLLOWING, PERCHING, SENTINEL -> true;
            default -> false;
        };
        if (bird instanceof AbstractColumbidEntity dove) return switch (dove.getBehaviorState()) {
            case IDLE, CURIOUS, WALKING, ALERT, FOLLOWING_OWNER, PAIR_FOLLOWING -> true;
            default -> false;
        };
        if (bird instanceof CrowEntity crow) return switch (crow.getBehaviorState()) {
            case IDLE, WALKING, WATCHING, ALERT, FOLLOWING_OWNER -> true;
            default -> false;
        };
        if (bird instanceof SeagullEntity gull) return !gull.isEating();
        if (bird instanceof NightHeronEntity heron) return switch (heron.getBehaviorState()) {
            case IDLE, REST_STAND, LOOK_AROUND, MICRO_STROLL, WATER_EDGE_WAIT, ALERT_FREEZE, SOCIAL_SPACING -> true;
            default -> false;
        };
        if (bird instanceof KiwiEntity kiwi) return switch (kiwi.getBehaviorState()) {
            case AWAKE, RETURNING_HOME -> true;
            default -> false;
        };
        if (bird instanceof KestrelEntity kestrel) return switch (kestrel.getKestrelBehaviorState()) {
            case PERCHED, STAY -> true;
            default -> false;
        };
        if (bird instanceof KingfisherEntity kingfisher)
            return kingfisher.getActivity() == KingfisherEntity.Activity.OBSERVE;
        if (bird instanceof HummingbirdEntity hummingbird)
            return hummingbird.activity() == HummingbirdEntity.Activity.PERCH;
        // Cassowaries and ostriches already own their head/neck gaze composition.
        return false;
    }
}
