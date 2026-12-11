package EdDYON.guaniao.world;

import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Folded strata and rotated rock voids, evaluated before surface rules and structure placement. */
public final class AvianBasinCliffs {
    public record Site(AvianBasinShape.Basin basin,int id,double angle,double height,Vec3 front,Vec3 outer,Vec3 tangent,double tilt){
        public Vec3 at(double u,double v,double depth){return front.add(tangent.scale(u)).add(0,v,0).add(outer.scale(depth));}
    }
    private AvianBasinCliffs(){}
    public static double bed(AvianBasinShape.Basin b,double x,double y,double z){
        double u=(x-b.x())*Math.cos(b.phase())+(z-b.z())*Math.sin(b.phase());
        return y-u*.39+5.5*Math.sin(u/83+b.phase())+2.2*Math.cos((x+z)/61.0);
    }
    public static double offset(AvianBasinShape.Shape shape,int x,int y,int z){
        if(shape==null||y<18||y>148)return 0;
        var b=shape.basin();double dx=(x-b.x())/b.rx(),dz=(z-b.z())/b.rz(),angle=Math.atan2(dz,dx);
        double actualRadius=Math.hypot(dx,dz)/(1+.045*Math.sin(angle*3+b.phase())+.025*Math.cos(angle*5-b.phase()));
        if(actualRadius<.82||actualRadius>1.10)return 0;
        double mask=AvianBasinShape.smooth(.82,.88,actualRadius)*(1-AvianBasinShape.smooth(1.04,1.10,actualRadius))
                *AvianBasinShape.smooth(18,32,y)*(1-AvianBasinShape.smooth(128,148,y));
        double layer=bed(b,x,y,z);
        double u=(x-b.x())*Math.cos(b.phase())+(z-b.z())*Math.sin(b.phase());
        double v=-(x-b.x())*Math.sin(b.phase())+(z-b.z())*Math.cos(b.phase());
        double warp=.014*Math.sin(u/57+b.phase())*Math.cos(v/91-b.phase())+.006*Math.sin(u/23+v/49+b.phase());
        double radius=actualRadius+warp;
        double shoulders=30*AvianBasinShape.smooth(.884,.904,radius)+36*AvianBasinShape.smooth(.944,.968,radius)
                -66*AvianBasinShape.smooth(.86,1.015,actualRadius);
        double gate1=Math.IEEEremainder(angle-b.phase(),Math.PI*2),gate2=Math.IEEEremainder(angle-b.phase()-Math.PI*.93,Math.PI*2);
        double gate=Math.max(Math.exp(-Math.pow(gate1/.11,2)),Math.exp(-Math.pow(gate2/.13,2)));
        double seam=Math.sin(u/91+v/137+b.phase());
        // Broad horizontal shoulders keep strata attached to the hill; only the sparse grottoes cut deep voids.
        return mask*((1-gate*.87)*shoulders+3*Math.sin(layer/8+.35*Math.sin(v/67))-8*Math.exp(-seam*seam/.025));
    }
    public static double sculpt(AvianBasinTerrain.Context context,AvianBasinShape.Shape shape,int x,int y,int z,double distance){
        if(shape==null||shape.radius()<.82||shape.radius()>1.10||y<18||y>148)return distance;
        distance+=offset(shape,x,y,z);
        for(var site:context.cliffs(shape.basin()))distance=carve(site,x,y,z,distance);
        return distance;
    }
    private static double carve(Site site,int x,int y,int z,double distance){
        double dx=x-site.front.x,dy=y-site.height,dz=z-site.front.z;
        if(Math.abs(dy)>23||dx*dx+dz*dz>48*48)return distance;
        double u=dx*site.tangent.x+dz*site.tangent.z,w=dx*site.outer.x+dz*site.outer.z;
        double sin=Math.sin(site.tilt),cos=Math.cos(site.tilt),a=u*cos+dy*sin,v=dy*cos-u*sin;
        double width=site.id==2?17:site.id==3?8:12,height=site.id==3?11:8;
        double q=Math.sqrt(a*a/(width*width)+v*v/(height*height)+(w-7)*(w-7)/(21*21));
        return Math.min(distance,(q-1)*11);
    }
    static boolean rockAt(Site site,net.minecraft.core.BlockPos p){
        var shape=AvianBasinShape.sample(site.basin,p.getX(),p.getZ());
        return carve(site,p.getX(),p.getY(),p.getZ(),interpolatedHeight(site.basin,p.getX(),p.getZ())-p.getY()+offset(shape,p.getX(),p.getY(),p.getZ()))>0;
    }
    static List<Site> selectSites(AvianBasinTerrain.Context context,AvianBasinShape.Basin b){
        var result=new ArrayList<Site>();
        for(int id=0;id<4;id++){
            double preferred=b.phase()+.66+id*Math.PI*.5+.08*Math.sin(b.phase()+id),height=id==3?92:(id==2?70:53)+7*Math.sin(b.phase()+id*1.7);
            for(int attempt=0;attempt<53;attempt++){
                double angle=preferred+(attempt==0?0:(attempt+1)/2*.12*(attempt%2==0?-1:1));
                if(result.stream().anyMatch(s->Math.abs(Math.IEEEremainder(angle-s.angle,Math.PI*2))<.34))continue;
                var front=surface(b,angle,height,0);var outer=new Vec3(Math.cos(angle)/b.rx(),0,Math.sin(angle)/b.rz()).normalize();var tangent=new Vec3(-outer.z,0,outer.x);
                var candidate=new Site(b,id,angle,height,front,outer,tangent,Math.toRadians(id%2==0?24:-19));
                if(!fits(context,candidate))continue;
                result.add(candidate);break;
            }
        }
        return List.copyOf(result);
    }
    private static boolean fits(AvianBasinTerrain.Context context,Site site){
        for(int u:new int[]{-38,-19,0,19,38})for(int v:new int[]{-12,0,12}){
            var face=surface(site.basin,site.angle,site.height+v,u);
            var p=net.minecraft.core.BlockPos.containing(face);
            var column=context.column(p.getX(),p.getZ());
            if(column.weight()<.999999||column.shape()==null)return false;
            double residual=interpolatedHeight(site.basin,p.getX(),p.getZ())-p.getY()+offset(column.shape(),p.getX(),p.getY(),p.getZ());
            if(Math.abs(residual)>4)return false;
            for(int depth:new int[]{-8,30}){
                var check=face.add(site.outer.scale(depth));var c=context.column(Mth.floor(check.x),Mth.floor(check.z));
                if(c.weight()<.999999||c.shape()==null)return false;
            }
        }
        return true;
    }
    public static Vec3 surface(AvianBasinShape.Basin b,double angle,double y,double tangentOffset){return surface(b,angle,y,tangentOffset,null);}
    public static Vec3 surface(Site site,double y,double tangentOffset,boolean caves){return surface(site.basin,site.angle,y,tangentOffset,caves?site:null);}
    private static Vec3 surface(AvianBasinShape.Basin b,double angle,double y,double tangentOffset,Site cave){
        double a=angle+tangentOffset/((b.rx()+b.rz())*.5),low=.78,high=1.07;
        for(int n=0;n<17;n++){
            double r=(low+high)*.5;int x=Mth.floor(b.x()+Math.cos(a)*b.rx()*r),z=Mth.floor(b.z()+Math.sin(a)*b.rz()*r);
            var shape=AvianBasinShape.sample(b,x,z);double distance=interpolatedHeight(b,x,z)-y;
            distance+=offset(shape,x,Mth.floor(y),z);if(cave!=null)distance=carve(cave,x,Mth.floor(y),z,distance);
            if(distance>0)high=r;else low=r;
        }
        double r=(low+high)*.5;return new Vec3(b.x()+Math.cos(a)*b.rx()*r,y,b.z()+Math.sin(a)*b.rz()*r);
    }
    public static double interpolatedHeight(AvianBasinShape.Basin b,int x,int z){
        int qx=Math.floorDiv(x-2,4)*4+2,qz=Math.floorDiv(z-2,4)*4+2;double tx=(x-qx)/4.0,tz=(z-qz)/4.0;
        return Mth.lerp(tz,Mth.lerp(tx,AvianBasinShape.sample(b,qx,qz).height(),AvianBasinShape.sample(b,qx+4,qz).height()),
                Mth.lerp(tx,AvianBasinShape.sample(b,qx,qz+4).height(),AvianBasinShape.sample(b,qx+4,qz+4).height()));
    }
}
