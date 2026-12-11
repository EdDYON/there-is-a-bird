package EdDYON.guaniao.client.figurine;
import EdDYON.guaniao.content.figurine.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
public final class AvianHarmonyRenderer implements BlockEntityRenderer<AvianHarmonyBlockEntity>{
    public AvianHarmonyRenderer(BlockEntityRendererProvider.Context context){}
    @Override public int getViewDistance(){return 192;}
    @Override public boolean shouldRenderOffScreen(AvianHarmonyBlockEntity sculpture){return false;}
    @Override public void render(AvianHarmonyBlockEntity sculpture,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
        stack.pushPose();stack.translate(.5,0,.5);stack.mulPose(Axis.YP.rotationDegrees(180-sculpture.getBlockState().getValue(AvianHarmonyBlock.FACING).toYRot()));
        stack.scale(AvianHarmonyBlock.MONUMENT_SCALE,AvianHarmonyBlock.MONUMENT_SCALE,AvianHarmonyBlock.MONUMENT_SCALE);
        AvianHarmonyVisuals.renderStatic(sculpture,sculpture.getBlockState().getValue(AvianHarmonyBlock.POSE),stack,buffers,sculpture.getLevel()==null?light:net.minecraft.client.renderer.LevelRenderer.getLightColor(sculpture.getLevel(),sculpture.getBlockPos().above(2)),overlay);stack.popPose();
    }
}
