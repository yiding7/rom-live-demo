package com.xeo;

/** Live round gate: a paused or recovery frame does not move, rotate, drop or score. */
final class RomSession {
    final RomPlay play;
    final LaneStep lane=new LaneStep();
    final ArmGesture arms=new ArmGesture();
    final BeatMark beat;
    float hitStop;
    private float clock;
    private boolean slamLatched;
    RomSession(int seed){this(seed,"beat");}
    RomSession(int seed,String style){play=new RomPlay(seed); beat=new BeatMark(style);}
    boolean live(boolean inputActive){return inputActive && !arms.resting && !play.over;}
    void frame(boolean inputActive,float dt){
        if(!live(inputActive)) return;
        if(hitStop>0){hitStop-=dt; if(hitStop<0) hitStop=0; return;}
        clock+=dt;
        play.update(dt);
        if(play.fxSlam && !slamLatched){hitStop=0.065f; slamLatched=true;}
        if(!play.fxSlam) slamLatched=false;
    }
    int steer(boolean inputActive,float lateral,float time,float dt){
        if(!live(inputActive)) return 0;
        int dir=lane.update(lateral,time,dt);
        if(dir==0 || !play.move(dir)) return 0;
        grant("move",time);
        return dir;
    }
    void hands(boolean inputActive,float leftU,float rightU,boolean leftSeen,boolean rightSeen,float wrists,float sampleTime,float time){
        if(!inputActive || play.over) return;
        // Music pauses during rest. The resume gesture must keep receiving real elapsed time.
        int n=arms.update(leftU,rightU,leftSeen,rightSeen,wrists,sampleTime);
        for(int i=0;i<n;i++){
            int action=arms.out[i];
            if(action==ArmGesture.REST || action==ArmGesture.RESUME || !live(true)) continue;
            if(action==ArmGesture.DROP){
                if(!play.canDrop()) continue;
                grant("drop",time);
                play.hardDrop();
            }else if(play.rotate(action==ArmGesture.ROT_L?-1:1)) grant("rotate",time);
        }
    }
    boolean drop(boolean inputActive,float time){
        if(!live(inputActive) || !play.canDrop()) return false;
        grant("drop",time);
        return play.hardDrop();
    }
    private void grant(String action,float time){
        int bonus=beat.award(action,time,BeatMark.bpm(play.level),BeatMark.latency(action));
        play.addScore(bonus);
    }
    float clock(){return clock;}
}
