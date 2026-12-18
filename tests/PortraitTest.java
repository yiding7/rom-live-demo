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
        upperBody(observer,rgb);
        int[] detail=new int[128*128];
        detail[0]=0xff123456;
        detail[129]=0xff654321;
        Motion.Portrait hd=new Motion.Portrait(.5f,.5f,detail);
        check(hd.pixelWidth==128 && hd.pixelHeight==128,"native head crop");
        hd.copyArgb(dst);
        check(dst[0]==detail[129],"compiled 64x64 client");
        int[] out=new int[detail.length];
        hd.copyDetailArgb(out);
        check(java.util.Arrays.equals(out,detail),"head detail");
        Motion.UpperBody body=new Motion.UpperBody(.5f,.5f,new int[384*288]);
        check(body.pixelWidth==384 && body.pixelHeight==288,"native body crop");
        body.copyArgb(new int[192*144]);
        body.copyDetailArgb(new int[384*288]);
        System.out.println("PASS detail crops and fixed-size legacy clients");
    }

    private static void upperBody(PortraitTest observer,ByteBuffer rgb){
        check(new Motion.Options(false,true,true,true).playerView==Motion.PlayerView.HEAD,"legacy head option");
        check(new Motion.Options(false,true,true).playerView==Motion.PlayerView.OFF,"no pixels by default");
        MotionProcessor m=new MotionProcessor(observer);
        m.playerView=Motion.PlayerView.UPPER_BODY;
        float[] a=person(320),b=person(540);
        for(int t=0;t<=1500;t+=50)m.update(pair(b,a),360,t*MS,rgb);
        Motion.UpperBody body=m.frame.upperBody;
        check(body!=null && body.x==.5f && m.frame.portrait==null,"only upper body, matched player");
        int[] dst=new int[Motion.UpperBody.WIDTH*Motion.UpperBody.HEIGHT];
        body.copyArgb(dst);
        check(dst[0]==0xfffff08c && dst[dst.length-1]==0xff00008c,"upright 4:3 RGB without padding");
        // An arm over the eyes must be visible in the NEW crop, even without head landmarks.
        float[] raised=person(320);
        for(int i=0;i<5;i++)raised[7+3*i]=0;
        raised[32]=320;raised[33]=154;
        raised[35]=484;raised[36]=240;
        for(int y=235;y<=245;y++)for(int x=479;x<=489;x++)rgb.put(3*(640*y+x)+1,(byte)201);
        m.update(pair(raised,b),360,1550*MS,rgb);
        check(m.frame.upperBody!=null && m.frame.upperBody!=body && m.frame.timeNs==1550*MS,"no freeze on hidden eyes");
        m.frame.upperBody.copyArgb(dst);
        check(java.util.Arrays.stream(dst).anyMatch(c->c==0xff00c98c),"extended hand included");
        check(java.util.Arrays.stream(dst).allMatch(c->(c&255)==140),"no black padding");
        m.update(pair(a,person(408)),360,1600*MS,rgb);
        check(m.frame!=null && m.frame.upperBody==null,"no second head");
        m.update(a,360,1650*MS);
        check(m.frame.upperBody==null,"no stale pixels");
        m.update(EMPTY,360,1700*MS,rgb);
        check(m.frame==null,"no HOLD frame");
        m.update(a,360,1750*MS,rgb);
        check(m.frame.upperBody!=null && m.frame.upperBody.y==body.y,"reset framing after HOLD");
        m.playerView=Motion.PlayerView.OFF;
        m.update(a,360,1800*MS,rgb);
        check(m.frame.portrait==null && m.frame.upperBody==null,"disabled");
        m.reset();
        System.out.println("PASS upper body, extended wrist, hidden eyes, overlap, HOLD, old options and image opt-out");
    }
}
