package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;
import static com.xeo.Arena.*;

public final class Hoops extends Sport {
    private final int[] made=new int[3],longest=new int[3],shots=new int[3];
    private int streak,points;
    private float left,flight,aim,move,swish;
    private boolean inAir,hit;
    void configure(){
        playerBadge=true;
        name="Hoop Rush";subtitle="60 seconds each    /    1–3 players";
        options=new String[]{"1 Player","2 Players","3 Players"};
        instruction="Hold your hands near your chest. Reach up to shoot!";
    }
    @Override String playerStats(int i){
        return "P"+(i+1)+"  "+scores[i]+" pts   "+made[i]+"/"+shots[i]+"   Best "+longest[i];
    }
    void newGame(){
        java.util.Arrays.fill(made,0);java.util.Arrays.fill(longest,0);java.util.Arrays.fill(shots,0);
        round();
        arena.scene=this::render;
    }
    private void round(){
        left=60;streak=0;move=aim=swish=0;resetBall();
    }
    private void resetBall(){
        inAir=hit=false;flight=0;arena.reset(true,0);
    }
    void inputs(Motion.Event e){
        if(e.action!=Motion.Action.SHOT_RELEASE || inAir || left<=0)return;
        points=left<=15?3:2;shots[player]++;
        float t=1.16f-.25f*e.strength;
        float x=move*.64f;
        float side=(aim+e.direction*.32f);
        side*=Math.abs(side)<.24f?.29f:.84f;
        float depth=(e.strength-.52f)*.48f;
        Physics.launch(arena.world,x,(side-x)/t,1.33f/t+4.905f*(t+.00833f),-(5+depth)/t);
        inAir=true;
        eye.state.event("SHOT");
        sound("launch");
    }
    void advance(float dt){
        left=Math.max(0,left-dt);
        swish=Math.max(0,swish-dt);
        if(inAir){
            flight+=dt;
            boolean through=Physics.update(arena.world,dt,arena.poses)==1;
            if(through && !hit){
                hit=true;swish=.38f;scores[player]+=points;made[player]++;
                longest[player]=Math.max(longest[player],++streak);
                eye.state.event(streak>=3?"STREAK":"SCORE");
                notice("+"+points+"   /   "+streak+" in a row",true);
            }
            if(flight>1.85f || (hit && flight>1.56f)){
                if(!hit){streak=0;notice("Try again",false);eye.state.event("MISS");}
                resetBall();
            }
        } else {
            move=Math.max(-1,Math.min(1,offset));
            aim=move*.35f;
        }
        if(left<=0 && !inAir){
            if(player+1<players){nextPlayer();round();}
            else standings();
        }
    }
    void overlay(Canvas c){
        hud(c,"Player "+(player+1)+"   /   "+players,(int)Math.ceil(left)+" s    ·    "+(left<=15?"3 PT":"2 PT"),"Score   "+scores[player]);
        pill(c,"Made   "+made[player]+" / "+shots[player],188,156,250,false);
        pill(c,"Streak   "+streak,1252,156,250,false);
        if(!inAir){ring(c,720+aim*146,365,18,3,ACCENT);dot(c,720+aim*146,365,4,WHITE);}
    }
    private void render(Arena a){
        a.camera(0,1.58f,1.52f,0,2.72f,-5,55,0xff65cdff);
        a.ball(-12,11,-39,3.3f,0xfffff6c0);
        for(int i=-9;i<=9;i++){
            float h=9+Math.floorMod(i*17,12);
            a.box(i*4,h/2,-41+Math.abs(i)*.5f,3.2f,h,3,0xff8176b4);
        }
        a.surface(CUBE,-1,0,-.05f,-3,14,.1f,20,0xff1ca9ba,0,0,6);
        a.box(0,.001f,-4.9f,3.6f,.005f,4.5f,0xfffe7043);
        for(int j=-1;j<=1;j+=2)a.box(j*1.8f,.01f,-4.9f,.038f,.01f,4.6f,IVORY);
        a.hoop(0,.02f,-2.6f,1.04f,IVORY);
        a.box(0,1.2f,-7.6f,17,2.4f,.15f,0xff3164b7);
        for(int i=-12;i<=12;i++){
            float h=4+Math.floorMod(i*17,9);
            float x=i*2.2f;
            a.box(x,h/2,-23+i%3,2,h,2,i%2==0?0xff8869ec:0xff5785de);
            for(int j=2;j<h;j+=2)a.box(x,j,-21.96f+i%3,1.4f,.45f,.1f,0xffadebff);
            a.box(i*.68f,1.6f,-7.46f,.08f,3.2f,.07f,INK);
        }
        for(int i=-10;i<=10;i++){
            float bounce=.035f*(float)Math.sin(i*1.3+a.time*6)+swish;
            int col=i%3==0?PINK:i%3==1?GOLD:CYAN;
            a.draw(BALL,-1,i*.66f,1.43f+bounce,-7.19f,.23f,.45f,.18f,col,0,0);
            for(int side=-1;side<=1;side+=2)
                a.draw(POST,-1,i*.66f+side*.24f,1.61f+bounce,-7.19f,.06f,.46f,.06f,col,side*(23+76*swish),2);
            a.ball(i*.66f,1.96f+bounce,-7.19f,.225f,i%2==0?0xff945236:0xffffbb78);
            a.ball(i*.66f,2.06f+bounce,-7.22f,.235f,INK);
        }
        for(int i=-1;i<=1;i+=2){
            a.post(i*5.4f,3.6f,-9,.12f,7.2f,0xff703858);
            for(int j=-2;j<=2;j++)a.draw(BALL,-1,i*5.4f+j*.52f,7.15f,-9,.96f,.22f,.72f,0xff00cc8e,j*23,2);
        }
        a.post(0,1.8f,-5.57f,.09f,3.6f,INK);
        a.box(0,3.52f,-5.39f,1.86f,1.16f,.08f,IVORY);
        a.box(0,3.52f,-5.34f,1.77f,1.07f,.028f,0xff263c86);
        a.box(0,3.3f,-5.31f,.68f,.5f,.018f,IVORY);
        a.box(0,3.3f,-5.29f,.605f,.435f,.018f,INK);
        a.box(0,3.05f,-5.27f,.12f,.05f,.12f,PINK);
        a.hoop(0,3.05f,-5,.24f,0xffff3a12);
        for(int i=0;i<14;i++){
            double t=i*Math.PI/7;
            float x=(float)Math.cos(t),z=(float)Math.sin(t);
            for(int j=0;j<4;j++){
                float r=.235f-.023f*j;
                a.post(x*r,2.996f-.094f*j-swish*.20f,-5+z*r,.006f,.11f,IVORY);
            }
        }
        for(int j=0;j<3;j++)a.hoop(0,2.93f-j*.12f-swish*.2f,-5,.21f-j*.028f,IVORY);
        int pose=inAir?0:-1;
        float x=inAir?0:move*.64f,y=inAir?0:1.4f,z=inAir?0:.20f;
        a.draw(BALL,-1,inAir?a.poses[12]:x,.013f,inAir?a.poses[14]:z,.19f,.005f,.16f,0xff174473,0,0);
        a.surface(BALL,pose,x,y,z,.12f,.12f,.12f,0xffff7918,0,0,2);
    }
}
