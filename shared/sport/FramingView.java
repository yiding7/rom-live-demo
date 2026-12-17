package com.xeo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import dev.romlive.motion.Motion;
import java.util.function.BooleanSupplier;
import static com.xeo.Shell.*;

/** Mirrored, camera-owned framing. Only the current foreground scene is retained. */
final class FramingView implements Motion.FramingPreview {
    private final Shell game;
    private final BooleanSupplier requested;
    private Bitmap scene;
    private long received;
    private boolean drawn;
    FramingView(Shell game,BooleanSupplier requested){this.game=game;this.requested=requested;}
    @Override public boolean needed(){return requested.getAsBoolean();}
    @Override public void onPreview(int[] pixels,int width,int height,long time){
        if(scene==null || scene.getWidth()!=width || scene.getHeight()!=height){
            clear();
            scene=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        }
        scene.setPixels(pixels,0,width,0,0,width,height);
        received=time;
    }
    void clear(){
        if(scene!=null)scene.eraseColor(0);
        scene=null;
        drawn=false;
    }
    static void banner(Shell game,Canvas c,String cue){
        if(cue==null)return;
        game.rect(c,477,112,486,62,31,0xf5181238);
        game.dot(c,511,143,7,0xffffc352);
        game.text(c,cue,729,143,27,WHITE);
    }
    void draw(Canvas c,String prompt,boolean full){
        if(scene!=null && SystemClock.elapsedRealtimeNanos()-received>=250_000_000L)clear();
        float x=full?720:238,y=full?413:632;
        float w=full?960:416,h=w*9/16;
        if(full){
            game.rect(c,0,0,1440,810,0,0xff120e2b);
            game.text(c,"Game paused",720,66,46,WHITE);
            game.text(c,"Return to the center of the camera view",720,112,25,ACCENT);
        }
        game.rect(c,x-w/2-8,y-h/2-8,w+16,h+(full?16:54),23,0xf2181238);
        if(scene!=null){
            float scale=Math.min(w/scene.getWidth(),h/scene.getHeight());
            w=scene.getWidth()*scale;h=scene.getHeight()*scale;
            c.save();c.scale(-1,1,x,y);
            game.cover(c,scene,x,y,w,h,16);
            c.restore();
            if(!drawn){
                drawn=true;
                android.util.Log.i("XeoFraming","Preview drawn "+scene.getWidth()+"x"+scene.getHeight());
            }
        }else game.text(c,"Waiting for camera…",x,y,23,WHITE);
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
            float a=x+i*w/4,b=y+j*(h/2-12);
            game.rect(c,a-(i>0?19:0),b,23,4,2,ACCENT);
            game.rect(c,a,b-(j>0?15:0),4,19,2,ACCENT);
        }
        game.text(c,prompt,x,full?740:771,full?29:19,WHITE);
    }
}
