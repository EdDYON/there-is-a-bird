package EdDYON.guaniao.client.figurine;
import EdDYON.guaniao.content.figurine.AvianHarmonyItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.*;
public final class AvianHarmonyItemRenderer extends BlockEntityWithoutLevelRenderer{
    public AvianHarmonyItemRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
    @Override public void renderByItem(ItemStack item,ItemDisplayContext context,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
        stack.pushPose();stack.translate(.5,.04,.5);stack.scale(.25F,.25F,.25F);stack.mulPose(Axis.YP.rotationDegrees(205));AvianHarmonyVisuals.render(AvianHarmonyItem.pose(item),stack,buffers,light,overlay);stack.popPose();
    }
}
