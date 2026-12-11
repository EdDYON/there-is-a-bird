package EdDYON.guaniao.content.bird.species;

import EdDYON.guaniao.content.bird.BirdActivitySchedule;
import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdTags;
import EdDYON.guaniao.content.bird.brain.BirdBrain;
import EdDYON.guaniao.content.bird.brain.BirdHabitatSnapshot;
import EdDYON.guaniao.content.bird.brain.BirdSenses;
import EdDYON.guaniao.content.bird.brain.BirdSpeciesProfile;
import EdDYON.guaniao.content.bird.redstart.RedstartEntity;
import EdDYON.guaniao.content.bird.redstart.RedstartHabitat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;

public final class RedstartProfile extends BirdSpeciesProfile {
    public static final RedstartProfile INSTANCE = new RedstartProfile();
    private RedstartProfile() { }
    @Override public float baseBoldness() { return 0.42F; }
    @Override public float baseWariness() { return 0.53F; }
    @Override public float baseActivity() { return 0.67F; }
    @Override public float baseSociability() { return 0.16F; }
    @Override public float baseFlightiness() { return 0.54F; }
    @Override public boolean isActiveTime(BirdSenses senses) { return BirdActivitySchedule.DIURNAL.isActiveTime(senses.dayTime()); }
    @Override public boolean isRoostTime(BirdSenses senses) { return !isActiveTime(senses); }
    @Override public boolean wantsMigrate(BirdBrain brain) { return false; }
    @Override public boolean isPreferredPrey(LivingEntity entity) { return false; }
    @Override public Player findNearestRelevantPlayer(PathfinderMob bird) {
        return ((RedstartEntity)bird).findNearestThreatPlayer(playerSenseRadius());
    }
    @Override public boolean isTemptingPlayer(Player player) {
        return BirdFoodSafety.matchesClean(BirdTags.PLUMBEOUS_WATER_REDSTART_FOODS, player.getMainHandItem())
                || BirdFoodSafety.matchesClean(BirdTags.PLUMBEOUS_WATER_REDSTART_FOODS, player.getOffhandItem());
    }
    @Override public int habitatScanCost() { return 4; }
    @Override public BirdHabitatSnapshot scanHabitat(PathfinderMob bird) {
        BlockPos water = RedstartHabitat.findWater(bird.level(), bird.blockPosition());
        if (bird instanceof RedstartEntity redstart) redstart.noteShoreWater(water);
        boolean cover = SparrowProfile.INSTANCE.isNearCover(bird);
        return new BirdHabitatSnapshot(water != null, water != null && bird.onGround(), cover,
                cover || RedstartHabitat.rock(bird.getBlockStateOn()));
    }
}
