package com.xeo;

import dev.romlive.motion.Motion;
import java.util.Random;

public final class ArcheryTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static Archery game(){
        return new Archery(0,1,new Random(42){@Override public double nextGaussian(){return 0;}});
    }
    static void waitFor(Archery a,int ticks){while(ticks-->0)a.tick(.01f);}
    static void shoot(Archery a,float x,float y,float pull){
        int before=a.total();
        a.x=x;a.y=y;a.pull(pull);a.loose();a.loose();
        check(a.total()==before-1);waitFor(a,40);
    }
    static Motion.Frame frame(int ms,float right,boolean visible){
        float[] xyz=new float[56];
        for(int j:new int[]{5,6,9,10}){
            xyz[5+j*3]=320+64*(j==5?.5f:j==6?-.5f:j==9?.8f:right);
            xyz[6+j*3]=300;
            xyz[7+j*3]=j==10 && !visible?0:1;
        }
        return new Motion.Frame(1,ms*1_000_000L,360,xyz);
    }
    static void hands(){
        BowHands hand=new BowHands();
        Archery a=game();
        for(int i=1;i<=1101;i+=50)hand.sample(a,frame(i,.35f,true));
        check(hand.joined && a.fired==0);
        hand.sample(a,frame(1150,.35f,true));
        hand.sample(a,frame(1200,-1,true));
        check(a.drawing && a.p>.95f);
        hand.sample(a,frame(1250,-.4f,false));
        hand.sample(a,frame(1300,-.4f,true));
        check(!a.drawing && a.fired==0 && hand.joined);
        hand.sample(a,frame(1350,.35f,true));
        hand.sample(a,frame(1400,-1,true));
        for(int i=1;i<=14;i++)hand.sample(a,frame(1400+i*50,-1+i*.1f,true));
        check(!a.drawing && a.fired==0);
        hand.sample(a,frame(2150,-1,true));hand.sample(a,frame(2350,-.5f,true));
        check(a.fired==0 && !hand.nocked);
        hand.sample(a,frame(2400,.35f,true));hand.sample(a,frame(2450,-1,true));
        hand.sample(a,frame(2500,-.6f,true));hand.sample(a,frame(2550,-.1f,true));
        check(a.fired==1 && a.total()==27);
    }
    public static void main(String[] args){
        hands();
        Archery a=game();
        a.load(new int[]{16,8,0,4});
        check(a.stock[0]==16 && a.total()==28);
        try{
            a.load(new int[]{15,11,0,2});
            throw new AssertionError("Overstock");
        }catch(IllegalArgumentException expected){}
        a.pull(.65f);waitFor(a,65);a.loose();
        check(a.blocked && a.shots==3);
        a=game();a.pull(1);waitFor(a,210);a.loose();
        check(a.blocked && a.shots==3 && a.fatigue>1.99);
        a=game();
        shoot(a,720,392,.2f);shoot(a,0,0,1);shoot(a,0,0,1);
        check(a.interlude && a.misses==3 && a.score==0);
        a.nextAct();waitFor(a,6100);
        check(a.over && !a.won && a.wall==55);
        a=game();
        for(int i=0;i<3;i++)shoot(a,720-a.drift(a.targets[0]),392,1);
        check(a.interlude && a.score==350 && a.hits==3);
        a.nextAct();
        for(int i=0;i<3;i++){
            for(int j=0;j<2;j++){
                Archery.Target beast=a.targets[j];
                shoot(a,beast.x-a.drift(beast),beast.y,1);
            }
            waitFor(a,2001);
        }
        check(a.kills==6 && a.wall==85 && a.interlude);
        a.nextAct();
        a.roar=2;a.tip=3;
        shoot(a,720,393,1);
        check(a.stun>2 && a.roar>24 && a.targets[0].hp>650);
        a.tip=1;
        for(int i=0;i<6;i++)shoot(a,720,476,1);
        check(a.over && a.won && a.grade().equals("S"));
        int finalScore=a.score;waitFor(a,500);check(finalScore==a.score);
        for(int b=0;b<4;b++)for(int l=0;l<3;l++){
            Archery next=new Archery(b,l,new Random(23));
            check(next.total()==Archery.CAP[b] && next.shots==3 && next.stock[0]>=3);
        }
        System.out.println("PASS Wind Whisper: release, occlusion, fatigue, waves, armor, interrupt, victory and defeat");
    }
}
