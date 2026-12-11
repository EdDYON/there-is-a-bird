package EdDYON.guaniao.mixin;

import EdDYON.guaniao.world.AvianForestClimate;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiNoiseBiomeSource.class)
public abstract class AvianForestBiomeSourceMixin {
    @Shadow private Climate.ParameterList<Holder<Biome>> parameters(){throw new AssertionError("Mixin shadow");}
    @Inject(method="getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",at=@At("HEAD"),cancellable=true,require=1)
    private void guaniao$largeWoodland(int x,int y,int z,Climate.Sampler sampler,CallbackInfoReturnable<Holder<Biome>> ci){
        Holder<Biome> mapped=AvianForestClimate.sample(parameters(),x,y,z,sampler);
        if(mapped!=null)ci.setReturnValue(mapped);
    }
}
