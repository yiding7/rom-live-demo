package dev.romlive.debug;

import android.content.res.AssetManager;
import android.media.Image;
import android.os.SystemClock;
import dev.romlive.motion.Motion;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Adapter for the pinned AAR when the host already owns a Camera2 YUV stream. */
public final class PreviewTracking implements AutoCloseable {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LivePose pose;
    private final MotionProcessor processor;

    public PreviewTracking(AssetManager assets,boolean inverted,boolean portraits,Motion.Listener listener){
        processor=new MotionProcessor(listener);
        pose=new LivePose(assets,worker,listener::onError,inverted,portraits);
        pose.displayRequested=portraits;
    }

    /** Call before the owner closes the image. The worker receives only a packed copy. */
    public void offer(Image image,long receivedNs){pose.offer(image,receivedNs);}

    /** Main thread, once per display frame. */
    public void poll(){
        LivePose.Result result=pose.poll();
        long now=SystemClock.elapsedRealtimeNanos();
        try{
            if(result!=null && now-result.received<PlayerTracker.STALE)
                processor.update(result.data,result.rows,result.received,result.pixels(),result.display());
            else processor.expire(now);
        }finally{
            pose.release(result);
        }
    }

    /** Stop submitting images before closing on the main thread. */
    @Override public void close(){
        pose.close();
        worker.shutdown();
        processor.reset();
    }
}
