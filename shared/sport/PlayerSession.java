package com.xeo;

import dev.romlive.motion.Motion;
import dev.romlive.motion.PlayerRecovery;
import static dev.romlive.motion.Motion.State.*;
import static dev.romlive.motion.PlayerRecovery.Step.*;

/** Own the seat even when a game's custom listener does not call its superclass. */
final class PlayerSession implements Motion.Listener {
    interface Display {
        void update(Motion.Frame frame);
        void clear();
        void pause(int id);
    }
    interface Reentry { void onConfirmed(); }
    private final PlayerRecovery seat=new PlayerRecovery();
    private final Motion.Listener game;
    private final Display display;
    private final GuestRound legacy;
    private Motion.State state=SEARCH;
    private boolean playing;
    private float lateral;
    float gaze(){return ready()?lateral:0;}

    PlayerSession(Motion.Listener game,Display display){
        this.game=game;
        this.display=display;
        legacy=GuestRound.forGame(game);
    }
    void reset(boolean resume){
        if(resume)seat.suspend();
        else seat.reset();
        if(legacy!=null)legacy.clear();
        guide.reset();
        state=SEARCH;
        lateral=0;
        playing=false;
        display.clear();
    }
    final PositionGuide guide=new PositionGuide();
    Motion.State state(){return state;}
    boolean visible(){return state==READY;}
    boolean ready(){return seat.active();}
    boolean playing(){return playing && ready();}
    String prompt(){
        if(seat.needsConfirmation())return state==READY?"Raise right hand for 1 s or press OK":"Return to the center";
        if(state==HOLD)return PositionGuide.CENTER;
        if(state==CALIBRATING)return "Stand still";
        return ready()?"":"Step into the center";
    }
    boolean confirm(){return seat.confirm();}
    @Override public void onTracking(Motion.State next,int id,String reason){
        boolean same=id==seat.playerId();
        if(next!=READY || !same){lateral=0;playing=false;}
        if(next==HOLD && same){
            display.pause(id);
            if(legacy!=null)legacy.pause();
        }else if(next!=READY || !same){
            display.clear();
            if(legacy!=null)legacy.clear();
        }
        state=next;
        seat.onTracking(next,id);
        game.onTracking(seat.needsConfirmation() && next==READY?HOLD:next,id,reason);
    }
    @Override public void onPlayerLost(int id){
        if(id!=seat.playerId() || id<=0)return;
        seat.onPlayerLost(id);
        if(legacy!=null)legacy.clear();
        playing=false;
        display.clear();
        game.onPlayerLost(id);
    }
    @Override public void onFrame(Motion.Frame f){
        boolean wasReady=seat.active();
        PlayerRecovery.Step step=seat.onFrame(f);
        // Also handle a gap in a replay or a source without an explicit HOLD.
        if(wasReady && (step==RESUMED || seat.needsConfirmation())){
            playing=false;
            lateral=0;
            display.clear();
            if(legacy!=null)legacy.pause();
            game.onTracking(HOLD,f.playerId,"frame gap");
            if(step==RESUMED)game.onTracking(READY,f.playerId,"frame resumed");
        }
        if(f.playerId==seat.playerId() && state==READY)guide.observe(f);
        if(step==BLOCKED)return;
        playing=step==ACTIVE;
        if(step==CONFIRMED){
            game.onTracking(READY,f.playerId,"confirmed");
            if(game instanceof Reentry)((Reentry)game).onConfirmed();
        }
        lateral=f.lateral;
        display.update(f);
        game.onFrame(f);
        if(legacy!=null && !playing)legacy.resume(step==CONFIRMED);
    }
    @Override public void onAction(Motion.Event event){
        if(playing && seat.allows(event))game.onAction(event);
    }
    @Override public void onError(String reason){
        reset(false);
        game.onError(reason);
    }
}
