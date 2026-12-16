package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.State.*;

public final class PlayerSessionTest implements Motion.Listener,PlayerSession.Display {
    Motion.State forwarded;
    int images,frames,hits,lost;
    final PlayerSession input=new PlayerSession(this,this);
    @Override public void onTracking(Motion.State state,int id,String reason){forwarded=state;}
    @Override public void onPlayerLost(int id){lost++;}
    @Override public void onFrame(Motion.Frame f){frames++;}
    @Override public void onAction(Motion.Event e){hits++;}
    @Override public void update(Motion.Frame f){images=f.portrait==null?0:f.playerId;}
    @Override public void pause(int id){images=0;}
    @Override public void clear(){images=0;}
    void frame(int id,int ms,boolean photo){
        float[] pose=new float[56];
        pose[24]=280;pose[25]=1;pose[36]=260;pose[37]=1;
        input.onFrame(new Motion.Frame(id,ms*1_000_000L,360,pose,0,0,
                photo?new Motion.Portrait(.4f,.4f,new int[4096]):null));
    }
    void hit(int player,int ms){
        input.onAction(new Motion.Event(Motion.Action.HAND_RAISE,Motion.Hand.RIGHT,null,player,ms*1_000_000L,1));
    }
    static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    void test(){
        input.onTracking(CALIBRATING,1,"");frame(1,50,true);hit(1,50);
        check(images==0 && hits==0 && frames==0,"not ready");
        input.onTracking(READY,1,"");frame(1,100,true);hit(1,100);
        check(images==1 && hits==1 && frames==1,"initial player");
        frame(1,150,false);check(images==0 && frames==2,"unavailable crop");
        frame(1,200,true);input.onTracking(HOLD,1,"");frame(1,250,true);hit(1,250);
        check(images==0 && hits==1 && frames==3 && !input.ready(),"HOLD");
        input.onTracking(READY,1,"");frame(1,300,true);
        hit(1,300);check(images==1 && frames==4 && hits==1,"short interruption");
        input.onPlayerLost(1);input.onTracking(SEARCH,1,"");
        check(!input.confirm() && images==0 && lost==1,"timeout");
        input.onTracking(READY,2,"");frame(1,1200,true);hit(1,1200);
        check(forwarded==HOLD && images==0 && frames==4,"no inherited input");
        for(int t=1300;t<=2300;t+=50)frame(2,t,true);
        hit(2,2300);
        check(forwarded==READY && frames==5 && hits==1,"confirmation does not score");
        frame(2,2350,true);hit(2,2350);hit(1,2350);
        check(images==2 && frames==6 && hits==2,"resumed");
        input.reset(true);
        check(images==0 && !input.ready(),"pause");
        input.onTracking(READY,3,"");
        check(input.confirm() && !input.ready(),"wait for baseline");
        frame(3,2400,true);check(input.ready() && forwarded==READY,"manual confirmation");
        input.reset(false);input.onTracking(READY,4,"");
        frame(4,2500,true);check(input.ready() && !input.confirm(),"new round");
        System.out.println("PASS shared preview and guest tracking, crop, HOLD, timeout, confirmation and restart");
    }
    public static void main(String[] args){new PlayerSessionTest().test();}
}
