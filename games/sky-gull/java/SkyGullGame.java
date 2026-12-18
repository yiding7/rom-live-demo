package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;

public final class SkyGullGame extends Sport {
    Flight run;
    Bitmap coast,menu,result,gate,digits;
    final Bitmap[] wing=new Bitmap[2],retry=new Bitmap[2],home=new Bitmap[2];
    final Paint pixel=new Paint();
    final Rect src=new Rect(),dst=new Rect();
    boolean live;
    void configure(){
        playerBadge=true;name="Sky Gull";options=new String[]{"Play"};
        best=getPreferences(0).getInt("record",0);
        coast=bitmap("coast.png");menu=bitmap("menu.png");result=bitmap("result.png");
        gate=bitmap("gate.png");digits=bitmap("digits.png");
        for(int i=0;i<2;i++){
            wing[i]=bitmap("wing"+i+".png");retry[i]=bitmap("RETRY"+i+".png");home[i]=bitmap("MENU"+i+".png");
        }
        pixel.setFilterBitmap(false);
    }
    @Override boolean joining(){return run!=null && !run.joined;}
    void newGame(){
        run=new Flight();live=false;
        instruction="Hold your right hand at shoulder height for 1 second";
        arena.scene=a->a.camera(0,1,3,0,1,0,52,0xff409ef5);
    }
    public void onTracking(Motion.State s,int id,String reason){
        super.onTracking(s,id,reason);
        if(run!=null && (s!=Motion.State.READY || run.owner!=id)){
            run.clear();run.owner=id;
        }
    }
    void onRecovery(Motion.Frame f,boolean confirmed){
        run.recover(f.playerId,confirmed);
    }
    public void onFrame(Motion.Frame f){
        super.onFrame(f);
        if(!running || run==null)return;
        if(!inputActive() || f.playerId!=run.owner){run.clear();return;}
        if(run.sample(f,live))cue("move",.45f,1.45f,false);
        if(run.joined)instruction="Lift both arms to shoulder height, then flap down";
    }
    void inputs(Motion.Event e){}
    void advance(float dt){
        live=true;
        run.tick(dt,inputActive());
        if(run.score!=scores[0]){scores[0]=run.score;sound("ok");}
        if(run.ended){
            best=Math.max(best,run.score);
            getPreferences(0).edit().putInt("record",best).apply();
            results("Game Over","Score "+run.score);
        }
    }
    void number(Canvas c,int n,int x,int y,int size){
        String s=Integer.toString(n);
        int w=Math.min(size,102/s.length());
        x-=w*s.length()/2;
        for(int i=0;i<s.length();i++,x+=w){
            int a=30*(s.charAt(i)-'0');
            src.set(a,0,a+30,40);dst.set(x,y,x+w,y+4*w/3);
            c.drawBitmap(digits,src,dst,pixel);
        }
    }
    void paint(Canvas c){
        if(screen==LIVE || screen==ERROR){super.paint(c);return;}
        c.save();c.scale(3,3);
        c.drawBitmap(screen==MENU_SCREEN?menu:result,0,0,pixel);
        if(screen==RESULT){
            number(c,run.score,181,115,24);number(c,best,299,115,24);
            int x=exitChoice==0?127:251;
            rect(c,x-3,175,108,40,3,WHITE);
            c.drawBitmap(retry[1-exitChoice],127,178,pixel);
            c.drawBitmap(home[exitChoice],251,178,pixel);
        }
        c.restore();
        rect(c,32,724,238,60,24,0xee222744);
        text(c,screen==MENU_SCREEN?"Back  /  Lobby":"Back  /  Menu",151,754,24,WHITE);
        if(screen==MENU_SCREEN)photoOption(c);
    }
    void tap(float x,float y){
        if(screen==MENU_SCREEN && x>=543 && x<=897 && y>=519 && y<=621){key(OK);return;}
        if(screen==MENU_SCREEN && y<710)return;
        if(screen==RESULT && y>=525 && y<=648){
            if(Math.abs(x-534)<=153 || Math.abs(x-906)<=153){exitChoice=x<720?0:1;key(OK);}
            return;
        }
        if(screen!=RESULT || y>710)super.tap(x,y);
    }
    void hover(float x,float y){
        if(screen==RESULT && y>=525 && y<=648 && (Math.abs(x-534)<=153 || Math.abs(x-906)<=153))
            exitChoice=x<720?0:1;
        else if(screen!=RESULT)super.hover(x,y);
    }
    void overlay(Canvas c){
        c.save();c.scale(3,3);
        c.drawBitmap(coast,0,0,pixel);
        c.save();c.clipRect(0,0,480,249);
        for(Flight.Gate a:run.gates){
            if(a.x>480)continue;
            c.drawBitmap(gate,Math.round(a.x),Math.round(a.center+a.gap/2),pixel);
            c.save();c.scale(1,-1);
            c.drawBitmap(gate,Math.round(a.x),-Math.round(a.center-a.gap/2),pixel);c.restore();
        }
        if(run.flash>0){
            for(int i=0;i<6;i++){
                float r=1-run.flash/.4f;
                float x=126+(float)Math.cos(i*1.047)*r*36,y=run.height+(float)Math.sin(i*1.047)*r*36;
                rect(c,x-3,y-1,7,2,0,0xffffef51);rect(c,x,y-3,2,7,0,WHITE);
            }
        }
        c.save();c.translate(126,run.height);c.rotate(Math.max(-14,Math.min(36,run.velocity*.16f)));
        c.scale(1.6f,1.6f);c.drawBitmap(wing[run.armed?0:1],-16,-10,pixel);c.restore();
        c.restore();number(c,run.score,62,9,30);c.restore();
        rect(c,359,734,722,65,20,0xff222744);
        if(live && inputActive() && !run.flying){
            rect(c,470,289,704,221,24,0xf1222744);
            text(c,run.joined?(run.armed?"Flap down!":"Lift both arms"):"Raise your right hand",822,356,44,WHITE);
            text(c,run.joined?"One downstroke lifts your gull":"Hold at shoulder height for 1 second",822,412,29,0xffffdf55);
            if(!run.joined){
                pixel.setStyle(Paint.Style.STROKE);pixel.setStrokeWidth(9);pixel.setColor(0xff506188);
                c.drawCircle(822,466,23,pixel);pixel.setColor(0xffffdf55);
                c.drawArc(799,443,845,489,-90,360*run.progress,false,pixel);
                pixel.setStyle(Paint.Style.FILL);
            }
        }
    }
}
