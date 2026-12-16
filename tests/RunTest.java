package com.xeo;

public class RunTest {
    private static void checkPace(int fps){
        Run r=new Run();
        r.start();
        float dt=1f/fps;
        if(r.speed!=7.5f)throw new AssertionError("start speed");
        for(int i=0;i<fps;i++)r.advance(dt,0,false);
        if(r.distance<7.53f || r.distance>7.56f)throw new AssertionError("opening pace");
        for(int type:new int[]{Run.LOW,Run.HIGH,Run.COIN}){
            r.start();
            r.distance=600;
            for(Run.Item item:r.items)item.at=700;
            Run.Item target=r.items[0];
            target.at=606;target.lane=1;target.type=type;
            if(type==Run.LOW)r.takeoff();
            for(int i=0;i<fps/2;i++)r.advance(dt,1,type==Run.HIGH);
            if(r.speed!=15 || r.x!=1 || !target.done || r.hearts!=3 || r.coins!=(type==Run.COIN?1:0))
                throw new AssertionError("full speed at "+fps+" FPS, type "+type);
        }
    }
    public static void main(String[] args){
        for(int fps:new int[]{30,60,120})checkPace(fps);
        Run r=new Run();
        r.start();
        for(int i=0;i<60;i++)r.advance(1f/60,1,false);
        if(r.lane!=1 || r.x!=1)throw new AssertionError();
        r.takeoff();
        for(int i=0;i<25;i++)r.advance(1f/60,0,false);
        if(r.x!=0 || r.height()<1)throw new AssertionError();
        for(int i=0;i<50;i++)r.advance(1f/60,-1,true);
        if(r.x!=-1 || r.duck<.9 || r.jump!=0)throw new AssertionError();
        for(int type:new int[]{Run.LOW,Run.HIGH,Run.COIN})for(boolean avoid:new boolean[]{true,false}){
            r.start();
            Run.Item test=r.items[1];
            test.at=2.5f;test.lane=0;test.type=type;
            if(avoid && type==Run.LOW)r.takeoff();
            for(int i=0;i<23;i++)r.advance(.016f,0,avoid && type==Run.HIGH);
            if(type==Run.COIN?r.coins!=1:r.hearts!=(avoid?3:2))throw new AssertionError("contact "+type+" "+avoid);
        }
        System.out.println("PASS lane changes, jump, duck, coins, obstacle hits");
    }
}
