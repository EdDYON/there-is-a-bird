package EdDYON.guaniao.client.entity.redstart;

import EdDYON.guaniao.client.entity.BirdHeadTrackingRenderer;
import EdDYON.guaniao.content.bird.redstart.RedstartEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;

public final class RedstartRenderer extends BirdHeadTrackingRenderer<RedstartEntity> {
    public RedstartRenderer(EntityRendererProvider.Context context) {
        super(context, new RedstartModel());
        this.shadowRadius = 0.12F;
    }
    @Override public void preRender(PoseStack pose, RedstartEntity bird, BakedGeoModel model,
            MultiBufferSource source, VertexConsumer buffer, boolean reRender, float partial, int light,
            int overlay, float red, float green, float blue, float alpha) {
        this.withScale(bird.getModelRenderScale());
        // The standing feet are 0.198 model pixels above the authored origin.
        if (!reRender) pose.translate(0, -0.198D / 16.0D * bird.getModelRenderScale(), 0);
        super.preRender(pose, bird, model, source, buffer, reRender, partial, light, overlay, red, green, blue, alpha);
    }
}
