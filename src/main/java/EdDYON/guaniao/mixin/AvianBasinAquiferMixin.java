package EdDYON.guaniao.mixin;
import EdDYON.guaniao.world.AvianBasinTerrain;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(NoiseChunk.class)
public abstract class AvianBasinAquiferMixin {
    @Redirect(method="<init>",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/Aquifer;create(Lnet/minecraft/world/level/levelgen/NoiseChunk;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/levelgen/NoiseRouter;Lnet/minecraft/world/level/levelgen/PositionalRandomFactory;IILnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;)Lnet/minecraft/world/level/levelgen/Aquifer;"),require=1)
    private Aquifer guaniao$dryBowl(NoiseChunk chunk,ChunkPos pos,NoiseRouter router,PositionalRandomFactory factory,int minY,int height,Aquifer.FluidPicker fluid,
            int count,RandomState random,int x,int z,NoiseSettings noise,DensityFunctions.BeardifierOrMarker beard,NoiseGeneratorSettings settings,Aquifer.FluidPicker picker,Blender blender){
        return guaniao$wrap(Aquifer.create(chunk,pos,router,factory,minY,height,fluid),random);
    }
    @Redirect(method="<init>",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/Aquifer;createDisabled(Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;)Lnet/minecraft/world/level/levelgen/Aquifer;"),require=1)
    private Aquifer guaniao$dryDisabled(Aquifer.FluidPicker fluid,
            int count,RandomState random,int x,int z,NoiseSettings noise,DensityFunctions.BeardifierOrMarker beard,NoiseGeneratorSettings settings,Aquifer.FluidPicker picker,Blender blender){
        return guaniao$wrap(Aquifer.createDisabled(fluid),random);
    }
    @Unique private static Aquifer guaniao$wrap(Aquifer original,RandomState random){
        var context=AvianBasinTerrain.context(random);return context==null?original:AvianBasinTerrain.aquifer(original,context);
    }
}
