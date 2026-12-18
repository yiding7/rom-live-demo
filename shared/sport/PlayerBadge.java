package com.xeo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import dev.romlive.motion.Motion;
import java.util.Arrays;
import static com.xeo.Shell.*;
import static dev.romlive.motion.Motion.PlayerView.*;

/** Main-thread only. Never retain a whole SDK frame, or show a previous player's crop. */
final class PlayerBadge implements PlayerSession.Display {
    private final Shell game;
    private Bitmap photo;
    private int[] pixels;
    private final PortraitState state=new PortraitState();
    private int frames,missing,held,expired;
    private long report;

    PlayerBadge(Shell game){this.game=game;}

    private Motion.PlayerView view=OFF;
    Motion.PlayerView view(){return view;}
    boolean enabled(){return view!=OFF;}
    boolean holding(){
        return photo!=null && state.holding(SystemClock.elapsedRealtimeNanos());
    }
    void setView(Motion.PlayerView value){
        clear();
        view=value;
        frames=missing=held=expired=0;report=0;
    }
    @Override public void clear(){
        state.reset();
        discard();
    }
    @Override public void pause(int id){
        state.pause(id,SystemClock.elapsedRealtimeNanos());
    }
    private void discard(){
        if(photo!=null){
            photo.eraseColor(0);
            photo=null;
            Arrays.fill(pixels,0);
            pixels=null;
        }
    }
    @Override public void update(Motion.Frame frame){
        if(!state.samePlayer(frame.playerId))discard();
        boolean body=view==UPPER_BODY;
        boolean fresh=state.update(frame,view);
        if(fresh){
            int w=body?frame.upperBody.pixelWidth:frame.portrait.pixelWidth;
            int h=body?frame.upperBody.pixelHeight:frame.portrait.pixelHeight;
            if(photo==null || w!=photo.getWidth() || h!=photo.getHeight()){
                discard();
                photo=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                pixels=new int[w*h];
            }
            if(body)frame.upperBody.copyDetailArgb(pixels);
            else frame.portrait.copyDetailArgb(pixels);
            photo.setPixels(pixels,0,w,0,0,w,h);
        }else if(photo!=null && !state.visible(frame.timeNs)){
            expired++;discard();
        }
        if(enabled()){
            frames++;
            if(body?frame.upperBody==null:frame.portrait==null)missing++;
            if(!fresh && photo!=null)held++;
            if(report==0)report=frame.timeNs;
            if(frame.timeNs-report>=5_000_000_000L){
                android.util.Log.i("XeoPortrait","view="+view+" frames="+frames+" missing="+missing+" held="+held+" expired="+expired);
                frames=missing=held=expired=0;report=frame.timeNs;
            }
        }
    }
    void single(Canvas c,PlayerSession session,float top){
        boolean body=view==UPPER_BODY;
        draw(c,0,session.ready(),22,body?top-116:top,body?.86f:.76f);
        if(!session.ready() && !holding()){
            String label=session.prompt();
            float width=label.length()>25?422:280;
            float x=body?258:228;
            game.rect(c,x,top+19,width,50,25,0xee181238);
            game.text(c,label,x+width/2,top+44,21,WHITE);
        }
    }
    void draw(Canvas c,int player,boolean ready,float left,float top,float scale){
        if(photo!=null && (!enabled() || !state.visible(SystemClock.elapsedRealtimeNanos()))){
            expired++;discard();
        }
        float position=state.position;
        int color=ready?0xff11efee:0xffffbf19;
        c.save();c.translate(left,top);c.scale(scale,scale);
        if(view==UPPER_BODY){
            game.rect(c,0,0,262,238,27,0xf2181238);
            game.rect(c,5,5,252,190,23,color);
            if(photo!=null){
                c.save();c.scale(-1,1,131,100);
                game.cover(c,photo,131,100,248,186,21);
                c.restore();
            }else{
                game.rect(c,7,7,248,186,21,0xff42336a);
                game.dot(c,131,80,20,ACCENT);
                game.rect(c,93,106,76,34,17,ACCENT);
            }
            game.text(c,"P"+(player+1),37,215,26,WHITE);
            game.rect(c,75,212,160,6,3,0x70ffffff);
            game.rect(c,154,206,2,18,1,WHITE);
            if(Float.isFinite(position))game.dot(c,75+160*clamp(position),215,9,color);
            c.restore();
            return;
        }
        game.rect(c,0,0,262,116,38,0xee181238);
        game.dot(c,59,58,46,0xff42336a);
        if(photo!=null){
            c.save();c.scale(-1,1,59,58);
            game.cover(c,photo,59,58,90,90,45);
            c.restore();
        }else{
            game.dot(c,59,45,13,ACCENT);
            game.rect(c,35,63,48,22,11,ACCENT);
        }
        game.ring(c,59,58,47,4,color);
        game.text(c,"P"+(player+1),179,38,31,WHITE);
        game.rect(c,125,77,108,6,3,0x70ffffff);
        game.rect(c,178,71,2,18,1,WHITE);
        if(Float.isFinite(position))game.dot(c,125+108*clamp(position),80,9,color);
        c.restore();
    }
}
