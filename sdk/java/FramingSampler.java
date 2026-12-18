package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Read a borrowed frame before LivePose returns the input to its pool. */
final class FramingSampler {
    private final Motion.FramingPreview target;
    private long last=-1;
    private int[] pixels;

    FramingSampler(Motion.FramingPreview target){this.target=target;}
    void reset(){last=-1;}

    // Return demand even on throttled frames so the camera can skip unused copies.
    boolean offer(ByteBuffer rgb,int rows,long time,DisplayFrame display){
        if(!target.needed()){reset();return false;}
        if(rgb==null || rows<2 || rows>640 || (last>=0 && time-last<50_000_000L))return true;
        last=time;
        int width=display!=null?DisplayFrame.WIDTH:320;
        int height=display!=null?DisplayFrame.HEIGHT:rows/2;
        if(pixels==null || pixels.length!=width*height)pixels=new int[width*height];
        try{
            if(display!=null)display.crop(0,0,640,rows,pixels,width,height);
            else {
                // Legacy path for other capture sizes or when re-enabling preview.
                int top=(640-rows)/2;
                for(int y=0,k=0;y<height;y++){
                    int at=((top+2*y+1)*640+1)*3;
                    for(int x=0;x<width;x++,at+=6)
                        pixels[k++]=0xff000000 | (rgb.get(at)&255)<<16 | (rgb.get(at+1)&255)<<8 | (rgb.get(at+2)&255);
                }
            }
            target.onPreview(pixels,width,height,time);
        }finally{
            Arrays.fill(pixels,0);
        }
        return true;
    }
}
