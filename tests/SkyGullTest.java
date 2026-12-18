package com.xeo;

import dev.romlive.motion.Motion;

public final class SkyGullTest {
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError(what);
    }
    // Only shoulders and wrists are visible. Test that no full-body gate is imposed.
    private static Motion.Frame pose(int ms,boolean up,boolean both){
        float[] data=new float[56];
        for(int joint:new int[]{5,6,9,10}){
            if(joint==9 && !both)continue;
            data[6+joint*3]=joint<=6?250:up?220:360;
            data[7+joint*3]=.9f;
        }
        return new Motion.Frame(1,ms*1_000_000L,360,data);
    }
    public static void main(String[] args){
        Flight f=new Flight();
        f.owner=1;
        for(int ms=0;ms<700;ms+=50)f.sample(pose(ms,true,false),true);
        // The first frame after a gap seeds tracking and must not count toward the hold.
        f.sample(pose(800,true,false),true);
        check(f.raised<0,"gap baseline");
        for(int ms=850;ms<1850;ms+=50)f.sample(pose(ms,true,false),true);
        check(!f.joined,"hold interrupted");
        f.sample(pose(1850,true,false),true);
        check(f.joined && !f.flying,"one second join, no automatic flap");
        f.sample(pose(1900,true,true),true);
        f.sample(pose(1950,false,false),true);
        check(!f.sample(pose(2000,false,true),true),"lost wrist cancels stroke");
        f.sample(pose(2050,true,true),true);
        check(f.sample(pose(2100,false,true),true) && f.velocity<0,"downstroke");
        check(!f.sample(pose(2150,false,true),true),"no duplicate");
        f.sample(pose(2200,true,true),true);
        check(!f.sample(pose(2250,false,true),true),"cooldown");
        f.sample(pose(2400,true,true),true);
        f.recover(1,false);
        f.tick(1,false);
        check(f.joined && !f.armed && f.clock==0 && !f.sample(pose(2500,false,true),true),"HOLD and recovery");
        f.recover(2,true);
        check(f.owner==2 && f.joined && !f.armed,"confirmed change of player");
        f.gates[0].x=78.1f;
        f.tick(.02f,true);
        f.tick(.02f,true);
        check(f.score==1 && f.gates[0].passed,"each gate scores once");
        f.gates[1].x=120;
        f.gates[1].center=50;
        f.tick(.01f,true);
        check(f.ended && f.score==1,"collision");
        Flight retry=new Flight();
        check(!retry.joined && !retry.flying && retry.score==0,"replay reset");
        retry.flying=true;
        retry.tick(2,true);
        check(retry.ended && retry.score==0,"fall");
        System.out.println("PASS Sky Gull join, flaps, cooldown, recovery, gates, collision and replay");
    }
}
