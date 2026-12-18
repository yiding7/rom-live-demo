package com.xeo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.os.SystemClock;
import dev.romlive.motion.Motion;
import java.util.function.BooleanSupplier;
import static com.xeo.Shell.*;

/** Mirrored, camera-owned framing. Only the current foreground scene is retained. */
final class FramingView implements Motion.FramingPreview {
    private final Shell game;
    private final BooleanSupplier requested;
    private final Path clip=new Path();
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
    static int accent(Motion.State state,String cue){
        if(cue!=null || state==Motion.State.CALIBRATING)return StanceFrame.ALIGN;
        return state==Motion.State.READY?StanceFrame.READY:StanceFrame.SEARCH;
    }
    void draw(Canvas c,String prompt,boolean paused,int accent){
        if(scene!=null && SystemClock.elapsedRealtimeNanos()-received>=250_000_000L)clear();
        float x=paused?720:228,y=paused?416:620;
        float w=paused?448:384,h=w*9/16;
        if(paused){
            // Block play visually while retaining the scene as the background.
            game.rect(c,0,0,1440,810,0,0xc0120e2b);
            game.text(c,"Game paused",720,189,46,WHITE);
            game.text(c,"Return to the center of the frame",720,242,25,ACCENT);
        }
        game.rect(c,x-w/2-8,y-h/2-8,w+16,h+58,23,0xf9181238);
        if(scene!=null){
            // Fit the complete active image, including non-16:9 camera inputs.
            float scale=Math.min(w/scene.getWidth(),h/scene.getHeight());
            float iw=scene.getWidth()*scale,ih=scene.getHeight()*scale;
            c.save();c.scale(-1,1,x,y);
            game.cover(c,scene,x,y,iw,ih,15);
            c.restore();
            clip.rewind();
            clip.addRoundRect(x-iw/2,y-ih/2,x+iw/2,y+ih/2,15,15,Path.Direction.CW);
            c.save();c.clipPath(clip);
            StanceFrame.draw(c,x,y,iw,ih,accent);
            c.restore();
            if(!drawn){
                drawn=true;
                android.util.Log.i("XeoFraming","Preview drawn "+scene.getWidth()+"x"+scene.getHeight());
            }
        }else{
            accent=StanceFrame.SEARCH;
            game.text(c,"Waiting for camera…",x,y,21,ACCENT);
        }
        game.dot(c,x-w/2+17,y+h/2+24,5,accent);
        game.text(c,prompt,x+8,y+h/2+24,paused?22:19,WHITE);
    }
}
