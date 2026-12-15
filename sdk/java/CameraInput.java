package dev.romlive.debug;

import android.content.Context;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Range;
import android.util.Size;
import android.view.Choreographer;
import dev.romlive.motion.Motion;
import dev.romlive.motion.MotionCamera;
import java.util.Objects;

/** Internal Camera2 adapter for games that do not need a camera preview. */
public final class CameraInput implements MotionCamera,Capture.Listener,Choreographer.FrameCallback {
    private final Capture capture;
    private final MotionProcessor processor;
    private final Motion.Listener listener;
    private final boolean inverted;
    private boolean running,closed;
    private long minTime,processed;

    public CameraInput(Context context,boolean inverted,Motion.Listener listener) {
        mainThread();
        this.listener=Objects.requireNonNull(listener);
        this.inverted=inverted;
        processor=new MotionProcessor(listener);
        capture=new Capture(context.getApplicationContext(),null,this);
    }
    private static void mainThread() {
        if(Looper.myLooper()!=Looper.getMainLooper()) throw new IllegalStateException("Main thread required");
    }
    @Override public void start() {
        mainThread();
        if(closed) throw new IllegalStateException("Camera closed");
        if(running) return;
        running=true;
        processed=0;
        Choreographer.getInstance().postFrameCallback(this);
        capture.open(new Size(1280,720),0,false,true,inverted);
    }
    @Override public void stop() {
        mainThread();
        if(!running) return;
        running=false;
        Choreographer.getInstance().removeFrameCallback(this);
        capture.close();
        processor.reset();
    }
    @Override public void close() {
        mainThread();
        if(closed) return;
        closed=true;
        stop();
        capture.destroy();
    }
    @Override public void resetPlayer() {
        mainThread();
        minTime=SystemClock.elapsedRealtimeNanos();
        processor.reset();
    }
    @Override public void setTargets(Motion.Target... targets) {
        mainThread();
        processor.targets(targets);
    }
    @Override public long processedFrames() { mainThread(); return processed; }
    @Override public void doFrame(long vsync) {
        if(!running) return;
        Choreographer.getInstance().postFrameCallback(this);
        LivePose pose=capture.stats().pose;
        LivePose.Result result=pose==null?null:pose.poll();
        long now=SystemClock.elapsedRealtimeNanos();
        if(result!=null && result.received>=minTime && now-result.received<PlayerTracker.STALE) {
            if(processed++==0) capture.onFrame();
            processor.update(result.data,result.rows,result.received);
        } else processor.expire(now);
    }
    @Override public void connecting() {}
    @Override public void configured(String id,Size size,Range<Integer> range,int degrees) {}
    @Override public void deviceError() {} // state() already notified the host.
    @Override public void poseError(String message) { state(message,false); }
    @Override public void state(String message,boolean active) {
        if(!active && running) {
            stop();
            listener.onError(message);
        }
    }
}
