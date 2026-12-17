package com.xeo;

import android.graphics.ImageFormat;
import dev.romlive.debug.PreviewTracking;
import android.hardware.camera2.*;
import android.media.*;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.util.Log;
import java.nio.ByteBuffer;
import java.util.Collections;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES30.*;

final class Mirror implements GLSurfaceView.Renderer {
    static final int W=64,H=36;
    private final Party game;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private PreviewTracking tracking;
    private int generation,program;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final int[] textures=new int[5];
    private final int[] last=new int[W*H],diff=new int[W*H];
    private final byte[] mask=new byte[W*H];
    volatile int mode;
    volatile long seen;
    private long historyTime,sampleTime,report;
    private int frames;
    Mirror(Party g){game=g;}
    void start(){
        int id=++generation;
        seen=0;sampleTime=historyTime=0;frames=0;report=SystemClock.elapsedRealtime();
        try{
            CameraManager m=game.getSystemService(CameraManager.class);
            String external=null;
            for(String c:m.getCameraIdList())if(Integer.valueOf(CameraCharacteristics.LENS_FACING_EXTERNAL)
                    .equals(m.getCameraCharacteristics(c).get(CameraCharacteristics.LENS_FACING))) {external=c;break;}
            if(external==null){game.error("No USB camera");return;}
            ImageReader stream=ImageReader.newInstance(1280,720,ImageFormat.YUV_420_888,3);
            synchronized(this){
                tracking=new PreviewTracking(game.getAssets(),Game.INVERTED_MOUNT,game.badge.enabled(),game.session);
                reader=stream;
            }
            stream.setOnImageAvailableListener(r->game.gl.requestRender(),main);
            m.openCamera(external,new CameraDevice.StateCallback(){
                public void onError(CameraDevice d,int e){d.close();if(generation==id)game.error("Camera "+e);}
                public void onDisconnected(CameraDevice d){onError(d,-1);}
                public void onOpened(CameraDevice d){
                    if(generation!=id){d.close();return;}
                    camera=d;
                    try{
                        CaptureRequest.Builder b=d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(stream.getSurface());
                        d.createCaptureSession(Collections.singletonList(stream.getSurface()),
                            new CameraCaptureSession.StateCallback(){
                                public void onConfigured(CameraCaptureSession s){
                                    if(generation!=id){s.close();return;}
                                    session=s;
                                    try{s.setRepeatingRequest(b.build(),null,main);}
                                    catch(Exception e){game.error(e.toString());}
                                }
                                public void onConfigureFailed(CameraCaptureSession s){
                                    if(generation==id)game.error("Camera configuration");
                                }
                            },main);
                    }catch(Exception e){game.error(e.toString());}
                }
            },main);
            main.postDelayed(()->{if(id==generation && seen==0)game.error("Camera timeout");},6000);
        }catch(Exception e){game.error(e.toString());}
    }
    void poll(){if(tracking!=null)tracking.poll();}
    synchronized void stop(){
        generation++;
        if(session!=null)session.close();
        if(camera!=null)camera.close();
        if(reader!=null)reader.close();
        if(tracking!=null){tracking.close();tracking=null;}
        reader=null;session=null;camera=null;seen=0;
        java.util.Arrays.fill(mask,(byte)0);
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        String vs="#version 300 es\nout vec2 uv;void main(){uv=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(uv*2.-1.,0.,1.);}";
        String fs;
        try(java.io.InputStream in=game.getAssets().open("mirror.frag")){
            fs=new java.util.Scanner(in,"UTF-8").useDelimiter("\\A").next();
        }catch(Exception e){throw new IllegalStateException(e);}
        program=GL.link(vs,fs);
        glUseProgram(program);glGenTextures(5,textures,0);
        glPixelStorei(GL_UNPACK_ALIGNMENT,1);
        int i=0;
        for(String name:new String[]{"luma","cb","cr","history","older"}){
            glActiveTexture(GL_TEXTURE0+i);
            glBindTexture(GL_TEXTURE_2D,textures[i]);
            glTexStorage2D(GL_TEXTURE_2D,1,GL_R8,1280,i==1||i==2?360:720);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glUniform1i(glGetUniformLocation(program,name),i++);
        }
        historyTime=0;
    }
    public void onSurfaceChanged(GL10 gl,int w,int h){glViewport(0,0,w,h);}
    private void upload(int unit,Image.Plane plane){
        int px=plane.getPixelStride();
        glPixelStorei(GL_UNPACK_ROW_LENGTH,plane.getRowStride());
        glActiveTexture(GL_TEXTURE0+unit);
        glBindTexture(GL_TEXTURE_2D,textures[unit]);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,unit==1||unit==2?639*px+1:1280,
                unit==1||unit==2?360:720,GL_RED,GL_UNSIGNED_BYTE,plane.getBuffer());
    }
    public synchronized void onDrawFrame(GL10 gl){
        if(reader==null){glClear(GL_COLOR_BUFFER_BIT);return;}
        try(Image image=reader.acquireLatestImage()){
            if(image==null)return;
            long received=SystemClock.elapsedRealtimeNanos();
            tracking.offer(image,received);
            long time=received/1_000_000L;
            Image.Plane[] planes=image.getPlanes();
            for(int i=0;i<3;i++)upload(i,planes[i]);
            if(time-historyTime>145 || historyTime==0){
                if(historyTime==0)upload(4,planes[0]);
                int t=textures[4]; textures[4]=textures[3];textures[3]=t;
                if(historyTime==0)upload(4,planes[0]);
                glActiveTexture(GL_TEXTURE4); glBindTexture(GL_TEXTURE_2D,textures[4]);
                upload(3,planes[0]);historyTime=time;
            }
            glUniform1i(glGetUniformLocation(program,"stepU"),planes[1].getPixelStride());
            glUniform1i(glGetUniformLocation(program,"stepV"),planes[2].getPixelStride());
            glUniform1i(glGetUniformLocation(program,"inverted"),Game.INVERTED_MOUNT?1:0);
            glUniform1i(glGetUniformLocation(program,"mode"),mode);
            glUniform1f(glGetUniformLocation(program,"time"),(time%600000)/1000f);
            glDrawArrays(GL_TRIANGLES,0,3);
            if(time-sampleTime>=40)sample(planes[0],time);
            seen=time;
            if(++frames>=120){
                Log.i("XeoParty","frames="+frames+" elapsedMs="+(time-report)+" GL="+glGetError()+" mode="+mode);
                report=time;frames=0;
            }
        }
    }
    private void sample(Image.Plane y,long time){
        ByteBuffer bytes=y.getBuffer();
        int sum=0;
        for(int j=0,i=0;j<H;j++)for(int x=0;x<W;x++,i++){
            int row=Game.INVERTED_MOUNT?H-1-j:j, col=Game.INVERTED_MOUNT?x:W-1-x;
            int v=bytes.get((row*20+10)*y.getRowStride()+(col*20+10)*y.getPixelStride())&255;
            diff[i]=v-last[i];sum+=diff[i];last[i]=v;
        }
        int bias=sum/last.length;
        int changed=0;
        for(int i=0;i<mask.length;i++) {
            mask[i]=(byte)(sampleTime!=0 && time-sampleTime<160 && Math.abs(diff[i]-bias)>31?1:0);
            changed+=mask[i];
        }
        if(changed>mask.length*.46)java.util.Arrays.fill(mask,(byte)0);
        sampleTime=time;
    }
    synchronized long read(byte[] dest){System.arraycopy(mask,0,dest,0,mask.length);return sampleTime;}
}
