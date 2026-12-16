package dev.romlive.motion;

import static dev.romlive.motion.Motion.State.*;
import static dev.romlive.motion.PlayerRecovery.Step.*;

public final class PlayerRecoveryTest {
    private static final PlayerRecovery seat=new PlayerRecovery();
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    private static PlayerRecovery.Step frame(int id,long ms,boolean raised){
        float[] pose=new float[56];
        pose[24]=280;pose[25]=1;pose[36]=260;pose[37]=raised?1:0;
        return seat.onFrame(new Motion.Frame(id,ms*1_000_000L,360,pose));
    }
    private static boolean hit(int id,long ms){
        return seat.allows(new Motion.Event(Motion.Action.HAND_RAISE,Motion.Hand.RIGHT,null,id,ms*1_000_000L,1));
    }
    public static void main(String[] args){
        for(int gap:new int[]{50,149,150,350,799,800,801}){
            seat.reset();
            seat.onTracking(CALIBRATING,1);
            check(frame(1,1,false)==BLOCKED,"calibration");
            seat.onTracking(READY,1);
            check(frame(1,10,false)==ACTIVE && hit(1,10),"fresh turn");
            seat.onTracking(HOLD,1);
            check(!seat.active() && !hit(1,11) && frame(1,11,true)==BLOCKED,"pause");
            seat.onTracking(READY,1);
            check(!seat.active() && !hit(1,12),"wait for baseline");
            check(frame(1,10+gap,false)==(gap<800?RESUMED:BLOCKED),"gap "+gap);
            check(!hit(1,10+gap) && seat.needsConfirmation()==(gap>=800),"no score");
            if(gap>=800)continue;
            check(frame(1,10+gap,true)==BLOCKED && frame(1,9+gap,true)==BLOCKED,"stale");
            check(frame(1,60+gap,true)==ACTIVE && hit(1,60+gap),"fresh action");
        }
        seat.reset();seat.onTracking(READY,1);
        frame(1,0,false);
        check(frame(1,149,false)==ACTIVE && frame(1,299,false)==RESUMED,"silent gap");
        seat.onPlayerLost(2);
        check(seat.active(),"stale loss");
        seat.onPlayerLost(1);seat.onTracking(SEARCH,1);
        check(!seat.confirm() && !seat.active(),"no lock");
        seat.onTracking(READY,2);
        check(frame(1,1100,true)==BLOCKED && !hit(1,1100),"old owner");
        for(int i=1200;i<2100;i+=50)frame(2,i,true);
        frame(2,2100,false);
        check(seat.progress()==0,"missing wrist");
        for(int i=2150;i<3000;i+=50)frame(2,i,true);
        frame(2,3100,true);
        check(seat.progress()==0,"stale frame");
        for(int i=3150;i<4000;i+=50)frame(2,i,true);
        seat.onTracking(HOLD,2);seat.onTracking(READY,2);
        for(int i=4000;i<5000;i+=50)check(frame(2,i,true)==BLOCKED,"early return");
        check(frame(2,5000,true)==CONFIRMED && !hit(2,5000),"confirmation");
        check(frame(2,5050,true)==ACTIVE && hit(2,5050),"return");
        seat.onTracking(READY,3);
        check(!seat.active() && seat.confirm() && !seat.confirm(),"manual handoff");
        check(frame(3,5100,false)==CONFIRMED && !hit(3,5100),"manual baseline");
        seat.suspend();seat.suspend();seat.onTracking(READY,3);
        check(seat.needsConfirmation(),"pause with same ID");
        seat.reset();
        check(seat.playerId()==0 && !seat.needsConfirmation() && seat.progress()==0,"new round");
        System.out.println("PASS PlayerRecovery HOLD, 149/150/799/800 ms, replacement, confirmation and actions");
    }
}
