package EdDYON.guaniao.client.entity.javasparrow;

import EdDYON.guaniao.client.entity.mutation.BirdMutationTextureFactory;
import EdDYON.guaniao.content.bird.javasparrow.JavaSparrowDefinition;
import EdDYON.guaniao.content.bird.javasparrow.JavaSparrowEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class JavaSparrowModel extends GeoModel<JavaSparrowEntity> {
    @Override public ResourceLocation getModelResource(JavaSparrowEntity bird) { return JavaSparrowDefinition.MODEL; }
    @Override public ResourceLocation getTextureResource(JavaSparrowEntity bird) {
        return BirdMutationTextureFactory.textureFor(JavaSparrowDefinition.texture(bird.getVariant()), bird);
    }
    @Override public ResourceLocation getAnimationResource(JavaSparrowEntity bird) { return JavaSparrowDefinition.ANIMATION; }
    @Override public RenderType getRenderType(JavaSparrowEntity bird, ResourceLocation texture) {
        // The authored legs and toes have coincident front/back faces with different UVs.
        // Cull the back-facing surface so the two sides cannot fight for the same depth.
        return RenderType.entityCutout(texture);
    }
}
