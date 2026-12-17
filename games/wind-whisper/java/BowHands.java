package com.xeo;

import dev.romlive.motion.Motion;
import static java.lang.Math.*;

/** A camera cannot see fingers. Require a fresh nock, spread, then a quick return of the draw wrist. */
final class BowHands {
    long raised,last;
    boolean joined,nocked,switching;
    private final long[] sampleTime=new long[24];
    private final float[] width=new float[24],wrist=new float[24];
    private int sampleCount;
    void reset(Archery a){
        raised=last=0;nocked=switching=false;sampleCount=0;
        a.cancel();
    }
    void sample(Archery a,Motion.Frame f){
        if(last!=0 && (f.timeNs<=last || f.timeNs-last>=150_000_000L))reset(a);
        last=f.timeNs;
        if(!joined || a.interlude){
            if(f.score(6)<.5f || f.score(10)<.5f || !(f.y(10)<=f.y(6)))raised=0;
            else if(raised==0)raised=last;
            else if(last-raised>=1_000_000_000L){
                joined=true;
                if(a.interlude)a.nextAct();
                reset(a);switching=true;
            }
            return;
        }
        if(f.score(5)<.5f || f.score(6)<.5f || f.score(9)<.5f || f.score(10)<.5f){
            reset(a);return;
        }
        float span=f.x(5)-f.x(6),h=span*16/9;
        if(!(span>.035f) || !Float.isFinite(f.x(9)+f.x(10)+f.y(9)+f.y(10)+f.y(5)+f.y(6))){
            reset(a);return;
        }
        float left=(f.x(9)-f.x(5))/span, right=(f.x(6)-f.x(10))/span;
        float up=(f.y(5)-f.y(9))/h, drawUp=(f.y(6)-f.y(10))/h;
        if(!a.drawing && drawUp>.65f){
            if(!switching)a.cycle(1);
            switching=true;nocked=false;return;
        }
        if(drawUp<.3f)switching=false;
        if(up<-.65f || drawUp<-.65f){reset(a);return;}
        float spread=left+right+1;
        if(spread<.70f && !a.drawing){
            a.blocked=false;nocked=true;sampleCount=0;
        }
        if(!nocked || a.blocked)return;
        float amount=min(1,max(0,(spread*.40f-.25f)/.45f));
        // Only a fast contraction in the bow's 80/120 ms release window fires.
        long window=a.bow==1 || a.bow==2?120_000_000L:80_000_000L;
        if(a.drawing){
            for(int i=0;i<min(sampleCount,width.length);i++){
                if(last-sampleTime[i]<=window && width[i]-spread>.26f && wrist[i]-right>.18f){
                    a.loose();nocked=false;sampleCount=0;return;
                }
            }
            if(amount<.05f){a.cancel();sampleCount=0;return;}
        }
        int index=sampleCount++%width.length;
        sampleTime[index]=last;width[index]=spread;wrist[index]=right;
        if(amount<.10f && !a.drawing)return;
        // SDK headTurn is positive towards the player's left. In mirror space this is screen left.
        float hand=(.48f-left)*1.75f;
        float aim=Float.isFinite(f.headTurn)?.7f*(-f.headTurn*2.6f)+.3f*hand:hand;
        a.x+=.28f*(max(145,min(1295,720+aim*520))-a.x);
        a.y+=.28f*(max(155,min(635,390-up*530))-a.y);
        a.pull(amount);
    }
}
