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

/** Camera2 adapter with optional same-frame camera imagery. */
public final class CameraInput implements MotionCamera,Capture.Listener,Choreographer.FrameCallback {
    private final Capture capture;
    private final MotionProcessor processor;
    private final Motion.Listener listener;
    private final boolean inverted,portraits;
    private final FramingSampler framing;
    private final FaceStream face;
    private boolean running,closed;
    private long minTime,processed;

    public CameraInput(Context context,boolean inverted,Motion.Listener listener) {
        this(context,inverted,listener,new Motion.Options(false,false,false));
    }
    public CameraInput(Context context,boolean inverted,Motion.Listener listener,Motion.Options options) {
        this(context,inverted,listener,options,null);
    }
    public CameraInput(Context context,boolean inverted,Motion.Listener listener,Motion.Options options,
                       Motion.FramingPreview preview) {
        mainThread();
        this.listener=Objects.requireNonNull(listener);
        this.inverted=inverted;
        framing=preview==null?null:new FramingSampler(preview);
        portraits=options.playerView!=Motion.PlayerView.OFF || framing!=null;
        processor=new MotionProcessor(listener);
        processor.playerView=options.playerView;
        processor.areaEnabled=options.handArea;
        processor.sportsEnabled=options.sports;
        face=options.face?new FaceStream(context.getAssets(),this::mouth):null;
        if(face!=null)face.observer=listener;
        capture=new Capture(context.getApplicationContext(),null,this);
    }
    private void mouth(FaceSignals.Event event,int id,long time,float value){
        if(running && processor.tracker.id==id && processor.tracker.state==PlayerTracker.State.READY)
            listener.onAction(new Motion.Event(Motion.Action.valueOf(event.name()),Motion.Hand.NONE,null,
                    id,time,face.score));
    }
    @Override public boolean calibrateFace(){mainThread();return face!=null && face.calibrate();}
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
        capture.open(new Size(1280,720),0,false,true,inverted,portraits);
    }
    @Override public void stop() {
        mainThread();
        if(!running) return;
        running=false;
        if(framing!=null)framing.reset();
        Choreographer.getInstance().removeFrameCallback(this);
        capture.close();
        if(face!=null)face.reset();
        processor.reset();
    }
    @Override public void close() {
        mainThread();
        if(closed) return;
        closed=true;
        stop();
        if(face!=null)face.close();
        capture.destroy();
    }
    @Override public void resetPlayer() {
        mainThread();
        minTime=SystemClock.elapsedRealtimeNanos();
        if(framing!=null)framing.reset();
        if(face!=null)face.reset();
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
        if(pose!=null && processed==0)pose.displayRequested=portraits;
        LivePose.Result result=pose==null?null:pose.poll();
        long now=SystemClock.elapsedRealtimeNanos();
        try {
            if(result!=null && result.received>=minTime && now-result.received<PlayerTracker.STALE) {
                if(processed++==0) capture.onFrame();
                processor.update(result.data,result.rows,result.received,result.pixels(),result.display());
                if(running && result.received>=minTime) {
                    boolean preview=framing!=null &&
                            framing.offer(result.pixels(),result.rows,result.received,result.display());
                    pose.displayRequested=preview || processor.playerView!=Motion.PlayerView.OFF;
                }
                if(running && face!=null)face.request(capture.stats(),inverted,processor.tracker,result.rows);
            } else processor.expire(now);
        } finally {
            if(result!=null && portraits)pose.release(result);
        }
        if(face!=null) {
            if(processor.tracker.state!=PlayerTracker.State.READY)face.reset();
            else face.expire(now);
        }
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
