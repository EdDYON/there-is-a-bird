package EdDYON.guaniao.mixin;

import EdDYON.guaniao.world.AvianForestClimate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiNoiseBiomeSourceParameterList.class)
public abstract class AvianForestClimateMixin {
    @Shadow @Final @Mutable private Climate.ParameterList<Holder<Biome>> parameters;
    @Unique private HolderGetter<Biome> guaniao$biomes;
    @Unique private boolean guaniao$overworld, guaniao$resolved;

    @Inject(method="<init>",at=@At("TAIL"),require=1)
    private void guaniao$forest(MultiNoiseBiomeSourceParameterList.Preset preset, HolderGetter<Biome> biomes, CallbackInfo ci) {
        guaniao$biomes=biomes;
        guaniao$overworld=preset == MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD;
    }

    @Inject(method="parameters",at=@At("HEAD"),require=1)
    private void guaniao$resolve(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Climate.ParameterList<Holder<Biome>>> ci) {
        if(!guaniao$resolved && guaniao$overworld){
            guaniao$resolved=true;
            guaniao$biomes.get(AvianForestClimate.BIOME).ifPresent(forest -> parameters=AvianForestClimate.insert(parameters,forest));
        }
    }
}
