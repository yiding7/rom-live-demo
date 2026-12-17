package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;

/** 30-second motion game. The optional portrait stays in memory. */
public final class StarScoopGame extends Sport {
    private long startHold,last;
    private int owner;
    private boolean playing;
    private Round round;
    private final Path star=new Path();
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String JOIN="Hold your right hand at shoulder height for 1 second";
    void configure(){
        playerBadge=true;
        name="Star Scoop"; subtitle="30 seconds    /    1 player";
        options=new String[]{"Start"};
        instruction=JOIN;
    }
    void newGame(){
        round=new Round();resetHold();
        arena.scene=a->a.camera(0,1,3,0,1,0,52,0xff23104b);
    }
    private void resetHold(){
        startHold=last=0;playing=false;
        instruction=JOIN;
    }
    @Override public void onTracking(Motion.State state,int id,String reason){
        super.onTracking(state,id,reason);
        if(state!=Motion.State.READY || owner!=id)startHold=last=0;
        owner=id;
    }
    @Override void onRecovery(Motion.Frame baseline,boolean confirmed){
        startHold=last=0;
        if(confirmed)join();
    }
    @Override boolean joining(){return !playing;}
    private void join(){
        playing=true;
        instruction="Step left or right to catch the stars!";
    }
    @Override public void onFrame(Motion.Frame f){
        super.onFrame(f);
        if(!inputActive() || f.playerId!=owner)return;
        owner=f.playerId;
        last=f.timeNs;
        if(playing)return;
        // Player's right wrist and shoulder, raw upright Y increases downwards.
        if(f.score(10)<.5f || f.score(6)<.5f || !(f.y(10)<=f.y(6))){
            startHold=0;return;
        }
        if(startHold==0)startHold=f.timeNs;
        if(f.timeNs-startHold>=1000000000L){
            join();
        }
    }
    void inputs(Motion.Event event){}
    void advance(float dt){
        if(!playing)return;
        int before=round.points+round.misses;
        round.step(dt,offset);
        if(round.points+round.misses!=before)sound(round.caught?"pop":"miss");
        if(round.remaining<=0)results("Stars    "+round.points,
                "Caught "+round.points+" of "+(round.points+round.misses)+"   /   30 seconds");
    }
    private void star(Canvas c,float x,float y){
        dot(c,x,y,73,0x25ffd54e);
        dot(c,x,y,58,0x42ffd54e);
        star.reset();
        for(int i=0;i<10;i++){
            double a=i*Math.PI/5-Math.PI/2;
            float r=i%2==0?52:30;
            float px=x+r*(float)Math.cos(a),py=y+r*(float)Math.sin(a);
            if(i==0)star.moveTo(px,py);else star.lineTo(px,py);
        }
        star.close();brush.setColor(0xffffd443);c.drawPath(star,brush);
        dot(c,x-11,y-3,4,DARK);dot(c,x+11,y-3,4,DARK);
        brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(4);brush.setColor(DARK);
        c.drawArc(x-8,y,x+8,y+12,15,150,false,brush);
        brush.setStyle(Paint.Style.FILL);
    }
    void overlay(Canvas c){
        hud(c,"Stars   "+round.points,((int)Math.ceil(round.remaining))+" s","Streak   "+round.chain);
        if(!playing){
            star(c,720,192);
            rect(c,230,532,980,94,28,0xee24164a);
            text(c,JOIN,720,579,31,WHITE);
            rect(c,470,642,500,22,11,0x53000000);
            if(startHold>0)rect(c,470,642,500*clamp((last-startHold)/1e9f),22,11,ACCENT);
            return;
        }
        for(int lane=-1;lane<=1;lane++){
            float x=720+lane*356;
            rect(c,x-159,127,318,580,44,lane==round.lane?0x28abfffe:0x13ffffff);
            rect(c,x-67,682,134,7,4,lane==round.lane?0xff53e7ff:0x45ffffff);
        }
        float pilot=720+round.lane*356;
        float dropX=720+round.target*356;
        float y=174+414*round.fall;
        for(int i=1;i<=5;i++)dot(c,dropX,y-12*i,13-2*i,0x75ffdf60);
        star(c,dropX,y);
        for(int s=-1;s<=1;s+=2){
            dot(c,pilot+s*72,640,25,0x334bfaff);
            dot(c,pilot+s*72,640,13,0xff4bfaff);
        }
        rect(c,pilot-107,586,214,55,28,0xff6a3aaf);
        rect(c,pilot-120,576,240,28,14,0xffe3ccff);
        rect(c,pilot-101,582,202,11,6,0xff442c74);
        dot(c,pilot,619,13,0xffffd84f);
        if(round.flash>0){
            float f=1-round.flash/.38f;
            ring(c,pilot,600,68+64*f,5,round.caught?0xffffdd65:0xffdb8dd6);
            text(c,round.caught?"+1":"Miss",pilot,510-38*f,46,WHITE);
        }
    }
}
