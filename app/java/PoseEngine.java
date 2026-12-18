package dev.romlive.debug;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** Single-worker ownership. One result is [box l,t,r,b,score, 17*(x,y,score)]. */
final class PoseEngine implements AutoCloseable {
    static { System.loadLibrary("rompose"); }
    static final int STRIDE=PlayerTracker.STRIDE;
    static final float MIN_SCORE=0.5f;
    private static native long open(ByteBuffer model);
    private static native String versions(long handle);
    private static native float[] infer(long handle,ByteBuffer rgb);
    private static native void release(long handle);
    static native int pack(ByteBuffer y,int yr,int yp,ByteBuffer u,int ur,int up,
                           ByteBuffer v,int vr,int vp,int w,int h,boolean inverted,ByteBuffer rgb,ByteBuffer display);

    private final ByteBuffer model;
    private long handle;

    PoseEngine(AssetManager assets) throws IOException {
        try(InputStream stream=assets.open("pose.rknn")) {
            model=ByteBuffer.allocateDirect(stream.available());
            byte[] chunk=new byte[65536];
            int read;
            while((read=stream.read(chunk))!=-1) model.put(chunk,0,read);
            model.flip();
        }
        handle=open(model);
    }

    String versions() { return versions(handle); }
    float[] run(ByteBuffer rgb) { return infer(handle,rgb); }
    public void close() {
        if(handle!=0) release(handle);
        handle=0;
    }

    static ByteBuffer rgb(Bitmap sample) {
        if(sample.getWidth()!=640 || sample.getHeight()!=640)
            throw new IllegalArgumentException("Expected 640 × 640 sample");
        int[] pixels=new int[640*640];
        sample.getPixels(pixels,0,640,0,0,640,640);
        ByteBuffer data=ByteBuffer.allocateDirect(640*640*3);
        for(int color:pixels) data.put((byte)(color>>16)).put((byte)(color>>8)).put((byte)color);
        data.flip();
        return data;
    }

    // Regression checks for the pinned bus.jpg, never apply to camera frames.
    static int checkSample(float[] data) {
        if(data.length!=3*STRIDE) throw new IllegalStateException("样图预期 3 人，检测到 "+data.length/STRIDE);
        for(float v:data) if(!Float.isFinite(v)) throw new IllegalStateException("输出含无效数值");
        int good=0, seen=0;
        for(int p=0;p<data.length;p+=STRIDE) {
            float center=(data[p]+data[p+2])/2;
            seen |= Math.abs(center-166)<30?1:Math.abs(center-249)<30?2:Math.abs(center-519)<45?4:0;
            int valid=0;
            for(int i=p+5;i<p+STRIDE;i+=3) {
                float score=data[i+2];
                if(score<0 || score>1) throw new IllegalStateException("关节置信度异常");
                if(score>=MIN_SCORE && data[i]>=0 && data[i]<640 && data[i+1]>=0 && data[i+1]<640) valid++;
            }
            if(center<350 && (valid<12 || data[p+6]+100>data[p+5+15*3+1]))
                throw new IllegalStateException("样图躯干或关节置信度异常");
            good+=valid;
        }
        if(seen!=7 || good<30) throw new IllegalStateException("样图人物位置或有效点不足");
        return good;
    }
}
