package com.xeo;

import java.nio.*;
import static java.lang.Math.*;

/** One continuous surface, from the deep X floor across its lip to the back pole. */
final class LittleX {
    private static final int SLICES=96, DOME=32;
    // Fraction of the opening radius and fraction of the climb from the floor to the sphere.
    private static final float[] PROFILE={
        0,0, .32f,0, .59f,0, .76f,0, .82f,.018f, .86f,.08f, .90f,.26f,
        .93f,.55f, .95f,.84f, .97f,.945f, 1,.988f, 1.035f,1
    };

    static FloatBuffer mesh(){
        int lip=PROFILE.length/2-1, rings=lip+DOME;
        float[][][] v=new float[SLICES][rings+1][6];
        for(int i=0;i<SLICES;i++){
            double a=2*PI*i/SLICES;
            // Four rounded lobes at 45 degrees. Keep the outside perfectly spherical.
            double radius=.555-.178*cos(4*a);
            double start=asin(radius*PROFILE[2*lip]);
            for(int j=0;j<=rings;j++){
                double r,z;
                if(j<lip){
                    r=radius*PROFILE[2*j];
                    z=.29+(sqrt(1-r*r)-.29)*PROFILE[2*j+1];
                }else{
                    double b=start+(PI-start)*(j-lip)/DOME;
                    r=sin(b);z=cos(b);
                }
                float[] p=v[i][j];
                p[0]=(float)(r*cos(a));p[1]=(float)(r*sin(a));p[2]=(float)z;
            }
        }
        for(int i=0;i<SLICES;i++)for(int j=0;j<=rings;j++){
            float[] p=v[i][j];
            if(j>=lip){System.arraycopy(p,0,p,3,3);continue;}
            if(j<=2){p[5]=1;continue;}
            float[] a=v[i][j-1],b=v[i][j+1],c=v[(i+SLICES-1)%SLICES][j],d=v[(i+1)%SLICES][j];
            for(int k=0;k<3;k++){
                int u=(k+1)%3,w=(k+2)%3;
                p[k+3]=(b[u]-a[u])*(d[w]-c[w])-(b[w]-a[w])*(d[u]-c[u]);
            }
        }
        FloatBuffer buf=ByteBuffer.allocateDirect(SLICES*rings*6*6*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int i=0;i<SLICES;i++)for(int j=0;j<rings;j++){
            float[][] a=v[i],b=v[(i+1)%SLICES];
            buf.put(a[j]).put(a[j+1]).put(b[j+1]).put(a[j]).put(b[j+1]).put(b[j]);
        }
        return buf;
    }

    static float hover(float clock,float idle){
        return (.048f+.042f*idle)*(float)sin(clock*2.4f);
    }
    static void draw(Arena a,float x,float y,float yaw,float scale,float clock,float duck,float lean,float idle){
        float center=1.09f+hover(clock,idle)-.43f*duck;
        float roll=idle*5*(float)sin(1.7*clock)-lean*18;
        a.group(x,y+center*scale,0,yaw,roll,scale);
        a.draw(Arena.BODY,-1,0,0,0,.77f+.06f*duck,.77f-.29f*duck,.77f,0xfffff6ef,0,0);
        a.ungroup();
    }
}
