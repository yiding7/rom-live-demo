package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.util.ArrayList;

public final class InteractionTest {
    private static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
    }
    private static Motion.Frame frame(int id,int ms,float wrist,float elbow,float score,int rows) {
        float[] d=PlayerTrackerTest.person(320);
        d[26]=elbow;
        d[32]=wrist;
        d[27]=d[33]=(640-rows)/2+.38f*rows;
        d[34]=score;
        return new Motion.Frame(id,ms*1_000_000L,rows,d);
    }
    private static void contact(int rows) {
        ArrayList<Motion.Event> events=new ArrayList<>();
        HandContact c=new HandContact(events::add,new Motion.Target("A",.68f,.38f,.075f));
        c.update(frame(1,0,340,300,1,rows),rows,90);
        c.update(frame(1,20,392,435,1,rows),rows,90);
        check(events.isEmpty(),"arm pointing away");
        c.update(frame(1,40,392,350,1,rows),rows,90);
        check(events.size()==1 && events.get(0).hand==Motion.Hand.LEFT,"hand reaches, wrist outside");
        c.update(frame(1,60,435,395,1,rows),rows,90);
        c.update(frame(1,80,392,350,1,rows),rows,90);
        check(events.size()==1,"no second event on wrist entry");
        c.update(frame(1,100,340,300,1,rows),rows,90);
        c.update(frame(1,120,515,470,1,rows),rows,90);
        check(events.size()==2,"fast sweep");
        c.update(frame(1,140,420,399,.2f,rows),rows,90);
        check(!c.hands[0].visible(),"invalid wrist");
        c.update(frame(1,160,340,300,1,rows),rows,90);
        c.update(frame(1,260,515,470,1,rows),rows,90);
        c.update(frame(2,280,340,300,1,rows),rows,90);
        check(events.size()==2,"no bridging after missing, timeout or player change");
        c.reset();
        c.update(frame(2,300,435,400,1,rows),rows,90);
        check(events.size()==2,"no spontaneous hit on reset");
    }
    private static void assist() {
        float[] d=PlayerTrackerTest.person(320);
        d[14]=340; d[17]=300;
        PitchAssist p=new PitchAssist();
        float base=PitchAssist.angle(d,360);
        d[6]-=14;
        float up=PitchAssist.angle(d,360);
        check(Math.abs(up-30)<.01 && base==0,"up vs neutral");
        check(Float.isNaN(p.estimate(0,up)),"needs a face reference");
        p.observe(1,base,2,0);
        check(Math.abs(p.estimate(2,up)-32)<.01,"relative pitch");
        check(Float.isNaN(p.estimate(2,base)),"neutral cannot trigger");
        check(Float.isNaN(p.estimate(2_000_000_002L,up)),"reference expires");
        d[5]+=20;
        check(Float.isNaN(PitchAssist.angle(d,360)),"side pose");
        d[5]-=20;
        d[16]=.1f;
        check(Float.isNaN(PitchAssist.angle(d,360)),"missing ear");
        p.clear();
        check(Float.isNaN(p.estimate(3,up)),"reset");
    }
    public static void main(String[] args) {
        contact(360);
        contact(400);
        assist();
        System.out.println("PASS hand area, sweep, rearm, stale frames, pitch fallback and rejection");
    }
}
