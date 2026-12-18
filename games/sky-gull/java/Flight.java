package com.xeo;

import dev.romlive.motion.Motion;
import java.util.Random;

final class Flight {
    static final class Gate {
        float x, center, gap;
        boolean passed;
        Gate(float x,float center,float gap){this.x=x;this.center=center;this.gap=gap;}
    }
    final Gate[] gates=new Gate[4];
    final Random random=new Random();
    int score,owner;
    float height=122,velocity,clock,flash,progress;
    boolean joined,flying,ended,armed;
    long raised=-1,last=-1,stroke=-1;
    Flight(){
        float h=122;
        for(int i=0;i<4;i++){
            if(i>0)h=nextHeight(h);
            gates[i]=new Gate(362+175*i,h,108);
        }
    }
    private float nextHeight(float prev){
        return Math.max(76,Math.min(170,prev+random.nextFloat()*94-47));
    }
    void clear(){
        progress=0; raised=last=stroke=-1; armed=false;
    }
    void recover(int id,boolean confirmed){
        clear(); owner=id;
        if(confirmed)joined=true;
    }
    boolean good(Motion.Frame f,int i){
        return f.score(i)>=.5f && Float.isFinite(f.y(i));
    }
    boolean sample(Motion.Frame f,boolean ready){
        long n=f.timeNs;
        if(owner!=f.playerId || (last>=0 && (n<=last || n-last>=150000000L))){
            clear(); owner=f.playerId; last=n; return false;
        }
        last=n;
        if(!joined){
            if(good(f,6)&&good(f,10)&&f.y(10)<=f.y(6)){
                if(raised<0)raised=n;
                progress=Math.min(1,(n-raised)/1e9f);
                joined=progress>=1;
            } else {raised=-1;progress=0;}
            return false;
        }
        if(!ready || ended || !good(f,5)||!good(f,6)||!good(f,9)||!good(f,10)){
            armed=false;return false;
        }
        float torso=good(f,11)&&good(f,12)?
            (f.y(11)+f.y(12)-f.y(5)-f.y(6))*.5f:.24f;
        torso=Math.max(.09f,Math.min(.46f,torso));
        float l=(f.y(9)-f.y(5))/torso,r=(f.y(10)-f.y(6))/torso;
        if(Math.max(l,r)<.18f)armed=true;
        if(armed && Math.min(l,r)>.43f){
            armed=false;
            if(stroke>=0 && n-stroke<280000000L)return false;
            stroke=n;flying=true;velocity=-105;return true;
        }
        return false;
    }
    void tick(float dt,boolean active){
        if(!active || !flying || ended)return;
        while(dt>0 && !ended){
            float d=Math.min(.01f,dt);dt-=d;
            clock+=d;flash=Math.max(0,flash-d);
            velocity+=202*d;height+=velocity*d;
            if(height<10){velocity=0;height=10;}
            if(height>=241){ended=true;return;}
            float right=0,prev=0;
            for(Gate gate:gates)if(gate.x>right){right=gate.x;prev=gate.center;}
            for(Gate gate:gates){
                gate.x-=(87+Math.min(28,score))*d;
                if(gate.x<138 && gate.x+37>115 && Math.abs(height-gate.center)>gate.gap*.5f-8){
                    ended=true;return;
                }
                if(!gate.passed && gate.x+37<=115){gate.passed=true;score++;flash=.4f;}
                if(gate.x<-38){
                    gate.x=right+175;gate.center=nextHeight(prev);
                    gate.gap=108-Math.min(22,score);gate.passed=false;
                }
            }
        }
    }
}
