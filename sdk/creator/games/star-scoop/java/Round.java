package com.xeo;

final class Round {
    static final float LENGTH=30f;
    float remaining=LENGTH,fall,flash;
    int lane,target,points,chain,misses;
    boolean caught;
    private final java.util.Random random=new java.util.Random();

    void step(float dt,float offset) {
        if(remaining<=0)return;
        dt=Math.min(remaining,dt);
        remaining-=dt;
        flash=Math.max(0,flash-dt);
        // Hysteresis keeps the ship stable near the edges of the center lane.
        if(offset>.46f)lane=1;
        else if(offset<-.46f)lane=-1;
        else if(Math.abs(offset)<.26f)lane=0;
        fall+=dt/(1.18f+.62f*remaining/LENGTH);
        if(fall<1)return;
        fall-=1;flash=.38f;
        caught=lane==target;
        if(caught){points++;chain++;}
        else{misses++;chain=0;}
        target=(target+2+random.nextInt(2))%3-1;
    }
}
