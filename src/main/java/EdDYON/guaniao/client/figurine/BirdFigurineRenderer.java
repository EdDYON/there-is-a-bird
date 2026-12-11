package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class BirdFigurineRenderer implements BlockEntityRenderer<BirdFigurineBlockEntity> {
    public BirdFigurineRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return 32; }
    @Override public void render(BirdFigurineBlockEntity bird, float partialTick, PoseStack matrices,
                                 MultiBufferSource buffers, int light, int overlay) {
        double time=bird.getLevel()==null?0:bird.getLevel().getGameTime()+partialTick;
        BirdFigurineVisuals.renderShowcase(matrices,buffers,bird.data(),time,bird.touchStart(),Math.max(0,bird.displayStart()),light,overlay);
    }
}
