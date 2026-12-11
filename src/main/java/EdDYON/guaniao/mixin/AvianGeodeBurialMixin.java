package EdDYON.guaniao.mixin;

import EdDYON.guaniao.world.AvianBasinTerrain;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both the basin biome and adjacent native biomes may request the same vanilla geode. */
@Mixin(GeodeFeature.class)
public class AvianGeodeBurialMixin {
    @Inject(method="place",at=@At("HEAD"),cancellable=true,require=1)
    private void guaniao$buriedGeodes(FeaturePlaceContext<GeodeConfiguration> context,CallbackInfoReturnable<Boolean> cir){
        if(!(context.level() instanceof WorldGenRegion))return;
        var pos=context.origin();var column=AvianBasinTerrain.column(context.level().getLevel(),pos.getX(),pos.getZ());
        if(column.shape()!=null&&pos.getY()+12>column.height())cir.setReturnValue(false);
    }
}
