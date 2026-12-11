package EdDYON.guaniao.client.camera.frame;

import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.content.camera.frame.FrameDesign;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** A front-facing, transparent render independent of window size, GUI scale and camera rotation. */
public final class FramePhotoExportRenderer {
    private static final ExportBuffers BUFFERS=new ExportBuffers();
    private FramePhotoExportRenderer(){ }
    public static NativeImage capture(ItemStack photo,FrameDesign design,boolean cropped) {
        RenderSystem.assertOnRenderThread();
        var window=FrameDesignRenderer.photoWindowBounds(design);
        if(cropped&&window==null)throw new IllegalArgumentException("The frame has no visible photograph window");
        float x0=-design.widthPixels()/32F,x1=-x0,y0=-design.heightPixels()/32F,y1=-y0;
        if(cropped){x0=window.x0();x1=window.x1();y0=window.y0();y1=window.y1();}
        else {
            for(var decoration:design.decorations()){
                var b=FrameDesignRenderer.decorationBounds(design,decoration);
                x0=Math.min(x0,b.x0());x1=Math.max(x1,b.x1());y0=Math.min(y0,b.y0());y1=Math.max(y1,b.y1());
            }
            float pad=Math.max(x1-x0,y1-y0)*.01F;x0-=pad;x1+=pad;y0-=pad;y1+=pad;
        }
        float w=x1-x0,h=y1-y0;if(w<=0||h<=0||!Float.isFinite(w+h))throw new IllegalArgumentException("Empty export area");
        double side=Math.max(PhotographData.width(photo),PhotographData.height(photo));
        if(!cropped&&window!=null){float visible=Math.max(window.x1()-window.x0(),window.y1()-window.y0());if(visible>0)side*=Math.max(w,h)/visible;}
        side=Math.max(1,Math.min(4096,side));int width=Math.max(1,(int)Math.ceil(side*w/Math.max(w,h))),height=Math.max(1,(int)Math.ceil(side*h/Math.max(w,h)));
        var state=new FrameVisualResources.RenderState();var modelView=RenderSystem.getModelViewStack();TextureTarget target=null;NativeImage result=null;
        modelView.pushPose();
        try {
            target=new TextureTarget(width,height,true,Minecraft.ON_OSX);target.setClearColor(0,0,0,0);
            RenderSystem.disableScissor();RenderSystem.colorMask(true,true,true,true);RenderSystem.depthMask(true);target.clear(Minecraft.ON_OSX);target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(x0,x1,y0,y1,1000,3000),VertexSorting.ORTHOGRAPHIC_Z);
            modelView.setIdentity();modelView.translate(0,0,-2000);RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShaderFogStart(Float.MAX_VALUE);RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
            RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);com.mojang.blaze3d.platform.Lighting.setupForFlatItems();
            var poses=new PoseStack();
            if(cropped)FrameDesignRenderer.renderPhotoExport(photo,design,poses,BUFFERS,LightTexture.FULL_BRIGHT);
            else FrameDesignRenderer.render(photo,design,0,poses,BUFFERS,LightTexture.FULL_BRIGHT);
            BUFFERS.endBatch();result=new NativeImage(width,height,false);RenderSystem.bindTexture(target.getColorTextureId());result.downloadTexture(0,false);result.flipY();
            NativeImage image=result;result=null;return image;
        } finally {
            if(result!=null)result.close();BUFFERS.abort();if(target!=null)target.destroyBuffers();modelView.popPose();RenderSystem.applyModelViewMatrix();state.restore();
        }
    }
    /** The offscreen buffer accumulates premultiplied color; PNG stores straight RGBA. Runs on the writer. */
    public static void straightAlpha(NativeImage image) {
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
            int c=image.getPixelRGBA(x,y),a=c>>>24;
            if(a==0){if(c!=0)image.setPixelRGBA(x,y,0);}
            else if(a<255){int r=Math.min(255,((c&255)*255+a/2)/a),g=Math.min(255,(((c>>>8)&255)*255+a/2)/a),b=Math.min(255,(((c>>>16)&255)*255+a/2)/a);image.setPixelRGBA(x,y,(a<<24)|(b<<16)|(g<<8)|r);}
        }
    }
    private static final class ExportBuffers extends MultiBufferSource.BufferSource {
        private final Map<RenderType,RenderType> types=new IdentityHashMap<>();
        ExportBuffers(){super(new BufferBuilder(262144),Map.of());}
        @Override public VertexConsumer getBuffer(RenderType type){return super.getBuffer(type instanceof AlphaType?type:types.computeIfAbsent(type,AlphaType::new));}
        void abort(){if(builder.building())builder.end().release();builder.discard();startedBuffers.clear();lastState=Optional.empty();types.clear();}
    }
    private static final class AlphaType extends RenderType {
        AlphaType(RenderType original){super("guaniao_photo_export",original.format(),original.mode(),original.bufferSize(),false,true,()->{
            original.setupRenderState();RenderSystem.enableBlend();RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA,GL11.GL_ONE,GL11.GL_ONE_MINUS_SRC_ALPHA);
        },original::clearRenderState);}
    }
}
