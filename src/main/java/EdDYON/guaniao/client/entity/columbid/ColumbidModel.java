package EdDYON.guaniao.client.entity.columbid;

import EdDYON.guaniao.client.entity.mutation.BirdMutationTextureFactory;
import EdDYON.guaniao.content.bird.columbid.AbstractColumbidEntity;
import EdDYON.guaniao.content.bird.columbid.ColumbidDefinition;
import EdDYON.guaniao.content.bird.columbid.SpottedDoveEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class ColumbidModel<T extends AbstractColumbidEntity> extends GeoModel<T> {
    // GeckoLib caches mutable baked bones by resource ID. Keep the new scaled
    // display rig separate from the pigeon's renderer and animation snapshots.
    private static final ResourceLocation SPOTTED_DOVE_MODEL = new ResourceLocation("guaniao", "geo/spotted_dove.geo.json");
    private static final ResourceLocation SPOTTED_DOVE_ANIMATION = new ResourceLocation("guaniao", "animations/spotted_dove.animation.json");

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return animatable instanceof SpottedDoveEntity ? SPOTTED_DOVE_MODEL : ColumbidDefinition.MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return BirdMutationTextureFactory.textureFor(animatable.getTextureResource(), animatable);
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return animatable instanceof SpottedDoveEntity ? SPOTTED_DOVE_ANIMATION : ColumbidDefinition.ANIMATION;
    }
}
