package dev.romlive.debug;

import dev.romlive.motion.Motion.UpperBody;
import java.nio.ByteBuffer;
import static dev.romlive.motion.Motion.UpperBody.*;

/** Per-lock framing. Only crop geometry survives a callback, never RGB data. */
final class UpperBodyCrop {
    private long last=-1;
    private float height;
    private final int[] columns=new int[WIDTH];

    void reset(){last=-1;}

    UpperBody sample(ByteBuffer rgb,float[] data,PlayerTracker tracker,int rows,long now,DisplayFrame display){
        int p=tracker.offset,top=(640-rows)/2;
        if(p<0 || tracker.state!=PlayerTracker.State.READY || tracker.baseline==null)return null;
        float[] d=tracker.filtered;
        // Use the smoothed torso for stability. The eyes can disappear during a release.
        float sx=(d[20]+d[23])*.5f,sy=(d[21]+d[24])*.5f;
        float hx=(d[38]+d[41])*.5f,hy=(d[39]+d[42])*.5f;
        float torso=(float)Math.hypot(sx-hx,sy-hy);
        float unit=Math.max(.82f*tracker.baseline.torso,torso);
        float x=.7f*sx+.3f*hx,y=sy+.12f*unit;
        float h=Math.max(2.18f*unit,1.5f*Math.abs(hy-sy));
        // Use current-frame arm positions so that fast wrists do not outrun a filtered crop.
        for(int joint=0;joint<=12;joint++){
            int j=p+5+joint*3;
            if(!PoseMap.valid(data,j,rows))continue;
            float pad=(joint<5?.27f:.19f)*unit;
            h=Math.max(h,1.5f*(Math.abs(data[j]-x)+pad));
            h=Math.max(h,2*(Math.abs(data[j+1]-y)+pad));
        }
        // Zoom out immediately, ease back over several frames when the arms lower.
        if(last>=0 && h<height)h+=(height-h)*(float)Math.exp(-(now-last)/340_000_000.);
        last=now;
        height=Math.min(h,Math.min(rows,480));
        float w=height*WIDTH/HEIGHT;
        x=Math.max(w/2,Math.min(640-w/2,x));
        y=Math.max(top+height/2,Math.min(top+rows-height/2,y));
        if(HeadCrop.otherHead(data,p,rows,x,y,w/2,height/2))return null;

        if(display!=null){
            int[] argb=new int[4*WIDTH*HEIGHT];
            display.crop(x-w/2,y-height/2-top,w,height,argb,2*WIDTH,2*HEIGHT);
            return new UpperBody(x/640,(y-top)/rows,argb);
        }
        int[] argb=new int[WIDTH*HEIGHT];
        for(int i=0;i<WIDTH;i++)columns[i]=3*(int)(x-w/2+(i+.5f)*w/WIDTH);
        for(int j=0,k=0;j<HEIGHT;j++){
            int row=640*3*(int)(y-height/2+(j+.5f)*height/HEIGHT);
            for(int i=0;i<WIDTH;i++){
                int at=row+columns[i];
                argb[k++]=0xff000000 | (rgb.get(at)&255)<<16 | (rgb.get(at+1)&255)<<8 | (rgb.get(at+2)&255);
            }
        }
        return new UpperBody(x/640,(y-top)/rows,argb);
    }
}
