package EdDYON.guaniao.client.camera.export;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.client.camera.frame.FrameDesignRenderer;
import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.content.camera.frame.FrameDesign;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Borrows its parent's container, so opening export options never returns or consumes its slots. */
public final class PhotoExportScreen extends Screen {
    private final Screen parent;
    private final AbstractContainerMenu borrowedMenu;
    private final ItemStack photograph;
    private final FrameDesign design;
    private final String name;
    private final boolean processedAllowed;
    private final List<Button> exportButtons=new ArrayList<>();
    private Button browse,apply,openImage;
    private EditBox location;
    private int left,top,panelWidth;
    private Component localStatus=Component.empty();
    private long seenRevision=-1;

    public PhotoExportScreen(Screen parent,ItemStack photograph,FrameDesign design,String name,boolean processedAllowed){
        super(PhotoExports.text("title"));this.parent=parent;this.photograph=photograph.copy();this.design=design;this.name=name;this.processedAllowed=processedAllowed;
        var player=Minecraft.getInstance().player;borrowedMenu=player==null?null:player.containerMenu;
    }
    @Override protected void init(){
        panelWidth=Math.min(360,width-12);left=(width-panelWidth)/2;top=(height-234)/2;exportButtons.clear();
        int x=left+12,w=panelWidth-24;
        for(var mode:PhotoExports.Mode.values()){
            var label=Component.literal(mode==PhotoExports.mode()?"✓ ":"").append(mode.label());
            exportButtons.add(button(x,top+28+mode.ordinal()*24,w,label,()->export(mode)));
        }
        location=new EditBox(font,x,top+114,w,18,PhotoExports.text("directory"));location.setMaxLength(2048);location.setValue(PhotoExports.directory().toString());addRenderableWidget(location);
        int third=(w-8)/3;
        browse=button(x,top+138,third,PhotoExports.text("browse"),this::browse);
        apply=button(x+third+4,top+138,third,PhotoExports.text("use_location"),()->{if(applyLocation())localStatus=PhotoExports.text("location_saved");});
        button(x+(third+4)*2,top+138,w-(third+4)*2,PhotoExports.text("open_folder"),PhotoExports::openDirectory);
        openImage=button(x,top+162,w,PhotoExports.text("open_image"),PhotoExports::openLastFile);
        button(x,top+208,w,CommonComponents.GUI_BACK,this::onClose);updateButtons();
    }
    private Button button(int x,int y,int width,Component label,Runnable action){return addRenderableWidget(Button.builder(label,b->action.run()).bounds(x,y,width,20).build());}
    private boolean applyLocation(){
        try{String value=location.getValue().strip();if(value.isEmpty())throw new IllegalArgumentException("Empty path");Path target=Path.of(value).toAbsolutePath().normalize();
            if(!target.equals(PhotoExports.directory()))PhotoExports.chooseDirectory(target);location.setValue(target.toString());return true;
        }catch(RuntimeException error){localStatus=PhotoExports.text("location_failed");return false;}
    }
    private void browse(){
        try{String value=TinyFileDialogs.tinyfd_selectFolderDialog(PhotoExports.text("directory").getString(),PhotoExports.directory().toString());
            if(value!=null&&!value.isBlank()){location.setValue(value);if(applyLocation())localStatus=PhotoExports.text("location_saved");}
        }catch(RuntimeException|LinkageError error){GuaniaoMod.LOGGER.warn("Could not open the photo-export folder picker",error);localStatus=PhotoExports.text("picker_failed");}
    }
    private void export(PhotoExports.Mode mode){
        if(!applyLocation())return;
        if(PhotoExports.start(photograph,design,name,mode))onClose();
    }
    private void updateButtons(){
        boolean idle=!PhotoExports.busy(),source=PhotographData.hasImage(photograph);
        for(var mode:PhotoExports.Mode.values()){
            boolean visible=processedAllowed&&design!=null&&design.widthPixels()>0&&design.heightPixels()>0;
            if(visible&&mode==PhotoExports.Mode.CROPPED)visible=FrameDesignRenderer.photoWindowBounds(design)!=null;
            exportButtons.get(mode.ordinal()).active=idle&&source&&(mode==PhotoExports.Mode.ORIGINAL||visible);
        }
        browse.active=apply.active=idle;location.setEditable(idle);openImage.active=PhotoExports.lastFile()!=null;
        if(seenRevision!=PhotoExports.revision()){seenRevision=PhotoExports.revision();localStatus=PhotoExports.message();}
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.level==null||minecraft.player.containerMenu!=borrowedMenu){minecraft.setScreen(null);return;}updateButtons();
    }
    @Override public void onClose(){minecraft.setScreen(minecraft.player!=null&&minecraft.player.containerMenu==borrowedMenu?parent:null);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        renderBackground(graphics);graphics.fill(left-2,top-2,left+panelWidth+2,top+236,0xFF303A37);graphics.fill(left,top,left+panelWidth,top+234,0xFFDEDCCE);
        graphics.drawCenteredString(font,title,left+panelWidth/2,top+10,0xFF303A37);
        graphics.drawString(font,PhotoExports.text("directory"),left+12,top+103,0xFF303A37,false);
        var lines=font.split(localStatus,panelWidth-24);for(int i=0;i<Math.min(2,lines.size());i++)graphics.drawString(font,lines.get(i),left+12,top+185+i*10,PhotoExports.phase()==PhotoExports.Phase.FAILED?0xFF8B2525:0xFF303A37,false);
        super.render(graphics,mouseX,mouseY,partial);
    }
}
