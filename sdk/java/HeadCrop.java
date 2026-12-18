package dev.romlive.debug;

import dev.romlive.motion.Motion.Portrait;
import java.nio.ByteBuffer;

/** Only sample the matched raw detection in the very same camera frame. */
final class HeadCrop {
    static Portrait sample(ByteBuffer rgb,float[] data,int p,int rows){
        return sample(rgb,data,p,rows,null);
    }
    static Portrait sample(ByteBuffer rgb,float[] data,int p,int rows,DisplayFrame display){
        int l=p+8,r=p+11,top=(640-rows)/2;
        if(p<0 || !PoseMap.valid(data,l,rows) || !PoseMap.valid(data,r,rows))return null;
        float dx=data[l]-data[r],dy=data[l+1]-data[r+1];
        float span=(float)Math.hypot(dx,dy);
        if(!(span>=4 && span<rows/5f && dx>.4f*span))return null;
        float x=(data[l]+data[r])*.5f-.20f*dy;
        float y=(data[l+1]+data[r+1])*.5f+.20f*dx;
        float side=4.4f*span,half=side*.5f;
        if(x<half || x+half>640 || y-top<half || y+half>top+rows)return null;
        if(otherHead(data,p,rows,x,y,half,half))return null;
        int n=display==null?Portrait.SIZE:2*Portrait.SIZE;
        int[] argb=new int[n*n];
        if(display!=null){
            display.crop(x-half,y-half-top,side,side,argb,n,n);
            return new Portrait(x/640,(y-top)/rows,argb);
        }
        for(int j=0,k=0;j<n;j++){
            int row=(int)(y-half+(j+.5f)*side/n);
            for(int i=0;i<n;i++){
                int col=(int)(x-half+(i+.5f)*side/n);
                int at=(row*640+col)*3;
                argb[k++]=0xff000000 | (rgb.get(at)&255)<<16 | (rgb.get(at+1)&255)<<8 | (rgb.get(at+2)&255);
            }
        }
        return new Portrait(x/640,(y-top)/rows,argb);
    }

    static boolean otherHead(float[] data,int p,int rows,float x,float y,float rx,float ry){
        for(int other=0;other<data.length;other+=PlayerTracker.STRIDE){
            if(other==p)continue;
            for(int j=other+5;j<other+20;j+=3)
                if(PoseMap.valid(data,j,rows) && Math.abs(data[j]-x)<=rx && Math.abs(data[j+1]-y)<=ry)
                    return true;
        }
        return false;
    }
}
