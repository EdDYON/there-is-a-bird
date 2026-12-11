package EdDYON.guaniao.client.entity.redstart;

import EdDYON.guaniao.client.entity.mutation.BirdMutationTextureFactory;
import EdDYON.guaniao.content.bird.redstart.RedstartDefinition;
import EdDYON.guaniao.content.bird.redstart.RedstartEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class RedstartModel extends GeoModel<RedstartEntity> {
    @Override public ResourceLocation getModelResource(RedstartEntity bird) { return RedstartDefinition.MODEL; }
    @Override public ResourceLocation getAnimationResource(RedstartEntity bird) { return RedstartDefinition.ANIMATION; }
    @Override public ResourceLocation getTextureResource(RedstartEntity bird) {
        return BirdMutationTextureFactory.textureFor(RedstartDefinition.TEXTURE, bird);
    }
    @Override public RenderType getRenderType(RedstartEntity bird, ResourceLocation texture) {
        return RenderType.entityCutout(texture);
    }
}
