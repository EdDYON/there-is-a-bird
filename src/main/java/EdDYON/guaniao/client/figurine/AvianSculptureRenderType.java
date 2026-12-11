package EdDYON.guaniao.client.figurine;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;

/** Block-atlas materials need mipmaps even when drawn through the entity shader. */
final class AvianSculptureRenderType extends RenderType {
    static final RenderType STONE=create("guaniao_sculpture_stone",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,262144,true,false,
            CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                    .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS,false,true))
                    .setTransparencyState(NO_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(true));
    private AvianSculptureRenderType(){super("guaniao_sculpture_internal",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
}
