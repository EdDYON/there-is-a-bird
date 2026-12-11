package EdDYON.guaniao.client.figurine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Vanilla button textures and states, with single-pass text to keep Chinese glyphs crisp. */
final class FigurineButton extends Button {
    private boolean selected;
    FigurineButton(int x,int y,int w,int h,Component label,Runnable action) {
        super(x,y,w,h,label,b->action.run(),Button.DEFAULT_NARRATION);
        if(Minecraft.getInstance().font.width(label)>w-10)setTooltip(Tooltip.create(label));
    }
    FigurineButton selected(boolean value) { selected=value;return this; }
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
        super.renderWidget(g,mx,my,partial);
        if(selected)g.renderOutline(getX(),getY(),width,height,0xFFFFFFFF);
    }
    @Override public void renderString(GuiGraphics g,Font font,int color) {
        Component shown=getMessage();
        if(font.width(shown)>width-10)shown=Component.literal(font.plainSubstrByWidth(shown.getString(),Math.max(0,width-18))+"…");
        g.drawString(font,shown,getX()+(width-font.width(shown))/2,getY()+(height-font.lineHeight)/2,
                color,false);
    }
}
