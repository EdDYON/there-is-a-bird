package EdDYON.guaniao.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A few slowly drifting, translucent patches above the spring, using vanilla smoke sprites. */
public final class AvianMistParticle extends TextureSheetParticle {
    private final float size;
    private AvianMistParticle(ClientLevel level,double x,double y,double z,double dx,double dy,double dz,SpriteSet sprites){
        super(level,x,y,z,0,0,0);pickSprite(sprites);hasPhysics=false;gravity=0;friction=1;
        xd=dx;yd=dy;zd=dz;lifetime=100+random.nextInt(60);size=2.8F+random.nextFloat()*2.4F;quadSize=size;
        rCol=.68F;gCol=.79F;bCol=.77F;alpha=0;roll=random.nextFloat()*Mth.TWO_PI;oRoll=roll;
    }
    @Override public void tick(){
        super.tick();float progress=age/(float)lifetime;
        alpha=.045F*Mth.sin(Mth.clamp(progress,0,1)*Mth.PI);quadSize=size*(.8F+progress*.3F);
    }
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    public static final class Provider implements ParticleProvider<SimpleParticleType>{
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites){this.sprites=sprites;}
        @Override public Particle createParticle(SimpleParticleType type,ClientLevel level,double x,double y,double z,double dx,double dy,double dz){
            return new AvianMistParticle(level,x,y,z,dx,dy,dz,sprites);
        }
    }
}
