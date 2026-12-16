package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.State.*;

/** Own the seat even when a game's custom listener does not call its superclass. */
final class PlayerSession implements Motion.Listener {
    interface Display {
        void update(Motion.Frame frame);
        void clear();
        void pause(int id);
    }
    private final PlayerSeat seat=new PlayerSeat();
    private final Motion.Listener game;
    private final Display display;
    private Motion.State state=SEARCH;
    private long confirmedAt=-1;
    private float lateral;
    float gaze(){return ready()?lateral:0;}

    PlayerSession(Motion.Listener game,Display display){
        this.game=game;
        this.display=display;
    }
    void reset(boolean resume){
        if(resume)seat.lost(seat.owner);
        else seat.clear();
        state=SEARCH;
        lateral=0;
        confirmedAt=-1;
        display.clear();
    }
    boolean ready(){return state==READY && seat.owner>0 && !seat.returning;}
    String prompt(){
        if(seat.returning)return state==READY?"Raise right hand for 1 s or press OK":"Return to the center";
        if(state==HOLD)return "Tracking paused";
        if(state==CALIBRATING)return "Stand still";
        return ready()?"":"Step into the center";
    }
    boolean confirm(){
        if(!seat.returning || state!=READY)return false;
        seat.returning=false;
        game.onTracking(READY,seat.owner,"confirmed");
        return true;
    }
    @Override public void onTracking(Motion.State next,int id,String reason){
        if(next!=READY || id!=seat.owner)lateral=0;
        if(next==HOLD && id==seat.owner)display.pause(id);
        else if(next!=READY || id!=seat.owner)display.clear();
        state=next;
        seat.tracking(next,id);
        game.onTracking(seat.returning && next==READY?HOLD:next,id,reason);
    }
    @Override public void onPlayerLost(int id){
        if(id!=seat.owner || id<=0)return;
        seat.lost(id);
        display.clear();
        game.onPlayerLost(id);
    }
    @Override public void onFrame(Motion.Frame f){
        if(state!=READY || seat.owner!=f.playerId || seat.owner<=0)return;
        if(seat.returning){
            seat.confirm(f);
            if(!seat.returning){
                confirmedAt=f.timeNs;
                game.onTracking(READY,f.playerId,"confirmed");
            }
            return;
        }
        lateral=f.lateral;
        display.update(f);
        game.onFrame(f);
    }
    @Override public void onAction(Motion.Event event){
        if(ready() && event.playerId==seat.owner && event.timeNs>confirmedAt)game.onAction(event);
    }
    @Override public void onError(String reason){
        reset(false);
        game.onError(reason);
    }
}
