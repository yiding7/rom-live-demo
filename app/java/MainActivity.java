package dev.romlive.debug;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.util.*;
import android.view.*;
import android.widget.*;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

public final class MainActivity extends Activity implements Capture.Listener,
        TextureView.SurfaceTextureListener {
    private static final int DARK=0xff0b1016, PANEL=0xff151e28, SOFT=0xff222f3e,
            INK=0xfff0f5fa, MUTED=0xff9baec1, MINT=0xff65efc0, GOLD=0xffffc47a;
    private static final Size[] SIZES = {new Size(640,360), new Size(1280,720),
            new Size(1920,1080), new Size(1920,1200)};
    private static final int[] FPS = {0,30,60};
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView[] values = new TextView[5], sizes = new TextView[4], rates = new TextView[3];
    private float unit;
    private int resolution = 1, rate;
    private boolean mirror=true, grid, correct=true, invertedMount=true, analyze=true;
    private boolean paused, foreground, requested, live;
    private int sensorDegrees;
    private Switch correction;
    private TextView pauseBtn, badge, message, stream, telemetry, note;
    private TextureView texture;
    private FrameLayout viewport;
    private View guides;
    private Capture capture;
    private long lastTime;
    private int previousPreview, previousImages, previousRepeats;
    private final HandlerThread sensors = new HandlerThread("BoardStats");
    private Handler sensorHandler;
    private Capture.Stats previous;
    private final Runnable reopen = this::connect;
    private final Runnable verify = () -> {
        if(foreground && live && analyze && !grid)
            Alignment.check(getWindow(),guides,capture.stats(),main);
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        sensors.start();
        sensorHandler=new Handler(sensors.getLooper());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        unit = Math.min(dm.widthPixels / 1280f, dm.heightPixels / 680f);
        paused = getIntent().getBooleanExtra("paused", false);
        LinearLayout root = column();
        root.setBackgroundColor(DARK);
        root.setPadding(px(26),px(10),px(26),px(4));
        LinearLayout header = row();
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        header.addView(logo,px(39),px(39));
        header.addView(label("  ROM LIVE",24,INK,true));
        header.addView(label("    /    体感调试台",18,MUTED,false));
        spacer(header);
        header.addView(label(Build.MODEL.toUpperCase(Locale.ROOT)+"     /     ANDROID "+Build.VERSION.RELEASE+
                "     /     API "+Build.VERSION.SDK_INT+"       ",14,MUTED,true));
        TextView debug=label(" DEBUG  0.4 ",13,MINT,true);
        debug.setBackground(box(0xff173a35,5));
        header.addView(debug,px(104),px(28));
        header.addView(new View(this),px(18),1);
        TextView pose=button("骨骼自检   ›",this::showPose);
        pose.setSelected(true);
        style(pose,true);
        header.addView(pose,px(134),px(39));
        root.addView(header,-1,px(62));

        LinearLayout body = row();
        LinearLayout left = column();
        viewport = new FrameLayout(this);
        viewport.setBackgroundColor(0xff060a0f);
        texture = new TextureView(this);
        viewport.addView(texture);
        guides = new View(this) {
            final Paint line = new Paint();
            protected void onDraw(Canvas c) {
                float w=getWidth(),h=getHeight();
                line.setColor(0x80ffffff);
                line.setStrokeWidth(px(1));
                for(int i=1;i<=2;i++){
                    c.drawLine(w*i/3,0,w*i/3,h,line);
                    c.drawLine(0,h*i/3,w,h*i/3,line);
                }
                line.setColor(MINT);
                c.drawLine(w/2-px(10),h/2,w/2+px(10),h/2,line);
                c.drawLine(w/2,h/2-px(10),w/2,h/2+px(10),line);
            }
        };
        viewport.addView(guides);
        message = label("",20,MUTED,true);
        message.setBackgroundColor(0xff0e161f);
        viewport.addView(message);
        badge = label("",14,MINT,true);
        badge.setBackground(box(0xda0a151c,6));
        overlay(badge,Gravity.TOP|Gravity.START);
        stream = label("",14,INK,true);
        stream.setBackground(box(0xda0a151c,6));
        overlay(stream,Gravity.TOP|Gravity.END);
        left.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout metrics = row();
        metrics.setBackground(box(PANEL,10));
        String[] names={"预览 FPS","分析 FPS","帧间隔  ms","平均亮度  Y","采样重复 %"};
        for(int i=0;i<values.length;i++){
            if (i>0) {
                View separator=new View(this);
                separator.setBackgroundColor(SOFT);
                metrics.addView(separator,px(1),px(46));
            }
            LinearLayout field=column();
            field.setGravity(Gravity.CENTER);
            field.addView(label(names[i],15,MUTED,false));
            values[i]=label("—",30,i<2?MINT:INK,true);
            values[i].setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
            field.addView(values[i]);
            metrics.addView(field,new LinearLayout.LayoutParams(0,-1,1));
        }
        space(left,12);
        left.addView(metrics,-1,px(91));
        body.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        body.addView(new View(this),px(20),1);

        LinearLayout panel = column();
        panel.setBackground(box(PANEL,14));
        panel.setPadding(px(20),px(17),px(20),px(18));
        LinearLayout title=row();
        title.addView(label("采集设置",22,INK,true));
        spacer(title);
        title.addView(label("CAMERA 2",13,MINT,true));
        panel.addView(title,-1,px(34));
        spacer(panel);
        panel.addView(label("输入分辨率",15,MUTED,false));
        space(panel,8);
        LinearLayout resolutionRow=row();
        for(int i=0;i<sizes.length;i++){
            final int index=i;
            sizes[i]=button(SIZES[i].getHeight()+"p",() -> {
                if (resolution==index) return;
                resolution=index;
                if (index>=2 && rate==2) rate=0;
                restart();
            });
            addChoice(resolutionRow, sizes[i], i);
        }
        panel.addView(resolutionRow,-1,px(42));
        spacer(panel);
        panel.addView(label("自动曝光目标  /  FPS",15,MUTED,false));
        space(panel,8);
        LinearLayout fpsRow=row();
        for(int i=0;i<rates.length;i++){
            final int index=i;
            rates[i]=button(new String[]{"自动","15–30","30–60"}[i],() -> {
                if (rate!=index) { rate=index; restart(); }
            });
            addChoice(fpsRow,rates[i],i);
        }
        panel.addView(fpsRow,-1,px(42));
        spacer(panel);
        toggle(panel,"YUV 亮度分析",analyze,(v,on) -> { analyze=on; restart(); });
        correction=toggle(panel,"抵消相机旋转",correct,(v,on) -> { correct=on; render(); });
        toggle(panel,"倒装补偿  ·  180°",invertedMount,(v,on) -> { invertedMount=on; render(); });
        toggle(panel,"水平镜像",mirror,(v,on) -> { mirror=on; render(); });
        toggle(panel,"构图辅助线",grid,(v,on) -> { grid=on; render(); });
        spacer(panel);
        note=label("",14,MUTED,false);
        panel.addView(note,-1,px(30));
        space(panel,10);
        LinearLayout actions=row();
        pauseBtn=button("",() -> { paused=!paused; restart(); });
        addChoice(actions,pauseBtn,0);
        TextView retry=button("重连相机",() -> {
            paused=false;
            requested=false;
            restart();
        });
        addChoice(actions,retry,1);
        panel.addView(actions,-1,px(48));
        body.addView(panel,px(350),-1);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout footer=row();
        telemetry=label("",14,MUTED,false);
        footer.addView(telemetry);
        spacer(footer);
        footer.addView(label("相机模式   /   无实时推理",14,MUTED,false));
        root.addView(footer,-1,px(47));
        capture=new Capture(this,texture,this);
        texture.setSurfaceTextureListener(this);
        viewport.addOnLayoutChangeListener((v,a,b,c,d,e,f,g,h) -> fit());
        setContentView(root);
        render();
        state(paused?"已暂停":"待连接",false);
        if(saved==null && getIntent().getBooleanExtra("pose",false)) showPose();
    }

    private void showPose() {
        startActivity(new android.content.Intent(this,PoseActivity.class));
    }

    private int px(int n) { return Math.round(unit*n); }
    private LinearLayout column() {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void spacer(LinearLayout parent) {
        parent.addView(new View(this),new LinearLayout.LayoutParams(0,0,1));
    }
    private void space(LinearLayout parent,int h) { parent.addView(new View(this),1,px(h)); }
    private GradientDrawable box(int color,int radius) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(px(radius));
        return bg;
    }
    private TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this);
        v.setText(s);
        v.setGravity(Gravity.CENTER);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    private void overlay(TextView v,int gravity) {
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-2,px(33),gravity);
        p.setMargins(px(15),px(15),px(15),0);
        v.setPadding(px(12),0,px(12),0);
        viewport.addView(v,p);
    }
    private void addChoice(LinearLayout row,TextView v,int i) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);
        if(i>0) p.leftMargin=px(6);
        row.addView(v,p);
    }
    private TextView button(String text,Runnable action) {
        TextView v=label(text,16,INK,true);
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(t -> action.run());
        v.setOnFocusChangeListener((t,focused) -> style(v,v.isSelected()));
        style(v,false);
        return v;
    }
    private void style(TextView v,boolean selected) {
        v.setSelected(selected);
        v.setTextColor(selected?DARK:INK);
        GradientDrawable bg=box(selected?MINT:SOFT,8);
        if(v.isFocused()) bg.setStroke(px(3),GOLD);
        v.setBackground(bg);
    }
    private Switch toggle(LinearLayout parent,String text,boolean initial,
                          CompoundButton.OnCheckedChangeListener listener) {
        Switch v=new Switch(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(17));
        v.setTextColor(INK);
        v.setShowText(false);
        v.setSplitTrack(false);
        v.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        v.setSwitchMinWidth(px(58));
        v.setTrackTintList(null);
        v.setThumbTintList(null);
        StateListDrawable tracks=new StateListDrawable(), thumbs=new StateListDrawable();
        for(boolean on:new boolean[]{true,false}) {
            int[] states={on?android.R.attr.state_checked:-android.R.attr.state_checked};
            GradientDrawable track=box(on?MINT:0xff465869,16);
            track.setSize(px(58),px(30));
            track.setPadding(px(4),px(4),px(4),px(4));
            tracks.addState(states,track);
            GradientDrawable dot=box(on?DARK:INK,12);
            dot.setSize(px(22),px(22));
            thumbs.addState(states,new InsetDrawable(dot,0,px(4),0,px(4)));
        }
        v.setTrackDrawable(tracks);
        v.setThumbDrawable(thumbs);
        v.setFocusable(true);
        v.setOnFocusChangeListener((item,focus) -> {
            GradientDrawable bg=box(Color.TRANSPARENT,8);
            if(focus) bg.setStroke(px(2),GOLD);
            item.setBackground(bg);
        });
        v.setPadding(px(6),0,px(6),0);
        v.setChecked(initial);
        v.setOnCheckedChangeListener(listener);
        parent.addView(v,-1,px(44));
        return v;
    }

    private void render() {
        for(int i=0;i<sizes.length;i++) style(sizes[i],resolution==i);
        for(int i=0;i<rates.length;i++) style(rates[i],rate==i);
        rates[2].setEnabled(resolution<2);
        rates[2].setAlpha(resolution<2?1:0.35f);
        pauseBtn.setText(paused?"继续采集":"暂停采集");
        style(pauseBtn,true);
        guides.setVisibility(grid?View.VISIBLE:View.INVISIBLE);
        note.setText(analyze?"YUV 420   /   JNI 亮度采样":"仅预览   /   分析已关闭");
        fit();
        scheduleCheck();
    }
    private void scheduleCheck() {
        main.removeCallbacks(verify);
        if(live && analyze && !grid) main.postDelayed(verify,1000);
    }

    private void fit() {
        int w=viewport.getWidth(),h=viewport.getHeight();
        if(w==0 || h==0) return;
        Size s=SIZES[resolution];
        // On this board TextureView applies the external HAL's sensor orientation.
        // Fixed mounting puts the subject upside down in the YUV frame.
        // Mount correction is independent of the HAL orientation and screen-space mirror.
        int rotation=(invertedMount?180:0)-(correct?sensorDegrees:0);
        boolean swap=rotation%180!=0;
        boolean portrait=(sensorDegrees+rotation)%180!=0;
        float ratio=portrait?(float)s.getHeight()/s.getWidth():(float)s.getWidth()/s.getHeight();
        int tw=Math.min(w,Math.round(h*ratio)), th=Math.min(h,Math.round(w/ratio));
        texture.setRotation(rotation);
        texture.setScaleX(mirror && !swap?-1:1);
        texture.setScaleY(mirror && swap?-1:1);
        center(texture,swap?th:tw,swap?tw:th);
        center(guides,tw,th);
    }
    private void center(View child,int width,int height) {
        if(child.getLayoutParams().width!=width || child.getLayoutParams().height!=height)
            child.setLayoutParams(new FrameLayout.LayoutParams(width,height,Gravity.CENTER));
    }

    @Override public void state(String text,boolean active) {
        live=active;
        scheduleCheck();
        badge.setText(active?"●  LIVE":paused?"Ⅱ  PAUSED":"●  CAMERA");
        badge.setTextColor(active?MINT:GOLD);
        message.setText(text);
        message.setVisibility(active?View.GONE:View.VISIBLE);
        if(!active) {
            for(TextView v:values) v.setText("—");
            stream.setText("USB   /   "+SIZES[resolution]);
        }
        Log.i("RomLive",text);
    }
    @Override public void configured(String id,Size size,Range<Integer> range,int degrees) {
        sensorDegrees=degrees;
        correction.setText("抵消相机旋转  ·  "+degrees+"°");
        fit();
        stream.setText("USB  "+id+"    /    "+size.toString().replace("x"," × "));
        Log.i("RomLive","camera="+id+" size="+size+" AE="+range+" YUV="+analyze+
                " sensor="+degrees+" display="+getWindowManager().getDefaultDisplay().getRotation()*90);
    }

    private void restart() {
        main.removeCallbacks(reopen);
        capture.close();
        render();
        state(paused?"已暂停   ·   相机已释放":"连接中",false);
        if(!paused && foreground) main.postDelayed(reopen,300);
    }
    private void connect() {
        if(!foreground || paused || !texture.isAvailable()) return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            state("需要相机权限，授权后重连",false);
            if(!requested) {
                requested=true;
                requestPermissions(new String[]{Manifest.permission.CAMERA},1);
            }
            return;
        }
        capture.open(SIZES[resolution],FPS[rate],analyze);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results) {
        super.onRequestPermissionsResult(code,names,results);
        if(code==1 && foreground) restart();
    }
    @Override protected void onResume() {
        super.onResume();
        foreground=true;
        restart();
        main.post(tick);
    }
    @Override protected void onPause() {
        foreground=false;
        main.removeCallbacks(verify);
        main.removeCallbacks(tick);
        main.removeCallbacks(reopen);
        capture.close();
        super.onPause();
    }
    @Override protected void onDestroy() {
        capture.destroy();
        sensors.quitSafely();
        super.onDestroy();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h) { restart(); }
    public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h) { fit(); }
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { capture.close(); return true; }
    public void onSurfaceTextureUpdated(SurfaceTexture t) { capture.onFrame(); }

    private static String num(double v) { return String.format(Locale.US,"%.1f",v); }
    private static String temperature() {
        try(BufferedReader f=new BufferedReader(new FileReader("/sys/class/thermal/thermal_zone0/temp"))) {
            return "     /     SoC  "+num(Double.parseDouble(f.readLine())/1000)+" °C";
        } catch(Exception ignored) { return ""; }
    }
    private static String npu() {
        try(BufferedReader f=new BufferedReader(new FileReader("/sys/kernel/debug/rknpu/load"))) {
            java.util.regex.Matcher match=java.util.regex.Pattern.compile("(\\d+)%").matcher(f.readLine());
            StringBuilder cores=new StringBuilder("     /     NPU  ");
            for(int i=0;i<3;i++) {
                if (!match.find()) return "";
                if (i!=0) cores.append(" · ");
                cores.append(match.group());
            }
            return cores.toString();
        } catch(Exception ignored) { return ""; }
    }
    private void boardStats() {
        ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        String chip=Build.VERSION.SDK_INT>=31?Build.SOC_MODEL:Build.HARDWARE;
        String text=chip+"     /     RAM 可用  "+num(m.availMem/1073741824.0)+" GiB"+
                temperature()+npu();
        main.post(() -> {
            if(foreground) telemetry.setText(text+"     /     显示  "+
                    Math.round(getWindowManager().getDefaultDisplay().getRefreshRate())+" Hz");
        });
    }
    private final Runnable tick = new Runnable() {
        public void run() {
            Capture.Stats stats=capture.stats();
            long now=SystemClock.elapsedRealtime();
            double seconds=(now-lastTime)/1000.0;
            int images=stats.images.get();
            int repeats=stats.repeats.get();
            if(live && stats==previous && seconds>0) {
                boolean fresh=images>previousImages;
                values[0].setText(num((stats.preview-previousPreview)/seconds));
                values[1].setText(analyze?num((images-previousImages)/seconds):"—");
                values[2].setText(fresh && stats.gapMs>0?num(stats.gapMs):"—");
                values[3].setText(fresh && stats.y>=0?num(stats.y):"—");
                values[4].setText(fresh?num(100.0*(repeats-previousRepeats)/(images-previousImages)):"—");
                boolean stalled=stats.preview==previousPreview || (analyze && !fresh);
                badge.setText(stalled?"●  等待帧":"●  LIVE");
                badge.setTextColor(stalled?GOLD:MINT);
                Log.i("RomLive","preview="+values[0].getText()+" yuv="+values[1].getText()+
                        " gapMs="+values[2].getText()+" meanY="+values[3].getText()+
                        " repeatPct="+values[4].getText());
            }
            previous=stats;
            previousPreview=stats.preview;
            previousImages=images;
            previousRepeats=repeats;
            lastTime=now;
            sensorHandler.post(MainActivity.this::boardStats);
            main.postDelayed(this,1000);
        }
    };
}
