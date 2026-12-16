package dev.romlive.debug;

import dev.romlive.motion.Motion;
import static dev.romlive.debug.PlayerTrackerTest.*;

public final class RecoveryStatsTest {
    public static void main(String[] args){
        RecoveryStats stats=new RecoveryStats();
        MotionProcessor motion=new MotionProcessor(new Motion.Listener(){
            public void onTracking(Motion.State state,int id,String why){stats.tracking(state,id);}
            public void onPlayerLost(int id){stats.lost(id);}
            public void onFrame(Motion.Frame f){stats.frame(f);}
            public void onAction(Motion.Event e){}
        });
        float[] pose=person(320);
        for(int t=0;t<=1600;t+=50)motion.update(pose,360,t*MS);
        check(stats.allow(1,1600*MS,"first"),"initial input");
        motion.expire(1750*MS);
        check(stats.from==1600*MS && !stats.allow(1,1750*MS,"hold"),"HOLD");
        motion.update(pose,360,2100*MS);
        check(!stats.allow(1,2100*MS,"boundary") && stats.blocked==2,"re-entry gate");
        motion.update(pose,360,2150*MS);
        check(stats.allow(1,2150*MS,"next") && stats.mean().equals("500 ms"),"resume");
        motion.expire(2950*MS);
        check(stats.timeouts==1 && stats.rate().equals("50%"),"timeout");
        for(int t=3000;t<=4600;t+=50)motion.update(pose,360,t*MS);
        check(stats.switches==1 && stats.turn.confirm(),"replacement");
        motion.update(pose,360,4650*MS);
        check(!stats.allow(2,4650*MS,"manual"),"manual confirmation");
        stats.disconnect();motion.reset();
        check(stats.completed()==2 && stats.from<0,"restart");
        stats.clear();
        check(stats.completed()==0 && stats.rate().equals("—") && stats.mean().equals("—"),"clear");
        System.out.println("PASS debug recovery rates, times, lock change, first frame and action gates");
    }
}
