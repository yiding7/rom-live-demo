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
    private Capture.Stats source;
    private final int[] primary=new int[192*192],alternate=new int[192*192];
    private boolean yuvBusy;
    dev.romlive.motion.Motion.Listener observer;
    private boolean busy,failed;
    private long next,last,lastTexture=-1;

    FaceStream(AssetManager assets,Listener listener) {
        this.assets=assets;
        this.listener=listener;
    }
    void reset() {
        generation++;
        if(source!=null && source.face.getAndSet(null)!=null)yuvBusy=false;
        source=null;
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

    private static int channel(int n){return Math.max(0,Math.min(255,n>>8));}
    // Crop upright RGB directly from the next full-resolution sensor image before Image.close().
    static void sample(android.media.Image image,FaceEngine.Crop roi,boolean inverted,int[] pixels) {
        android.media.Image.Plane[] plane=image.getPlanes();
        java.nio.ByteBuffer y=plane[0].getBuffer(),u=plane[1].getBuffer(),v=plane[2].getBuffer();
        int w=image.getWidth(),h=image.getHeight(),yr=plane[0].getRowStride(),yp=plane[0].getPixelStride();
        int ur=plane[1].getRowStride(),up=plane[1].getPixelStride(),vr=plane[2].getRowStride(),vp=plane[2].getPixelStride();
        for(int j=0,k=0;j<192;j++){
            int row=(int)((roi.cy+((j+.5f)/192-.5f)*roi.side)*h/roi.rows);
            if(inverted)row=h-1-row;
            for(int i=0;i<192;i++,k++){
                int x=(int)((roi.cx+((i+.5f)/192-.5f)*roi.side)*w/640);
                if(inverted)x=w-1-x;
                if(x<0 || row<0 || x>=w || row>=h){pixels[k]=0;continue;}
                int a=298*((y.get(row*yr+x*yp)&255)-16)+128;
                int b=(u.get(row/2*ur+x/2*up)&255)-128,d=(v.get(row/2*vr+x/2*vp)&255)-128;
                pixels[k]=channel(a+409*d)<<16|channel(a-100*b-208*d)<<8|channel(a+516*b);
            }
        }
    }
    void request(Capture.Stats stats,boolean inverted,PlayerTracker player,int rows) {
        if(!enabled || failed)return;
        if(player.state!=PlayerTracker.State.READY || player.offset<0){if(owner!=0)reset();return;}
        if(owner!=player.id){reset();owner=player.id;}
        long now=SystemClock.elapsedRealtimeNanos();
        if(now<next || yuvBusy)return;
        next=now+80_000_000L;
        FaceEngine.Crop region=FaceEngine.Crop.from(player.filtered,0,rows);
        FaceEngine.Crop retry=FaceEngine.Crop.recovery(player.filtered,rows,region);
        float angle=PitchAssist.angle(player.filtered,rows);
        if(region==null && retry==null){missing("请正对镜头，露出双眼");return;}
        int token=generation;
        source=stats;
        yuvBusy=true;
        stats.face.set(image->{
            long time=SystemClock.elapsedRealtimeNanos();
            try{
                if(region!=null)sample(image,region,inverted,primary);
                if(retry!=null)sample(image,retry,inverted,alternate);
                worker.execute(()->{
                    try{
                        if(engine==null)engine=new FaceEngine(assets);
                        FaceSignals.Sample first=region==null?null:engine.infer(primary);
                        FaceSignals.Sample s=first==null && retry!=null?engine.infer(alternate):first;
                        main.post(()->{
                            yuvBusy=false;
                            finish(token,time,s,angle);
                            if(token==generation && observer!=null)observer.onFace(new dev.romlive.motion.Motion.Face(
                                    owner,time,signals.mouthOpenness,signals.headYaw,signals.headPitch,
                                    signals.headRoll,s==null?0:s.score,assisted));
                        });
                    }catch(IOException|RuntimeException|LinkageError e){failure(token,e);}
                });
            }catch(RuntimeException e){failure(token,e);}
        });
    }
    private void failure(int token,Throwable e){
        main.post(()->{
            yuvBusy=false;
            if(token==generation){failed=true;missing("面部推理失败，请重新开启");Log.e("RomFace","YUV",e);}
        });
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
        if(now-time>PlayerTracker.STALE) { missing("面部数据超时"); return; }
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
