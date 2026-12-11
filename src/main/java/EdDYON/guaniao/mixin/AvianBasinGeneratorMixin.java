package EdDYON.guaniao.mixin;

import EdDYON.guaniao.world.AvianBasinTerrain;
import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class AvianBasinGeneratorMixin {
    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;
    @Unique private void guaniao$bind(RandomState random){
        if(settings.is(NoiseGeneratorSettings.OVERWORLD)||settings.is(NoiseGeneratorSettings.LARGE_BIOMES)||settings.is(NoiseGeneratorSettings.AMPLIFIED))
            AvianBasinTerrain.bind(random,((NoiseBasedChunkGenerator)(Object)this).getBiomeSource());
    }
    @Inject(method="createNoiseChunk",at=@At("HEAD"),require=1)
    private void guaniao$chunk(ChunkAccess chunk,StructureManager manager,Blender blender,RandomState random,CallbackInfoReturnable<NoiseChunk> ci){guaniao$bind(random);}
    @Inject(method="iterateNoiseColumn",at=@At("HEAD"),require=1)
    private void guaniao$column(LevelHeightAccessor height,RandomState random,int x,int z,MutableObject<NoiseColumn> column,Predicate<BlockState> stop,CallbackInfoReturnable<OptionalInt> ci){guaniao$bind(random);}
}
