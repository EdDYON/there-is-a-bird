package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.AvianAltarBlock;
import EdDYON.guaniao.content.figurine.AvianAltarBlockEntity;
import EdDYON.guaniao.registry.GuaniaoBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;

/** The baked stone mesh turns in sixteenth turns, without coplanar overlays. */
public final class AvianAltarRenderer implements BlockEntityRenderer<AvianAltarBlockEntity> {
    public AvianAltarRenderer(BlockEntityRendererProvider.Context context){}
    @Override public void render(AvianAltarBlockEntity altar,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=altar.getBlockState();var north=GuaniaoBlocks.AVIAN_ALTAR.get().defaultBlockState();
        var dispatcher=Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YN.rotationDegrees(AvianAltarBlock.step(state)*22.5F));pose.translate(-.5,0,-.5);
        dispatcher.getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.solid()),north,dispatcher.getBlockModel(north),
                1,1,1,state.getValue(AvianAltarBlock.LIT)?LightTexture.pack(10,LightTexture.sky(light)):light,overlay);
        pose.popPose();
    }
}
