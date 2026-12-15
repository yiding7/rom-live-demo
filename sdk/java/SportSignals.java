package dev.romlive.debug;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.*;

/** Release gestures use projected screen-plane motion. No estimated depth is required. */
final class SportSignals {
    private final Listener sink;
    private long last=-1,release=-1;
    private boolean ground,airborne;
    private float footL,footR,hip;
    private final Arm[] arms={new Arm(),new Arm()};
    private static final class Arm {
        boolean valid,low,loaded;
        float x,y;
        long lift,load;
    }
    SportSignals(Listener sink){this.sink=sink;}
    void reset(){
        ground=airborne=false;last=release=-1;
        for(Arm a:arms)a.valid=a.low=a.loaded=false;
    }
    private static float bound(float n){return Math.max(-1,Math.min(1,n));}

    void update(Frame f,float[] d,float torso) {
        long t=f.timeNs;
        if(last>=0 && (t<=last || t-last>=150_000_000L))reset();
        float dt=last<0?0:(t-last)/1e9f;
        last=t;
        float ankle=Math.min(f.score(15),f.score(16));
        if(ankle<.5f)ground=false;
        else {
            float h=(d[39]+d[42])/2;
            if(airborne){
                if(Math.abs(footL-d[51])<.055f*torso && Math.abs(footR-d[54])<.055f*torso)
                    airborne=false;
            }else if(!ground) {
                if(Math.abs(f.drop)<.12f){footL=d[51];footR=d[54];hip=h;ground=true;}
            }else if(Math.min(footL-d[51],footR-d[54])>.075f*torso && hip-h>.085f*torso){
                sink.onAction(new Motion.Event(Action.JUMP,Hand.NONE,null,f.playerId,t,
                        Math.min(ankle,Math.min(f.score(11),f.score(12)))));
                ground=false;
                // Require landing at the old ankle level before accepting another takeoff.
                airborne=true;
            }else if(Math.abs(f.drop)<.1f && Math.abs(footL-d[51])<.04f*torso){
                footL=.97f*footL+.03f*d[51];footR=.97f*footR+.03f*d[54];hip=.97f*hip+.03f*h;
            }
        }
        for(int i=0;i<2;i++) {
            Arm a=arms[i];int w=32+i*3,e=w-6,s=e-6;
            float score=Math.min(d[w+2],Math.min(d[e+2],d[s+2]));
            if(score<.5f){a.valid=a.low=a.loaded=false;continue;}
            float x=d[w],y=d[w+1],height=(d[s+1]-y)/torso;
            float speed=a.valid && dt>0?(a.y-y)/torso/dt:0;
            if(height<-.82f){a.low=true;a.lift=t;a.loaded=false;}
            if(height>-.38f && height<.27f && d[e+1]>y && speed<1.3f){
                a.loaded=true;a.load=t;
            }
            boolean bowl=a.low && t-a.lift<850_000_000L && height>-.50f && height<.30f && speed>.72f;
            boolean shoot=a.loaded && t-a.load<1050_000_000L && height>.34f && y<d[e+1] && speed>.64f;
            if(a.valid && (bowl || shoot) && (release<0 || t-release>600_000_000L)){
                float direction=bound((d[s]-x)/torso*.82f+(a.x-x)/torso*.035f/dt);
                sink.onAction(new Motion.Event(shoot?Action.SHOT_RELEASE:Action.BOWL_RELEASE,
                    i==0?Hand.LEFT:Hand.RIGHT,null,f.playerId,t,score,f.x(9+i),f.y(9+i),
                    direction,Math.min(1,speed/5)));
                release=t;
                for(Arm other:arms)other.low=other.loaded=false;
            }
            a.valid=true;a.x=x;a.y=y;
        }
    }
}
