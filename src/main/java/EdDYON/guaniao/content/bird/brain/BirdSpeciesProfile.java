package EdDYON.guaniao.content.bird.brain;

import EdDYON.guaniao.content.effect.QuietObservationEffect;

import EdDYON.guaniao.config.BirdConfigManager;
import EdDYON.guaniao.content.bird.command.BirdCommandMode;
import EdDYON.guaniao.content.bird.command.CommandableBird;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

public abstract class BirdSpeciesProfile {
    public double playerSenseRadius() {
        return 18.0D;
    }

    public Player findNearestRelevantPlayer(PathfinderMob bird) {
        return QuietObservationEffect.findNearestPlayer(bird, this.playerSenseRadius());
    }

    public float baseBoldness() {
        return 0.35F;
    }

    public float baseWariness() {
        return 0.65F;
    }

    public float baseActivity() {
        return 0.5F;
    }

    public float baseSociability() {
        return 0.45F;
    }

    public float baseFlightiness() {
        return 0.55F;
    }

    public float hungerGainPerTick(BirdSenses senses) {
        return senses.activeTime() ? 0.00018F : 0.00008F;
    }

    public float flightFatigueGainPerTick() {
        return 0.0015F;
    }

    public float restFatigueRecoveryPerTick(BirdSenses senses) {
        return senses.nearRoost() || senses.roostTime() ? 0.0022F : 0.0011F;
    }

    public float fearRiseRate() {
        return 0.08F;
    }

    public float fearFallRate() {
        return 0.018F;
    }

    public float computeComfort(BirdSenses senses) {
        float comfort = 0.35F;
        if (senses.nearWater()) {
            comfort += 0.18F;
        }
        if (senses.nearCover()) {
            comfort += 0.18F;
        }
        if (senses.nearRoost()) {
            comfort += 0.2F;
        }
        if (senses.hasNearbyThreat() && this.playerCountsAsRisk(senses.nearestPlayer())) {
            comfort -= 0.22F;
        }
        return this.clamp(comfort);
    }

    public float computeRisk(BirdBrain brain) {
        BirdSenses senses = brain.senses();
        BirdMotivation motivation = brain.motivation();
        BirdPersonality personality = brain.personality();
        float risk = 0.0F;

        Player player = senses.nearestPlayer();
        if (!BirdConfigManager.aprilFoolsMode() && this.playerCountsAsRisk(player)) {
            double radius = Math.max(1.0D, this.playerSenseRadius());
            float closeness = (float)(1.0D - Mth.clamp(QuietObservationEffect.perceivedDistance(player, senses.nearestPlayerDistance()) / radius, 0.0D, 1.0D));
            risk += closeness * 0.62F;
            if (senses.nearestPlayerSprinting()) {
                risk += 0.18F;
            }
            if (senses.temptingPlayerNearby()) {
                risk -= 0.16F;
            }
        }

        if (senses.nearCover()) {
            risk -= 0.08F;
        }

        risk += personality.wariness() * 0.22F;
        risk += personality.flightiness() * 0.18F;
        risk -= personality.boldness() * 0.22F;
        risk -= motivation.hunger() * 0.08F;
        risk += motivation.fear() * 0.24F;
        return this.clamp(risk);
    }

    /** Lets a species keep its threat and risk rules consistent. */
    protected boolean playerCountsAsRisk(Player player) {
        return player != null && player.isAlive() && !player.isSpectator();
    }

    public boolean wantsForage(BirdBrain brain) {
        return brain.senses().activeTime()
                && brain.motivation().hunger() > 0.45F
                && brain.computeRiskScore() < 0.55F;
    }

    public boolean wantsRoost(BirdBrain brain) {
        return brain.senses().roostTime()
                && (brain.motivation().roostNeed() > 0.35F || brain.motivation().fatigue() > 0.55F)
                && brain.computeRiskScore() < 0.7F;
    }

    public boolean wantsShortEscape(BirdBrain brain) {
        float risk = brain.computeRiskScore();
        return risk >= 0.58F && risk < 0.78F;
    }

    public boolean wantsLongEscape(BirdBrain brain) {
        return brain.computeRiskScore() >= 0.78F;
    }

    public boolean wantsMigrate(BirdBrain brain) {
        if (!BirdConfigManager.migrationEnabled()) {
            return false;
        }
        PathfinderMob bird = brain.bird();
        if (bird instanceof TamableAnimal tamable && tamable.isTame()) {
            return false;
        }
        if (bird instanceof CommandableBird commandable && commandable.getBirdCommandMode() != BirdCommandMode.FREE) {
            return false;
        }
        BirdSenses senses = brain.senses();
        if (!senses.roostTime() || brain.motivation().fatigue() > 0.3F || brain.computeRiskScore() >= 0.4F) {
            return false;
        }
        // Migration runs on a real schedule (migrationIntervalTicks) rather than a flat
        // 1/200 per-tick dice roll, and stays armed across ticks so a long migration state
        // machine can actually play out. 0 arms the first interval without migrating.
        long now = bird.level().getGameTime();
        long next = brain.nextMigrationTick();
        int interval = Math.max(1, BirdConfigManager.migrationIntervalTicks());
        int jitter = Math.max(1, interval / 4);
        if (next <= 0L) {
            brain.setNextMigrationTick(now + interval + bird.getRandom().nextInt(jitter + 1));
            return false;
        }
        if (now < next) {
            return false;
        }
        brain.setNextMigrationTick(now + interval + bird.getRandom().nextInt(jitter));
        return true;
    }

    public abstract boolean isActiveTime(BirdSenses senses);

    public abstract boolean isRoostTime(BirdSenses senses);

    public abstract boolean isPreferredPrey(LivingEntity entity);

    public boolean isTemptingPlayer(Player player) {
        return false;
    }

    public boolean isTemptingPlayer(PathfinderMob bird, Player player) {
        return this.isTemptingPlayer(player);
    }

    public LivingEntity findNearestPrey(PathfinderMob bird) {
        return null;
    }

    public boolean isNearWater(PathfinderMob bird) {
        return false;
    }

    public boolean isWaterEdge(PathfinderMob bird) {
        return false;
    }

    public boolean isNearCover(PathfinderMob bird) {
        return false;
    }

    public boolean isNearRoost(PathfinderMob bird) {
        return false;
    }

    public int habitatScanCost() {
        return 0;
    }

    public BirdHabitatSnapshot scanHabitat(PathfinderMob bird) {
        return new BirdHabitatSnapshot(
                this.isNearWater(bird),
                this.isWaterEdge(bird),
                this.isNearCover(bird),
                this.isNearRoost(bird));
    }

    protected float clamp(float value) {
        return Mth.clamp(value, 0.0F, 1.0F);
    }
}
