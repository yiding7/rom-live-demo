package com.xeo;

import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.Log;
import java.nio.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES30.*;

/** Meshes are built on surface creation. Each draw uses a rigid pose and local scale. */
class Arena implements GLSurfaceView.Renderer {
    interface Scene {void render(Arena a);}
    Scene scene;
    boolean basketball;
    java.util.function.Supplier<FloatBuffer> bodyMesh;
    float time;
    long world;
    final float[] poses=new float[16*11];
    private float aspect;
    private final float[] view=new float[16],proj=new float[16],pv=new float[16],model=new float[16],mvp=new float[16];
    private final int[] vbo=new int[7],count=new int[7];
    private int program,transform,normal,tint;
    private long start;
    private int total;
    static final int CUBE=0,BALL=1,POST=2,RING=3,BODY=4,PIN=5,LEATHER=6;
    static final int IVORY=0xfff7f4ff,INK=0xff222258,GOLD=0xffffbf19,PINK=0xffff3164,BLUE=0xff2357fb,CYAN=0xff11efee;
    private int skyProgram,zenith,horizon,eye,material,mist;
    private final float[] parent=new float[16];
    private boolean grouped;
    private String vs,fs,skyVs,skyFs;
    private static String load(android.content.Context context,String name){
        try(java.io.InputStream in=context.getAssets().open(name);
                java.util.Scanner reader=new java.util.Scanner(in,"UTF-8")){
            return reader.useDelimiter("\\A").next();
        }catch(java.io.IOException error){throw new IllegalStateException(name,error);}
    }
    void prepare(android.content.Context context){
        vs=load(context,"lit.vert");fs=load(context,"lit.frag");
        skyVs=load(context,"sky.vert");skyFs=load(context,"sky.frag");
    }
    private static void rgb(int id,int value){
        glUniform3f(id,((value>>16)&255)/255f,((value>>8)&255)/255f,(value&255)/255f);
    }
    void release(){if(world!=0){Physics.destroy(world);world=0;}}
    void reset(boolean hoops,int mask){
        release();world=Physics.create(hoops,mask);Physics.update(world,0,poses);
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config) {
        skyProgram=GL.link(skyVs,skyFs);
        zenith=glGetUniformLocation(skyProgram,"zenith");horizon=glGetUniformLocation(skyProgram,"horizon");
        program=GL.link(vs,fs);glUseProgram(program);
        eye=glGetUniformLocation(program,"eye");material=glGetUniformLocation(program,"material");
        mist=glGetUniformLocation(program,"mist");
        transform=glGetUniformLocation(program,"transform");normal=glGetUniformLocation(program,"model");
        tint=glGetUniformLocation(program,"tint");
        glEnable(GL_DEPTH_TEST);glEnableVertexAttribArray(0);glEnableVertexAttribArray(1);
        glGenBuffers(vbo.length,vbo,0);
        for(int i=0;i<vbo.length;i++)make(i);
    }
    public void onSurfaceChanged(GL10 gl,int w,int h){glViewport(0,0,w,h);aspect=w/(float)h;}
    public synchronized void onDrawFrame(GL10 gl){
        if(scene==null){glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);return;}
        scene.render(this);
        if(++total==180){
            long t=android.os.SystemClock.elapsedRealtime();
            if(start>0)Log.i("XeoGL","180 frames in "+(t-start)+" ms GL="+glGetError());
            start=t;total=0;
        }
    }
    void camera(float x,float y,float z,float tx,float ty,float tz,float fov,int sky){
        glClearColor(((sky>>16)&255)/255f,((sky>>8)&255)/255f,(sky&255)/255f,1);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        int fog=sky==0xff3a166f?0xffa145d8:sky==0xff65cdff?0xffffd9ad:0xffbc97fc;
        glUseProgram(skyProgram);glDisable(GL_DEPTH_TEST);
        rgb(zenith,sky);rgb(horizon,fog);glDrawArrays(GL_TRIANGLES,0,3);
        glUseProgram(program);glEnable(GL_DEPTH_TEST);
        glUniform3f(eye,x,y,z);rgb(mist,fog);
        Matrix.setLookAtM(view,0,x,y,z,tx,ty,tz,0,1,0);
        Matrix.perspectiveM(proj,0,fov,aspect,.04f,125);
        Matrix.multiplyMM(pv,0,proj,0,view,0);
    }
    // Radius and height pairs, in meters relative to the Bullet pin origin.
    private static final float[] PROFILE={0,-.15f,.031f,-.15f,.045f,-.128f,.061f,-.075f,
        .061f,-.046f,.051f,-.008f,.028f,.049f,.023f,.088f,.024f,.126f,.034f,.161f,
        .035f,.184f,.029f,.206f,.016f,.223f,0,.228f};
    private void make(int type){
        if(type==LEATHER && !basketball)return;
        if(type==BODY){
            if(bodyMesh!=null)upload(type,bodyMesh.get());
            return;
        }

        int slices=type==CUBE?6:24,stacks=type==CUBE?1:type==BALL?16:type==RING?8:3;
        if(type==PIN)stacks=PROFILE.length/2-1;
        if(type==LEATHER){slices=80;stacks=48;}
        FloatBuffer buf=ByteBuffer.allocateDirect(slices*stacks*6*6*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        int[] corners={0,1,3,0,3,2};
        for(int i=0;i<slices;i++)for(int j=0;j<stacks;j++)for(int k:corners){
            float u=k&1,v=k>>1;
            if(type==CUBE){
                int axis=i/2;float sign=i%2==0?-1:1;
                float[] t=new float[6];t[axis]=sign*.5f;t[axis+3]=sign;
                t[(axis+1)%3]=u-.5f;t[(axis+2)%3]=v-.5f;buf.put(t);continue;
            }
            double theta=(i+u)*2*Math.PI/slices,phi=(j+v)*Math.PI/stacks;
            float x=(float)Math.cos(theta),z=(float)Math.sin(theta);
            if(type==PIN){
                int at=2*(j+(int)v),lo=Math.max(0,at-2),hi=Math.min(PROFILE.length-2,at+2);
                float dr=PROFILE[hi]-PROFILE[lo],dy=PROFILE[hi+1]-PROFILE[lo+1];
                buf.put(PROFILE[at]*x).put(PROFILE[at+1]).put(PROFILE[at]*z).put(x*dy).put(-dr).put(z*dy);
            }else if(type==POST){
                float radius=(j+v==0 || j+v==3)?0:1;
                buf.put(x*radius).put(j+v<=1?-.5f:.5f).put(z*radius);
                buf.put(j==1?x:0).put(j-1).put(j==1?z:0);
            }else{
                if(type==RING)phi*=2;
                float h=(float)Math.cos(phi),r=(float)Math.sin(phi);
                float s=type==RING?1+.09f*r:r;
                float radius=1;
                if(type==LEATHER){
                    float channel=Math.min(Math.min(Math.abs(x*r),Math.abs(h)),Math.abs(Math.abs(z*r)-.58f+.28f*h*h));
                    radius-=.012f*(float)Math.exp(-channel*channel*820);
                }
                buf.put(x*s*radius).put(type==RING?.09f*h:h*radius).put(z*s*radius).put(x*r).put(h).put(z*r);
            }
        }
        upload(type,buf);
    }
    private void upload(int type,FloatBuffer buf){
        buf.flip();count[type]=buf.remaining()/(type==BODY?9:6);
        glBindBuffer(GL_ARRAY_BUFFER,vbo[type]);glBufferData(GL_ARRAY_BUFFER,buf.remaining()*4,buf,GL_STATIC_DRAW);
    }
    void group(float x,float y,float z,float yaw,float roll,float scale){
        Matrix.setIdentityM(parent,0);
        Matrix.translateM(parent,0,x,y,z);
        Matrix.rotateM(parent,0,yaw,0,1,0);
        Matrix.rotateM(parent,0,roll,0,0,1);
        Matrix.scaleM(parent,0,scale,scale,scale);
        grouped=true;
    }
    void ungroup(){grouped=false;}
    void draw(int mesh,int pose,float x,float y,float z,float sx,float sy,float sz,int color,float angle,int axis){
        int finish=mesh==BODY?3:color==CYAN?5:mesh==BALL && color==GOLD?1:0;
        surface(mesh,pose,x,y,z,sx,sy,sz,color,angle,axis,finish);
    }
    void surface(int mesh,int pose,float x,float y,float z,float sx,float sy,float sz,int color,float angle,int axis,int finish){
        if(grouped)System.arraycopy(parent,0,model,0,16);
        else if(pose<0)Matrix.setIdentityM(model,0);
        else System.arraycopy(poses,pose*16,model,0,16);
        Matrix.translateM(model,0,x,y,z);
        if(angle!=0)Matrix.rotateM(model,0,angle,axis==0?1:0,axis==1?1:0,axis==2?1:0);
        Matrix.scaleM(model,0,sx,sy,sz);
        glUniformMatrix4fv(normal,1,false,model,0);
        glUniform1i(material,finish);
        Matrix.multiplyMM(mvp,0,pv,0,model,0);
        glUniformMatrix4fv(transform,1,false,mvp,0);
        glUniform3f(tint,((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f);
        glBindBuffer(GL_ARRAY_BUFFER,vbo[mesh]);
        int stride=mesh==BODY?36:24;
        glVertexAttribPointer(0,3,GL_FLOAT,false,stride,0);
        glVertexAttribPointer(1,3,GL_FLOAT,false,stride,12);
        if(mesh==BODY){
            glEnableVertexAttribArray(2);
            glVertexAttribPointer(2,3,GL_FLOAT,false,stride,24);
        }
        glDrawArrays(GL_TRIANGLES,0,count[mesh]);
        if(mesh==BODY)glDisableVertexAttribArray(2);
    }
    void shadow(float x,float z,float radius,float intensity){
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        surface(CUBE,-1,x,.013f,z,2*radius,.002f,1.6f*radius,
                Math.round(intensity*255)<<16,0,0,8);
        glDepthMask(true);
        glDisable(GL_BLEND);
    }
    void cord(float x,float y,float z,float tx,float ty,float tz,int color){
        float dx=tx-x,dy=ty-y,dz=tz-z;
        float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        Matrix.setIdentityM(parent,0);
        Matrix.translateM(parent,0,(tx+x)*.5f,(ty+y)*.5f,(tz+z)*.5f);
        Matrix.rotateM(parent,0,(float)Math.toDegrees(Math.acos(dy/length)),dz,0,-dx);
        grouped=true;
        post(0,0,0,.0052f,length+.006f,color);
        ungroup();
    }
    void box(float x,float y,float z,float w,float h,float d,int c){draw(CUBE,-1,x,y,z,w,h,d,c,0,0);}
    void ball(float x,float y,float z,float r,int c){draw(BALL,-1,x,y,z,r,r,r,c,0,0);}
    void hoop(float x,float y,float z,float r,int c){draw(RING,-1,x,y,z,r,r,r,c,0,0);}
    void post(float x,float y,float z,float r,float h,int c){draw(POST,-1,x,y,z,r,h,r,c,0,0);}
}
