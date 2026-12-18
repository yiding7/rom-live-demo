package com.xeo;

import android.graphics.Canvas;
import android.os.SystemClock;
import dev.romlive.motion.Motion;
import dev.romlive.motion.PlayerRecovery;

// Compile-time declarations for the pinned Radio Fit submission. Only the
// three wrappers and the session recovery logic are linked into the game.
class Sport {long now; native boolean inputActive();}
class Stage {boolean frontCamera;}
class Judge {native void calibrate(Motion.Frame f);}
class Session {
    boolean joined,done;
    int owner,candidate,count;
    private long last;
    boolean interrupted;
    Motion.State state;
    Judge judge;

    void seedBeat(Motion.Frame frame){
        if(!joined){
            // After true loss the seat already required explicit confirmation.
            judge.calibrate(frame);
            joined=true;
            count=4;
        }
        interrupted=false;
        last=frame.timeNs;
        candidate=0;
    }
}
class RadioFitGame extends Sport {
    private Session session;
    private Stage ui;
    private long arrival;
    private native boolean inRound();
    native void overlay(Canvas canvas);
    public native void originalTracking(Motion.State state,int id,String reason);
    public native void originalFrame(Motion.Frame frame);
    native void originalDrawLive(Canvas canvas);

    public void onTracking(Motion.State state,int id,String reason){
        if(inRound() && !ui.frontCamera && session.joined && !session.done){
            if(state==Motion.State.HOLD && id==session.owner){
                // PlayerSession blocks input until the same seat resumes.
                // Keep the beat, countdown and calibration, not a pending hit.
                session.state=state;
                session.candidate=0;
                return;
            }
            if(state!=Motion.State.READY || id!=session.owner)session.interrupted=true;
        }
        originalTracking(state,id,reason);
    }

    public void onFrame(Motion.Frame frame){
        // PlayerSession only forwards ACTIVE, RESUMED and CONFIRMED frames.
        // On the latter two, advance neither music nor score across the gap.
        if(inRound() && !ui.frontCamera && !session.done && !inputActive()
                && session.state==Motion.State.READY && frame.playerId==session.owner
                && (session.joined || session.interrupted)){
            session.seedBeat(frame);
            arrival=SystemClock.elapsedRealtime();
            return;
        }
        originalFrame(frame);
    }

    void drawLive(Canvas canvas){
        if(!ui.frontCamera && session.joined && !session.done
                && now-arrival>=PlayerRecovery.GAP_NS/1_000_000L){
            // The original draw watchdog calls pause() before HOLD may arrive.
            if(now-arrival<PlayerRecovery.TIMEOUT_NS/1_000_000L){
                overlay(canvas);
                return;
            }
            session.interrupted=true;
        }
        originalDrawLive(canvas);
    }
}
