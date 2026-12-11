package EdDYON.guaniao.client.figurine;

import java.util.*;
import org.joml.Vector3f;

/** Resolve coincident authored cards before subdivision; retain one two-sided surface and stable inset layers. */
final class AvianSculpturePlanes {
    record Plan(boolean[] skip,Vector3f[] offsets){}
    private record Face(int index,String key,String plane,float area,float x0,float y0,float x1,float y1,Vector3f normal,int priority){}
    private record Layer(Face face,int depth){}
    private AvianSculpturePlanes(){}
    static Plan prepare(float[] raw,String[] bones,float scale,Set<String> details){
        int count=raw.length/32;boolean[] skip=new boolean[count];var offsets=new Vector3f[count];var winners=new HashMap<String,Face>();
        for(int n=0;n<count;n++){
            offsets[n]=new Vector3f();int at=n*32;var points=new Vector3f[4];var keys=new ArrayList<String>();
            for(int k=0;k<4;k++){int i=at+k*8;var p=new Vector3f(raw[i],raw[i+1],raw[i+2]).mul(scale);points[k]=p;keys.add(Math.round(p.x*10000)+","+Math.round(p.y*10000)+","+Math.round(p.z*10000));}
            var u=new Vector3f(points[1]).sub(points[0]);var v=new Vector3f(points[3]).sub(points[0]);var cross=new Vector3f(u).cross(v);float area=cross.length();
            if(area<.00000001F){skip[n]=true;continue;}var normal=new Vector3f(cross).normalize();
            if(Math.abs(normal.x)>1e-5?normal.x<0:Math.abs(normal.y)>1e-5?normal.y<0:normal.z<0)normal.negate();
            int drop=Math.abs(normal.x)>Math.abs(normal.y)&&Math.abs(normal.x)>Math.abs(normal.z)?0:Math.abs(normal.y)>Math.abs(normal.z)?1:2;
            float x0=Float.POSITIVE_INFINITY,y0=x0,x1=-x0,y1=-x0;for(var p:points){float x=drop==0?p.y:p.x,y=drop==2?p.y:p.z;x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y);}
            Collections.sort(keys);String key=keys.toString(),plane=Math.round(normal.x*10000)+","+Math.round(normal.y*10000)+","+Math.round(normal.z*10000)+","+Math.round(normal.dot(points[0])*500);
            var lightNormal=new Vector3f(raw[at+5],raw[at+6],raw[at+7]).normalize();var face=new Face(n,key,plane,area,x0,y0,x1,y1,lightNormal,details.contains(bones[n])?1:0);var previous=winners.get(key);
            if(previous==null)winners.put(key,face);else if(face.priority>previous.priority){skip[previous.index]=true;winners.put(key,face);}else skip[n]=true;
        }
        var faces=new ArrayList<>(winners.values());faces.sort(Comparator.comparingDouble((Face f)->-f.area).thenComparingInt(Face::index));var planes=new HashMap<String,List<Layer>>();
        for(var face:faces){var layers=planes.computeIfAbsent(face.plane,k->new ArrayList<>());int depth=0;Vector3f outward=face.normal;
            for(var placed:layers){var other=placed.face;if(Math.min(face.x1,other.x1)-Math.max(face.x0,other.x0)>.0001&&Math.min(face.y1,other.y1)-Math.max(face.y0,other.y0)>.0001){depth=Math.max(depth,placed.depth+1);outward=layers.get(0).face.normal;}}
            offsets[face.index]=new Vector3f(outward).mul(depth*.015F);layers.add(new Layer(face,depth));
        }
        return new Plan(skip,offsets);
    }
}
