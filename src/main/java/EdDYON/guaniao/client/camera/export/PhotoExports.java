package EdDYON.guaniao.client.camera.export;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.client.camera.PhotoClientRepository;
import EdDYON.guaniao.client.camera.PhotographTextureCache;
import EdDYON.guaniao.client.camera.frame.FramePhotoExportRenderer;
import EdDYON.guaniao.client.camera.frame.FrameVisualResources;
import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.content.camera.frame.FrameDesign;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.concurrent.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One bounded export at a time, independent of the lifetime of an open photo/workbench screen. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,value=Dist.CLIENT)
public final class PhotoExports {
    public enum Mode {ORIGINAL,CROPPED,FRAMED;
        public Component label(){return text("mode."+name().toLowerCase(java.util.Locale.ROOT));}
    }
    public enum Phase {IDLE,READING,RENDERING,SAVING,SAVED,FAILED}
    private static final long TIMEOUT=TimeUnit.SECONDS.toNanos(40);
    private static final ThreadPoolExecutor WRITER=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8),task->{
        var thread=new Thread(task,"Guaniao-Photo-Export");thread.setDaemon(true);return thread;
    });
    private record Request(ItemStack photo,FrameDesign design,Mode mode,String title,Path directory,Object connection,long started){ }
    private static Request pending;
    private static Phase phase=Phase.IDLE;
    private static Component message=Component.empty();
    private static Path lastFile;
    private static long revision;
    private PhotoExports(){ }
    public static Component text(String key,Object... args){return Component.translatable("gui.guaniao.photo_export."+key,args);}
    public static Mode mode(){return PhotoExportSettings.get().mode;}
    public static Path directory(){return PhotoExportSettings.get().directory;}
    public static Phase phase(){return phase;}
    public static Component message(){return message;}
    public static long revision(){return revision;}
    public static Path lastFile(){return lastFile;}
    public static boolean busy(){return phase==Phase.READING||phase==Phase.RENDERING||phase==Phase.SAVING;}

    public static boolean start(ItemStack photo,FrameDesign design,String title,Mode selected){
        if(busy())return false;
        if(!PhotographData.hasImage(photo)){update(Phase.FAILED,text("missing_photo"));return false;}
        if(selected!=Mode.ORIGINAL&&(design==null||design.widthPixels()<=0||design.heightPixels()<=0)){
            update(Phase.FAILED,text("invalid_design"));return false;
        }
        var settings=PhotoExportSettings.get();settings.mode=selected;
        var mc=Minecraft.getInstance();
        String name=title==null||title.isBlank()?photo.getHoverName().getString():title;
        pending=new Request(photo.copy(),design,selected,name,settings.directory,mc.getConnection(),System.nanoTime());
        update(Phase.READING,text("reading"));return true;
    }
    public static void chooseDirectory(Path directory){
        if(busy())return;
        var settings=PhotoExportSettings.get();settings.directory=directory.toAbsolutePath().normalize();
        Mode selected=settings.mode;Path target=settings.directory;
        try{WRITER.execute(()->{try{settings.save(selected,target);}catch(IOException error){Minecraft.getInstance().execute(()->{
            GuaniaoMod.LOGGER.warn("Could not save photo-export preferences",error);
            auxiliaryFailure("settings_failed",error);
        });}});}
        catch(RejectedExecutionException error){auxiliaryFailure("settings_failed",error);}
    }
    public static void openDirectory(){
        Path target=directory();
        try{WRITER.execute(()->{try{Files.createDirectories(target);Minecraft.getInstance().execute(()->Util.getPlatform().openFile(target.toFile()));}
            catch(IOException error){Minecraft.getInstance().execute(()->auxiliaryFailure("location_failed",error));}});}
        catch(RejectedExecutionException error){auxiliaryFailure("location_failed",error);}
    }
    public static void openLastFile(){if(lastFile!=null&&Files.isRegularFile(lastFile))Util.getPlatform().openFile(lastFile.toFile());}
    private static void update(Phase next,Component status){phase=next;message=status;revision++;}
    private static void auxiliaryFailure(String key,Throwable error){
        if(!busy()){fail(key,error);return;}
        GuaniaoMod.LOGGER.warn("Photo-export location action failed: {}",key,error);
        toast(text("failed"),text(key));
    }
    private static void fail(String key,Throwable error){
        GuaniaoMod.LOGGER.warn("Photo export failed: {}",key,error);pending=null;update(Phase.FAILED,text(key));
        toast(text("failed"),message);
    }
    private static void toast(Component title,Component detail){
        var component=Minecraft.getInstance().getToasts();
        var existing=component.getToast(ExportToast.class,Toast.NO_TOKEN);
        if(existing==null)component.addToast(new ExportToast(title,detail));else existing.update(title,detail);
    }
    /** Vanilla's single-line reset keeps the first toast's width and clips longer later messages. */
    private static final class ExportToast implements Toast {
        private SystemToast content;
        private boolean changed=true;
        private long started;
        ExportToast(Component title,Component detail){update(title,detail);}
        void update(Component title,Component detail){content=SystemToast.multiline(Minecraft.getInstance(),SystemToast.SystemToastIds.PERIODIC_NOTIFICATION,title,detail);changed=true;}
        @Override public int width(){return 230;}
        @Override public int height(){return 68;}
        @Override public Visibility render(GuiGraphics graphics,ToastComponent component,long time){
            if(changed){started=time;changed=false;}
            return content.render(graphics,component,time-started);
        }
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent event){
        if(event.phase!=TickEvent.Phase.END||pending==null||phase==Phase.SAVING)return;
        var mc=Minecraft.getInstance();if(mc.getOverlay()!=null)return;Request request=pending;
        if(mc.getConnection()!=request.connection){fail("disconnected",new IOException("Photo connection changed"));return;}
        if(System.nanoTime()-request.started>TIMEOUT){fail("unavailable",new IOException("Timed out waiting for photo/export resources"));return;}
        try{
            byte[] jpeg=PhotoClientRepository.getOrRequest(PhotographData.id(request.photo),PhotographData.contentHash(request.photo));
            if(jpeg==null)return;
            NativeImage image=null;
            if(request.mode!=Mode.ORIGINAL){
                updateIfChanged(Phase.RENDERING,text("rendering"));
                if(PhotographTextureCache.readyTextureFor(request.photo)==null)return;
                if(request.mode==Mode.FRAMED&&!FrameVisualResources.prepareExport(request.design))return;
                image=FramePhotoExportRenderer.capture(request.photo,request.design,request.mode==Mode.CROPPED);
            }
            NativeImage pixels=image;update(Phase.SAVING,text("saving"));
            try{WRITER.execute(()->write(request,jpeg,pixels));}
            catch(RejectedExecutionException error){if(image!=null)image.close();throw error;}
        }catch(Exception error){fail(error instanceof IllegalArgumentException?"invalid_design":"render_failed",error);}
    }
    private static void updateIfChanged(Phase next,Component status){if(phase!=next)update(next,status);}
    private static void write(Request request,byte[] jpeg,NativeImage image){
        Path temporary=null;
        try{
            PhotoExportSettings.get().save(request.mode,request.directory);
            Files.createDirectories(request.directory);
            temporary=Files.createTempFile(request.directory,".guaniao-photo-",".tmp");
            if(image==null)Files.write(temporary,jpeg,StandardOpenOption.TRUNCATE_EXISTING);
            else{FramePhotoExportRenderer.straightAlpha(image);image.writeToFile(temporary);}
            String stem=safeName(request.title)+"_"+LocalDate.now()+switch(request.mode){case ORIGINAL->"";case CROPPED->"_crop";case FRAMED->"_frame";};
            String extension=request.mode==Mode.ORIGINAL?".jpg":".png";Path saved=null;
            for(int i=1;i<=99999;i++){
                Path target=request.directory.resolve(stem+"_"+String.format(java.util.Locale.ROOT,"%03d",i)+extension);
                try{Files.move(temporary,target);saved=target;temporary=null;break;}catch(FileAlreadyExistsException collision){ }
            }
            if(saved==null)throw new IOException("Photo export sequence is full");
            Path result=saved;Minecraft.getInstance().execute(()->{
                pending=null;lastFile=result;update(Phase.SAVED,text("saved",result.getFileName().toString()));
                toast(text("saved_title"),Component.literal(result.getFileName().toString()));
            });
        }catch(Exception error){Minecraft.getInstance().execute(()->fail("write_failed",error));}
        finally{
            if(image!=null)image.close();
            if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(IOException error){GuaniaoMod.LOGGER.warn("Could not remove incomplete photo-export file {}",temporary,error);}
        }
    }
    private static String safeName(String name){
        String clean=name.replaceAll("[\\p{Cntrl}<>:\"/\\\\|?*]","_").strip().replaceAll("[. ]+$","");
        if(clean.isEmpty())clean="photo";
        if(clean.codePointCount(0,clean.length())>48)clean=clean.substring(0,clean.offsetByCodePoints(0,48));return clean;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        if(pending!=null&&phase!=Phase.SAVING){pending=null;update(Phase.FAILED,text("disconnected"));}
    }
}
