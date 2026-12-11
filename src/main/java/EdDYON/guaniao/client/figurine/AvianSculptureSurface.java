package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.*;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Subtract opaque terrain from the posed surface, retaining the authored silhouette, UVs and material patches. */
final class AvianSculptureSurface {
    final AvianSculptureVisuals.Mesh original,mesh;final Matrix4f transform;
    final Map<BlockPos,BlockState> terrain;private long checkedTick;
    private record Vertex(float x,float y,float z,float u,float v){
        float axis(int axis){return axis==0?x:axis==1?y:z;}
        Vertex lerp(Vertex other,float t){return new Vertex(x+(other.x-x)*t,y+(other.y-y)*t,z+(other.z-z)*t,u+(other.u-u)*t,v+(other.v-v)*t);}
    }
    private AvianSculptureSurface(AvianSculptureVisuals.Mesh original,AvianSculptureVisuals.Mesh mesh,Matrix4f transform,Map<BlockPos,BlockState> terrain,long tick){this.original=original;this.mesh=mesh;this.transform=transform;this.terrain=terrain;checkedTick=tick;}
    boolean matches(AvianSculptureBlockEntity bird,AvianSculptureVisuals.Mesh raw,Matrix4f matrix){
        if(original!=raw||!transform.equals(matrix))return false;var level=bird.getLevel();if(level==null||checkedTick==level.getGameTime())return true;checkedTick=level.getGameTime();
        for(var entry:terrain.entrySet())if(level.getBlockState(entry.getKey())!=entry.getValue())return false;return true;
    }
    static AvianSculptureSurface bake(AvianSculptureBlockEntity bird,AvianSculptureVisuals.Mesh raw,Matrix4f transform){
        var level=bird.getLevel();var origin=bird.getBlockPos();var terrain=new HashMap<BlockPos,BlockState>();var vertices=new FloatArrayList();var patches=new ArrayList<AvianSculpturePalette.Patch>();
        var normals=new Matrix3f(transform).invert().transpose();float[] bounds={Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY};
        var source=raw.vertices();
        for(int at=0;at<source.length;at+=32){
            var polygon=new ArrayList<Vertex>();float minX=Float.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=-minX,maxY=-minX,maxZ=-minX;
            for(int n=0;n<4;n++){int i=at+n*8;var p=transform.transformPosition(new Vector3f(source[i],source[i+1],source[i+2]));polygon.add(new Vertex(p.x,p.y,p.z,source[i+3],source[i+4]));minX=Math.min(minX,p.x);minY=Math.min(minY,p.y);minZ=Math.min(minZ,p.z);maxX=Math.max(maxX,p.x);maxY=Math.max(maxY,p.y);maxZ=Math.max(maxZ,p.z);}
            List<List<Vertex>> pieces=new ArrayList<>();pieces.add(polygon);
            if(level!=null){
                for(int x=(int)Math.floor(minX-.003);x<=Math.floor(maxX+.003);x++)for(int y=(int)Math.floor(minY-.003);y<=Math.floor(maxY+.003);y++)for(int z=(int)Math.floor(minZ-.003);z<=Math.floor(maxZ+.003);z++){
                    var p=origin.offset(x,y,z);var state=terrain.computeIfAbsent(p,level::getBlockState);if(!state.isSolidRender(level,p)||pieces.isEmpty())continue;
                    var outside=new ArrayList<List<Vertex>>();for(var piece:pieces)subtract(piece,x-.003F,y-.003F,z-.003F,x+1.003F,y+1.003F,z+1.003F,outside);pieces=outside;
                }
            }
            var normal=normals.transform(new Vector3f(source[at+5],source[at+6],source[at+7])).normalize();
            for(var piece:pieces){
                if(piece.size()==4)quad(vertices,patches,raw.patches()[at/32],normal,bounds,piece.get(0),piece.get(1),piece.get(2),piece.get(3));
                else for(int n=1;n+1<piece.size();n++)quad(vertices,patches,raw.patches()[at/32],normal,bounds,piece.get(0),piece.get(n),piece.get(n+1),piece.get(n+1));
            }
        }
        double[] extent=new double[6];for(int n=0;n<6;n++)extent[n]=Float.isFinite(bounds[n])?bounds[n]:0;
        var mesh=new AvianSculptureVisuals.Mesh(vertices.toFloatArray(),extent,raw.originalQuads(),patches.toArray(AvianSculpturePalette.Patch[]::new));
        return new AvianSculptureSurface(raw,mesh,new Matrix4f(transform),terrain,level==null?0:level.getGameTime());
    }
    private static void subtract(List<Vertex> polygon,float x0,float y0,float z0,float x1,float y1,float z1,List<List<Vertex>> outside){
        List<Vertex> remaining=polygon;float[] planes={x0,x1,y0,y1,z0,z1};
        for(int face=0;face<6&&!remaining.isEmpty();face++){int axis=face/2;float direction=face%2==0?-1:1,boundary=planes[face];
            var visible=clip(remaining,axis,boundary,direction,true);if(visible.size()>=3)outside.add(visible);remaining=clip(remaining,axis,boundary,direction,false);
        }
    }
    private static List<Vertex> clip(List<Vertex> polygon,int axis,float boundary,float direction,boolean outside){
        var result=new ArrayList<Vertex>();for(int n=0;n<polygon.size();n++){
            var a=polygon.get(n);var b=polygon.get((n+1)%polygon.size());float da=(a.axis(axis)-boundary)*direction,db=(b.axis(axis)-boundary)*direction;
            boolean keepA=outside?da>=0:da<=0,keepB=outside?db>=0:db<=0;if(keepA)result.add(a);if(keepA!=keepB)result.add(a.lerp(b,da/(da-db)));
        }return result;
    }
    private static void quad(FloatArrayList vertices,List<AvianSculpturePalette.Patch> patches,AvianSculpturePalette.Patch patch,Vector3f normal,float[] bounds,Vertex... points){
        for(var p:points){vertices.add(p.x);vertices.add(p.y);vertices.add(p.z);vertices.add(p.u);vertices.add(p.v);vertices.add(normal.x);vertices.add(normal.y);vertices.add(normal.z);
            bounds[0]=Math.min(bounds[0],p.x);bounds[1]=Math.min(bounds[1],p.y);bounds[2]=Math.min(bounds[2],p.z);bounds[3]=Math.max(bounds[3],p.x);bounds[4]=Math.max(bounds[4],p.y);bounds[5]=Math.max(bounds[5],p.z);
        }patches.add(patch);
    }
}
