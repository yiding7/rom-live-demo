package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;
import static com.xeo.Arena.*;

public final class Bowling extends Sport {
    private final TenPin[] cards=new TenPin[4];
    private int missing;
    private float flight,aim,delay;
    private boolean rolling;
    void configure(){
        playerBadge=true;
        name="Strike Club";subtitle="Ten-pin bowling    /    1–4 players";
        options=new String[]{"1 Player","2 Players","3 Players","4 Players"};
        instruction="Step sideways to aim. Swing low, then forward to roll.";
    }
    void newGame(){
        for(int i=0;i<4;i++){cards[i]=new TenPin();cards[i].score();}
        missing=0;aim=delay=0;resetLane();
        arena.scene=this::render;
    }
    private void resetLane(){
        flight=0;rolling=false;
        arena.reset(false,missing);
    }
    void inputs(Motion.Event event){
        if(event.action!=Motion.Action.BOWL_RELEASE || rolling || delay>0)return;
        float start=aim*.38f;
        float end=aim*.56f+event.direction*.26f;
        if(Math.abs(end)<.13f)end=.053f*(end<0?-1:1);
        float speed=7.8f+4.8f*event.strength;
        Physics.launch(arena.world,start,(end-start)*speed/17.2f,0,-speed);
        rolling=true;flight=0;sound("launch");
    }
    void advance(float dt){
        if(delay>0){
            delay-=dt;
            if(delay<=0)resetLane();
            return;
        }
        if(!rolling){aim=Math.max(-1,Math.min(1,offset));return;}
        flight+=dt;
        int knocked=Physics.update(arena.world,dt,arena.poses);
        if(flight<3.6f && !(flight>2.85f && arena.poses[14]<-19))return;
        int pins=Integer.bitCount(knocked & ~missing);
        missing|=knocked;
        TenPin t=cards[player];
        scores[player]=t.add(pins);
        notice(t.strike?"STRIKE!":t.spare?"SPARE!":pins==0?"Miss":pins+" pins",pins>0);
        if(t.remaining==10)missing=0;
        rolling=false;delay=1.3f;
        if(t.attempt==0){
            if(t.frame==10 && player==players-1){standings();return;}
            nextPlayer();
            if(players>1) {resetLane();delay=0;}
        }
    }
    void overlay(Canvas c){
        TenPin t=cards[player];
        hud(c,"Player "+(player+1)+" / "+players,"Frame "+Math.min(10,t.frame+1)+"    ·    Ball "+(t.attempt+1),"Score   "+scores[player]);
        for(int i=0;i<10;i++){
            float x=381+i*75;
            rect(c,x-34,116,68,64,10,t.frame==i?ACCENT:0xde21183f);
            int ink=t.frame==i?DARK:WHITE;
            text(c,t.notation[i].isEmpty()?""+(i+1):t.notation[i],x,132,16,ink);
            text(c,t.marks[i]<0?"–":String.valueOf(t.marks[i]),x,158,22,ink);
        }
        if(messageTime>0 && (message.startsWith("STRIKE") || message.startsWith("SPARE"))){
            float age=1.15f-messageTime;
            for(int j=0;j<42;j++){
                float angle=j*2.4f;
                float spread=age*(190+70*(j%5));
                dot(c,720+(float)Math.cos(angle)*(190+spread),238+(float)Math.sin(angle)*spread+210*age*age,
                        3+j%6,j%3==0?PINK:j%3==1?CYAN:ACCENT);
            }
        }
        if(!rolling && delay<=0){
            rect(c,506,678,428,10,5,0xaa12082e);
            dot(c,720+204*aim,683,12,ACCENT);
        }
    }
    private void render(Arena a){
        float track=Math.min(15.35f,Math.max(0,-a.poses[14]-.7f));
        a.camera(.12f*aim,.91f,2.3f-track,0,.17f,-3.2f-track,43,0xff3a166f);
        a.box(0,-.15f,-9,11,.05f,25,0xff171241);
        a.box(0,2,-20,13,6,.3f,0xff502590);
        for(int i=-7;i<=7;i++){
            a.box(i*.74f,1.55f,-19.80f,.59f,2.8f,.07f,i%2==0?0xff812bc8:0xff642bb6);
            a.box(i*.74f,1.6f,-19.7f,.06f,1.95f,.08f,i%2==0?CYAN:PINK);
        }
        for(int side=-1;side<=1;side+=2){
            a.box(5*side,1.8f,-9,.2f,4.2f,23,0xff35176b);
            for(int j=0;j<12;j++)
                a.draw(CUBE,-1,4.86f*side,1.45f,-2*j,.09f,2.6f,.16f,j%2==0?CYAN:PINK,32,0);
        }
        for(int lane=-2;lane<=2;lane++){
            float x=lane*1.7f;
            for(int strip=-4;strip<=4;strip++)
                a.surface(CUBE,-1,x+strip*.122f,-.044f,-9,.121f,.088f,21,strip%2==0?0xffffb559:0xffed9649,0,0,6);
            for(int sign:new int[]{1,-1}) {
                a.box(x+.69f*sign,-.115f,-9,.26f,.05f,21,INK);
                a.box(x+.559f*sign,.005f,-9,.018f,.01f,21,lane==0?CYAN:PINK);
            }
            for(int j=0;j<4;j++)a.box(x,2.8f,-2-j*5,1.3f,.08f,.27f,IVORY);
        }
        for(int i=-3;i<=3;i++)a.box(i*.12f,.004f,-4+Math.abs(i)*.22f,.03f,.004f,.135f,INK);
        for(int i=1;i<=10;i++)if(a.poses[i*16+15]!=0){
            int k=i*16;
            if(Math.abs(a.poses[k+12])<.53f)
                a.draw(BALL,-1,a.poses[k+12],.003f,a.poses[k+14],.075f,.003f,.09f,0xffaf663a,0,0);
            a.surface(PIN,i,0,0,0,1,1,1,IVORY,0,0,7);
        }
        int ball=rolling || delay>0?0:-1;
        float x=ball==0?0:aim*.38f,y=ball==0?0:.11f;
        float bx=ball==0?a.poses[12]:x,bz=ball==0?a.poses[14]:0;
        if(Math.abs(bx)<.55f && bz>-19.5f)a.draw(BALL,-1,bx,.003f,bz,.125f,.004f,.14f,0xffa75c32,0,0);
        a.surface(BALL,ball,x,y,0,.109f,.109f,.109f,0xff2f38dd,0,0,1);
        for(int j=0;j<3;j++)a.draw(BALL,ball,x+(j-1)*.028f,y+(j==1?.066f:.03f),j==1?.085f:.098f,.012f,.012f,.012f,INK,0,0);
        if(!rolling && delay<=0)for(int i=1;i<=8;i++)a.ball(aim*(.38f+i*.006f),.022f,-i*.47f,.021f,CYAN);
    }
}
