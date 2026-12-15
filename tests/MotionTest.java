package dev.romlive.debug;

import java.util.ArrayList;
import java.util.List;
import dev.romlive.motion.Motion;
import static dev.romlive.debug.PlayerTrackerTest.*;
import static dev.romlive.motion.Motion.Action.*;

public final class MotionTest {
    private final List<Motion.Event> actions=new ArrayList<>();
    private final MotionProcessor m=new MotionProcessor(actions::add);
    private long now;
    private final int step;
    MotionTest(int step) {this.step=step;}
    void pose(float[] p,int ms) {
        for(int n=0;n<ms;n+=step) m.update(p,360,now+=step*MS);
    }
    void expect(Motion.Action expected) {
        check(actions.size()==1 && actions.get(0).action==expected,"Expected "+expected+", got "+
                (actions.isEmpty()?"nothing":actions.get(0).action+" x"+actions.size()));
        Motion.Event e=actions.remove(0);
        check(e.playerId==1 && e.timeNs<=now && e.confidence>=.5f,"event metadata");
    }
    void exercise() {
        float[] stand=person(320),left=stand.clone(),right=stand.clone();
        left[33]=right[36]=168;
        pose(left,900);
        check(actions.isEmpty(),"before calibration");
        pose(stand,1500);
        check(m.frame!=null && m.frame.headTurn==0 && m.frame.eyeTiltDegrees==0,"neutral head");
        float[] turn=stand.clone();
        turn[5]+=6;
        pose(turn,200);
        check(m.frame.headTurn>.5f,"left head");
        turn[10]=0;
        pose(turn,80);
        check(Float.isNaN(m.frame.headTurn),"missing eye");
        pose(left,100); pose(stand,300);
        check(actions.isEmpty(),"too short");
        pose(left,1000);
        check(actions.get(0).hand==Motion.Hand.LEFT,"left arm");
        expect(HAND_RAISE);
        pose(EMPTY,step);
        pose(left,500);
        check(actions.isEmpty(),"held hand cannot retrigger after a short dropout");
        pose(stand,300); pose(right,800);
        check(actions.get(0).hand==Motion.Hand.RIGHT,"right arm");
        expect(HAND_RAISE);
        pose(stand,300);
        float[] lean=stand.clone();
        lean[38]+=39; lean[41]+=39;
        pose(lean,400); pose(stand,300);
        check(actions.isEmpty(),"lean without shoulders");
        for(int sign:new int[]{1,-1}) {
            for(int x=5;x<=50;x+=5) pose(person(320+x*sign),step);
            pose(person(320+sign*50),600);
            expect(sign>0?MOVE_LEFT:MOVE_RIGHT);
            for(int x=45;x>=0;x-=5) pose(person(320+x*sign),step);
            pose(stand,300);
        }
        float[] crouch=stand.clone();
        for(int j=0;j<13;j++) crouch[6+3*j]+=36;
        crouch[44]+=44; crouch[47]-=44;
        float[] missing=crouch.clone(); missing[52]=0;
        pose(missing,400);
        check(actions.isEmpty(),"missing ankle");
        pose(crouch,700);
        expect(SQUAT);
        pose(stand,300);
        m.targets(new Motion.Target("test",430f/640,167f/360,.05f));
        float[] through=stand.clone();
        through[32]=480;
        pose(stand,100); pose(through,100);
        check("test".equals(actions.get(0).targetId),"target");
        expect(HAND_TOUCH);
        float[] invalid=stand.clone(); invalid[34]=0;
        pose(invalid,step); pose(stand,100);
        check(actions.isEmpty(),"do not bridge a missing wrist");
        now+=100*MS;
        pose(through,step);
        check(actions.isEmpty(),"do not bridge 100 ms");
        pose(EMPTY,step);
        check(m.frame==null && m.tracker.state==PlayerTracker.State.HOLD,"no stale control");
        pose(stand,300);
        check(actions.isEmpty(),"no touch on recovery");
        m.enable(false); pose(left,800);
        check(actions.isEmpty(),"disabled");
        m.reset();
        check(m.frame==null,"reset");
    }
    public static void main(String[] args) {
        for(int dt:new int[]{16,22,33,50}) new MotionTest(dt).exercise();
        System.out.println("PASS: 5 actions, hold/rearm, visibility, gaps, disabled, head validity at 4 frame rates");
    }
}
