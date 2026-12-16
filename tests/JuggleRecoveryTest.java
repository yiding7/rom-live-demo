package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.State.*;

/** Compile against either the pinned upstream Performer or the board edition. */
public final class JuggleRecoveryTest {
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    private static Motion.Frame frame(int id,int ms){
        float[] raw=new float[56];
        for(int j:new int[]{5,6,9,10,11,12}){
            raw[5+3*j]=(j%2==0?280:360);
            raw[6+3*j]=j>10?390:j>6?265:290;
            raw[7+3*j]=1;
        }
        return new Motion.Frame(id,ms*1_000_000L,360,raw);
    }
    static Performer joined(boolean circus){
        Performer p=new Performer(circus,false);
        p.tracking(READY,1);
        for(int t=0;t<=1000;t+=50)p.frame(frame(1,t));
        check(p.joined,"initial entry");
        return p;
    }
    public static void main(String[] args){
        boolean upstream=args.length!=0;
        for(boolean circus:new boolean[]{false,true}){
            Performer p=joined(circus);
            p.tracking(HOLD,1);
            if(upstream){
                check(!p.joined,"upstream HOLD unexpectedly retained seat");
                p=joined(circus);
                p.idle(150);
                check(!p.joined,"upstream 150 ms gap unexpectedly retained seat");
                continue;
            }
            for(int gap:new int[]{50,149,150,350,799}){
                p=joined(circus);
                p.show.buffered=true;
                p.show.score=200;
                float time=p.show.time;
                p.tracking(HOLD,1);
                p.idle(gap);
                check(p.joined && p.frozen && !p.show.buffered,"hold "+gap);
                p.tracking(READY,1);
                p.frame(frame(1,1000+gap));
                check(p.joined && !p.frozen && p.show.score==200 && p.show.time==time,"resume");
                p.frame(frame(1,1050+gap));
                check(p.show.time>time && p.show.score==200,"clock or phantom lift");
            }
            p=joined(circus);
            p.frame(frame(1,1450));
            check(p.joined && !p.frozen && p.show.time==0,"gap without HOLD");
            p.tracking(HOLD,1);
            p.tracking(READY,2);
            p.frame(frame(2,1550));
            check(!p.joined,"swapped player");
            p=joined(circus);
            p.idle(800);
            check(!p.joined,"expired seat");
            p=joined(circus);
            p.tracking(SEARCH,1);
            check(!p.joined && !p.frozen,"lost player");
            p.tracking(READY,2);
            for(int t=0;t<1000;t+=50)p.frame(frame(2,t));
            p.tracking(HOLD,2);
            p.tracking(READY,2);
            p.frame(frame(2,1050));
            check(!p.joined && p.progress()==0,"broken entry");
        }
        System.out.println(upstream?"PASS reproduced upstream USB reset on HOLD and 150 ms gap":
                "PASS both USB modes: HOLD, gaps, same ID, timeout, replacement, interrupted join, no extra points");
    }
}
