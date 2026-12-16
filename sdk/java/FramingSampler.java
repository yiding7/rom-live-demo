package dev.romlive.debug;

import dev.romlive.motion.Motion;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Read only the active 640-wide RGB rows before LivePose recycles its buffer. */
final class FramingSampler {
    private final Motion.FramingPreview target;
    private long last=-1;
    private int[] pixels;

    FramingSampler(Motion.FramingPreview target){this.target=target;}
    void reset(){last=-1;}
    void offer(ByteBuffer rgb,int rows,long time){
        if(!target.needed()){reset();return;}
        if(rgb==null || rows<2 || rows>640 || (last>=0 && time-last<50_000_000L))return;
        last=time;
        int height=rows/2,top=(640-rows)/2;
        if(pixels==null || pixels.length!=320*height)pixels=new int[320*height];
        try{
            for(int y=0,k=0;y<height;y++){
                int at=((top+2*y+1)*640+1)*3;
                for(int x=0;x<320;x++,at+=6)
                    pixels[k++]=0xff000000 | (rgb.get(at)&255)<<16 | (rgb.get(at+1)&255)<<8 | (rgb.get(at+2)&255);
            }
            target.onPreview(pixels,320,height,time);
        }finally{
            Arrays.fill(pixels,0);
        }
    }
}
