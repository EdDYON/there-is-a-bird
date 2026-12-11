package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.BirdFigurineData;
import EdDYON.guaniao.content.figurine.BirdFigurineAnimations;
import com.google.gson.*;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.util.RenderUtils;

/** Immutable copies of authored standing rigs. Never animates or mutates the live birds' baked bones. */
public final class BirdFigurineVisuals {
    private static final Map<String, Rig> RIGS = new HashMap<>();
    private static JsonObject profiles;
    private static final ResourceLocation CLAY=new ResourceLocation("minecraft","textures/block/clay.png");
    private record ShowKey(String species,int pose,String display,String touch){}
    private static final Map<ShowKey,Bounds> SHOW_BOUNDS=new LinkedHashMap<>(32,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<ShowKey,Bounds> entry){return size()>64;}
    };
    private BirdFigurineVisuals() { }

    public static void clear() { RIGS.clear(); profiles = null;SHOW_BOUNDS.clear();FigurineAnimationFrames.clear(); }

    private static JsonObject profiles() {
        if (profiles == null) {
            var id = new ResourceLocation("guaniao", "figurine/poses.json");
            try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(id).openAsReader()) {
                profiles = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (IOException e) { throw new IllegalStateException("Cannot load figurine standing poses", e); }
        }
        return profiles;
    }

    private static Rig rig(String species) { return RIGS.computeIfAbsent(species, BirdFigurineVisuals::createRig); }

    private static Rig createRig(String species) {
        JsonObject profile = profiles().getAsJsonObject(species);
        if (profile == null) throw new IllegalArgumentException("Unknown figurine: " + species);
        var model = GeckoLibCache.getBakedModels().get(new ResourceLocation(profile.get("model").getAsString()));
        if (model == null) throw new IllegalStateException("Missing original bird model: " + species);
        List<Node> roots = model.topLevelBones().stream().map(b -> copy(b, profile.getAsJsonObject("bones"))).toList();
        Rig rig = new Rig(new ResourceLocation(profile.get("texture").getAsString()), roots);
        // Fit every saved pose and the complete touch gesture once. Geometry and UVs are unchanged.
        Bounds bounds = new Bounds();
        for (int pose = 0; pose < 3; pose++) {
            rig.still[pose] = bake(rig, pose, -1);
            bounds.add(rig.still[pose]);
            for (int frame = 0; frame <= 16; frame++) bounds.add(bake(rig, pose, frame / 16F));
        }
        rig.floor = bounds.minY;
        rig.centerX = (bounds.minX + bounds.maxX) / 2;
        rig.centerZ = (bounds.minZ + bounds.maxZ) / 2;
        double diameter = Math.hypot(bounds.maxX - bounds.minX, bounds.maxZ - bounds.minZ);
        rig.scale = (float)Math.min(.66 / Math.max(.001, diameter), .66 / Math.max(.001, bounds.maxY - bounds.minY));
        for(int pose=0;pose<3;pose++)rig.icons[pose]=fitIcon(rig.still[pose]);
        return rig;
    }

    private static float[] vector(JsonObject pose, String key, float a, float b, float c) {
        if (pose == null || !pose.has(key)) return new float[]{a, b, c};
        JsonArray v = pose.getAsJsonArray(key);
        return new float[]{v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat()};
    }

    private static Node copy(GeoBone bone, JsonObject poses) {
        var bind = bone.getInitialSnapshot();
        var frame = poses.getAsJsonObject(bone.getName());
        float[] rotation = vector(frame, "rotation", 0, 0, 0);
        float[] position = vector(frame, "position", 0, 0, 0);
        float[] scale = vector(frame, "scale", 1, 1, 1);
        float rx = bind == null ? bone.getRotX() : bind.getRotX();
        float ry = bind == null ? bone.getRotY() : bind.getRotY();
        float rz = bind == null ? bone.getRotZ() : bind.getRotZ();
        return new Node(bone.getName(), bone.getPivotX()/16, bone.getPivotY()/16, bone.getPivotZ()/16,
                rx - radians(rotation[0]), ry - radians(rotation[1]), rz + radians(rotation[2]),
                -position[0]/16, position[1]/16, position[2]/16, scale[0], scale[1], scale[2],
                rx,ry,rz,List.copyOf(bone.getCubes()), bone.getChildBones().stream().map(b -> copy(b, poses)).toList());
    }

    /** A separate immutable pose of the original geometry; never changes the cached live-bird rig. */
    public static float[] authoredMesh(String species,JsonObject bones) {
        JsonObject profile=profiles().getAsJsonObject(species);
        var model=GeckoLibCache.getBakedModels().get(new ResourceLocation(profile.get("model").getAsString()));
        if(model==null)throw new IllegalStateException("Missing original bird model: "+species);
        var separate=new Rig(new ResourceLocation(profile.get("texture").getAsString()),
                model.topLevelBones().stream().map(bone->copy(bone,bones)).toList());
        return bake(separate,0,-1);
    }

    public record AuthoredSurface(float[] vertices,String[] bones){}
    public static AuthoredSurface authoredSurface(String species,JsonObject bones){
        JsonObject profile=profiles().getAsJsonObject(species);
        var model=GeckoLibCache.getBakedModels().get(new ResourceLocation(profile.get("model").getAsString()));
        if(model==null)throw new IllegalStateException("Missing original bird model: "+species);
        var out=new FloatArrayList();var labels=new ArrayList<String>();var matrices=new PoseStack();
        for(var bone:model.topLevelBones())bakeNode(copy(bone,bones),0,-1,matrices,out,labels);
        return new AuthoredSurface(out.toFloatArray(),labels.toArray(String[]::new));
    }

    private static float radians(float degrees) { return (float)Math.toRadians(degrees); }

    private static float[] bake(Rig rig, int pose, float progress) {
        FloatArrayList out = new FloatArrayList();
        PoseStack matrices = new PoseStack();
        for (Node root : rig.roots) bakeNode(root, pose, progress, matrices, out);
        return out.toFloatArray();
    }

    private static void bakeNode(Node n,int pose,float progress,PoseStack matrices,FloatArrayList out){
        bakeNode(n,pose,progress,matrices,out,null);
    }
    private static void bakeNode(Node n, int pose, float progress, PoseStack matrices, FloatArrayList out,List<String> labels) {
        bakeNode(n,pose,progress,matrices,out,labels,Map.of(),Map.of(),0);
    }
    private static void bakeNode(Node n,int pose,float progress,PoseStack matrices,FloatArrayList out,List<String> labels,
                                 Map<String,FigurineAnimationFrames.Transform> display,Map<String,FigurineAnimationFrames.Transform> touch,float blend){
        float[] values=transform(n,display.get(n.name),!display.isEmpty());
        if(blend>0){float[] action=transform(n,touch.get(n.name),!touch.isEmpty());for(int i=0;i<values.length;i++)values[i]+=(action[i]-values[i])*blend;}
        if(Math.abs(values[6]*values[7]*values[8])<.000001)return;
        float rx = values[0], ry = values[1], rz = values[2];
        boolean head = n.name.equalsIgnoreCase("head");
        if (head) {
            if (pose == 1) { ry += radians(30); rz += radians(-7); rx += radians(-3); }
            if (pose == 2) { rx += radians(12); ry += radians(-12); }
            if (progress >= 0) {
                // Zero velocity at both ends, a held curious tilt, then a gentle nod back home.
                double envelope = Math.pow(Math.sin(Math.PI * progress), 2);
                ry += radians((float)(12 * envelope));
                rz += radians((float)(-11 * envelope));
                rx += radians((float)(7 * envelope * Math.sin(Math.PI * progress * 2)));
            }
        }
        String lower = n.name.toLowerCase(Locale.ROOT);
        if (progress >= 0 && (lower.equals("crest") || lower.equals("bone4") || lower.equals("tianxian")))
            rx += radians((float)(-12 * Math.pow(Math.sin(Math.PI * progress), 2)));
        matrices.pushPose();
        matrices.translate(values[3] + n.px, values[4] + n.py, values[5] + n.pz);
        matrices.mulPose(Axis.ZP.rotation(rz));matrices.mulPose(Axis.YP.rotation(ry));matrices.mulPose(Axis.XP.rotation(rx));
        matrices.scale(values[6], values[7], values[8]);matrices.translate(-n.px, -n.py, -n.pz);
        int cubeIndex=0;
        for (GeoCube cube : n.cubes) {
            int surfaceCube=cubeIndex++;
            matrices.pushPose();
            RenderUtils.translateToPivotPoint(matrices, cube);RenderUtils.rotateMatrixAroundCube(matrices, cube);
            RenderUtils.translateAwayFromPivotPoint(matrices, cube);
            for (GeoQuad quad : cube.quads()) if (quad != null) {
                if(labels!=null)labels.add(n.name+"#"+surfaceCube);
                Vector3f normal = matrices.last().normal().transform(new Vector3f(quad.normal())).normalize();
                RenderUtils.fixInvertedFlatCube(cube, normal);
                for (GeoVertex vertex : quad.vertices()) {
                    Vector3f v = matrices.last().pose().transformPosition(new Vector3f(vertex.position()));
                    out.add(v.x);out.add(v.y);out.add(v.z);out.add(vertex.texU());out.add(vertex.texV());
                    out.add(normal.x);out.add(normal.y);out.add(normal.z);
                }
            }
            matrices.popPose();
        }
        for (Node child : n.children) bakeNode(child, pose, progress, matrices, out,labels,display,touch,blend);
        matrices.popPose();
    }

    private static float[] transform(Node n,FigurineAnimationFrames.Transform frame,boolean animated){
        float[] v=animated?new float[]{n.brx,n.bry,n.brz,0,0,0,1,1,1}:new float[]{n.rx,n.ry,n.rz,n.x,n.y,n.z,n.sx,n.sy,n.sz};if(frame==null)return v;
        if(frame.rotation()!=null){v[0]=n.brx-radians(frame.rotation()[0]);v[1]=n.bry-radians(frame.rotation()[1]);v[2]=n.brz+radians(frame.rotation()[2]);}
        if(frame.position()!=null){v[3]=-frame.position()[0]/16;v[4]=frame.position()[1]/16;v[5]=frame.position()[2]/16;}
        if(frame.scale()!=null)System.arraycopy(frame.scale(),0,v,6,3);
        return v;
    }

    private static float[] animatedMesh(Rig rig,BirdFigurineData data,double time,double touchTime,double displayStart){
        double actionAge=(time-touchTime)*data.speed();
        double actionLength=data.touchAnimation().equals("gesture")?32:BirdFigurineAnimations.ticks(data.species(),data.touchAnimation())+8;
        if(data.displayAnimation().isEmpty()&&(touchTime<0||!data.animated()||data.touchAnimation().isEmpty()||actionAge<0||actionAge>=actionLength))return rig.still[data.pose()];
        var display=FigurineAnimationFrames.sample(data.species(),data.displayAnimation(),Math.max(0,time-displayStart)*data.speed(),data.loopDisplay());
        Map<String,FigurineAnimationFrames.Transform> touch=Map.of();float blend=0,gesture=-1;
        if(touchTime>=0&&data.animated()&&!data.touchAnimation().isEmpty()){
            double age=(time-touchTime)*data.speed();
            if(data.touchAnimation().equals("gesture")){if(age>=0&&age<=32)gesture=(float)(age/32);}
            else{
                double length=BirdFigurineAnimations.ticks(data.species(),data.touchAnimation());
                if(age>=0&&age<length+8){touch=FigurineAnimationFrames.sample(data.species(),data.touchAnimation(),age,false);
                    blend=(float)Math.min(Math.min(age/4,1),Math.max(0,(length+8-age)/8));blend=blend*blend*(3-2*blend);}
            }
        }
        var out=new FloatArrayList();var stack=new PoseStack();
        for(Node root:rig.roots)bakeNode(root,data.pose(),gesture,stack,out,null,display,touch,blend);
        return out.toFloatArray();
    }

    private static Bounds showBounds(Rig rig,BirdFigurineData data){
        return SHOW_BOUNDS.computeIfAbsent(new ShowKey(data.species(),data.pose(),data.displayAnimation(),data.touchAnimation()),key->{
            var bounds=new Bounds();bounds.add(rig.still[data.pose()]);
            if(data.touchAnimation().equals("gesture"))for(int i=0;i<=16;i++)bounds.add(bake(rig,data.pose(),i/16F));
            for(String id:List.of(data.displayAnimation(),data.touchAnimation()))if(!id.isEmpty()&&!id.equals("gesture")){
                int length=BirdFigurineAnimations.ticks(data.species(),id);
                for(int i=0;i<=40;i++){
                    var pose=FigurineAnimationFrames.sample(data.species(),id,length*i/40D,false);var out=new FloatArrayList();var stack=new PoseStack();
                    for(Node root:rig.roots)bakeNode(root,data.pose(),-1,stack,out,null,pose,Map.of(),0);bounds.add(out.toFloatArray());
                }
            }
            return bounds;
        });
    }
    private record Placement(float scale,double centerX,double centerY,double centerZ,double floor){}
    private static Matrix4f tilt(BirdFigurineData data){return new Matrix4f().rotateZ(radians(data.roll())).rotateX(radians(data.pitch()));}
    private static Placement placement(Bounds b,BirdFigurineData data){
        var m=tilt(data);var v=new Vector3f();double x=(b.minX+b.maxX)/2,y=(b.minY+b.maxY)/2,z=(b.minZ+b.maxZ)/2;var rotated=new Bounds();
        for(double px:new double[]{b.minX,b.maxX})for(double py:new double[]{b.minY,b.maxY})for(double pz:new double[]{b.minZ,b.maxZ}){
            m.transformPosition(v.set((float)(px-x),(float)(py-y),(float)(pz-z)));rotated.point(v.x,v.y,v.z);
        }
        float scale=data.size().modelScale(data.blank()?"sparrow":data.species());
        return new Placement(scale,x,y,z,rotated.minY);
    }
    public static void renderShowcase(PoseStack matrices,MultiBufferSource buffers,BirdFigurineData data,double time,double touchTime,int light,int overlay){
        renderShowcase(matrices,buffers,data,time,touchTime,0,light,overlay);
    }
    public static void renderShowcase(PoseStack matrices,MultiBufferSource buffers,BirdFigurineData data,double time,double touchTime,double displayStart,int light,int overlay){
        Rig rig=rig(data.blank()?"sparrow":data.species());
        float[] mesh=data.blank()?rig.still[0]:animatedMesh(rig,data,time,touchTime,displayStart);
        Bounds bounds=data.blank()?new Bounds():showBounds(rig,data);if(data.blank())bounds.add(mesh);
        Placement fit=placement(bounds,data);double floor=fit.floor;
        // The complete selected clips determine scale; an extreme keyframe can only lift, never enter its support.
        var m=tilt(data);var vertex=new Vector3f();for(int i=0;i<mesh.length;i+=8){m.transformPosition(vertex.set((float)(mesh[i]-fit.centerX),(float)(mesh[i+1]-fit.centerY),(float)(mesh[i+2]-fit.centerZ)));floor=Math.min(floor,vertex.y);}
        matrices.pushPose();matrices.translate(.5,.002-floor*fit.scale,.5);matrices.mulPose(Axis.YP.rotationDegrees(data.yaw()+180));
        matrices.scale(fit.scale,fit.scale,fit.scale);matrices.mulPose(Axis.ZP.rotationDegrees(data.roll()));matrices.mulPose(Axis.XP.rotationDegrees(data.pitch()));
        matrices.translate(-fit.centerX,-fit.centerY,-fit.centerZ);renderMesh(matrices,buffers,mesh,data.blank()?CLAY:rig.texture,light,overlay);matrices.popPose();
    }

    public static void renderBird(PoseStack matrices, MultiBufferSource buffers, BirdFigurineData data,
                                  float progress, int light, int overlay) {
        renderWithMaterial(matrices,buffers,data,progress,light,overlay,null);
    }

    public static void renderMaterialBird(PoseStack matrices, MultiBufferSource buffers, BirdFigurineData data,
                                           int light, int overlay, ResourceLocation material) {
        renderWithMaterial(matrices,buffers,data,-1,light,overlay,material);
    }

    private static void renderWithMaterial(PoseStack matrices, MultiBufferSource buffers, BirdFigurineData data,
                                            float progress, int light, int overlay, ResourceLocation material) {
        // An unconfigured photo figurine still has a visible bird silhouette, without a plinth.
        Rig rig = rig(data.blank() ? "sparrow" : data.species());
        float[] mesh = progress < 0 ? rig.still[data.pose()] : bake(rig, data.pose(), Math.min(1, progress));
        matrices.pushPose();
        matrices.translate(.5, .001, .5);
        matrices.mulPose(Axis.YP.rotationDegrees(data.yaw() + 180));
        float size = rig.scale * (data.small() ? .65F : 1);
        matrices.scale(size, size, size);matrices.translate(-rig.centerX, -rig.floor, -rig.centerZ);
        renderMesh(matrices,buffers,mesh,material==null?(data.blank()?CLAY:rig.texture):material,light,overlay);
        matrices.popPose();
    }

    /** Fit the projected silhouette, rather than the feet, to the centre of the inventory slot. */
    public static void renderGuiBird(PoseStack matrices,MultiBufferSource buffers,BirdFigurineData data,int light,int overlay){
        var rig=rig(data.blank()?"sparrow":data.species());var fit=rig.icons[data.pose()];
        matrices.pushPose();matrices.translate(.5,.5,.5);matrices.scale(fit.scale,fit.scale,fit.scale);
        matrices.translate(-fit.x,-fit.y,-fit.z);
        matrices.mulPose(Axis.XP.rotationDegrees(20));matrices.mulPose(Axis.YP.rotationDegrees(30));
        renderMesh(matrices,buffers,rig.still[data.pose()],data.blank()?CLAY:rig.texture,light,overlay);matrices.popPose();
    }
    private static IconFit fitIcon(float[] mesh){
        var rotation=new Matrix4f().rotateX(radians(20)).rotateY(radians(30));var vertex=new Vector3f();
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
        for(int i=0;i<mesh.length;i+=8){
            rotation.transformPosition(vertex.set(mesh[i],mesh[i+1],mesh[i+2]));
            minX=Math.min(minX,vertex.x);maxX=Math.max(maxX,vertex.x);minY=Math.min(minY,vertex.y);maxY=Math.max(maxY,vertex.y);minZ=Math.min(minZ,vertex.z);maxZ=Math.max(maxZ,vertex.z);
        }
        return new IconFit((minX+maxX)*.5,(minY+maxY)*.5,(minZ+maxZ)*.5,(float)(.80/Math.max(.001,Math.max(maxX-minX,maxY-minY))));
    }
    private record IconFit(double x,double y,double z,float scale){}
    private static void renderMesh(PoseStack matrices,MultiBufferSource buffers,float[] mesh,ResourceLocation texture,int light,int overlay){
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        Matrix4f matrix = matrices.last().pose();
        Vector3f normal = new Vector3f();
        for (int i = 0; i < mesh.length; i += 8) {
            normal.set(mesh[i+5],mesh[i+6],mesh[i+7]);matrices.last().normal().transform(normal).normalize();
            buffer.vertex(matrix,mesh[i],mesh[i+1],mesh[i+2]).color(255,255,255,255).uv(mesh[i+3],mesh[i+4])
                    .overlayCoords(overlay).uv2(light).normal(normal.x,normal.y,normal.z).endVertex();
        }
    }

    private record PreviewFit(Matrix4f view,Bounds bounds,float scale) {}
    private static PreviewFit previewFit(Rig rig,BirdFigurineData data,float[] mesh,int w,int h,float zoom,
                                          float cameraYaw,float cameraPitch,double time,double touchTime) {
        var view=new Matrix4f().rotateX(radians(cameraPitch)).rotateY(radians(cameraYaw))
                .rotateY(radians(data.yaw()+180)).rotateZ(radians(data.roll())).rotateX(radians(data.pitch()));
        var projected=new Bounds();var vertex=new Vector3f();
        double age=(time-touchTime)*data.speed();
        boolean touch=touchTime>=0&&age>=0&&age<(data.touchAnimation().equals("gesture")?32:BirdFigurineAnimations.ticks(data.species(),data.touchAnimation())+8);
        if(data.displayAnimation().isEmpty()&&!touch){
            // Fit the visible silhouette itself, not its feet or its physical block size.
            for(int i=0;i<mesh.length;i+=8){view.transformPosition(vertex.set(mesh[i],mesh[i+1],mesh[i+2]));projected.point(vertex.x,vertex.y,vertex.z);}
        }else{
            // One stable envelope for a complete animation, so the camera does not pump every frame.
            var b=showBounds(rig,data);
            for(double x:new double[]{b.minX,b.maxX})for(double y:new double[]{b.minY,b.maxY})for(double z:new double[]{b.minZ,b.maxZ}){
                view.transformPosition(vertex.set((float)x,(float)y,(float)z));projected.point(vertex.x,vertex.y,vertex.z);
            }
        }
        float scale=(float)Math.min(Math.max(1,w-24)/Math.max(.001,projected.maxX-projected.minX),
                Math.max(1,h-24)/Math.max(.001,projected.maxY-projected.minY))*zoom;
        return new PreviewFit(view,projected,scale);
    }

    public static void renderPreview(GuiGraphics graphics,BirdFigurineData data,int x,int y,int w,int h,float zoom,
                                     float cameraYaw,float cameraPitch,double time,double touchTime,double displayStart){
        var rig=rig(data.blank()?"sparrow":data.species());var mesh=data.blank()?rig.still[0]:animatedMesh(rig,data,time,touchTime,displayStart);
        var fit=previewFit(rig,data,mesh,w,h,zoom,cameraYaw,cameraPitch,time,touchTime);var b=fit.bounds;
        graphics.flush();var matrices=graphics.pose();matrices.pushPose();
        matrices.translate(x+w/2D,y+h/2D,200);matrices.scale(fit.scale,-fit.scale,fit.scale);
        matrices.translate(-(b.minX+b.maxX)/2,-(b.minY+b.maxY)/2,-(b.minZ+b.maxZ)/2);
        matrices.mulPose(Axis.XP.rotationDegrees(cameraPitch));matrices.mulPose(Axis.YP.rotationDegrees(cameraYaw));
        matrices.mulPose(Axis.YP.rotationDegrees(data.yaw()+180));matrices.mulPose(Axis.ZP.rotationDegrees(data.roll()));matrices.mulPose(Axis.XP.rotationDegrees(data.pitch()));
        Lighting.setupForEntityInInventory();
        try{
            var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
            renderMesh(matrices,buffers,mesh,data.blank()?CLAY:rig.texture,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);buffers.endBatch();
        }finally{matrices.popPose();Lighting.setupFor3DItems();}
    }

    /** Pixel bounds relative to the preview centre, using the same camera as the menu. */
    public static double[] previewBounds(BirdFigurineData data,int w,int h,float zoom,float yaw,float pitch,double time,double touchTime){
        var rig=rig(data.blank()?"sparrow":data.species());var mesh=data.blank()?rig.still[0]:animatedMesh(rig,data,time,touchTime,0);
        var fit=previewFit(rig,data,mesh,w,h,zoom,yaw,pitch,time,touchTime);var b=fit.bounds;var actual=new Bounds();var v=new Vector3f();
        for(int i=0;i<mesh.length;i+=8){fit.view.transformPosition(v.set(mesh[i],mesh[i+1],mesh[i+2]));
            actual.point((v.x-(b.minX+b.maxX)/2)*fit.scale,(v.y-(b.minY+b.maxY)/2)*fit.scale,0);}
        return new double[]{actual.minX,actual.minY,actual.maxX,actual.maxY};
    }

    /** Targeted QA diagnostics, expressed in block units after the same fitting transform as rendering. */
    public static double[] bounds(BirdFigurineData data, float progress) {
        Rig rig = rig(data.blank() ? "sparrow" : data.species());Bounds b = new Bounds();
        b.add(progress < 0 ? rig.still[data.pose()] : bake(rig, data.pose(), progress));
        double s = rig.scale*(data.small() ? .65 : 1);
        return new double[]{(b.minX-rig.centerX)*s,(b.minY-rig.floor)*s+.001,(b.minZ-rig.centerZ)*s,
                (b.maxX-rig.centerX)*s,(b.maxY-rig.floor)*s+.001,(b.maxZ-rig.centerZ)*s};
    }

    /** Same showcase transform as the world renderer, for checking authored clips against their support. */
    public static double[] showcaseBounds(BirdFigurineData data,double time,double touchTime){
        var rig=rig(data.blank()?"sparrow":data.species());var mesh=data.blank()?rig.still[0]:animatedMesh(rig,data,time,touchTime,0);
        var b=data.blank()?new Bounds():showBounds(rig,data);if(data.blank())b.add(mesh);var fit=placement(b,data);var rotation=tilt(data);var v=new Vector3f();double floor=fit.floor;
        for(int i=0;i<mesh.length;i+=8){rotation.transformPosition(v.set((float)(mesh[i]-fit.centerX),(float)(mesh[i+1]-fit.centerY),(float)(mesh[i+2]-fit.centerZ)));floor=Math.min(floor,v.y);}
        var result=new Bounds();var yaw=new Matrix4f().rotateY(radians(data.yaw()+180));
        for(int i=0;i<mesh.length;i+=8){rotation.transformPosition(v.set((float)(mesh[i]-fit.centerX),(float)(mesh[i+1]-fit.centerY),(float)(mesh[i+2]-fit.centerZ)));yaw.transformPosition(v);
            result.point(.5+v.x*fit.scale,.002+(v.y-floor)*fit.scale,.5+v.z*fit.scale);}
        return new double[]{result.minX,result.minY,result.minZ,result.maxX,result.maxY,result.maxZ};
    }

    private record Node(String name, float px,float py,float pz,float rx,float ry,float rz,float x,float y,float z,
                        float sx,float sy,float sz,float brx,float bry,float brz,List<GeoCube> cubes,List<Node> children) { }
    private static final class Rig {
        final ResourceLocation texture;final List<Node> roots;final float[][] still = new float[3][];
        final IconFit[] icons=new IconFit[3];
        double floor,centerX,centerZ;float scale;
        Rig(ResourceLocation texture,List<Node> roots){this.texture=texture;this.roots=roots;}
    }
    private static final class Bounds {
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
        void point(double x,double y,double z){minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);}
        void add(float[] mesh){for(int i=0;i<mesh.length;i+=8){minX=Math.min(minX,mesh[i]);maxX=Math.max(maxX,mesh[i]);
            minY=Math.min(minY,mesh[i+1]);maxY=Math.max(maxY,mesh[i+1]);minZ=Math.min(minZ,mesh[i+2]);maxZ=Math.max(maxZ,mesh[i+2]);}}
    }
}
