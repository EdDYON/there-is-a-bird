package EdDYON.guaniao.client.entity.seagull;

import EdDYON.guaniao.content.bird.seagull.SeagullEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import EdDYON.guaniao.client.entity.BirdHeadTrackingRenderer;

public class SeagullRenderer extends BirdHeadTrackingRenderer<SeagullEntity> {
    public SeagullRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, (GeoModel)new SeagullModel());
        this.addRenderLayer(new SeagullHeldFoodLayer(this));
        this.shadowRadius = 0.20F;
    }

    @Override
    public void preRender(PoseStack poseStack, SeagullEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        this.withScale(animatable.getModelRenderScale());
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
