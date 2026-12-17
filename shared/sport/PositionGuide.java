package com.xeo;

import dev.romlive.motion.Motion;

/** Display policy only. Never synthesize landmarks or grant ownership. Times in elapsed ms. */
final class PositionGuide {
    static final long WARN_MS=220, PAUSE_MS=2000;
    static final String CENTER="Move to the center", BACK="Take a step back", CLOSER="Step closer";
    private boolean started;
    private long missing=-1, hintSince=-1;
    private String hint;

    void reset(){
        started=false;
        missing=hintSince=-1;
        hint=null;
    }
    void update(boolean playable,long now){
        if(playable){
            started=true;
            missing=-1;
        }else if(started && missing<0)missing=now;
    }
    boolean waiting(){return missing>=0;}
    boolean warning(long now){return waiting() && now-missing>=WARN_MS;}
    boolean paused(long now){return waiting() && now-missing>=PAUSE_MS;}
    // Shoulder span and torso height are relative to the active image. Never require
    // eyes, wrists, knees or ankles for framing and never pause for distance alone.
    void observe(Motion.Frame f){
        float x=(f.x(5)+f.x(6))*.5f;
        float span=Math.abs(f.x(5)-f.x(6));
        float torso=(f.y(11)+f.y(12)-f.y(5)-f.y(6))*.5f;
        String next=null;
        if(x<.13f || x>.87f)next=CENTER;
        else if(span>.33f || torso>.51f)next=BACK;
        else if(span<.065f && torso<.14f)next=CLOSER;
        if(next!=hint){hintSince=f.timeNs/1_000_000L;hint=next;}
    }
    String cue(long now){
        if(waiting())return warning(now)?(hint!=null && now-missing<1000?hint:CENTER):null;
        return hint!=null && now-hintSince>=450?hint:null;
    }
}
