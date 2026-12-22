package com.ponyrpg.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Animated six-sided beam, local +Z. Render with lightning QUADS. */
public final class BeamModel {
    private static final int SIDES = 6;

    /** Базовый радиус оболочки луча (блоки). Общий с магическим выстрелом. */
    public static final float BASE_RADIUS = 0.14f;
    public void render(PoseStack ps, VertexConsumer vc, float len, float time, float phase, int magic, boolean hit) {
        if (len < 0.05f) return;
        Matrix4f m = ps.last().pose();
        float r=((magic>>16)&255)/255f, g=((magic>>8)&255)/255f, b=(magic&255)/255f;
        float cr=r+(1-r)*.75f, cg=g+(1-g)*.75f, cb=b+(1-b)*.75f;
        int n=Math.max(1,Mth.ceil(len/.5f));
        float pulse=.75f+.25f*Mth.sin(time*9+phase);
        for(int i=0;i<n;i++){
            float z0=len*i/n,z1=len*(i+1)/n;
            float w0=width(z0,len,time,phase),w1=width(z1,len,time,phase);
            float a0=time*2.2f+z0*.9f+phase,a1=time*2.2f+z1*.9f+phase;
            tube(m,vc,z0,z1,w0,w1,a0,a1,r,g,b,.38f*pulse);
            tube(m,vc,z0,z1,w0*.38f,w1*.38f,a0,a1,cr,cg,cb,.95f);
        }
        float tip=.10f+.025f*Mth.sin(time*8+phase);
        crystal(m,vc,0,tip,cr,cg,cb,.9f);
        crystal(m,vc,0,tip*1.9f,r,g,b,.35f);
        if(hit){
            float f=.22f+.06f*Mth.sin(time*11+phase);
            crystal(m,vc,len,f,cr,cg,cb,.8f);
            crystal(m,vc,len,f*1.8f,r,g,b,.3f);
        }
    }
    private static float width(float z,float len,float t,float p){
        return BASE_RADIUS*(1+.18f*Mth.sin(t*6-z*1.4f+p))*Mth.clamp((len-z)/.6f,.25f,1f)*Mth.clamp(z/.35f,.45f,1f);
    }
    private static void tube(Matrix4f m,VertexConsumer v,float z0,float z1,float r0,float r1,float a0,float a1,float r,float g,float b,float a){
        for(int s=0;s<SIDES;s++){
            float t0=a0+(float)(s*Math.PI*2/SIDES),t1=a0+(float)((s+1)*Math.PI*2/SIDES);
            float u0=a1+(float)(s*Math.PI*2/SIDES),u1=a1+(float)((s+1)*Math.PI*2/SIDES);
            quad(m,v,r0*Mth.cos(t0),r0*Mth.sin(t0),z0,r0*Mth.cos(t1),r0*Mth.sin(t1),z0,r1*Mth.cos(u1),r1*Mth.sin(u1),z1,r1*Mth.cos(u0),r1*Mth.sin(u0),z1,r,g,b,a);
        }
    }
    private static void crystal(Matrix4f m,VertexConsumer v,float z,float rad,float r,float g,float b,float a){
        for(int s=0;s<4;s++){
            float t=(float)(s*Math.PI/2),u=(float)((s+1)*Math.PI/2);
            float x=rad*Mth.cos(t),y=rad*Mth.sin(t),xx=rad*Mth.cos(u),yy=rad*Mth.sin(u);
            quad(m,v,x,y,z,xx,yy,z,0,0,z+rad*1.6f,0,0,z+rad*1.6f,r,g,b,a);
            quad(m,v,xx,yy,z,x,y,z,0,0,z-rad*1.6f,0,0,z-rad*1.6f,r,g,b,a);
        }
    }
    private static void quad(Matrix4f m,VertexConsumer v,float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz,float r,float g,float b,float a){
        v.vertex(m,ax,ay,az).color(r,g,b,a).endVertex();
        v.vertex(m,bx,by,bz).color(r,g,b,a).endVertex();
        v.vertex(m,cx,cy,cz).color(r,g,b,a).endVertex();
        v.vertex(m,dx,dy,dz).color(r,g,b,a).endVertex();
        v.vertex(m,dx,dy,dz).color(r,g,b,a).endVertex();
        v.vertex(m,cx,cy,cz).color(r,g,b,a).endVertex();
        v.vertex(m,bx,by,bz).color(r,g,b,a).endVertex();
        v.vertex(m,ax,ay,az).color(r,g,b,a).endVertex();
    }
}
