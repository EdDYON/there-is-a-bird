package EdDYON.guaniao.world;

import com.mojang.serialization.Codec;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;

/** Wild berries remain in the forest; village berries grow in the tended orchards. */
public final class BlueberryPatchFeature extends RandomPatchFeature {
    public BlueberryPatchFeature(Codec<RandomPatchConfiguration> codec){super(codec);}
    @Override public boolean place(FeaturePlaceContext<RandomPatchConfiguration> placement){
        var origin=placement.origin();var random=placement.level().getLevel().getChunkSource().randomState();
        var terrain=AvianBasinTerrain.context(random);var shape=AvianBasinShape.sample(random.sampler(),origin.getX(),origin.getZ());
        if(terrain!=null&&shape!=null&&terrain.hasVillage(shape.basin())){
            var village=terrain.village(shape.basin());
            if(Math.hypot(origin.getX()-village.x(),origin.getZ()-village.z())<260)return false;
        }
        return super.place(placement);
    }
}
