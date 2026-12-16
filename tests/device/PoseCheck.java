package dev.romlive.debug;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.util.Log;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Only uses the bundled bus.jpg. No camera, screen capture or stored imagery. */
public final class PoseCheck extends Instrumentation {
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    private static void check(boolean ok,String why) {
        if(!ok) throw new AssertionError(why);
    }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            result.putString("summary",exercise());
            finish(Activity.RESULT_OK,result);
        } catch(Throwable e) {
            Log.e("PoseCheck","failure",e);
            result.putString("error",e.toString());
            finish(Activity.RESULT_CANCELED,result);
        }
    }

    private String exercise() throws Exception {
        Bitmap sample;
        try(InputStream in=getTargetContext().getAssets().open("bus.jpg")){
            sample=BitmapFactory.decodeStream(in);
        }
        AtomicReference<String> error=new AtomicReference<>();
        ExecutorService executor=Executors.newSingleThreadExecutor();
        try(ImageReader reader=ImageReader.newInstance(1280,720,ImageFormat.YUV_420_888,3);
            ImageWriter writer=ImageWriter.newInstance(reader.getSurface(),2);
            LivePose live=new LivePose(getTargetContext().getAssets(),executor,error::set,true,true)) {
            // Use a barrier on the engine's worker to wait for model initialization.
            executor.submit(()->{}).get(6,TimeUnit.SECONDS);
            Image source=writer.dequeueInputImage();
            fillInverted(sample,source);
            source.setTimestamp(987654321L);
            writer.queueInputImage(source);
            try(Image frame=reader.acquireLatestImage()) {
                check(frame!=null,"Missing YUV frame");
                for(int i=0;i<24;i++) live.offer(frame,SystemClock.elapsedRealtimeNanos());
            }
            // Source is closed before the last inference. All memory must be owned by LivePose.
            executor.submit(()->{}).get(5,TimeUnit.SECONDS);
            check(error.get()==null,"Inference error "+error.get());
            LivePose.Result pose=live.poll();
            check(pose!=null && pose.rows==360,"No result or incorrect letterbox");
            check(pose.timestamp==987654321L,"Lost input timestamp");
            check(live.completed.get()+live.replaced.get()==24,"Frame accounting");
            check(live.replaced.get()>0,"Expected latest-frame replacement");
            check(pose.pixels()!=null,"Missing retained RGB buffer");
            int crops=0;
            for(int p=0;p<pose.data.length;p+=PoseEngine.STRIDE)
                if(HeadCrop.sample(pose.pixels(),pose.data,p,pose.rows)!=null)crops++;
            check(crops>0,"Missing sample portrait");
            live.release(pose);
            int people=pose.data.length/PoseEngine.STRIDE;
            check(people>=2,"Expected at least two people, got "+people);
            int index=-1;
            for(int p=0;p<pose.data.length;p+=PoseEngine.STRIDE) {
                float cx=(pose.data[p]+pose.data[p+2])/2;
                if(Math.abs(cx-166)<25) index=p;
            }
            check(index>=0,"Missing left pedestrian");
            int valid=0;
            for(int j=0;j<17;j++)
                if(PoseMap.valid(pose.data,index+5+3*j,pose.rows)) valid++;
            check(valid>=10,"Too few joints: "+valid);
            // Nose and ankle should be upright after the fixed 180 degree compensation.
            float nose=pose.data[index+6]-140;
            float ankle=pose.data[index+6+3*15]-140;
            check(nose>=20 && nose<100 && ankle>250 && ankle<360,"Orientation: "+nose+" "+ankle);
            int shoulder=index+5+3*5;
            check(PoseMap.valid(pose.data,shoulder,pose.rows),"Expected a visible shoulder");
            AtomicReference<Throwable> failure=new AtomicReference<>();
            runOnMainSync(()->{
                try { checkDrawing(pose,shoulder); }
                catch(Throwable e) {failure.set(e);}
            });
            if(failure.get()!=null) throw new AssertionError(failure.get());
            String burst="completed="+live.completed.get()+" replaced="+live.replaced.get();
            PlayerTracker tracker=new PlayerTracker((state,id,reason)->Log.i("PoseCheck",state+" "+reason));
            int ready=0;
            Image repeated=writer.dequeueInputImage();
            fillInverted(sample,repeated);
            writer.queueInputImage(repeated);
            try(Image frame=reader.acquireLatestImage()) {
                check(frame!=null,"Missing repeated frame");
                try(FaceEngine face=new FaceEngine(getTargetContext().getAssets())){
                    int[] rgb=new int[192*192];
                    int faces=0;
                    for(int p=0;p<pose.data.length;p+=PoseEngine.STRIDE){
                        FaceEngine.Crop crop=FaceEngine.Crop.from(pose.data,p,360);
                        if(crop==null)continue;
                        FaceStream.sample(frame,crop,true,rgb);
                        if(face.infer(rgb)!=null)faces++;
                    }
                    check(faces>0,"No face from YUV crop");
                }
                long start=SystemClock.elapsedRealtimeNanos();
                int verified=0;
                // Approximate a 120 Hz source. Only count unique results read from poll().
                for(int i=0;verified<300;i++) {
                    long now=SystemClock.elapsedRealtimeNanos();
                    check(now-start<20_000_000_000L,"Replay timed out");
                    live.offer(frame,now);
                    LivePose.Result r=live.poll();
                    if(r!=null) {
                        check(r.data.length==pose.data.length,"Unstable person count");
                        int good=0;
                        for(int j=0;j<17;j++)
                            if(PoseMap.valid(r.data,index+5+3*j,r.rows)) good++;
                        check(good>=10,"Missing joints during replay");
                        // Move the left pedestrian to center and duplicate it at the edge.
                        // Reverse detector order every frame to exercise rank-independent tracking.
                        int target=(verified%2)*PoseEngine.STRIDE;
                        float[] pair=pair(r.data,index,target);
                        tracker.update(pair,r.rows,r.received);
                        check(tracker.offset==target,"Lost central candidate: "+tracker.hint);
                        if(tracker.state==PlayerTracker.State.READY) ready++;
                        live.release(r);
                        verified++;
                    }
                    long remaining=start+(i+1)*1_000_000_000L/120-SystemClock.elapsedRealtimeNanos();
                    if(remaining>0) TimeUnit.NANOSECONDS.sleep(remaining);
                }
                double seconds=(SystemClock.elapsedRealtimeNanos()-start)/1e9;
                check(tracker.id==1 && ready>100,"Tracking not stable: "+tracker.hint);
                return "PASS people="+people+" valid="+valid+" "+burst+
                        " portraits="+crops+" mirror=ok scores=ok stale=ok color=ok replay="+verified+" ready="+ready+" fps="+(verified/seconds);
            }
        } finally {
            executor.shutdown();
            executor.awaitTermination(5,TimeUnit.SECONDS);
            sample.recycle();
        }
    }

    private static float[] pair(float[] source,int index,int target) {
        int stride=PoseEngine.STRIDE;
        float[] pair=new float[stride*2];
        for(int p=0;p<pair.length;p+=stride) {
            System.arraycopy(source,index,pair,p,stride);
            int shift=p==target?155:345;
            pair[p]+=shift;
            pair[p+2]+=shift;
            for(int j=0;j<17;j++) pair[p+5+3*j]+=shift;
        }
        return pair;
    }

    private void checkDrawing(LivePose.Result pose,int joint) {
        PoseOverlay overlay=new PoseOverlay(getTargetContext(),1f);
        overlay.layout(0,0,640,360);
        Bitmap out=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);
        overlay.show(pose);
        int x=Math.round(pose.data[joint]),y=Math.round(pose.data[joint+1])-140;
        overlay.transform(0,false);
        overlay.draw(canvas);
        check(Color.alpha(out.getPixel(x,y))>0,"Unexpected unmirrored location");
        out.eraseColor(0);
        overlay.transform(0,true);
        overlay.draw(canvas);
        check(Color.alpha(out.getPixel(640-x,y))>0,"Unexpected mirrored location");
        int[] colors=new int[640*360];
        int before=coverage(out,colors);
        overlay.scores=true;
        overlay.draw(canvas);
        check(coverage(out,colors)>before,"Missing confidence labels");
        overlay.scores=false;
        overlay.transform(0,false);
        overlay.tracker=new PlayerTracker((state,id,reason)->{});
        float[] original=pose.data.clone();
        java.util.Arrays.fill(pose.data,0);
        for(int i=0;i<34;i++) {
            int target=(i%2)*PoseEngine.STRIDE;
            float[] pair=pair(original,joint-5-3*5,target);
            System.arraycopy(pair,0,pose.data,0,pair.length);
            overlay.tracker.update(pair,pose.rows,i*50_000_000L);
            if(i<30) continue;
            out.eraseColor(0);
            overlay.onlyPlayer=i>=32;
            overlay.draw(canvas);
            check(out.getPixel(x+155,y)==0xff65efc0,"Primary color changed at "+i);
            check((Color.alpha(out.getPixel(x+345,y))==0)==overlay.onlyPlayer,"Bystander visibility");
        }
        System.arraycopy(original,0,pose.data,0,original.length);
        SystemClock.sleep(155);
        out.eraseColor(0);
        overlay.draw(canvas);
        check(coverage(out,colors)==0,"Stale pose remained visible");
        overlay.show(null);
        out.recycle();
    }
    private static int coverage(Bitmap b,int[] pixels) {
        b.getPixels(pixels,0,640,0,0,640,360);
        int count=0;
        for(int pixel:pixels) if(Color.alpha(pixel)>0) count++;
        return count;
    }
    private static void fillInverted(Bitmap source,Image out) {
        // Upright crop (0,200)-(640,560), doubled in both dimensions, then inverted.
        int[] rgb=new int[640*360];
        source.getPixels(rgb,0,640,0,200,640,360);
        Image.Plane[] planes=out.getPlanes();
        ByteBuffer y=planes[0].getBuffer(),u=planes[1].getBuffer(),v=planes[2].getBuffer();
        int yr=planes[0].getRowStride(),ur=planes[1].getRowStride(),vr=planes[2].getRowStride();
        int up=planes[1].getPixelStride(),vp=planes[2].getPixelStride();
        for(int j=0;j<360;j++) for(int i=0;i<640;i++) {
            int c=rgb[(359-j)*640+639-i],r=(c>>16)&255,g=(c>>8)&255,b=c&255;
            byte value=(byte)(16+((66*r+129*g+25*b+128)>>8));
            int k=j*2*yr+i*2;
            y.put(k,value).put(k+1,value).put(k+yr,value).put(k+yr+1,value);
            u.put(j*ur+i*up,(byte)(128+((-38*r-74*g+112*b+128)>>8)));
            v.put(j*vr+i*vp,(byte)(128+((112*r-94*g-18*b+128)>>8)));
        }
    }
}
