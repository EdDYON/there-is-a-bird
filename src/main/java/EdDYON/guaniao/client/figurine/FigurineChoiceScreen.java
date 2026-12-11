package EdDYON.guaniao.client.figurine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

/** Searchable native picker for both bird species and existing animation clips. */
final class FigurineChoiceScreen extends Screen {
    record Choice(String id,Component label){}
    private final Screen parent;private final List<Choice> choices;private final String selected;private final Consumer<String> choose;
    private final List<Button> entries=new ArrayList<>();private EditBox search;private Button previous,next;private int left,top,w,h,page,rows,pages=1;
    FigurineChoiceScreen(Screen parent,Component title,List<Choice> choices,String selected,Consumer<String> choose){super(title);this.parent=parent;this.choices=List.copyOf(choices);this.selected=selected;this.choose=choose;}
    @Override protected void init(){
        w=Math.min(360,width-16);h=Math.min(330,height-12);left=(width-w)/2;top=(height-h)/2;rows=Math.max(2,(h-104)/24);entries.clear();
        search=new EditBox(font,left+12,top+32,w-24,20,BirdFigurineScreen.text("search"));search.setMaxLength(60);search.setHint(BirdFigurineScreen.text("search"));search.setResponder(value->{page=0;rebuildEntries();});addRenderableWidget(search);
        previous=addRenderableWidget(new FigurineButton(left+12,top+h-27,24,20,Component.literal("<"),()->{page--;rebuildEntries();}));
        next=addRenderableWidget(new FigurineButton(left+40,top+h-27,24,20,Component.literal(">"),()->{page++;rebuildEntries();}));
        addRenderableWidget(new FigurineButton(left+w-72,top+h-27,60,20,CommonComponents.GUI_BACK,this::onClose));rebuildEntries();setInitialFocus(search);}
    private void rebuildEntries(){
        for(var b:entries)removeWidget(b);entries.clear();String query=search.getValue().strip().toLowerCase(Locale.ROOT);
        var matches=choices.stream().filter(c->(c.id+" "+c.label.getString()).toLowerCase(Locale.ROOT).contains(query)).toList();pages=Math.max(1,(matches.size()+rows-1)/rows);page=Math.max(0,Math.min(pages-1,page));
        for(int i=page*rows;i<Math.min(matches.size(),(page+1)*rows);i++){
            var c=matches.get(i);var label=Component.literal(c.id.equals(selected)?"• ":"").append(c.label);
            entries.add(addRenderableWidget(new FigurineButton(left+12,top+60+(i-page*rows)*24,w-24,20,label,()->{choose.accept(c.id);minecraft.setScreen(parent);}).selected(c.id.equals(selected))));}
        if(previous!=null){previous.active=page>0;next.active=page+1<pages;}}
    @Override public boolean mouseScrolled(double x,double y,double delta){if(delta!=0){page+=delta<0?1:-1;rebuildEntries();return true;}return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int x,int y,float partial){renderBackground(g);BirdFigurineScreen.renderPanel(g,left,top,w,h);centered(g,title,top+12);super.render(g,x,y,partial);centered(g,Component.literal((page+1)+" / "+pages),top+h-21);}
    private void centered(GuiGraphics g,Component text,int y){g.drawString(font,text,left+(w-font.width(text))/2,y,0xFF404040,false);}
}
