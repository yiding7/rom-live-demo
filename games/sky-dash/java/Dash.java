package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;
import static com.xeo.Arena.*;

public final class Dash extends Sport {
    private final Run run=new Run();
    private float squat;
    void configure(){
        name="Sky Dash";subtitle="Endless runner   /   1 player";
        options=new String[]{"Start Run"};
        instruction="Step to steer    /    Jump orange hurdles    /    Duck under pink gates";
    }
    void newGame(){
        run.start();squat=0;
        best=getPreferences(0).getInt("best",0);
        arena.scene=this::render;
    }
    void inputs(Motion.Event e){
        if(e.action==Motion.Action.JUMP){run.takeoff();sound("row");}
        if(e.action==Motion.Action.SQUAT)squat=.38f;
    }
    void advance(float dt){
        int before=run.hearts,money=run.coins;
        squat=Math.max(0,squat-dt);
        run.advance(dt,offset,drop>.22f || squat>0);
        if(run.coins>money)sound("pop");
        if(before!=run.hearts){sound("miss");}
        if(run.hearts==0){
            best=Math.max(best,run.score());getPreferences(0).edit().putInt("best",best).apply();
            results("Score   "+run.score(),(int)run.distance+" m     /     "+run.coins+" coins     /     Best   "+best);
        }
    }
    void overlay(Canvas c){
        hud(c,(int)run.distance+" m","Score   "+run.score(),"Coins   "+run.coins);
        for(int i=0;i<3;i++){
            int col=run.hearts>i?PINK:0x770e1b45;
            int x=124+i*56;
            dot(c,x-8,146,11,col);dot(c,x+8,146,11,col);
            Path a=new Path();a.moveTo(x-18,151);a.lineTo(x,170);a.lineTo(x+18,151);a.close();c.drawPath(a,p);
        }
        if(run.invincible>1.5f)c.drawColor(((int)((run.invincible-1.5f)*130)<<24)|0xff344e);
        Run.Item first=null;
        for(Run.Item it:run.items) if(!it.done && it.lane==run.lane && it.type!=Run.COIN &&
                it.at-run.distance<run.speed*1.35f && (first==null||it.at<first.at))first=it;
        if(first!=null)pill(c,first.type==Run.LOW?"Jump!":"Duck!",720,159,208,true);
    }
    void render(Arena a){
        float x=run.x*2.25f,y=1.52f+run.height()*.72f-run.duck*.8f;
        float d=run.distance;
        a.camera(x,y,.48f,x*.68f,y-.55f,-8,69,0xff49baf6);
        a.ball(16,19,-55,7,0xffffeeac);
        for(int i=0;i<10;i++){
            float z=-8*i+d%8;
            int tile=i+(int)(d/8);
            for(int j=-1;j<=1;j++){
                a.box(j*2.25f,-.14f,z,2.21f,.25f,7.96f,j==0?0xff08a8c9:0xff18d2d0);
                a.box(j*2.25f,.002f,z,.07f,.01f,1.48f,IVORY);
            }
            for(int s=-1;s<=1;s+=2){
                a.box(s*3.34f,.07f,z,.14f,.16f,8,IVORY);
                a.box(s*3.34f,.225f,z,.084f,.072f,8,BLUE);
                float h=6+Math.floorMod(tile*11+s*7,22);
                float city=s*(9+Math.floorMod(tile*3,5));
                a.box(city,-8+h/2,z,4,h,4,IVORY);
                a.box(city-1.99f*s,-8+h/2,z,.07f,h*.91f,2.9f,0xff3575c1);
                a.post(city,h-7.6f,z,2.2f,.58f,CYAN);
                a.ball(city,h-7,z,.5f,GOLD);
                a.ball(s*18,4+tile%8,z-12,4,IVORY);
                if(tile%4==2){
                    a.post(s*3.6f,3.3f,z,.24f,6.6f,IVORY);
                    a.box(0,6.5f,z,7.66f,.57f,.52f,IVORY);
                    a.box(0,6.5f,z+.29f,6.8f,.32f,.1f,CYAN);
                }
            }
        }
        for(Run.Item item:run.items){
            float z=d-item.at,px=item.lane*2.25f;
            if(item.done || z< -70)continue;
            if(item.type==Run.COIN){
                float bob=.98f+.10f*(float)Math.sin(4*a.time-z);
                a.draw(BALL,-1,px,bob,z,.33f,.33f,.09f,GOLD,180*a.time,1);
                a.draw(RING,-1,px,bob,z,.31f,.31f,.31f,0xffffe67b,90,0);
            }else if(item.type==Run.LOW){
                a.box(px,.34f,z,2.10f,.68f,.51f,0xffff5620);
                for(int s=-1;s<=1;s++)a.draw(CUBE,-1,px+s*.63f,.34f,z+.27f,.22f,.59f,.03f,GOLD,-30,2);
            }else{
                a.box(px,1.91f,z,2.17f,1.56f,.45f,PINK);
                for(int s:new int[]{1,-1}) {
                    a.post(px+s,1.22f,z,.065f,2.44f,INK);
                    a.draw(CUBE,-1,px+s*.25f,1.83f,z+.25f,.67f,.16f,.03f,IVORY,s*34,2);
                }
            }
        }
    }
}
