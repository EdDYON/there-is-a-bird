package EdDYON.guaniao.content.bird.species;

import EdDYON.guaniao.content.bird.BirdActivitySchedule;
import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.brain.BirdBrain;
import EdDYON.guaniao.content.bird.brain.BirdSenses;
import EdDYON.guaniao.content.bird.brain.BirdSpeciesProfile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;

/** Resident seed eater of open lowlands; shared habitat scans remain budgeted by BirdBrain. */
public final class JavaSparrowProfile extends BirdSpeciesProfile {
    public static final JavaSparrowProfile INSTANCE = new JavaSparrowProfile();
    private JavaSparrowProfile() { }

    @Override public float baseBoldness() { return 0.40F; }
    @Override public float baseWariness() { return 0.54F; }
    @Override public float baseActivity() { return 0.62F; }
    @Override public float baseSociability() { return 0.86F; }
    @Override public float baseFlightiness() { return 0.52F; }
    @Override public boolean isActiveTime(BirdSenses senses) {
        return BirdActivitySchedule.DIURNAL.isActiveTime(senses.dayTime());
    }
    @Override public boolean isRoostTime(BirdSenses senses) { return !isActiveTime(senses); }
    @Override public boolean isPreferredPrey(LivingEntity entity) { return false; }
    @Override public boolean wantsMigrate(BirdBrain brain) { return false; }
    @Override public boolean isTemptingPlayer(Player player) {
        return BirdFoodSafety.matchesClean(BirdTags.JAVA_SPARROW_FOODS, player.getMainHandItem())
                || BirdFoodSafety.matchesClean(BirdTags.JAVA_SPARROW_FOODS, player.getOffhandItem());
    }
    @Override public boolean isNearCover(PathfinderMob bird) { return SparrowProfile.INSTANCE.isNearCover(bird); }
    @Override public boolean isNearRoost(PathfinderMob bird) { return SparrowProfile.INSTANCE.isNearRoost(bird); }
    @Override public int habitatScanCost() { return 3; }
    @Override public float computeComfort(BirdSenses senses) { return SparrowProfile.INSTANCE.computeComfort(senses); }
    @Override public boolean wantsForage(BirdBrain brain) { return SparrowProfile.INSTANCE.wantsForage(brain); }
}
