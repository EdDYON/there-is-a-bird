package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class AvianSculptureRenderer implements BlockEntityRenderer<AvianSculptureBlockEntity> {
    public AvianSculptureRenderer(BlockEntityRendererProvider.Context context){}
    @Override public int getViewDistance(){return 512;}
    @Override public boolean shouldRenderOffScreen(AvianSculptureBlockEntity sculpture){return true;}
    @Override public void render(AvianSculptureBlockEntity sculpture,float partialTick,PoseStack matrices,MultiBufferSource buffers,int light,int overlay){
        AvianSculptureVisuals.render(sculpture,matrices,buffers,light,overlay);
    }
}
