package EdDYON.guaniao.client.entity.columbid;

import EdDYON.guaniao.content.bird.columbid.SpottedDoveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import EdDYON.guaniao.client.entity.BirdHeadTrackingRenderer;

public class SpottedDoveRenderer extends BirdHeadTrackingRenderer<SpottedDoveEntity> {
    public SpottedDoveRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new ColumbidModel<>());
        this.shadowRadius = 0.14F;
    }

    @Override
    public void preRender(PoseStack poseStack, SpottedDoveEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        this.withScale(animatable.getModelRenderScale());
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(PoseStack pose, SpottedDoveEntity bird, GeoBone bone, RenderType type,
            MultiBufferSource source, VertexConsumer buffer, boolean reRender, float partial, int light,
            int overlay, float red, float green, float blue, float alpha) {
        if (bird.hasCourtshipFootPose() && (bone.getName().equals("Leg_Left") || bone.getName().equals("Leg_Right"))) {
            float rootY = getGeoModel().getBone("Root").orElseThrow().getPosY();
            GeoBone all = getGeoModel().getBone("all").orElseThrow();
            pose.pushPose();
            // The body keeps its authored bob. Feet stay supported while the slim legs extend into the body.
            pose.translate(0, -rootY / 16.0D, 0);
            pose.scale(1 / all.getScaleX(), 1 + Math.max(0, rootY) / 2.19342F, 1 / all.getScaleZ());
            super.renderRecursively(pose, bird, bone, type, source, buffer, reRender, partial,
                    light, overlay, red, green, blue, alpha);
            pose.popPose();
            return;
        }
        super.renderRecursively(pose, bird, bone, type, source, buffer, reRender, partial,
                light, overlay, red, green, blue, alpha);
    }
}
