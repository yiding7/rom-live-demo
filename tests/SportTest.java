package dev.romlive.debug;
import dev.romlive.motion.Motion;
import java.util.*;
import static dev.romlive.debug.PlayerTrackerTest.*;

public class SportTest {
    private final List<Motion.Event> events=new ArrayList<>();
    private final SportSignals detector=new SportSignals(events::add);
    private long now;
    private void sample(int wrist,int height,int dt) {
        float[] d=person(320);
        d[33]=wrist;
        for(int i=6;i<d.length;i+=3)d[i]-=height;
        detector.update(new Motion.Frame(1,now+=dt*MS,360,d,0,0),d,92);
    }
    private void expect(Motion.Action action){
        check(events.size()==1 && events.get(0).action==action,"expected "+action+" got "+events.size());
        if(action==Motion.Action.BOWL_RELEASE || action==Motion.Action.SHOT_RELEASE)check(events.get(0).strength>0,"strength");
        events.clear();
    }
    private void exercise(){
        for(int i=0;i<15;i++) sample(307,0,30);
        sample(307,14,40);sample(307,18,30);sample(307,0,30);sample(307,0,20);
        expect(Motion.Action.JUMP);
        sample(307,16,40);sample(307,0,20);
        expect(Motion.Action.JUMP);
        sample(275,0,50);sample(244,0,50);sample(213,0,50);
        expect(Motion.Action.BOWL_RELEASE);
        sample(180,0,180);
        sample(207,0,50);sample(199,0,50);sample(166,0,50);sample(151,0,50);
        expect(Motion.Action.SHOT_RELEASE);
        sample(202,0,50);sample(155,0,200);
        check(events.isEmpty(),"gap must reset");
        MotionProcessor processor=new MotionProcessor(events::add);
        processor.areaEnabled=true;
        processor.targets(new Motion.Target("A",.68f,.38f,.075f));
        float[] d=person(320);
        for(int i=0;i<90;i++)processor.update(d,360,now+=20*MS);
        d[32]=392;d[33]=277;
        for(int i=0;i<8;i++)processor.update(d,360,now+=20*MS);
        expect(Motion.Action.HAND_TOUCH);
    }
    public static void main(String[] args){
        new SportTest().exercise();
        System.out.println("PASS 0.2 jump, landing, bowl, shot, gaps, opt-in hand area");
    }
}
