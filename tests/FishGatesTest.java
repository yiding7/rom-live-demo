package com.xeo;

import dev.romlive.motion.Motion;

public class FishGatesTest {
    static void check(boolean ok,String what) {
        if (!ok) throw new AssertionError(what);
    }
    public static void main(String[] args) {
        float[] filtered=new float[56];
        for (int i : new int[]{11,12,15,16}) filtered[i*3+7]=.8f;
        check(River.depth(new Motion.Frame(1,1,360,filtered,0,.3f))==.3f,"knees not needed");
        filtered[16*3+7]=0;
        check(Float.isNaN(River.depth(new Motion.Frame(1,2,360,filtered,0,.3f))),"stale ankle");
        River r=new River();
        long tick=100_000_000L;
        for(int i=0;i<8;i++)r.pose(i*tick,true,0,0);
        for(int i=10;i<20;i++)r.pose(i*tick,true,0,0);
        check(!r.joined,"no join across a gap");
        r.pose(20*tick,true,0,.21f);
        check(r.joined && r.open,"raise and open");
        r.pose(21*tick,false,0,.15f);
        check(r.open,"hysteresis");
        r.advance(4.3f);
        check(r.saved==3 && r.score()==5,"complete school");
        r.interrupt();
        r.advance(1);
        check(r.time==4.3f && r.joined && !r.open,"hold preserves seat only");
        r.pose(23*tick,false,-.7f,.26f);
        r.advance(.1f);
        check(r.lane==-1 && r.open && r.score()==5,"resume without double scoring");
        r.pose(24*tick,false,0,0);
        check(!r.open && r.lane==0,"release and return");
        r.advance(50);
        check(r.time==45 && r.score()==5,"time limit");
        River next=new River();
        check(!next.joined && next.time==0 && next.score()==0,"fresh turn");
        System.out.println("PASS Fish Gates visibility, join, school bonus, HOLD, turn and end");
    }
}
