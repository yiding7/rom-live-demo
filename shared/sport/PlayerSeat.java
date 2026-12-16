package com.xeo;

import dev.romlive.motion.Motion;

/** A turn can outlive a tracker ID. Require a deliberate return after losing the lock. */
final class PlayerSeat {
    int owner;
    boolean returning;
    private long raised=-1,last=-1;

    void clear(){
        owner=0;returning=false;raised=last=-1;
    }
    void lost(int id){
        if(id>0 && owner==id){clear();returning=true;}
    }
    void tracking(Motion.State state,int id){
        if(state!=Motion.State.READY || id!=owner)raised=last=-1;
        if(state==Motion.State.CALIBRATING || state==Motion.State.READY){
            if(owner!=0 && id!=owner)returning=true;
            owner=id;
        }
    }
    void confirm(Motion.Frame frame){
        if(!returning || owner!=frame.playerId || owner==0)return;
        long t=frame.timeNs;
        if(last<0 || t<=last || t-last>=150_000_000L)raised=-1;
        last=t;
        if(frame.score(10)<.5f || frame.score(6)<.5f || !(frame.y(10)<=frame.y(6))){
            raised=-1;return;
        }
        if(raised<0)raised=t;
        if(t-raised>=1_000_000_000L)returning=false;
    }
    float progress(){return raised<0?0:(last-raised)/1e9f;}
}
