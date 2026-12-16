package com.xeo;

import dev.romlive.motion.Motion;
import static dev.romlive.motion.Motion.State.*;

/** Mirror only the public callback behavior and field layouts of the two pinned APKs. */
final class FruitRushGame extends GuestRoundTest {private final Round r=round;}
final class CoastRallyGame extends GuestRoundTest {private final Round m=round;}
public class GuestRoundTest implements Motion.Listener,PlayerSession.Display {
    static final class Round {private boolean joined,queued;}
    final Round round=new Round();
    final PlayerSession session=new PlayerSession(this,this);
    int swings;
    public void update(Motion.Frame f){}
    public void pause(int id){}
    public void clear(){}
    public void onAction(Motion.Event e){throw new AssertionError("recovery action");}
    public void onTracking(Motion.State state,int id,String reason){
        if(state!=READY)round.queued=round.joined=false;
    }
    public void onFrame(Motion.Frame f){
        if(round.queued && round.joined)swings++;
    }
    void frame(int id,int ms){
        session.onFrame(new Motion.Frame(id,ms*1_000_000L,360,new float[56]));
    }
    void test(){
        session.onTracking(READY,1,"");frame(1,0);
        session.onTracking(HOLD,1,"");session.onTracking(READY,1,"");frame(1,150);
        if(round.joined)throw new AssertionError("auto-join before first entry");
        round.joined=round.queued=true;
        session.onTracking(HOLD,1,"");
        if(round.joined || round.queued || session.playing())throw new AssertionError("pause");
        session.onTracking(READY,1,"");frame(1,949);
        if(!round.joined || session.playing())throw new AssertionError("799ms");
        frame(1,999);
        if(!session.playing())throw new AssertionError("next frame");
        round.queued=true;
        frame(1,1150);
        if(!round.joined || round.queued || swings!=0)throw new AssertionError("gap");
        frame(1,1950);
        if(round.joined || session.playing())throw new AssertionError("800ms");
        session.onPlayerLost(1);session.onTracking(SEARCH,1,"");session.onTracking(READY,2,"");
        frame(2,2500);
        if(round.joined || !session.confirm())throw new AssertionError("replacement");
        frame(2,2550);
        if(!round.joined || session.playing() || swings!=0)throw new AssertionError("confirm once");
    }
    public static void main(String[] args){
        new FruitRushGame().test();
        new CoastRallyGame().test();
        System.out.println("PASS simulated Fruit Rush and Coast Rally joins, queued input and timeout");
    }
}
