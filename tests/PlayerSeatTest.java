package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.State.*;

public final class PlayerSeatTest {
    private static void raised(PlayerSeat seat,int id,long ms,boolean visible){
        float[] pose=new float[56];
        pose[24]=280;pose[25]=1;
        pose[36]=260;pose[37]=visible?1:0;
        seat.confirm(new Motion.Frame(id,ms*1_000_000L,360,pose));
    }
    public static void main(String[] args){
        PlayerSeat seat=new PlayerSeat();
        seat.tracking(READY,1);seat.tracking(HOLD,1);seat.tracking(READY,1);
        if(seat.returning || seat.owner!=1)throw new AssertionError("brief HOLD");
        seat.lost(1);seat.tracking(SEARCH,1);seat.tracking(READY,2);
        if(!seat.returning || seat.owner!=2)throw new AssertionError("new ID needs confirmation");
        for(int i=0;i<1200;i+=50)raised(seat,1,i,true);
        if(seat.progress()!=0)throw new AssertionError("old player");
        for(int i=1200;i<2100;i+=50)raised(seat,2,i,true);
        raised(seat,2,2100,false);
        if(seat.progress()!=0)throw new AssertionError("missing wrist");
        for(int i=2150;i<3000;i+=50)raised(seat,2,i,true);
        raised(seat,2,3100,true);
        if(seat.progress()!=0)throw new AssertionError("stale frame");
        for(int i=3150;i<4000;i+=50)raised(seat,2,i,true);
        seat.tracking(HOLD,2);seat.tracking(READY,2);
        for(int i=4000;i<5000;i+=50)raised(seat,2,i,true);
        if(!seat.returning)throw new AssertionError("early resume");
        raised(seat,2,5000,true);
        if(seat.returning)throw new AssertionError("confirm");
        seat.clear();
        if(seat.owner!=0 || seat.returning || seat.progress()!=0)throw new AssertionError("handoff");
        System.out.println("PASS turn ownership, interrupted and complete return gesture, handoff");
    }
}
