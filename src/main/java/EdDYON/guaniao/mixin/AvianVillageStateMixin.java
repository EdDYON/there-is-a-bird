package EdDYON.guaniao.mixin;

import EdDYON.guaniao.world.AvianBasinTerrain;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class AvianVillageStateMixin {
    @Inject(method="createForNormal",at=@At("HEAD"),require=1)
    private static void guaniao$bindVillage(RandomState random,long seed,BiomeSource source,HolderLookup<StructureSet> structures,CallbackInfoReturnable<ChunkGeneratorStructureState> ci){
        AvianBasinTerrain.bindVillage(seed,random,source);
    }
}
