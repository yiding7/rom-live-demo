package com.xeo;

import java.nio.*;
import static java.lang.Math.*;

/** Continuous ivory skin. +Z faces the player, the tip curls towards -X and -Z. */
final class LittleX {
    private static final int SLICES=112, DOME=48;
    // Distance from the star and rise from the floor of the X towards the rim.
    private static final float[] PROFILE={
        0,0, .32f,0, .59f,0, .76f,0, .82f,.018f, .86f,.08f, .90f,.26f,
        .93f,.55f, .95f,.84f, .97f,.945f, 1,.988f, 1.035f,1
    };

    private static double smooth(double lo,double hi,double value){
        double u=max(0,min(1,(value-lo)/(hi-lo)));
        return u*u*(3-2*u);
    }
    private static void sculpt(float[] p,double x,double y,double z){
        // Keep the unbent surface as material coordinates for the inset face and side wells.
        p[6]=(float)x;p[7]=(float)y;p[8]=(float)z;
        double crown=smooth(.59,1.036,y);
        double curl=smooth(.65,.984,y);
        double width=.96-.14*y-.10*y*y+.42*curl-.19*smooth(.88,1,y);
        double port=hypot(y-.035,z);
        double recess=.087*(1-smooth(.18,.305,port));
        p[0]=(float)(x*(width-recess)+.075*y-.60*curl);
        p[1]=(float)(y*(1-.09*y*y)+.43*crown-.02*x*crown);
        p[2]=(float)(z*(.92-.09*y)-.25*curl);
    }

    static FloatBuffer mesh(){
        int lip=PROFILE.length/2-1, rings=lip+DOME;
        float[][][] v=new float[SLICES][rings+1][9];
        for(int i=0;i<SLICES;i++){
            double a=2*PI*i/SLICES;
            double radius=.510-.155*cos(4*a);
            double start=asin(radius*PROFILE[2*lip]);
            for(int j=0;j<=rings;j++){
                double r,z;
                if(j<lip){
                    r=radius*PROFILE[2*j];
                    z=.57+(sqrt(1-r*r)-.57)*PROFILE[2*j+1];
                }else{
                    double b=start+(PI-start)*(j-lip)/DOME;
                    r=sin(b);z=cos(b);
                }
                sculpt(v[i][j],r*cos(a),r*sin(a),z);
            }
        }
        // Take both tangents on the shaped skin, including the inside of the curl.
        for(int i=0;i<SLICES;i++)for(int j=0;j<=rings;j++){
            float[] p=v[i][j];
            if(j==0 || j==rings){
                p[4]=j==0?.051f:.098f;
                p[5]=j==0?1:-1;
                continue;
            }
            float[] a=v[i][j-1],b=v[i][j+1],c=v[(i+SLICES-1)%SLICES][j],d=v[(i+1)%SLICES][j];
            for(int k=0;k<3;k++){
                int u=(k+1)%3,w=(k+2)%3;
                p[k+3]=(b[u]-a[u])*(d[w]-c[w])-(b[w]-a[w])*(d[u]-c[u]);
            }
        }
        FloatBuffer buf=ByteBuffer.allocateDirect(SLICES*rings*6*9*Float.BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int i=0;i<SLICES;i++)for(int j=0;j<rings;j++){
            float[][] a=v[i],b=v[(i+1)%SLICES];
            buf.put(a[j]).put(a[j+1]).put(b[j+1]).put(a[j]).put(b[j+1]).put(b[j]);
        }
        return buf;
    }

    static float hover(float clock,float idle){
        return .085f*(float)sin(3.6*clock)+.019f*(float)sin(1.8*clock+.6)
                +idle*.03f*(float)sin(2.4*clock);
    }
    static void draw(Arena a,float x,float y,float yaw,float scale,float clock,float duck,float lean,float idle){
        float lift=hover(clock,idle)*(1-.72f*duck);
        float breath=.026f*(float)sin(3.6*clock-.85);
        float center=1.02f+lift-.38f*duck;
        float roll=(2.5f+idle*2)*(float)sin(1.8*clock)+lean*14;
        float pitch=(1-idle)*(9+lean*lean*3)+2.4f*(float)cos(clock*3.6);
        float width=.76f+.07f*duck-.5f*breath;
        a.group(x,y+center*scale,0,yaw,roll,scale);
        a.draw(Arena.BODY,-1,0,0,0,width,.76f-.34f*duck+breath,width,0xfffff6ef,pitch,0);
        a.ungroup();
    }
}
