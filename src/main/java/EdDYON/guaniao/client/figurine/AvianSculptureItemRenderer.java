package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.AvianSculptureItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class AvianSculptureItemRenderer extends BlockEntityWithoutLevelRenderer {
    public AvianSculptureItemRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack matrices,MultiBufferSource buffers,int light,int overlay){
        AvianSculptureVisuals.renderItem(AvianSculptureItem.data(stack),matrices,buffers,light,overlay);
    }
}
