package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.PlayerView.*;

public final class PortraitStateTest {
    private static final long MS=1_000_000L;
    private static Motion.Frame frame(int id,int ms,boolean photo,boolean arm){
        return frame(id,ms,photo,arm?10:0,.5f);
    }
    private static Motion.Frame frame(int id,int ms,boolean photo,int raisedWrist,float center){
        float[] d=new float[56];
        for(int i:new int[]{5,6,7,8,9,10,11,12}){
            int p=5+i*3;
            boolean arm=i==raisedWrist || i==raisedWrist-2;
            d[p]=i==5?280:i==6?360:arm?320:440;
            d[p+1]=140+(i==raisedWrist?45:140);d[p+2]=1;
        }
        return new Motion.Frame(id,ms*MS,360,d,0,0,photo?new Motion.Portrait(center,.25f,new int[4096]):null);
    }
    private static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        PortraitState s=new PortraitState();
        check(s.update(frame(1,100,true,false),HEAD));
        check(!s.update(frame(1,150,false,false),HEAD) && s.visible(150*MS));
        check(!s.update(frame(1,200,true,true),HEAD) && s.visible(200*MS));
        check(!s.update(frame(1,600,false,true),HEAD) && s.visible(699*MS));
        check(!s.visible(700*MS));
        check(s.update(frame(1,750,true,false),HEAD));
        s.pause(1,800*MS);
        check(s.visible(1019*MS) && !s.visible(1020*MS));
        check(s.update(frame(1,1080,true,false),HEAD));
        check(!s.update(frame(2,1120,false,false),HEAD) && !s.visible(1120*MS));
        check(s.update(frame(2,1160,true,false),HEAD));
        check(!s.update(frame(2,1200,true,false),OFF) && !s.visible(1200*MS));
        s.reset();check(!s.visible(1200*MS));
        for(int fps:new int[]{12,20,30,60}){
            for(int wrist:new int[]{9,10}){
                s.reset();
                check(s.update(frame(1,0,true,false),HEAD));
                for(int i=1;i<=fps/2;i++){
                    int t=i*1000/fps;
                    check(!s.update(frame(1,t,i%3!=0,wrist,.5f),HEAD));
                    check(s.visible(t*MS));
                }
                check(s.update(frame(1,550,true,false),HEAD));
                check(!s.update(frame(1,590,true,0,.8f),HEAD) && s.visible(590*MS));
                check(s.update(frame(1,620,true,false),HEAD));
                s.pause(2,660*MS);
                check(!s.visible(660*MS));
            }
        }
        s.reset();
        int[] pixels=new int[Motion.UpperBody.WIDTH*Motion.UpperBody.HEIGHT];
        Motion.UpperBody body=new Motion.UpperBody(.5f,.5f,pixels);
        float[] joints=new float[56];
        for(int i:new int[]{7,8,9,10}){
            joints[5+i*3]=320;joints[6+i*3]=230;joints[7+i*3]=1;
        }
        for(int i=0;i<20;i++){
            Motion.Frame f=new Motion.Frame(1,50*i*MS,360,joints,0,0,null,body);
            check(s.update(f,UPPER_BODY) && s.visible(f.timeNs));
        }
        check(!s.update(frame(1,1000,false,true),UPPER_BODY) && s.visible(1000*MS));
        check(!s.update(frame(2,1050,false,true),UPPER_BODY) && !s.visible(1050*MS));
        System.out.println("PASS upper-body updates with crossed arms, transient gap and new owner");
        System.out.println("PASS portrait gaps, left/right shooting arms at 4 rates, outlier, HOLD, expiry, owner, disable and reset");
    }
}
