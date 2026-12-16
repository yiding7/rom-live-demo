package com.xeo;

import java.util.Random;

/** Meters along the track. Each row has an obstacle-free lane reachable in at most one step. */
final class Run {
    static final float START_SPEED=7.5f, MAX_SPEED=15f;
    static final int COIN=0,LOW=1,HIGH=2;
    static final class Item {
        int lane,type;
        float at;
        boolean done;
    }
    final Item[] items=new Item[32];
    private final Random rand=new Random();
    private int safe;
    private float next;
    int hearts,coins,lane;
    float distance,speed,x,jump,duck,invincible;
    boolean crouching;
    Run(){for(int i=0;i<items.length;i++)items[i]=new Item();}
    void start(){
        hearts=3;coins=lane=safe=0;distance=x=duck=invincible=jump=0;next=12;speed=START_SPEED;crouching=false;
        for(int i=0;i<items.length;i+=4)generate(i);
    }
    private void generate(int i){
        safe=Math.max(-1,Math.min(1,safe+rand.nextInt(3)-1));
        int type=rand.nextBoolean()?LOW:HIGH;
        for(int j=0;j<4;j++){
            Item row=items[i+j];
            row.at=next+(j==3?-5:0);
            row.lane=j==3?safe:j-1;
            row.type=row.lane==safe?COIN:type;
            row.done=false;
        }
        next+=17+rand.nextInt(6);
    }
    void takeoff(){if(jump==0 && duck<.35f)jump=.85f;}
    float height(){return 1.35f*(float)Math.sin(jump*Math.PI/.85);}
    void advance(float dt,float offset,boolean squat){
        if(hearts<=0)return;
        float desired=offset>.5f?1:offset<-.5f?-1:Math.abs(offset)<.26f?0:lane;
        lane=(int)desired;
        x+=Math.signum(desired-x)*Math.min(dt*5,Math.abs(desired-x));
        crouching=squat && jump==0;
        duck+=((crouching?1:0)-duck)*Math.min(1,dt*19);
        jump=Math.max(0,jump-dt);
        invincible=Math.max(0,invincible-dt);
        speed=Math.min(MAX_SPEED,START_SPEED*(1+distance/600));
        distance+=dt*speed;
        for(int k=0;k<items.length;k+=4){
            if(items[k].at<distance-6)generate(k);
            for(int n=k;n<k+4;n++){
                Item it=items[n];
                if(it.done || it.at>distance+.48f)continue;
                it.done=true;
                if(Math.abs(x-it.lane)>.5f)continue;
                if(it.type==COIN)coins++;
                else if(invincible==0 && ((it.type==LOW && height()<.55f) || (it.type==HIGH && duck<.53f))){
                    hearts--;invincible=2;
                }
            }
        }
    }
    int score(){return (int)distance+coins*25;}
}
