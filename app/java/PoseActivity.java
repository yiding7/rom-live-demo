package dev.romlive.debug;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;

public final class PoseActivity extends Activity {
    private static final int BG=0xff0b1016, PANEL=0xff151e28, SOFT=0xff243240,
            FG=0xfff0f5fa, MUTE=0xffa6bacc, MINT=0xff65efc0, GOLD=0xffffc47a;
    private static final int WARM=30, RUNS=300;
    private static final String TAG="RomPose";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> job;
    private float unit;
    private SampleView sample;
    private TextView status, runtime, people, valid, p50, p95, progress, rerun, overlay;
    private ProgressBar bar;
    private int generation;
    private boolean completed;
    private int px(int v){return Math.round(v*unit);}

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        DisplayMetrics dm=getResources().getDisplayMetrics();
        unit=Math.min(dm.widthPixels/1280f,dm.heightPixels/680f);
        LinearLayout page=layout(true);
        page.setBackgroundColor(BG);
        page.setPadding(px(26),px(10),px(26),px(20));
        LinearLayout top=layout(false);
        top.addView(button("‹   返回相机",this::finish),px(132),px(41));
        top.addView(text("    ROM LIVE   /   骨骼自检",23,FG,true));
        gap(top);
        top.addView(text("RK3588S    /    DEBUG  "+Release.VERSION,15,MINT,true));
        page.addView(top,-1,px(61));
        LinearLayout body=layout(false);
        sample=new SampleView();
        body.addView(sample,new LinearLayout.LayoutParams(0,-1,1));
        body.addView(new View(this),px(20),1);
        LinearLayout panel=layout(true);
        panel.setBackground(box(PANEL));
        panel.setPadding(px(27),px(20),px(27),px(23));
        LinearLayout title=layout(false);
        title.addView(text("YOLOv8 Pose",26,FG,true));
        gap(title);
        status=text("准备中",17,GOLD,true);
        title.addView(status);
        panel.addView(title,-1,px(40));
        panel.addView(text("静态样图    /    RGB 640 × 640    /    INT8 + FP16",16,MUTE,false),-1,px(34));
        gap(panel);
        runtime=text("正在查询运行库与驱动",16,FG,false);
        panel.addView(runtime,-1,px(35));
        gap(panel);
        LinearLayout counts=layout(false);
        people=metric(counts,"检测人数",false);
        valid=metric(counts,"有效关节  /  置信度 ≥ 0.5",false);
        panel.addView(counts,-1,px(96));
        panel.addView(new View(this),1,px(10));
        LinearLayout times=layout(false);
        p50=metric(times,"推理与解码  P50  ·  ms",true);
        p95=metric(times,"推理与解码  P95  ·  ms",true);
        panel.addView(times,-1,px(96));
        gap(panel);
        progress=text("",16,MUTE,false);
        panel.addView(progress,-1,px(48));
        bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(RUNS);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        panel.addView(bar,-1,px(16));
        panel.addView(text("17 点 / 人   ·   仅绘制有效关节   ·   样图不使用相机",15,MUTE,false),-1,px(44));
        gap(panel);
        LinearLayout controls=layout(false);
        overlay=button("隐藏骨架",() -> {
            sample.drawPose=!sample.drawPose;
            sample.invalidate();
            overlay.setText(sample.drawPose?"隐藏骨架":"显示骨架");
        });
        controls.addView(overlay,new LinearLayout.LayoutParams(0,-1,1));
        controls.addView(new View(this),px(14),1);
        rerun=button("重新自检",this::start);
        controls.addView(rerun,new LinearLayout.LayoutParams(0,-1,1));
        panel.addView(controls,-1,px(50));
        body.addView(panel,px(570),-1);
        page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(page);
    }

    @Override protected void onResume() {
        super.onResume();
        if(!completed) start();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    @Override protected void onPause(){
        generation++;
        if(job!=null) job.cancel(true);
        super.onPause();
    }
    @Override protected void onDestroy(){ worker.shutdownNow(); super.onDestroy(); }

    private void start(){
        int token=++generation;
        completed=false;
        rerun.setEnabled(false);
        rerun.setText("测试中…");
        rerun.setAlpha(.55f);
        status.setText("●  加载中");
        status.setTextColor(GOLD);
        progress.setText("准备静态样图");
        runtime.setText("正在查询运行库与驱动");
        bar.setProgress(0);
        for(TextView v:new TextView[]{people,valid,p50,p95}) v.setText("—");
        sample.data=null;
        sample.invalidate();
        job=worker.submit(()->test(token));
    }

    private void update(int token,Runnable fn) {
        runOnUiThread(()->{ if(token==generation) fn.run(); });
    }
    private void finishTest(boolean ok,String msg) {
        completed=true;
        status.setText(ok?"●  自检通过":"●  自检失败");
        status.setTextColor(ok?MINT:GOLD);
        progress.setText(msg);
        rerun.setText("重新自检");
        rerun.setEnabled(true);
        rerun.setAlpha(1f);
    }
    private void test(int token) {
        try(InputStream input=getAssets().open("bus.jpg")) {
            Bitmap image=BitmapFactory.decodeStream(input);
            ByteBuffer rgb=PoseEngine.rgb(image);
            update(token,()->{sample.image=image; sample.invalidate();});
            try(PoseEngine engine=new PoseEngine(getAssets())) {
                String versions=engine.versions();
                Log.i(TAG,"backend=RKNN "+versions);
                String[] parts=versions.split("[|]");
                update(token,()->{
                    runtime.setText("NPU   /   RKNN "+parts[0].split(" ")[0]+"     ·     驱动 "+parts[1]);
                    status.setText("●  预热中");
                    progress.setText("预热 "+WARM+" 次，随后计时 "+RUNS+" 次");
                });
                double[] ms=new double[RUNS];
                for(int step=-WARM;step<RUNS;step++) {
                    if(Thread.currentThread().isInterrupted()) return;
                    long t=SystemClock.elapsedRealtimeNanos();
                    float[] result=engine.run(rgb);
                    double elapsed=(SystemClock.elapsedRealtimeNanos()-t)/1e6;
                    int n=PoseEngine.checkSample(result);
                    if(step==-WARM) {
                        Log.i(TAG,"people="+result.length/PoseEngine.STRIDE+" valid="+n+" joints="+result.length/PoseEngine.STRIDE*17);
                        for(int p=0;p<result.length;p+=PoseEngine.STRIDE)
                            Log.i(TAG,"box="+Arrays.toString(Arrays.copyOfRange(result,p,p+5)));
                        update(token,()->{
                            sample.data=result;
                            sample.invalidate();
                            people.setText(String.valueOf(result.length/PoseEngine.STRIDE));
                            valid.setText(n+" / "+(result.length/PoseEngine.STRIDE*17));
                        });
                    }
                    if(step<0) continue;
                    ms[step]=elapsed;
                    final int count=step+1;
                    if(count==1 || count%10==0) update(token,()->{
                        status.setText("●  计时中");
                        progress.setText("预热 "+WARM+" 次完成     ·     计时 "+count+" / "+RUNS);
                        bar.setProgress(count);
                    });
                }
                Arrays.sort(ms);
                String median=format(ms[(RUNS-1)/2]), tail=format(ms[(int)Math.ceil(.95*RUNS)-1]);
                Log.i(TAG,"PASS warmup="+WARM+" runs="+RUNS+" p50Ms="+median+" p95Ms="+tail);
                update(token,()->{
                    p50.setText(median);
                    p95.setText(tail);
                    finishTest(true,"预热 "+WARM+" 次     ·     "+RUNS+" / "+RUNS+" 次输出通过校验");
                });
            }
        } catch(Exception | LinkageError e) {
            Log.e(TAG,"FAIL",e);
            update(token,()->finishTest(false,e.toString()));
        }
    }
    private static String format(double v){return String.format(Locale.US,"%.2f",v);}
    private LinearLayout layout(boolean column) {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void gap(LinearLayout l){l.addView(new View(this),new LinearLayout.LayoutParams(0,0,1));}
    private GradientDrawable box(int color){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(px(11));
        return bg;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this);
        v.setText(s);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        v.setGravity(Gravity.CENTER_VERTICAL);
        if(bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    private TextView button(String s,Runnable click) {
        TextView v=text(s,17,FG,true);
        v.setGravity(Gravity.CENTER);
        v.setFocusable(true);
        v.setBackground(box(SOFT));
        v.setOnClickListener(view->click.run());
        v.setOnFocusChangeListener((view,focus)->{
            v.setTextColor(focus?BG:FG);
            v.setBackground(box(focus?MINT:SOFT));
        });
        return v;
    }
    private TextView metric(LinearLayout parent,String title,boolean accent){
        if(parent.getChildCount()>0) parent.addView(new View(this),px(12),1);
        LinearLayout field=layout(true);
        field.setBackground(box(BG));
        field.setPadding(px(17),0,0,0);
        field.addView(text(title,15,MUTE,false));
        TextView result=text("—",32,accent?MINT:FG,true);
        result.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        field.addView(result);
        parent.addView(field,new LinearLayout.LayoutParams(0,-1,1));
        return result;
    }

    private final class SampleView extends View {
        Bitmap image;
        float[] data;
        boolean drawPose=true;
        final int[] colors={MINT,0xff72c9ff,GOLD};
        final int[][] edges={{0,1},{0,2},{1,3},{2,4},{5,6},{5,7},{7,9},{6,8},{8,10},
                {5,11},{6,12},{11,12},{11,13},{13,15},{12,14},{14,16}};
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        SampleView(){super(PoseActivity.this);setBackgroundColor(0xff060a0f);}
        private boolean visible(int i) {
            return data[i+2]>=PoseEngine.MIN_SCORE && data[i]>=0 && data[i]<640 &&
                    data[i+1]>=0 && data[i+1]<640;
        }
        @Override protected void onDraw(Canvas c) {
            if(image==null) return;
            int w=Math.min(getWidth(),getHeight());
            c.save();
            c.translate((getWidth()-w)/2f,(getHeight()-w)/2f);
            c.scale(w/640f,w/640f);
            c.drawBitmap(image,null,new Rect(0,0,640,640),null);
            if(drawPose && data!=null) for(int p=0;p<data.length;p+=PoseEngine.STRIDE) {
                int id=p/PoseEngine.STRIDE;
                int color=colors[id%colors.length];
                ink.setColor(color);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(1.6f);
                c.drawRect(data[p],data[p+1],data[p+2],data[p+3],ink);
                ink.setStyle(Paint.Style.FILL);
                c.drawRoundRect(data[p],data[p+1]-24,data[p]+68,data[p+1],4,4,ink);
                ink.setColor(BG); ink.setTextSize(14); ink.setTypeface(Typeface.DEFAULT_BOLD);
                c.drawText("P"+(id+1)+"  "+Math.round(100*data[p+4])+"%",data[p]+5,data[p+1]-7,ink);
                for(int[] pair:edges) {
                    int a=p+5+3*pair[0],b=p+5+3*pair[1];
                    if(!visible(a)||!visible(b)) continue;
                    ink.setColor(0xb009121a); ink.setStrokeWidth(5);
                    c.drawLine(data[a],data[a+1],data[b],data[b+1],ink);
                    ink.setColor(color); ink.setStrokeWidth(3);
                    c.drawLine(data[a],data[a+1],data[b],data[b+1],ink);
                }
                for(int i=p+5;i<p+PoseEngine.STRIDE;i+=3) if(visible(i)) {
                    ink.setColor(BG);
                    c.drawCircle(data[i],data[i+1],4.7f,ink);
                    ink.setColor(color);
                    c.drawCircle(data[i],data[i+1],3.2f,ink);
                }
            }
            c.restore();
        }
    }
}
