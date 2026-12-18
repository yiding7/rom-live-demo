package dev.romlive.debug;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.lang.reflect.Field;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.view.Surface;
import dev.romlive.motion.Motion;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.concurrent.FutureTask;

/** Synthetic YUV bars only. Check the installed AAR and Ink surface without opening Camera2. */
public final class DetailCheck extends Instrumentation implements Motion.FramingPreview {
    private static final int W=1280,H=720;
    private int[] borrowed;
    private int frames;
    private ImageReader sink;
    private Method draw;

    private boolean testMenu;
    @Override public void onCreate(Bundle args){
        super.onCreate(args);
        testMenu=args!=null && "true".equals(args.getString("menu"));
        start();
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    @Override public boolean needed(){return true;}
    @Override public void onPreview(int[] pixels,int w,int h,long time){
        check(w==W && h==H,"HD frame");
        check(frames==0 || borrowed==pixels,"preview reallocated");
        borrowed=pixels;
        int first=frames++==0?0:w*h-1;
        check(pixels[first]==0xff000000 && pixels[first==0?1:first-1]==0xffffffff,"one-pixel bars");
        try{draw.invoke(null,sink.getSurface(),pixels,w,h);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
        try(Image output=sink.acquireNextImage()){
            check(output!=null,"missing mirror frame");
            Image.Plane plane=output.getPlanes()[0];
            ByteBuffer rgba=plane.getBuffer();
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int at=y*plane.getRowStride()+x*plane.getPixelStride();
                int source=pixels[y*w+w-1-x];
                check(rgba.get(at)==(byte)(source>>16) && rgba.get(at+1)==(byte)(source>>8)
                        && rgba.get(at+2)==(byte)source && rgba.get(at+3)==(byte)255,"mirror or color");
            }
        }
    }
    private void verify() throws Exception {
        draw=Class.forName("com.xeo.InkMirror").getDeclaredMethod("draw",Surface.class,int[].class,int.class,int.class);
        draw.setAccessible(true);
        ByteBuffer y=ByteBuffer.allocateDirect(W*H),u=ByteBuffer.allocateDirect(W*H/4),v=ByteBuffer.allocateDirect(W*H/4);
        ByteBuffer rgb=ByteBuffer.allocateDirect(640*640*3);
        for(int i=0;i<W*H;i++)y.put(i,(byte)((i%2==0)?16:235));
        for(int i=0;i<W*H/4;i++){u.put(i,(byte)128);v.put(i,(byte)(i==0?128:225));}
        FramingSampler sampler=new FramingSampler(this);
        for(boolean inverted:new boolean[]{false,true}){
            DisplayFrame hd=new DisplayFrame(inverted);
            int rows=PoseEngine.pack(y,W,1,u,W/2,1,v,W/2,1,W,H,inverted,rgb,hd.yuv);
            check(rows==360,"model input");
            sampler.offer(rgb,rows,inverted?50_000_000L:0,hd);
            for(int p:borrowed)check(p==0,"uncleared callback");
            int[] crop=new int[128*128];
            hd.crop(0,0,64,64,crop,128,128);
            if(!inverted)check(crop[0]==0xff000000 && crop[1]==0xffffffff,"detail crop");
        }
        check(frames==2,"wrong callback count");
    }
    private static Field field(Object owner,String name) throws ReflectiveOperationException {
        Field f=owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
    // Optional live launch with synthetic game states. No camera frames leave the app.
    private void verifyMenu() throws Exception {
        Activity game=startActivitySync(new Intent().setClassName(getTargetContext(),"com.xeo.SuperMeInkGame")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            SystemClock.sleep(4200);
            FutureTask<Void> test=new FutureTask<>(()->{
                Object match=field(game,"m").get(game);
                Object lobby=field(match,"lobby").get(match);
                Object camera=field(game,"camera").get(game);
                check(camera!=null,"camera unavailable");
                Field phase=field(match,"phase"),step=field(lobby,"step");
                for(int i=0;i<=3;i++){
                    phase.setInt(match,i);
                    step.setInt(lobby,i==0?1:0);
                    game.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK));
                    game.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK));
                    check(!game.isFinishing() && phase.getInt(match)==0 && step.getInt(lobby)==0,"Back from "+i);
                    check(field(game,"camera").get(game)==camera,"stream replaced");
                }
                game.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ESCAPE));
                check(game.isFinishing(),"menu exit");
                return null;
            });
            runOnMainSync(test);
            test.get();
        }finally{runOnMainSync(game::finish);}
    }
    @Override public void onStart(){
        Bundle out=new Bundle();
        try(ImageReader reader=ImageReader.newInstance(W,H,PixelFormat.RGBA_8888,2)){
            sink=reader;
            FutureTask<Void> test=new FutureTask<>(()->{verify();return null;});
            runOnMainSync(test);
            test.get();
            if(testMenu)verifyMenu();
            out.putString("summary","PASS synthetic 720p, 180 degrees, RGBA mirror, crop and wipe"
                    +(testMenu?", live Ink menu and simulated Back states":""));
            finish(Activity.RESULT_OK,out);
        }catch(Throwable e){
            out.putString("error",String.valueOf(e.getCause()==null?e:e.getCause()));
            finish(Activity.RESULT_CANCELED,out);
        }
    }
}
