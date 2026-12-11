package EdDYON.guaniao.client.entity.cassowary;

import EdDYON.guaniao.content.bird.cassowary.CassowaryEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import EdDYON.guaniao.client.entity.BirdGroundLandingPose;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class CassowaryRenderer extends GeoEntityRenderer<CassowaryEntity> {
    private final BirdGroundLandingPose groundLandings = new BirdGroundLandingPose();
    public CassowaryRenderer(EntityRendererProvider.Context context) {
        super(context, new CassowaryModel());
        this.shadowRadius = 0.493F;
    }

    @Override
    public void preRender(PoseStack poseStack, CassowaryEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.withScale(animatable.getModelRenderScale());
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(PoseStack pose, CassowaryEntity bird, GeoBone bone, RenderType type,
            MultiBufferSource source, VertexConsumer vertices, boolean reRender, float partial,
            int light, int overlay, float r, float g, float b, float a) {
        float y = bone.getPosY(), drop = groundLandings.drop(bird, bone, partial);
        if (drop > 0) bone.setPosY(y - drop * 16 / Math.max(.01F, this.scaleHeight));
        try {
            if (bone.getParent() == null) groundLandings.renderRoot(pose, bird, bone, partial, this.entityRenderTranslations, reRender,
                    () -> super.renderRecursively(pose, bird, bone, type, source, vertices, reRender, partial, light, overlay, r, g, b, a),
                    measure -> this.renderRecursively(pose, bird, bone, type, ignored -> measure, measure, true, partial, light, overlay, r, g, b, a));
            else super.renderRecursively(pose, bird, bone, type, source, vertices, reRender, partial, light, overlay, r, g, b, a);
        }
        finally { if (drop > 0) bone.setPosY(y); }
    }
}
