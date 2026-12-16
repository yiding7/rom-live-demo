package dev.romlive.motion;

import static dev.romlive.motion.Motion.State.*;

/**
 * Optional main-thread policy for a single turn. Forward tracking, loss and frame
 * callbacks in order. The game owns its initial join gesture and gameplay state.
 * Do not advance gameplay while paused or carry trajectories across a boundary.
 */
public final class PlayerRecovery {
    public static final long GAP_NS=150_000_000L, TIMEOUT_NS=800_000_000L;
    public enum Step {
        /** Ignore this frame. */ BLOCKED,
        /** Normal input, including initial join samples. */ ACTIVE,
        /** Same player after a short interruption. Seed positions only. */ RESUMED,
        /** First sample after deliberate re-entry. Seed positions only. */ CONFIRMED
    }
    private int owner;
    private Motion.State state=SEARCH;
    private long last=-1,raised=-1,blockedThrough=-1;
    private boolean waiting,interrupted,confirmed;

    public int playerId(){return owner;}
    public boolean needsConfirmation(){return waiting;}
    public boolean active(){return state==READY && owner>0 && !waiting && !interrupted && !confirmed && last>=0;}
    public float progress(){return raised<0?0:(last-raised)/1e9f;}

    /** Start a new turn. No previous player or confirmation carries over. */
    public void reset(){
        state=SEARCH;
        owner=0;
        last=raised=blockedThrough=-1;
        waiting=interrupted=confirmed=false;
    }
    /** Call on pause when the current turn should survive camera shutdown. */
    public void suspend(){
        boolean returning=waiting || owner>0;
        reset();
        waiting=returning;
    }
    public void onPlayerLost(int id){
        if(id>0 && owner==id)suspend();
    }
    public void onTracking(Motion.State next,int id){
        if(next!=READY || owner!=id)raised=-1;
        if(next==SEARCH || next==CANDIDATE || (owner>0 && id!=owner))suspend();
        if(next==CALIBRATING || next==READY)owner=id;
        if(next==HOLD && last>=0 && !waiting)interrupted=true;
        state=next;
    }
    /** Accept explicit user input (e.g. OK) only after the new lock is ready. */
    public boolean confirm(){
        if(!waiting || state!=READY || owner<=0)return false;
        waiting=false;
        confirmed=true;
        raised=-1;
        return true;
    }
    public Step onFrame(Motion.Frame frame){
        long now=frame.timeNs;
        if(state!=READY || owner<=0 || owner!=frame.playerId || now<=last)return Step.BLOCKED;
        long gap=last<0?0:now-last;
        last=now;
        if(gap>=TIMEOUT_NS)waiting=true;
        if(gap>=GAP_NS)raised=-1;
        if(waiting){
            if(frame.score(10)>=.5f && frame.score(6)>=.5f && frame.y(10)<=frame.y(6)){
                if(raised<0)raised=now;
                if(now-raised>=1_000_000_000L)confirm();
            }else raised=-1;
            if(waiting)return Step.BLOCKED;
        }
        if(confirmed || interrupted || gap>=GAP_NS){
            Step step=confirmed?Step.CONFIRMED:Step.RESUMED;
            interrupted=confirmed=false;
            blockedThrough=now;
            return step;
        }
        return Step.ACTIVE;
    }
    /** Suppress actions on the recovery sample, including the confirmation gesture. */
    public boolean allows(Motion.Event event){
        return active() && event.playerId==owner && event.timeNs>blockedThrough;
    }
}
