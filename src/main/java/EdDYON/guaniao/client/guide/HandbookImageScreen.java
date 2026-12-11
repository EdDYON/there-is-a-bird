package EdDYON.guaniao.client.guide;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** An illustration can be read at full window size, then returned to the same handbook position. */
final class HandbookImageScreen extends Screen {
    private final Screen parent;
    private final ResourceLocation image;
    private final int imageWidth,imageHeight;

    HandbookImageScreen(Screen parent,ResourceLocation image,int imageWidth,int imageHeight){
        super(Component.translatable("gui.guaniao.handbook.image_hint"));
        this.parent=parent;this.image=image;this.imageWidth=imageWidth;this.imageHeight=imageHeight;
    }

    @Override protected void init(){
        addRenderableWidget(Button.builder(Component.translatable("gui.back"),button->onClose())
                .bounds(width/2-50,height-27,100,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        graphics.fill(0,0,width,height,0xF0181B1E);
        double scale=Math.min(Math.max(1,width-16)/(double)imageWidth,Math.max(1,height-42)/(double)imageHeight);
        int w=Math.max(1,(int)(imageWidth*scale)),h=Math.max(1,(int)(imageHeight*scale)),x=(width-w)/2,y=(height-36-h)/2;
        graphics.blit(image,x,y,w,h,0,0,imageWidth,imageHeight,imageWidth,imageHeight);
        super.render(graphics,mouseX,mouseY,partial);
    }
}
