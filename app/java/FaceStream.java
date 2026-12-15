package dev.romlive.debug;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.TextureView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Debug preview sampler. All state except the interpreter belongs to the main thread.
 * The bitmap is exclusively loaned to the worker until finish() runs. */
final class FaceStream implements AutoCloseable {
    interface Listener { void event(FaceSignals.Event event,int player,long time,float openness); }
    final FaceSignals signals=new FaceSignals();
    private final PitchAssist pitch=new PitchAssist();
    private float lastAngle;
    boolean assisted;
    boolean enabled=true;
    String hint="等待锁定主玩家";
    float score;
    long latency;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"FaceMesh"));
    private final Listener listener;
    private final AssetManager assets;
    private FaceEngine engine;
    private Bitmap buffer;
    private int generation,owner;
    private boolean busy,failed;
    private long next,last,lastTexture=-1;

    FaceStream(AssetManager assets,Listener listener) {
        this.assets=assets;
        this.listener=listener;
    }
    void reset() {
        generation++;
        owner=0;
        last=next=0;
        lastTexture=-1;
        signals.reset();
        pitch.clear();
        assisted=false;
        hint="等待锁定主玩家";
    }
    boolean calibrate() {
        if(!signals.calibrate()) return false;
        pitch.clear();
        pitch.observe(last,lastAngle,0,0);
        return true;
    }
    void enable(boolean on) {
        reset();
        failed=false;
        enabled=on;
    }
    void expire(long now) {
        if(last!=0 && now-last>FaceSignals.MAX_GAP) missing("面部数据超时");
    }
    private void missing(String why) {
        last=0;
        signals.missing();
        assisted=false;
        hint=why;
    }

    void offer(TextureView texture,Size size,int rotation,PlayerTracker player,int rows) {
        if(!enabled || failed) return;
        if(player.state!=PlayerTracker.State.READY || player.offset<0) {
            if(owner!=0) reset();
            return;
        }
        if(owner!=player.id) { reset(); owner=player.id; }
        long now=SystemClock.elapsedRealtimeNanos();
        if(busy || now<next || !texture.isAvailable()) return;
        next=now+80_000_000L;
        FaceEngine.Crop region=FaceEngine.Crop.from(player.filtered,0,rows);
        FaceEngine.Crop retry=FaceEngine.Crop.recovery(player.filtered,rows,region);
        float angle=PitchAssist.angle(player.filtered,rows);
        if(region==null && retry==null) { missing("请正对镜头，露出双眼"); return; }
        long stamp=texture.getSurfaceTexture().getTimestamp();
        if(lastTexture==stamp) return;
        lastTexture=stamp;
        boolean swap=rotation%180!=0;
        int w=swap?size.getHeight():size.getWidth(), h=swap?size.getWidth():size.getHeight();
        if(buffer==null || buffer.getWidth()!=w || buffer.getHeight()!=h) {
            if(buffer!=null) buffer.recycle();
            buffer=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        }
        Bitmap frame=texture.getBitmap(buffer);
        if(frame==null) { missing("等待预览帧"); return; }
        busy=true;
        int token=generation;
        worker.execute(()->{
            try {
                if(engine==null) engine=new FaceEngine(assets);
                FaceSignals.Sample sample=engine.detect(frame,region,retry,rotation);
                main.post(()->finish(token,now,sample,angle));
            } catch(IOException | RuntimeException | LinkageError e) {
                Log.e("RomFace","Face Mesh unavailable",e);
                main.post(()->{
                    busy=false;
                    if(token!=generation) return;
                    failed=true;
                    missing("面部推理失败，请重新开启");
                });
            }
        });
    }
    private void finish(int token,long time,FaceSignals.Sample sample,float angle) {
        busy=false;
        long now=SystemClock.elapsedRealtimeNanos();
        if(token!=generation) return;
        if(now-time>PoseOverlay.MAX_NS) { missing("面部数据超时"); return; }
        if(sample==null) {
            missing("未确认人脸，请正对镜头");
            float estimate=pitch.estimate(time,angle);
            if(Float.isFinite(estimate)) {
                assisted=true;
                signals.headPitch=estimate;
                hint="P1  #"+owner+"    /    俯仰辅助";
                last=time;
            }
            return;
        }
        assisted=false;
        lastAngle=angle;
        last=time;
        latency=(now-time)/1_000_000;
        score=sample.score;
        hint="P1  #"+owner;
        FaceSignals.Event event=signals.update(owner,time,sample);
        pitch.observe(time,angle,signals.headPitch,signals.headYaw);
        if(event!=null) listener.event(event,owner,time,signals.mouthOpenness);
    }
    public void close() {
        reset();
        worker.execute(()->{ if(engine!=null) engine.close(); });
        worker.shutdown();
    }
}
