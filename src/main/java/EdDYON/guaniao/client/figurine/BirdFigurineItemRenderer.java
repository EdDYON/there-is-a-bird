package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.BirdFigurineData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class BirdFigurineItemRenderer extends BlockEntityWithoutLevelRenderer {
    public BirdFigurineItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack matrices,
                                       MultiBufferSource buffers, int light, int overlay) {
        BirdFigurineData data = BirdFigurineData.fromItem(stack);
        if(context==ItemDisplayContext.GUI)BirdFigurineVisuals.renderGuiBird(matrices,buffers,data,light,overlay);
        else BirdFigurineVisuals.renderBird(matrices,buffers,data,-1,light,overlay);
    }
}
