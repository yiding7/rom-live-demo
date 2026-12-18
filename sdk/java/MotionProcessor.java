package dev.romlive.debug;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.*;

/** Shared dispatch for the debug app and the camera SDK. No Android or drawing dependencies. */
final class MotionProcessor {
    private static final long MS=1_000_000L;
    final PlayerTracker tracker;
    private final Listener listener;
    private final java.util.ArrayDeque<Motion.Event> pending=new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<Runnable> changes=new java.util.ArrayDeque<>();
    private final Gate[] hands={new Gate(),new Gate()};
    private final Gate squat=new Gate(), move=new Gate();
    private Target[] targets={};
    private boolean[][] armed=new boolean[2][0];
    private final float[] lastX=new float[2],lastY=new float[2],lastScore=new float[2];
    private final long[] lastTime={-1,-1};
    private long last=-1;
    private int direction;
    private boolean enabled=true,resetting;
    Frame frame;
    boolean areaEnabled,sportsEnabled;
    PlayerView playerView=PlayerView.HEAD; // Original preview adapter passes pixels only for head crops.
    private final UpperBodyCrop upperBody=new UpperBodyCrop();
    private HandContact area;
    private final SportSignals sports=new SportSignals(pending::add);

    MotionProcessor(Listener listener) {
        this.listener=listener;
        tracker=new PlayerTracker((state,id,reason)->{
            if(state!=PlayerTracker.State.READY) interrupt(state==PlayerTracker.State.HOLD);
            if(state==PlayerTracker.State.SEARCH && id!=0 && !resetting)
                changes.add(()->listener.onPlayerLost(id));
            changes.add(()->listener.onTracking(State.valueOf(state.name()),id,reason));
        });
    }
    void targets(Target... values) {
        for(int i=0;i<values.length;i++) {
            if(values[i]==null) throw new IllegalArgumentException("Null target");
            for(int j=0;j<i;j++) if(values[j].id.equals(values[i].id))
                throw new IllegalArgumentException("Duplicate target ID");
        }
        targets=values.clone();
        area=areaEnabled?new HandContact(pending::add,values):null;
        armed=new boolean[2][values.length];
        lastTime[0]=lastTime[1]=-1;
    }
    void enable(boolean on) {
        enabled=on;
        interrupt(false);
    }
    void reset() {
        changes.clear();
        resetting=true;
        tracker.reset();
        resetting=false;
        last=-1;
        interrupt(false);
        notifyChanges();
    }
    void expire(long now) { tracker.expire(now); notifyChanges(); }
    private void notifyChanges() {
        while(!changes.isEmpty()) changes.remove().run();
    }

    private void interrupt(boolean keepLatch) {
        upperBody.reset();
        frame=null;
        pending.clear();
        sports.reset();
        if(area!=null)area.reset();
        // A short loss must break hold times without scoring an already held action twice.
        squat.since=move.since=-1;
        if(!keepLatch) squat.latched=move.latched=false;
        for(int i=0;i<2;i++) {
            hands[i].since=-1;
            if(!keepLatch) hands[i].latched=false;
            breakPath(i);
        }
    }
    private void breakPath(int i) {
        lastTime[i]=-1;
        java.util.Arrays.fill(armed[i],false);
    }
    private static final class Gate {
        long since=-1;
        boolean latched;
        void clear() { since=-1; latched=false; }
        boolean trigger(boolean active,boolean neutral,long now,long holdMs) {
            if(neutral) clear();
            if(!active || latched) { since=-1; return false; }
            if(since<0) since=now;
            if(now-since<holdMs*MS) return false;
            latched=true;
            return true;
        }
    }

    void update(float[] data,int rows,long now) {
        update(data,rows,now,null);
    }
    void update(float[] data,int rows,long now,java.nio.ByteBuffer pixels) {
        update(data,rows,now,pixels,null);
    }
    void update(float[] data,int rows,long now,java.nio.ByteBuffer pixels,DisplayFrame display) {
        if(now<=last) return;
        last=now;
        tracker.update(data,rows,now);
        notifyChanges();
        if(tracker.state!=PlayerTracker.State.READY) return;
        float[] d=tracker.filtered;
        PlayerTracker.Baseline b=tracker.baseline;
        frame=new Frame(tracker.id,now,rows,d,(b.center-(d[38]+d[41])/2)/b.width,
                (b.hipHeight-(d[51]+d[54]-d[39]-d[42])/2)/b.torso,
                pixels!=null && playerView==PlayerView.HEAD?HeadCrop.sample(pixels,data,tracker.offset,rows,display):null,
                pixels!=null && playerView==PlayerView.UPPER_BODY?
                        upperBody.sample(pixels,data,tracker,rows,now,display):null);
        listener.onFrame(frame);
        if(!enabled || frame==null) return;
        if(area!=null)area.update(frame,rows,b.torso);
        if(sportsEnabled)sports.update(frame,d,b.torso);
        detect(d,rows,now);
        // Games can replace the targets or close the camera from an action callback.
        while(!pending.isEmpty()) listener.onAction(pending.remove());
    }
    private void detect(float[] d,int rows,long now) {
        PlayerTracker.Baseline b=tracker.baseline;
        for(int i=0;i<2;i++) {
            int wrist=5+3*(9+i), shoulder=5+3*(5+i);
            float score=Math.min(d[wrist+2],d[shoulder+2]);
            if(score<.5f) {
                hands[i].since=-1;
                breakPath(i);
                continue;
            }
            Hand hand=i==0?Hand.LEFT:Hand.RIGHT;
            float height=d[shoulder+1]-d[wrist+1];
            if(hands[i].trigger(height>=.25f*b.torso,height<=0,now,250))
                emit(Action.HAND_RAISE,hand,null,now,score);
            if(area==null)touch(i,hand,d[wrist],d[wrist+1],d[wrist+2],rows,now);
        }
        float hx=(d[38]+d[41])*.5f, sx=(d[20]+d[23])*.5f;
        float shift=(hx-b.center)/b.width;
        float shoulders=(sx-b.center)/b.width;
        int sign=shift>0?1:-1;
        if(sign!=direction) move.since=-1;
        direction=sign;
        float core=Math.min(Math.min(d[22],d[25]),Math.min(d[40],d[43]));
        if(move.trigger(Math.abs(shift)>=.6f && sign*shoulders>=.4f,
                Math.abs(shift)<.25f && Math.abs(shoulders)<.35f,now,100))
            emit(sign>0?Action.MOVE_LEFT:Action.MOVE_RIGHT,Hand.NONE,null,now,core);

        float legs=core;
        for(int j=13;j<=16;j++) legs=Math.min(legs,d[7+3*j]);
        if(legs<.5f) { squat.since=-1; return; }
        float drop=(b.hipHeight-((d[51]+d[54]-d[39]-d[42])*.5f))/b.torso;
        float bend=b.knee-Math.max(PlayerTracker.knee(d,38),PlayerTracker.knee(d,41));
        if(squat.trigger(drop>=.25f && bend>=25,drop<.12f,now,120))
            emit(Action.SQUAT,Hand.NONE,null,now,legs);
    }
    private void touch(int i,Hand hand,float x,float y,float score,int rows,long now) {
        if(lastTime[i]<0 || now-lastTime[i]>=100*MS) breakPath(i);
        for(int j=0;j<targets.length;j++) {
            Target target=targets[j];
            float cx=640*target.x,cy=(640-rows)/2+target.y*rows,r=target.radius*rows;
            if(armed[i][j] && lastTime[i]>=0) {
                float dx=x-lastX[i],dy=y-lastY[i];
                float t=((cx-lastX[i])*dx+(cy-lastY[i])*dy)/Math.max(.0001f,dx*dx+dy*dy);
                t=Math.max(0,Math.min(1,t));
                if(Math.hypot(lastX[i]+dx*t-cx,lastY[i]+dy*t-cy)<=r) {
                    emit(Action.HAND_TOUCH,hand,target.id,now,Math.min(score,lastScore[i]));
                    armed[i][j]=false;
                }
            }
            if(Math.hypot(x-cx,y-cy)>1.30f*r) armed[i][j]=true;
        }
        lastX[i]=x; lastY[i]=y; lastTime[i]=now; lastScore[i]=score;
    }
    private void emit(Action action,Hand hand,String target,long now,float score) {
        pending.add(new Motion.Event(action,hand,target,tracker.id,now,score));
    }
}
