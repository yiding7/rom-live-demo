package com.xeo;

public final class EyeStateTest {
    private static void expect(EyeState e,long now,String wire){
        EyeState.Update update=e.poll(now);
        String actual=update==null?"":update.wire;
        if(!actual.equals(wire))throw new AssertionError(now+": expected "+wire+" got "+actual);
    }
    public static void main(String[] args){
        EyeState lobby=new EyeState();
        lobby.resume(true,0);
        expect(lobby,0,"STATE BROWSE\n");
        lobby.pause();
        expect(lobby,15,"STATE IDLE\n");
        EyeState e=new EyeState();
        e.resume(false,0);
        expect(e,0,"STATE THANKS\n");
        expect(e,1800,"");
        expect(e,2600,"STATE GAME\n");
        e.frame(true,false,-.55f,2605);
        expect(e,2605,"LOOK -55\n");
        e.frame(true,false,2,2606);
        expect(e,2606,"");
        expect(e,2655,"LOOK 100\n");
        e.event("SHOT");
        expect(e,2660,"EVENT SHOT 1\n");
        e.frame(true,false,Float.NaN,2705);
        expect(e,2705,"LOOK 0\n");
        e.frame(false,true,0,3000);
        expect(e,3000,"STATE CELEBRATE\n");
        e.frame(false,true,0,3300);
        expect(e,3300,"");
        expect(e,5750,"STATE GAME\n");
        e.frame(true,false,0,6100);
        e.frame(false,false,0,6110);
        expect(e,6120,"");
        e.pause();
        e.resume(false,6500);
        expect(e,6500,"STATE GAME\n");
        e.frame(true,false,0,7100);
        e.frame(false,true,0,7200);
        expect(e,7200,"STATE CELEBRATE\n");
        e.frame(true,false,.04f,7300);
        expect(e,7300,"STATE GAME\nLOOK 4\n");
        e.resetTransport();
        expect(e,7310,"STATE GAME\nLOOK 4\n");
        EyeState relay=new EyeState();
        if(!relay.receive("BROWSE 0",true,0))throw new AssertionError("launcher rejected");
        expect(relay,0,"STATE BROWSE\n");
        if(relay.receive("BROWSE 0",false,1) || relay.receive("GAME 0",true,1))
            throw new AssertionError("wrong sender");
        for(String invalid:new String[]{null,"","IDLE 0","LOOK 0","GAME 101","GAME -101",
                "THANKS 1","GAME 0 FINISH","GAME 2 SCORE\nSTATE IDLE","GAME 0 SHOT 1"}){
            if(relay.receive(invalid,false,2))throw new AssertionError("invalid report "+invalid);
        }
        expect(relay,3,"");
        if(!relay.receive("THANKS 0",false,10))throw new AssertionError("entry");
        expect(relay,10,"STATE THANKS\n");
        if(!relay.receive("GAME -85 SHOT",false,2610))throw new AssertionError("action");
        expect(relay,2610,"STATE GAME\nLOOK -85\nEVENT SHOT 1\n");
        relay.resetTransport();
        expect(relay,2620,"STATE GAME\nLOOK -85\n");
        if(!relay.receive("CELEBRATE 0",false,3200))throw new AssertionError("result");
        expect(relay,3200,"STATE CELEBRATE\n");
        System.out.println("PASS Launcher relay, sender roles, invalid messages and event replay protection");
        System.out.println("PASS launcher, entry, gaze, results, replay, interruption and reconnect");
    }
}
