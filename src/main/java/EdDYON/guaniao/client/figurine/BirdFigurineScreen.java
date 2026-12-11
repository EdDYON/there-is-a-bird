package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.figurine.*;
import EdDYON.guaniao.network.*;
import java.text.Collator;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;

/** Draft changes stay local until Save; animation selection is specific to each bird. */
public final class BirdFigurineScreen extends Screen {
    private static final int TEXT=0xFF404040;
    private static final ResourceLocation PANEL=new ResourceLocation("minecraft","textures/gui/demo_background.png");
    private final BlockPos pos;private BirdFigurineData draft;
    private int left,top,panelWidth,panelHeight,previewWidth,tab;private float zoom=1,cameraYaw=-25,cameraPitch=16;
    private boolean dragging;private double previewTouch=-1,previewStart=-1;
    public BirdFigurineScreen(BlockPos pos,BirdFigurineData data,List<String> ignored){super(text("title"));this.pos=pos.immutable();this.draft=data;}
    static Component text(String key,Object...args){return Component.translatable("gui.guaniao.figurine."+key,args);}
    static Component animationName(String id){
        if(id.isEmpty())return text("none");if(id.equals("gesture"))return text("gentle_gesture");
        return text("animation."+id.replace("animation.",""));
    }
    public static void open(BlockPos pos,List<String> ignored){var mc=Minecraft.getInstance();
        if(mc.level!=null&&mc.level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird&&!bird.data().blank())mc.setScreen(new BirdFigurineScreen(pos,bird.data(),List.of()));}
    private double time(){return minecraft==null||minecraft.level==null?0:minecraft.level.getGameTime();}
    @Override protected void init(){
        if(previewStart<0)previewStart=time();
        panelWidth=Math.min(580,width-12);panelHeight=Math.min(280,height-12);left=(width-panelWidth)/2;top=(height-panelHeight)/2;
        previewWidth=Math.max(96,(panelWidth-36)*2/5);int x=left+previewWidth+24,w=panelWidth-previewWidth-36,y=top+62;
        button(left+12,top+30,(panelWidth-28)/2,20,text("tab.animation"),()->{tab=0;rebuild();}).selected(tab==0);
        button(left+16+(panelWidth-28)/2,top+30,(panelWidth-28)/2,20,text("tab.placement"),()->{tab=1;rebuild();}).selected(tab==1);
        if(tab==0){
            button(x,y,w,20,text("species",Component.translatable(BirdSpecies.fromId(draft.species()).translationKey())),this::chooseSpecies);
            button(x,y+24,w,20,text("display_clip",draft.displayAnimation().isEmpty()?text("still"):animationName(draft.displayAnimation())),()->chooseAnimation(false));
            button(x,y+48,w,20,text("touch_clip",animationName(draft.touchAnimation())),()->chooseAnimation(true));
            button(x,y+72,(w-4)/2,20,text("preview_touch"),()->previewTouch=time()).active=!draft.touchAnimation().isEmpty();
            button(x+(w+4)/2,y+72,(w-4)/2,20,text("speed",String.format(Locale.ROOT,"%.2f",draft.speed())),()->{
                float next=.25F;for(float value:new float[]{.25F,.5F,.75F,1,1.25F,1.5F,2})if(value>draft.speed()+.01F){next=value;break;}
                draft=draft.withPlayback(draft.displayAnimation(),draft.touchAnimation(),next,draft.loopDisplay());rebuild();});
            button(x,y+96,(w-4)/2,20,text("loop",Component.translatable(draft.loopDisplay()?"options.on":"options.off")),()->{
                draft=draft.withPlayback(draft.displayAnimation(),draft.touchAnimation(),draft.speed(),!draft.loopDisplay());previewStart=time();previewTouch=-1;rebuild();}).active=!draft.displayAnimation().isEmpty();
            button(x+(w+4)/2,y+96,(w-4)/2,20,text("pose",text("pose."+draft.pose())),()->{draft=draft.withPose((draft.pose()+1)%3);rebuild();}).active=draft.displayAnimation().isEmpty();
        }else{
            angleRow(x,y,w,"yaw",draft.yaw(),()->angles(-5,0,0),()->angles(5,0,0));
            angleRow(x,y+24,w,"pitch",draft.pitch(),()->angles(0,-5,0),()->angles(0,5,0));
            angleRow(x,y+48,w,"roll",draft.roll(),()->angles(0,0,-5),()->angles(0,0,5));
            int slot=(w-9)/4;
            for(var size:BirdFigurineSize.values()){
                var choice=button(x+size.ordinal()*(slot+3),y+72,size.ordinal()==3?w-3*(slot+3):slot,20,text("size."+size.id()+".short"),()->{draft=draft.withSize(size);rebuild();}).selected(draft.size()==size);
                choice.setTooltip(Tooltip.create(text("size",text("size."+size.id()))));
            }
            button(x,y+96,w,20,text("reset_angles"),()->{draft=draft.withPlacement(0,0,0,draft.size());rebuild();});
        }
        int bottom=top+panelHeight-27,bw=(panelWidth-36)/2;
        button(left+12,bottom,bw,20,CommonComponents.GUI_CANCEL,this::onClose);
        button(left+24+bw,bottom,bw,20,text("apply"),()->{GuaniaoNetwork.sendToServer(new ConfigureBirdFigurinePacket(pos,draft));onClose();});
    }
    private void rebuild(){clearWidgets();init();}
    private FigurineButton button(int x,int y,int w,int h,Component label,Runnable action){
        return addRenderableWidget(new FigurineButton(x,y,w,h,label,action));
    }
    private void angleRow(int x,int y,int w,String key,float value,Runnable minus,Runnable plus){
        button(x,y,26,20,Component.literal("−"),minus);button(x+w-26,y,26,20,Component.literal("+"),plus);
        button(x+30,y,w-60,20,text("angle."+key,String.format(Locale.ROOT,"%.0f",value)),()->{}).active=false;}
    private void angles(float yaw,float pitch,float roll){draft=draft.withPlacement(draft.yaw()+yaw,draft.pitch()+pitch,draft.roll()+roll,draft.size());rebuild();}
    private void chooseSpecies(){
        var choices=new ArrayList<FigurineChoiceScreen.Choice>();for(var bird:BirdSpecies.values())choices.add(new FigurineChoiceScreen.Choice(bird.id(),Component.translatable(bird.translationKey())));
        Collator c=Collator.getInstance(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')));choices.sort((a,b)->c.compare(a.label().getString(),b.label().getString()));
        minecraft.setScreen(new FigurineChoiceScreen(this,text("choose_species"),choices,draft.species(),id->{draft=draft.withSpecies(id);previewTouch=-1;previewStart=-1;}));}
    private void chooseAnimation(boolean touch){
        var choices=new ArrayList<FigurineChoiceScreen.Choice>();choices.add(new FigurineChoiceScreen.Choice("",touch?text("none"):text("still")));
        if(touch)choices.add(new FigurineChoiceScreen.Choice("gesture",text("gentle_gesture")));
        for(var clip:BirdFigurineAnimations.clips(draft.species()))choices.add(new FigurineChoiceScreen.Choice(clip.id(),animationName(clip.id())));
        minecraft.setScreen(new FigurineChoiceScreen(this,text(touch?"choose_touch":"choose_display"),choices,touch?draft.touchAnimation():draft.displayAnimation(),id->{
            draft=draft.withPlayback(touch?draft.displayAnimation():id,touch?id:draft.touchAnimation(),draft.speed(),draft.loopDisplay());previewTouch=-1;previewStart=-1;}));}
    @Override public void tick(){if(minecraft==null||minecraft.player==null||minecraft.level==null||!(minecraft.level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity)
            ||minecraft.player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64)onClose();}
    @Override public boolean isPauseScreen(){return false;}
    private boolean inPreview(double x,double y){return x>=left+12&&x<left+12+previewWidth&&y>=top+62&&y<top+panelHeight-48;}
    @Override public boolean mouseClicked(double x,double y,int key){if(key==0&&inPreview(x,y)){dragging=true;return true;}return super.mouseClicked(x,y,key);}
    @Override public boolean mouseReleased(double x,double y,int key){if(dragging&&key==0){dragging=false;return true;}return super.mouseReleased(x,y,key);}
    @Override public boolean mouseDragged(double x,double y,int key,double dx,double dy){if(dragging&&key==0){cameraYaw=net.minecraft.util.Mth.wrapDegrees(cameraYaw+(float)dx);cameraPitch=net.minecraft.util.Mth.clamp(cameraPitch+(float)dy,-60,60);return true;}return super.mouseDragged(x,y,key,dx,dy);}
    @Override public boolean mouseScrolled(double x,double y,double delta){if(inPreview(x,y)){zoom=net.minecraft.util.Mth.clamp(zoom+(float)delta*.1F,.65F,1.5F);return true;}return super.mouseScrolled(x,y,delta);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);renderPanel(g,left,top,panelWidth,panelHeight);
        centered(g,title,left+panelWidth/2,top+10,TEXT);
        int x=left+12,y=top+62,h=panelHeight-111;
        g.fill(x,y,x+previewWidth,y+h,0xFF8B8B8B);
        g.hLine(x,x+previewWidth-1,y,0xFF373737);g.vLine(x,y,y+h-1,0xFF373737);
        g.hLine(x+1,x+previewWidth-1,y+h-1,0xFFFFFFFF);g.vLine(x+previewWidth-1,y+1,y+h-1,0xFFFFFFFF);
        int modelHeight=h-(panelHeight>=240?22:2);
        if(panelHeight>=240)g.fill(x+1,y+h-21,x+previewWidth-1,y+h-1,0xFFC6C6C6);
        g.enableScissor(x+1,y+1,x+previewWidth-1,y+1+modelHeight);
        try{BirdFigurineVisuals.renderPreview(g,draft,x+1,y+1,previewWidth-2,modelHeight,zoom,cameraYaw,cameraPitch,time()+partial,previewTouch,previewStart);}finally{g.disableScissor();}
        centered(g,text("drag_hint"),x+previewWidth/2,y+h+6,TEXT);
        if(panelHeight>=240)centered(g,text("size",text("size."+draft.size().id())),x+previewWidth/2,y+h-14,TEXT);
        super.render(g,mx,my,partial);}
    static void renderPanel(GuiGraphics g,int x,int y,int w,int h){g.blitNineSliced(PANEL,x,y,w,h,4,248,166,0,0);}
    private void centered(GuiGraphics g,Component label,int x,int y,int color){
        String shown=font.plainSubstrByWidth(label.getString(),previewWidth>0&&x==left+12+previewWidth/2?previewWidth-8:panelWidth-24);
        g.drawString(font,shown,x-font.width(shown)/2,y,color,false);
    }
}
