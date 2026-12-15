package com.xeo;

public class RunTest {
    public static void main(String[] args){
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
