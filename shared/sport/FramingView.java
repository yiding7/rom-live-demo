package com.xeo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import dev.romlive.motion.Motion;

/** The scene belongs to the camera, never to a player or a score. */
final class FramingView implements Motion.FramingPreview {
    private final Sport game;
    private Bitmap scene;
    private long received;
    private boolean drawn;

    FramingView(Sport game){this.game=game;}
    @Override public boolean needed(){return game.needsFraming();}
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
    boolean draw(Canvas c,String prompt){
        if(scene==null)return false;
        if(SystemClock.elapsedRealtimeNanos()-received>=250_000_000L){clear();return false;}
        // Keep the entire view, including both feet. Mark the central half used for acquisition.
        float scale=Math.min(416f/scene.getWidth(),234f/scene.getHeight());
        float w=scene.getWidth()*scale,h=scene.getHeight()*scale;
        game.rect(c,22,507,432,288,23,0xf2181238);
        c.save();
        c.scale(-1,1,238,632);
        game.cover(c,scene,238,632,w,h,16);
        c.restore();
        for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2){
            float a=238+x*w/4,b=632+y*(h/2-12);
            game.rect(c,a-(x>0?19:0),b,23,4,2,Shell.ACCENT);
            game.rect(c,a,b-(y>0?15:0),4,19,2,Shell.ACCENT);
        }
        game.text(c,prompt==null?"Keep your head and feet in view":prompt,238,771,19,Shell.WHITE);
        if(!drawn){
            drawn=true;
            android.util.Log.i("XeoFraming","Preview drawn "+scene.getWidth()+"x"+scene.getHeight());
        }
        return true;
    }
}
