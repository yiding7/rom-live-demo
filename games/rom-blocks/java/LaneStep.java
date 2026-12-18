package com.xeo;

/** One cell each time the body crosses the outer line. Holding the lean does not repeat. */
final class LaneStep {
    static final float ENTER=0.50f,EXIT=0.22f,CONFIRM=0.06f,GAP=0.30f,SMOOTH=0.4f;
    float pos,raw;
    int zone;
    private boolean init;
    private float confirmT,lastMove=-10;
    private int confirmN;
    /** @return -1, 0 or +1. Positive is the player's right. */
    int update(float lateral,float time,float dt){
        raw=lateral;
        if(!init){pos=raw; init=true;}
        else pos+=SMOOTH*(raw-pos);
        float abs=Math.abs(pos);
        int dir=pos<0?-1:1;
        if(zone==0){
            if(abs<EXIT){confirmT=0; confirmN=0;}
            else if(abs>ENTER && raw*dir>EXIT){
                if(confirmN==0){confirmT=0; confirmN=1;}
                else{confirmT+=Math.min(dt,0.05f); confirmN++;}
                if(confirmN>=2 && confirmT>=CONFIRM && time-lastMove>=GAP){
                    zone=dir; confirmT=0; confirmN=0; lastMove=time;
                    return dir;
                }
            }else{confirmT=0; confirmN=0;}
        }else if(abs<EXIT || dir!=zone){
            zone=0; confirmT=0; confirmN=0;
        }
        return 0;
    }
    void clearConfirm(){confirmT=0; confirmN=0;}
    /** Keep a lean latched after a short loss so it does not immediately move again. */
    void rebuild(float lateral){
        pos=raw=lateral; init=true; confirmT=0; confirmN=0;
        zone=Math.abs(pos)<EXIT?0:(pos<0?-1:1);
    }
    void reset(){pos=raw=0; zone=0; init=false; confirmT=0; confirmN=0; lastMove=-10;}
}
