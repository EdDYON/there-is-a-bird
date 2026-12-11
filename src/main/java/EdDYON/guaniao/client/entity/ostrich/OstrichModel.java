package EdDYON.guaniao.client.entity.ostrich;

import EdDYON.guaniao.client.entity.mutation.BirdMutationTextureFactory;
import EdDYON.guaniao.content.bird.ostrich.OstrichDefinition;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class OstrichModel extends GeoModel<OstrichEntity> {
    @Override
    public void setCustomAnimations(OstrichEntity bird, long instanceId,
                                    AnimationState<OstrichEntity> animationState) {
        super.setCustomAnimations(bird, instanceId, animationState);
        if (bird.isGuidePreviewActive() || bird.getActivity() != OstrichEntity.Activity.IDLE
                || bird.isInWaterOrBubble() || bird.isOnFire() || bird.hurtTime > 0) return;
        float partialTick = animationState.getPartialTick();
        float weight = bird.getClientGazeWeight(partialTick);
        if (weight <= 0.001F) return;

        // GeckoLib's bone axes use the opposite head angles to Minecraft's LookControl.
        float yaw = -bird.getClientGazeYaw(partialTick);
        float pitch = -bird.getClientGazePitch(partialTick);
        // Blend out the authored idle scan while watching a target; adding both
        // rotations would turn the head past the neck's comfortable range.
        this.getBone("head").ifPresent(head -> {
            head.setRotX(Mth.lerp(weight, head.getRotX(), pitch * 0.7F * Mth.DEG_TO_RAD));
            head.setRotY(Mth.lerp(weight, head.getRotY(), yaw * 0.75F * Mth.DEG_TO_RAD));
        });
        this.getBone("NeckAll").ifPresent(neck -> {
            neck.setRotX(neck.getRotX() + pitch * 0.3F * weight * Mth.DEG_TO_RAD);
            neck.setRotY(neck.getRotY() + yaw * 0.25F * weight * Mth.DEG_TO_RAD);
        });
    }

    @Override
    public ResourceLocation getModelResource(OstrichEntity animatable) {
        return OstrichDefinition.MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(OstrichEntity animatable) {
        return BirdMutationTextureFactory.textureFor(OstrichDefinition.TEXTURE, animatable);
    }

    @Override
    public ResourceLocation getAnimationResource(OstrichEntity animatable) {
        return OstrichDefinition.ANIMATION;
    }
}
