package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.GuaniaoMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Static statue vertices stay on the GPU; pose matrices and the vanilla lightmap remain live. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,value=Dist.CLIENT)
public final class AvianStaticMeshCache {
    private static final long BUDGET=64L*1024*1024;
    private static final int MAX_ENTRIES=128;
    private static final BufferBuilder BUILDER=new BufferBuilder(262144);
    private static final Map<Object,Entry> CACHE=new LinkedHashMap<>(32,.75F,true);
    private static long bytes;
    @FunctionalInterface interface Writer {void write(VertexConsumer vertices);}
    private static final class Entry {
        final Object geometry,appearance;final VertexBuffer buffer;final long bytes;final int light,overlay;int[] lights;
        Entry(Object geometry,Object appearance,int[] lights,int light,int overlay,Writer writer){
            this.geometry=geometry;this.appearance=appearance;this.lights=lights;this.light=light;this.overlay=overlay;
            BUILDER.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);writer.write(BUILDER);var data=BUILDER.end();
            bytes=(long)data.drawState().vertexCount()*data.drawState().format().getVertexSize();
            buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);buffer.bind();buffer.upload(data);VertexBuffer.unbind();BufferUploader.reset();
        }
        boolean matches(Object geometry,Object appearance,int[] lights,int light,int overlay){
            if(this.geometry!=geometry||this.appearance!=appearance||this.overlay!=overlay||(lights==null&&this.light!=light))return false;
            if(this.lights!=lights){if(!Arrays.equals(this.lights,lights))return false;this.lights=lights;}return true;
        }
    }
    private AvianStaticMeshCache(){}
    static boolean draw(Object owner,Object geometry,Object appearance,int[] lights,int light,int overlay,PoseStack stack,MultiBufferSource buffers,Writer writer){
        // Outline and other special consumers retain their own rendering contract.
        if(!(buffers instanceof MultiBufferSource.BufferSource))return false;
        RenderSystem.assertOnRenderThread();var type=AvianSculptureRenderType.STONE;type.setupRenderState();var shader=RenderSystem.getShader();
        // Shader loaders can extend the entity vertex format and draw pipeline. Their normal
        // BufferSource must supply that contract instead of our vanilla-format static VBO.
        if(shader==null||shader.getClass()!=ShaderInstance.class||shader.LIGHT0_DIRECTION==null||shader.LIGHT1_DIRECTION==null){type.clearRenderState();return false;}
        var entry=CACHE.get(owner);
        if(entry==null||!entry.matches(geometry,appearance,lights,light,overlay)){
            if(entry!=null){CACHE.remove(owner);bytes-=entry.bytes;entry.buffer.close();}
            entry=new Entry(geometry,appearance,lights,light,overlay,writer);CACHE.put(owner,entry);bytes+=entry.bytes;
            var iterator=CACHE.entrySet().iterator();while((CACHE.size()>MAX_ENTRIES||bytes>BUDGET)&&CACHE.size()>1){var oldest=iterator.next().getValue();bytes-=oldest.bytes;oldest.buffer.close();iterator.remove();}
        }
        RenderSystem.setupShaderLights(shader);var a=shader.LIGHT0_DIRECTION.getFloatBuffer();var b=shader.LIGHT1_DIRECTION.getFloatBuffer();
        var light0=new Vector3f(a.get(0),a.get(1),a.get(2));var light1=new Vector3f(b.get(0),b.get(1),b.get(2));
        // The old consumer transformed normals on the CPU. Transform the two light directions instead,
        // preserving identical directional shading without rewriting every vertex when the camera turns.
        var normal=new Matrix3f(stack.last().normal()).transpose();
        try{
            RenderSystem.setShaderLights(normal.transform(new Vector3f(light0)),normal.transform(new Vector3f(light1)));
            entry.buffer.bind();entry.buffer.drawWithShader(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.last().pose()),RenderSystem.getProjectionMatrix(),shader);
        }finally{RenderSystem.setShaderLights(light0,light1);VertexBuffer.unbind();BufferUploader.reset();type.clearRenderState();}
        return true;
    }
    public static void clear(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(AvianStaticMeshCache::clear);return;}
        for(var entry:CACHE.values())entry.buffer.close();CACHE.clear();bytes=0;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void unload(LevelEvent.Unload event){if(event.getLevel().isClientSide())clear();}
}
