package EdDYON.guaniao.client.entity.javasparrow;

import EdDYON.guaniao.content.bird.javasparrow.JavaSparrowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import EdDYON.guaniao.client.entity.BirdHeadTrackingRenderer;

public final class JavaSparrowRenderer extends BirdHeadTrackingRenderer<JavaSparrowEntity> {
    public JavaSparrowRenderer(EntityRendererProvider.Context context) {
        super(context, new JavaSparrowModel());
        this.shadowRadius = 0.10F;
    }
    @Override public void preRender(PoseStack pose, JavaSparrowEntity bird, BakedGeoModel model,
            MultiBufferSource source, VertexConsumer buffer, boolean reRender, float partial, int light,
            int overlay, float red, float green, float blue, float alpha) {
        float scale = bird.getModelRenderScale();
        this.withScale(scale);
        // Authored resting feet are 1.4145 model pixels below the origin.
        if (!reRender) pose.translate(0, 1.4145F / 16.0F * scale, 0);
        super.preRender(pose, bird, model, source, buffer, reRender, partial, light, overlay, red, green, blue, alpha);
    }
}
