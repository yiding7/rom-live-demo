package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.nio.ByteBuffer;

public final class FramingTest implements Motion.FramingPreview {
    boolean enabled;
    int count;
    int[] borrowed;
    public boolean needed(){return enabled;}
    public void onPreview(int[] pixels,int w,int h,long time){
        if(w!=320 || h!=180 || pixels[0]!=0xffab2345 || pixels[w*h-1]!=0xff0099ff)
            throw new AssertionError("padding, orientation or RGB");
        if(borrowed!=null && pixels!=borrowed)throw new AssertionError("allocation");
        borrowed=pixels;
        count++;
    }
    public static void main(String[] args){
        FramingTest test=new FramingTest();
        FramingSampler sampler=new FramingSampler(test);
        ByteBuffer rgb=ByteBuffer.allocateDirect(640*640*3);
        rgb.putInt((141*640+1)*3,0xab234500);
        rgb.putInt((499*640+639)*3,0x0099ff00);
        sampler.offer(rgb,360,0,null);
        if(test.count!=0)throw new AssertionError("opt out");
        test.enabled=true;
        for(int i=0;i<10;i++)sampler.offer(rgb,360,i*10_000_000L,null);
        if(test.count!=2)throw new AssertionError("rate");
        test.enabled=false;
        sampler.offer(rgb,360,91_000_000L,null);
        test.enabled=true;
        sampler.offer(rgb,360,92_000_000L,null);
        sampler.reset();
        sampler.offer(null,360,93_000_000L,null);
        sampler.offer(rgb,360,94_000_000L,null);
        if(test.count!=4)throw new AssertionError("immediate restart");
        for(int p:test.borrowed)if(p!=0)throw new AssertionError("retained pixels");
        System.out.println("PASS framing preview, orientation, throttle, privacy and restart");
    }
}
