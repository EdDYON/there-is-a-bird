package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.world.AvianForestClimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Open basins below sea level retain a natural sky instead of vanilla's underground black disc. */
@Mixin(LevelRenderer.class)
public abstract class AvianBasinSkyMixin {
    @Redirect(method="renderSky",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel$ClientLevelData;getHorizonHeight(Lnet/minecraft/world/level/LevelHeightAccessor;)D"),require=1)
    private double guaniao$openBasinHorizon(ClientLevel.ClientLevelData data,LevelHeightAccessor height){
        var mc=Minecraft.getInstance();var at=BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition());
        return mc.level!=null&&mc.level.hasChunkAt(at)&&mc.level.getBiome(at).is(AvianForestClimate.BIOME)?height.getMinBuildHeight()-16:data.getHorizonHeight(height);
    }
}
