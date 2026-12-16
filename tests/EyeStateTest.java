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
        System.out.println("PASS launcher, entry, gaze, results, replay, interruption and reconnect");
    }
}
