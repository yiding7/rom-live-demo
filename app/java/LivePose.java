package dev.romlive.debug;

import android.content.res.AssetManager;
import android.media.Image;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** One camera generation. The camera owns Images, the worker exclusively owns its RKNN context. */
final class LivePose implements AutoCloseable {
    interface Listener {
        void poseError(String reason);
    }
    static final class Result {
        final long received, ready, timestamp;
        final int rows;
        final float[] data;
        private final Input retained;
        ByteBuffer pixels(){return retained==null?null:retained.pixels;}
        DisplayFrame display(){return retained!=null && retained.hasDisplay?retained.display:null;}
        final double prepMs, waitMs, inferMs;
        Result(Input input, long start, float[] output, boolean portraits) {
            retained=portraits?input:null;
            ready=SystemClock.elapsedRealtimeNanos();
            received=input.received;
            timestamp=input.timestamp;
            rows=input.rows;
            data=output;
            prepMs=(input.packed-received)/1e6;
            waitMs=(start-input.packed)/1e6;
            inferMs=(ready-start)/1e6;
        }
    }
    private static final class Input {
        final ByteBuffer pixels=ByteBuffer.allocateDirect(640*640*3);
        DisplayFrame display;
        boolean hasDisplay;
        long timestamp, received, packed;
        int rows;
    }
    final AtomicInteger submitted=new AtomicInteger(), replaced=new AtomicInteger();
    final AtomicInteger completed=new AtomicInteger(), withPeople=new AtomicInteger();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Listener listener;
    private final ExecutorService worker;
    private final boolean inverted,portraits;
    private final ArrayDeque<Input> pool=new ArrayDeque<>();
    private final AtomicReference<Result> newest=new AtomicReference<>();
    private volatile boolean stopped, failed, ready;
    // Only the SDK camera adapter requests full-resolution same-frame pixels.
    volatile boolean displayRequested;
    private Input pending;
    private boolean running;
    private PoseEngine engine;

    // Consume at vsync so results delivered during the last UI frame aren't queued.
    Result poll() { return stopped || failed ? null : newest.getAndSet(null); }

    LivePose(AssetManager assets, ExecutorService worker, Listener listener, boolean inverted) {
        this(assets,worker,listener,inverted,false);
    }

    LivePose(AssetManager assets, ExecutorService worker, Listener listener, boolean inverted, boolean portraits) {
        this.portraits=portraits;
        this.worker=worker;
        this.listener=listener;
        this.inverted=inverted;
        worker.execute(()->{
            if(stopped) return;
            try {
                engine=new PoseEngine(assets);
                // Packing, pending, inference, plus at most one published and one polled result.
                for(int i=0;i<(portraits?5:3);i++) pool.add(new Input());
                Log.i("RomLive","RKNN "+engine.versions()+" inverted="+inverted);
                ready=true;
            } catch(Exception | LinkageError e) { fail(e); }
        });
    }

    // Camera thread: at most one pending input, overwritten by the next complete RGB frame.
    void offer(Image image, long received) {
        if(!ready || stopped || failed) return;
        Input input;
        synchronized(this) { input=pool.poll(); }
        if(input==null) return;
        try {
            Image.Plane[] p=image.getPlanes();
            input.timestamp=image.getTimestamp();
            input.received=received;
            input.hasDisplay=portraits && displayRequested && image.getWidth()==DisplayFrame.WIDTH &&
                    image.getHeight()==DisplayFrame.HEIGHT;
            if(input.hasDisplay && input.display==null)input.display=new DisplayFrame(inverted);
            input.rows=PoseEngine.pack(p[0].getBuffer(),p[0].getRowStride(),p[0].getPixelStride(),
                    p[1].getBuffer(),p[1].getRowStride(),p[1].getPixelStride(),
                    p[2].getBuffer(),p[2].getRowStride(),p[2].getPixelStride(),
                    image.getWidth(),image.getHeight(),inverted,input.pixels,input.hasDisplay?input.display.yuv:null);
            if(input.rows<=0) throw new IllegalArgumentException("YUV layout");
            input.packed=SystemClock.elapsedRealtimeNanos();
            synchronized(this) {
                if(stopped || failed) return;
                if(pending!=null) {pool.add(pending); replaced.incrementAndGet();}
                pending=input;
                if(!running) {
                    running=true;
                    worker.execute(this::drain);
                }
            }
        } catch(RuntimeException | LinkageError e) { fail(e); }
    }

    private void drain() {
        while(true) {
            Input input;
            synchronized(this) {
                if(stopped || failed || pending==null) {running=false; return;}
                input=pending;
                pending=null;
            }
            boolean published=false;
            try {
                long start=SystemClock.elapsedRealtimeNanos();
                submitted.incrementAndGet();
                Result result=new Result(input,start,engine.run(input.pixels),portraits);
                completed.incrementAndGet();
                if(result.data.length>0) withPeople.incrementAndGet();
                synchronized(this){
                    if(stopped)return;
                    release(newest.getAndSet(result));
                    published=true;
                }
            } catch(RuntimeException | LinkageError e) { fail(e); }
            finally { if(!published || !portraits) synchronized(this) {pool.add(input);} }
        }
    }

    // Ownership passes to poll() or to the worker replacing an unread result, never both.
    synchronized void release(Result result) {
        if(result!=null && result.retained!=null)pool.add(result.retained);
    }

    private void fail(Throwable error) {
        failed=true;
        Log.e("RomLive","Pose failed",error);
        ui.post(()->{ if(!stopped) listener.poseError(error.getClass().getSimpleName()); });
    }

    public synchronized void close() {
        stopped=true;
        newest.set(null);
        pending=null;
        worker.execute(()->{if(engine!=null) engine.close();});
    }
}
