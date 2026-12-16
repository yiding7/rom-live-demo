package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;
import static com.xeo.Arena.*;

public final class Dash extends Sport {
    private final Run run=new Run();
    private float squat,transition,clock;
    private boolean preview;
    private void stage(){
        run.start();squat=0;transition=0;
        arena.scene=this::render;
    }
    void configure(){
        playerBadge=true;
        arena.bodyMesh=LittleX::mesh;
        stage();preview=true;
        name="X Dash";subtitle="Endless runner   /   1 player";
        options=new String[]{"Start Run"};
        instruction="Step to steer    /    Jump orange hurdles    /    Duck under pink gates";
    }
    void newGame(){
        stage();preview=false;
        best=getPreferences(0).getInt("best",0);
    }
    @Override void paint(Canvas c){
        if(screen==MENU_SCREEN){
            synchronized(arena){
                if(!preview){stage();preview=true;}
                clock+=dt;
            }
            gl.requestRender();
            p.setShader(new LinearGradient(0,0,1010,0,new int[]{0xff100b26,0xf01a103c,0x001a103c},
                    new float[]{0,.42f,1},Shader.TileMode.CLAMP));
            rect(c,0,0,1440,810,0,WHITE);p.setShader(null);
            logo(c,80,60,145,0,WHITE);
            text(c,"LITTLE X    /    THE SENSING LIFEFORM",375,198,21,ACCENT);
            text(c,name,375,280,98,WHITE);
            pill(c,"Start Run",375,396,424,true);
            text(c,"Little X wakes up on a silent planet.",375,509,26,WHITE);
            text(c,"Glide, leap and collect golden echoes",375,550,26,WHITE);
            text(c,"to bring its senses back to life.",375,591,26,WHITE);
            text(c,"Back  /  Home",161,763,20,WHITE);
            photoOption(c);
            return;
        }
        if(screen==LIVE){
            synchronized(arena){clock+=dt;transition=Math.min(1,transition+dt/1.1f);}
            if(!running)gl.requestRender();
        }
        super.paint(c);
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
    @Override int promptOffset(){return -186;}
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
        float t=ease(transition),idle=1-t;
        float x=run.x*2.25f,d=run.distance;
        float height=run.height();
        float cameraX=x*.68f-1.26f*idle;
        a.camera(cameraX,1.36f+t*1.32f+height*.26f,3.62f+.79f*t,
                cameraX,.98f-.91f*t,-.10f-3.22f*t,46+12*t,0xff160f4d);
        a.ball(-1,9,-51,6,0xffc4acff);
        a.draw(RING,-1,-1,9,-51,10,.9f,12,0xffefd8ff,17,2);
        float yaw=180*t+idle*(5+8*(float)Math.sin(clock*1.6))+t*5*(float)Math.sin(clock*1.8);
        LittleX.draw(a,x,height,yaw,
                1-.26f*t,clock,run.duck,Math.max(-1,Math.min(1,run.lane-run.x)),idle);
        // Keep adjacent segments underneath the following camera as the track scrolls.
        for(int i=-1;i<10;i++){
            float z=-8*i+d%8;
            int tile=i+(int)(d/8);
            for(int j=-1;j<=1;j++){
                a.surface(CUBE,-1,j*2.25f,-.14f,z,2.21f,.25f,7.96f,j==0?0xff6551c9:0xff335eb7,0,0,6);
                a.box(j*2.25f+1.087f,.002f,z,.042f,.017f,7.92f,CYAN);
                if(j!=0)a.box(j*2.25f,.002f,z,.07f,.01f,1.48f,IVORY);
            }
            for(int s=-1;s<=1;s+=2){
                a.box(s*3.34f,.07f,z,.14f,.16f,8,IVORY);
                a.box(s*3.34f,.225f,z,.084f,.072f,8,BLUE);
                if(t<.55f)continue;
                float h=6+Math.floorMod(tile*11+s*7,14);
                float city=s*(9+Math.floorMod(tile*3,5));
                a.box(city,-8+h/2,z,4,h,4,IVORY);
                a.box(city-1.99f*s,-8+h/2,z,.07f,h*.91f,2.9f,0xff6638b6);
                a.post(city,h-7.6f,z,2.2f,.58f,CYAN);
                a.ball(city,h-7,z,.5f,GOLD);
                a.ball(s*18,4+tile%8,z-12,4,IVORY);
                if(tile%4==2 && s==1){
                    a.post(3.6f,3.3f,z,.24f,6.6f,IVORY);
                    a.post(-3.6f,3.3f,z,.24f,6.6f,IVORY);
                    a.box(0,6.5f,z,7.66f,.57f,.52f,IVORY);
                    a.box(0,6.5f,z+.29f,6.8f,.32f,.1f,CYAN);
                }
            }
        }
        float gap=height+LittleX.hover(clock,idle)-.12f*run.duck;
        a.shadow(x,0,.88f-.20f*gap,.66f-.24f*gap);
        if(t<.55f){
            a.draw(RING,-1,0,.025f,0,1.55f,.06f,1.55f,0xff9068f0,0,0);
            for(int i=0;i<22;i++){
                float px=2.4f*(float)Math.sin(i*2.4f+clock*.25f);
                float py=(i*.63f+clock*.17f)%3.65f;
                a.ball(px,py,-1.6f-(i%4)*.5f,.012f+.008f*(i%3),i%2==0?CYAN:0xffdaa6ff);
            }
            return;
        }
        for(Run.Item item:run.items){
            float z=d-item.at,px=item.lane*2.25f;
            if(item.done || z< -70)continue;
            if(item.type==Run.COIN){
                float bob=.98f+.10f*(float)Math.sin(4*a.time-z);
                a.group(px,bob,z,150*clock+item.at*9,0,1);
                a.draw(BALL,-1,0,0,0,.33f,.33f,.09f,GOLD,0,0);
                a.draw(RING,-1,0,0,0,.31f,.31f,.31f,0xffffe67b,90,0);
                a.ungroup();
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
