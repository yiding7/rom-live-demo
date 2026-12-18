package dev.romlive.debug;

import java.util.ArrayList;
import java.util.List;
import static dev.romlive.debug.PlayerTracker.State.*;

public final class PlayerTrackerTest {
    static final int N=PlayerTracker.STRIDE;
    static final long MS=1_000_000L;
    static final float[] EMPTY=new float[0];
    static final List<String> events=new ArrayList<>();
    static PlayerTracker tracker() {
        return new PlayerTracker((state,id,reason)->events.add(state+"#"+id));
    }
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
    }
    static float[] person(int x) {
        float[] d=new float[N];
        d[0]=x-55; d[1]=154; d[2]=x+55; d[3]=474; d[4]=.93f;
        int[] heights={180,175,175,180,180,215,215,270,270,307,307,307,307,386,386,462,462};
        for(int i=0;i<17;i++) {
            d[5+3*i]=x+(i==0?0:(i%2==1?1:-1)*(i<5?8:i<11?30:18));
            d[6+3*i]=heights[i]; d[7+3*i]=.9f;
        }
        return d;
    }
    static float[] pair(float[] a,float[] b) {
        float[] d=new float[2*N];
        System.arraycopy(a,0,d,0,N);
        System.arraycopy(b,0,d,N,N);
        return d;
    }
    static void frame(PlayerTracker t,float[] data,long ms) { t.update(data,360,ms*MS); }
    static PlayerTracker ready(int step) {
        PlayerTracker t=tracker();
        for(int ms=0;ms<=1500;ms+=step) {
            boolean reversed=(ms/step)%2==0;
            float[] a=person(320), b=person(461);
            frame(t,reversed?pair(b,a):pair(a,b),ms);
            check(t.offset==(reversed?N:0),"rank change");
            check(t.state==(ms<500?CANDIDATE:ms<1500?CALIBRATING:READY),"phase "+ms);
        }
        check(t.id==1 && t.valid==17,"identity");
        PlayerTracker.Baseline b=t.baseline;
        check(b.center==320 && b.width==60 && b.torso==92 && b.hipHeight==155 && b.knee==180,"baseline");
        return t;
    }
    public static void main(String[] args) {
        for(int step:new int[]{10,20,25,50,100}) ready(step);
        // Radio Fit: lower shoulders to 60% torso height, hold for two beats
        // and straighten. Neither a visible face nor fresh calibration is needed.
        PlayerTracker t=ready(50);
        PlayerTracker.Baseline standing=t.baseline;
        for(int i=1;i<=46;i++){
            float[] fold=person(320);
            int drop=Math.min(37,Math.min(i,46-i)*5);
            for(int j=0;j<5;j++)fold[7+j*3]=0;
            for(int j=5;j<=10;j++)fold[6+j*3]+=j>=9?drop*1.65f:drop;
            fold[1]+=drop;
            frame(t,fold,1500+50*i);
            check(t.state==READY && t.id==1 && t.baseline==standing,"face hidden in forward fold");
        }
        t=tracker();
        float[] hidden=person(320);
        hidden[7+15*3]=.1f;
        for(int i=0;i<40;i++) frame(t,hidden,i*50);
        check(t.state==SEARCH,"incomplete body");
        frame(t,pair(person(260),person(380)),2050);
        check(t.state==SEARCH,"ambiguous center");
        frame(t,person(320),2100);
        frame(t,person(320),2500);
        check(t.state==CANDIDATE && t.progress==0,"dropped frames cannot acquire");
        for(int i=1;i<=40;i++) {
            float[] bent=person(320);
            bent[5+3*13]+=75;
            frame(t,bent,2500+i*50);
        }
        check(t.state==CALIBRATING && t.baseline==null,"no squat baseline");
        for(int i=1;i<=21;i++) frame(t,person(320+(i==9?6:0)),4500+i*50);
        check(t.state==READY && t.baseline.center==320,"stable median");
        for(int run=0;run<10;run++) {
            t=ready(20);
            PlayerTracker.Baseline first=t.baseline;
            int sign=run%2==0?1:-1;
            for(int i=1;i<=26;i++) {
                float[] side=person(320+sign*i*5);
                frame(t,pair(person(320-sign*70),side),1500+i*20);
                check(t.state==READY && t.id==1 && t.offset==N,"follow moving target");
            }
            int x=320+sign*130;
            frame(t,pair(person(x-4),person(x+4)),2040);
            check(t.state==HOLD && t.offset<0,"crossing");
            frame(t,person(320-sign*80),2100);
            check(t.state==HOLD && t.valid==0,"no bystander takeover");
            frame(t,person(x),2190);
            check(t.state==HOLD && t.offset<0,"merged box cannot inherit control");
            frame(t,pair(person(x),person(x-sign*96)),2350);
            check(t.state==READY && t.id==1 && t.baseline==first,"brief recovery");
            frame(t,EMPTY,2370);
            check(t.state==HOLD && t.offset<0,"no stale output");
            frame(t,person(x),2480);
            check(t.state==READY && t.baseline==first,"simple occlusion");
            t.expire(3280*MS);
            check(t.state==SEARCH && t.id==0 && t.baseline==null,"timeout");
            for(int ms=3300;ms<=4800;ms+=20) frame(t,person(320),ms);
            check(t.id==2 && t.state==READY && t.baseline!=first,"new identity");
            t.reset();
            check(t.state==SEARCH && t.offset==-1 && t.baseline==null,"manual clear");
        }
        t=ready(20);
        float[] core=person(320);
        for(int i=0;i<17;i++)if(i!=5 && i!=6 && i!=11 && i!=12)core[7+3*i]=0;
        for(int ms=1520;ms<=4120;ms+=20)frame(t,core,ms);
        check(t.state==READY && t.id==1 && t.valid==4,"calibrated torso remains playable");
        t=ready(20);
        int wrist=5+9*3;
        float[] moved=person(320);
        moved[wrist]+=3;
        frame(t,moved,1520);
        check(t.filtered[wrist]>350 && t.filtered[wrist]<352,"small motion smoothed");
        moved[wrist]+=60;
        frame(t,moved,1540);
        check(Math.abs(t.filtered[wrist]-moved[wrist])<1,"fast motion responsive");
        moved[wrist+2]=.1f;
        frame(t,moved,1560);
        check(t.filtered[wrist+2]==0 && t.valid==16,"hide invalid");
        frame(t,person(320),1580);
        check(t.filtered[wrist]==350,"no stale filter after occlusion");
        frame(t,EMPTY,1580);
        check(t.state==READY,"ignore duplicate");
        t.expire(1730*MS);
        check(t.state==HOLD && events.contains("READY#2"),"stall and events");
        System.out.println("PASS: 5 rates, calibration, rank swaps, crossing, loss/reentry x10, joint smoothing");
    }
}
