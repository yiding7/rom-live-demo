package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.util.Arrays;

/** Debug-only hand proxy. Coordinates are unpadded, upright 640 x rows pixels. */
final class HandContact {
    static final class Hand {
        float x,y,endX,endY,radius,score;
        private long time=-1;
        private final boolean[] armed;
        Hand(int count) { armed=new boolean[count]; }
        boolean visible() { return time>=0; }
        void clear() {
            time=-1;
            Arrays.fill(armed,false);
        }
    }

    final Hand[] hands;
    final Motion.Target[] targets;
    private final Motion.Listener listener;
    private int player,rows;

    HandContact(Motion.Listener listener,Motion.Target... targets) {
        this.listener=listener;
        this.targets=targets.clone();
        hands=new Hand[]{new Hand(targets.length),new Hand(targets.length)};
    }
    void reset() {
        for(Hand h:hands) h.clear();
    }
    private static double distance(float x,float y,float u,float v,float cx,float cy) {
        float dx=u-x,dy=v-y;
        float t=((cx-x)*dx+(cy-y)*dy)/Math.max(.0001f,dx*dx+dy*dy);
        t=Math.max(0,Math.min(t,1));
        return Math.hypot(x+t*dx-cx,y+t*dy-cy);
    }

    // Called only for READY frames. Keep a separate latch per hand and target.
    void update(Motion.Frame frame,int height,float torso) {
        if(frame.playerId!=player || rows!=height) reset();
        rows=height;
        player=frame.playerId;
        for(int i=0;i<2;i++) {
            Hand h=hands[i];
            int wrist=9+i,elbow=7+i;
            if(frame.score(wrist)<.5f) { h.clear(); continue; }
            if(h.visible() && (frame.timeNs<=h.time || frame.timeNs-h.time>=100_000_000L))
                h.clear();
            float x=frame.x(wrist)*640,y=frame.y(wrist)*rows;
            float u=x,v=y,score=frame.score(wrist);
            float radius=.075f*torso;
            if(frame.score(elbow)>=.5f) {
                float dx=x-frame.x(elbow)*640,dy=y-frame.y(elbow)*rows;
                float length=(float)Math.hypot(dx,dy);
                // Foreshortened forearms give shorter reach. Cap outlying elbow estimates.
                float reach=Math.min(.55f,.28f*torso/Math.max(1,length));
                u+=reach*dx;
                v+=reach*dy;
                score=Math.min(score,frame.score(elbow));
            }
            for(int j=0;j<targets.length;j++) {
                Motion.Target target=targets[j];
                float cx=640*target.x,cy=rows*target.y,r=target.radius*rows;
                double gap=distance(x,y,u,v,cx,cy)-radius;
                if(h.armed[j] && h.visible()) {
                    // Cover the current capsule and both ends of a fast swipe.
                    boolean hit=gap<=r || distance(h.x,h.y,x,y,cx,cy)<=r+radius ||
                            distance(h.endX,h.endY,u,v,cx,cy)<=r+radius;
                    if(hit) {
                        h.armed[j]=false;
                        listener.onAction(new Motion.Event(Motion.Action.HAND_TOUCH,
                                i==0?Motion.Hand.LEFT:Motion.Hand.RIGHT,target.id,player,
                                frame.timeNs,Math.min(h.score,score)));
                    }
                }
                if(gap>1.3f*r) h.armed[j]=true;
            }
            h.x=x; h.y=y; h.endX=u; h.endY=v;
            h.radius=radius; h.time=frame.timeNs; h.score=score;
        }
    }
}
