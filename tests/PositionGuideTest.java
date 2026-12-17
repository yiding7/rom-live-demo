package com.xeo;

import dev.romlive.motion.Motion;

public final class PositionGuideTest {
    static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    static Motion.Frame body(float x,float width,float height,long ms){
        float[] data=new float[56];
        for(int j:new int[]{5,6,11,12}){
            data[5+3*j]=640*(x+(j%2==0?-width:width)*.5f);
            data[6+3*j]=640*(j<11?.23f:.23f+height);
            data[7+3*j]=.9f;
        }
        return new Motion.Frame(1,ms*1_000_000L,640,data);
    }
    public static void main(String[] args){
        PositionGuide g=new PositionGuide();
        g.update(false,0);
        check(!g.paused(9000),"initial acquisition is not a pause");
        g.update(true,10000);
        g.observe(body(.5f,.12f,.27f,10000));
        check(g.cue(10500)==null,"shoulders and hips only");
        g.observe(body(.5f,.35f,.5f,11000));
        check(g.cue(11300)==null,"debounce");
        check(g.cue(11500).equals(PositionGuide.BACK) && !g.paused(16000),"close but playable");
        g.observe(body(.5f,.05f,.12f,17000));
        check(g.cue(17500).equals(PositionGuide.CLOSER) && !g.waiting(),"far but playable");
        g.observe(body(.92f,.12f,.29f,18000));
        check(g.cue(18500).equals(PositionGuide.CENTER),"edge");
        g.update(false,19000);
        check(g.cue(19219)==null && g.warning(19220),"brief gap");
        g.update(false,20100);
        check(!g.paused(20999) && g.paused(21000),"one continuous timeout");
        g.update(true,21010);
        check(!g.waiting() && !g.paused(24000),"return");
        g.update(false,24000);
        g.reset();
        check(!g.paused(30000) && g.cue(30000)==null,"turn change");
        System.out.println("PASS partial pose, framing advice, grace, pause and reset");
    }
}
