package EdDYON.guaniao.content.bird.nightheron;

import EdDYON.guaniao.content.bird.BirdNaturalBehavior;

import java.util.EnumSet;
import EdDYON.guaniao.content.bird.nightheron.NightHeronBehaviorState;
import EdDYON.guaniao.content.bird.nightheron.NightHeronEntity;
import EdDYON.guaniao.content.bird.nightheron.NightHeronFlightController;
import EdDYON.guaniao.content.bird.nightheron.NightHeronLandingSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import EdDYON.guaniao.content.bird.flight.BirdSoaringCourse;

public class NightHeronAmbientFlightGoal
extends Goal {
    private final NightHeronEntity nightHeron;
    private BlockPos landingTarget;
    private Vec3 flightDirection = Vec3.ZERO;
    private FlightKind flightKind = FlightKind.LOCAL;
    private int remainingTicks;
    private int totalTicks, nextLandingSearchTick;
    private boolean preparingLanding;
    private final BirdSoaringCourse soaringCourse = new BirdSoaringCourse();

    public NightHeronAmbientFlightGoal(NightHeronEntity nightHeron) {
        this.nightHeron = nightHeron;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
    }

    public boolean canUse() {
        if (this.nightHeron.isTame()) return false;
        if (!BirdNaturalBehavior.readyToDepart(this.nightHeron, null)) return false;
        int chance;
        if (!this.nightHeron.onGround() || this.nightHeron.getTarget() != null || this.nightHeron.hasExternalFright()) {
            return false;
        }
        int n = chance = this.nightHeron.isActiveTime() ? 120 : 900;
        if (this.nightHeron.getRandom().nextInt(chance) != 0) {
            return false;
        }
        this.flightKind = this.chooseFlightKind();
        int minRadius = this.flightKind == FlightKind.SOARING ? 42 : 10;
        int maxRadius = this.flightKind == FlightKind.SOARING ? 108 : 44;
        this.landingTarget = NightHeronLandingSelector.findTransitLanding(this.nightHeron, minRadius, maxRadius);
        return this.landingTarget != null;
    }

    public boolean canContinueToUse() {
        if (this.nightHeron.isTame()) return false;
        return this.nightHeron.isControlledFlightActive() && (this.remainingTicks > 0 || !this.nightHeron.onGround()) && this.landingTarget != null && !this.nightHeron.hasExternalFright();
    }

    public void start() {
        this.remainingTicks = this.flightKind == FlightKind.SOARING ? this.randomBetween(480, 760) : this.randomBetween(100, 220);
        this.totalTicks = this.remainingTicks;
        this.preparingLanding = false;
        this.nextLandingSearchTick = 0;
        this.flightDirection = NightHeronLandingSelector.directionTo(this.landingTarget, this.nightHeron);
        this.soaringCourse.reset(this.flightDirection, this.nightHeron.getRandom());
        NightHeronFlightController.takeOff(this.nightHeron, this.flightDirection, 0.56, 0.82);
    }

    public void stop() {
        this.remainingTicks = 0;
        this.preparingLanding = false;
        this.landingTarget = null;
        this.flightDirection = Vec3.ZERO;
        this.nightHeron.getNavigation().stop();
        this.nightHeron.settleInterruptedFlight(NightHeronBehaviorState.IDLE);
    }

    public void tick() {
        --this.remainingTicks;
        this.nightHeron.getNavigation().stop();
        if (this.nightHeron.onGround() && this.nightHeron.isTakeoffFlapping()) return;
        if (this.flightKind == FlightKind.SOARING
                && this.remainingTicks <= Math.max(200, this.totalTicks / 3)
                && (!this.preparingLanding || !NightHeronLandingSelector.isSafeLanding(this.nightHeron.level(), this.landingTarget))
                && this.nightHeron.tickCount >= this.nextLandingSearchTick) {
            int radius = (int)Math.max(24, Math.min(52, this.nightHeron.heightAboveSurface() * 1.8));
            BlockPos nearby = NightHeronLandingSelector.findApproachLanding(this.nightHeron,
                    this.nightHeron.getDeltaMovement(), radius, radius + 24);
            this.nextLandingSearchTick = this.nightHeron.tickCount + 30;
            if (nearby != null) {
                this.landingTarget = nearby;
                this.preparingLanding = true;
                this.nightHeron.clearLandingApproach();
            }
        }
        if (this.preparingLanding && NightHeronLandingSelector.isSafeLanding(this.nightHeron.level(), this.landingTarget)
                || this.flightKind != FlightKind.SOARING
                && NightHeronFlightController.shouldBeginLandingApproach(this.nightHeron, this.landingTarget, this.remainingTicks, 14)) {
            if (NightHeronFlightController.tickLandingApproach(this.nightHeron, this.landingTarget)) {
                this.remainingTicks = 0;
            }
            return;
        }
        if (this.flightKind == FlightKind.SOARING) {
            this.flightDirection = this.soaringCourse.next(this.nightHeron);
            NightHeronFlightController.tickSoaringFlight(this.nightHeron, this.flightDirection);
        } else {
            this.flightDirection = NightHeronLandingSelector.directionTo(this.landingTarget, this.nightHeron);
            NightHeronFlightController.tickLocalFlight(this.nightHeron, this.flightDirection);
        }
    }

    private FlightKind chooseFlightKind() {
        if (this.nightHeron.isActiveTime() && this.nightHeron.getRandom().nextInt(4) == 0) {
            return FlightKind.SOARING;
        }
        return FlightKind.LOCAL;
    }

    private int randomBetween(int min, int max) {
        return min + this.nightHeron.getRandom().nextInt(max - min + 1);
    }

    private static enum FlightKind {
        LOCAL,
        SOARING;

    }
}
