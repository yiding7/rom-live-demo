package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.nio.ByteBuffer;
import static dev.romlive.debug.PlayerTrackerTest.*;

public final class PortraitTest implements Motion.Listener {
    private int lost,owner,frames;
    private Motion.Frame last;
    public void onAction(Motion.Event e){}
    public void onFrame(Motion.Frame f){last=f;frames++;}
    public void onPlayerLost(int id){lost++;owner=id;}

    public static void main(String[] args){
        check(!new Motion.Options(true,true,true).portrait,"opt in only");
        PortraitTest observer=new PortraitTest();
        MotionProcessor m=new MotionProcessor(observer);
        ByteBuffer rgb=ByteBuffer.allocateDirect(640*640*3);
        for(int y=140;y<500;y++)for(int x=0;x<640;x++){
            int i=3*(640*y+x);
            rgb.put(i,(byte)(x<320?255:0)).put(i+1,(byte)(y<178?240:0)).put(i+2,(byte)140);
        }
        float[] a=person(320),b=person(460);
        for(int t=0;t<=1500;t+=50)m.update(pair(b,a),360,t*MS,rgb);
        check(observer.frames==1 && observer.last.playerId==1 && observer.last.timeNs==1500*MS,"ready only");
        Motion.Portrait head=observer.last.portrait;
        check(head!=null && head.x==.5f && Math.abs(head.y-.106f)<.001,"upright crop, remove letterbox");
        int[] dst=new int[64*64];
        head.copyArgb(dst);
        check(dst[0]==0xfffff08c && dst[4095]==0xff00008c,"unmirrored ARGB");
        m.update(pair(a,b),360,1550*MS,rgb);
        check(observer.last.portrait.x==head.x,"order independent");
        m.update(a,360,1600*MS);
        check(observer.last.portrait==null,"no pixels, no old crop");
        check(HeadCrop.sample(rgb,pair(a,person(338)),0,360)==null,"overlapping heads");
        check(HeadCrop.sample(rgb,person(15),0,360)==null,"edge");
        float[] hidden=person(320);hidden[10]=0;
        m.update(hidden,360,1650*MS,rgb);
        check(observer.last.portrait==null,"missing eye");
        m.update(EMPTY,360,1700*MS,rgb);
        check(m.frame==null && observer.lost==0,"hold");
        m.update(a,360,1750*MS,rgb);
        check(m.frame.playerId==1 && m.frame.portrait!=null,"brief recovery");
        m.expire(2550*MS);m.expire(2600*MS);
        check(observer.lost==1 && observer.owner==1 && m.frame==null,"one timeout");
        for(int t=2650;t<=4150;t+=50)m.update(a,360,t*MS,rgb);
        check(m.frame.playerId==2,"reacquisition");
        m.reset();
        check(observer.lost==1 && m.frame==null,"intentional reset");
        System.out.println("PASS same-frame head crop, ambiguity, HOLD, timeout, re-entry and reset");
    }
}
