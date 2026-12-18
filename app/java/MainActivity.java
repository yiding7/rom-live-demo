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
import dev.romlive.motion.Motion;

public final class MainActivity extends Activity implements Capture.Listener,
        TextureView.SurfaceTextureListener {
    private static final int DARK=0xff0b1016, PANEL=0xff151e28, SOFT=0xff222f3e,
            INK=0xfff0f5fa, MUTED=0xff9baec1, MINT=0xff65efc0, GOLD=0xffffc47a;
    private static final Size[] SIZES = {new Size(640,360), new Size(1280,720),
            new Size(1920,1080), new Size(1920,1200)};
    private static final int[] FPS = {0,30,60};
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView[] values = new TextView[5], sizes = new TextView[4], rates = new TextView[3];
    private final TextView[] captions=new TextView[5];
    private static final String[] CAMERA_NAMES={"预览 FPS","分析 FPS","帧间隔  ms","平均亮度  Y","采样重复 %"};
    private static final String[] POSE_NAMES={"预览 FPS","推理 FPS","检测人数","主玩家关节","推理  ms"};
    private static final Motion.Target[] TARGETS={
            new Motion.Target("A",.68f,.38f,.075f),new Motion.Target("B",.32f,.38f,.075f)};
    private static final String[] ACTION_NAMES={"举手","挥手触碰","下蹲","左移","右移","张嘴","闭嘴","跳跃","保龄出手","投篮出手"};
    private final boolean[] enabledActions={true,true,true,true,true,true,true,true,true,true};
    private FaceStream face;
    private LinearLayout facePanel;
    private TextView faceTab,faceStatus,faceQuality,mouth,yaw,pitch,roll,faceEvent,zero;
    private ProgressBar openness;
    private int poseRows=360;
    private final HandContact contact=new HandContact(this::actionEvent,TARGETS);
    final MotionProcessor motion=new MotionProcessor(new Motion.Listener() {
        public void onTracking(Motion.State state,int id,String reason) { playerEvent(state,id,reason); }
        public void onFrame(Motion.Frame frame) {
            frameInput(frame);
        }
        public void onPlayerLost(int id){recovery.lost(id);}
        public void onAction(Motion.Event e) { actionEvent(e); }
    });
    private final PlayerTracker player=motion.tracker;
    private TextView actionFilter, head;
    private boolean printActions=true;
    private LinearLayout trackingPanel, cameraPanel;
    private TextView trackingTab, cameraTab, playerName, playerHint, playerCounts, baseSize, baseLegs;
    private final TextView[] events=new TextView[3];
    private ProgressBar progress;
    private long nextPanelUpdate, minReceived;
    private int trackedFrames, completeFrames;
    private boolean poseEnabled=true;
    private PoseOverlay skeleton;
    private TextView poseStatus;
    private Switch scoreSwitch;
    private LivePose.Result latest;
    private int prevDone,prevValid,prevSubmitted,prevDropped,validJoints;
    private String poseFailure;
    private float unit;
    private int resolution = 1, rate, retries;
    private boolean mirror=true, grid, correct=true, invertedMount=false, analyze=true;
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
        if(foreground && live && analyze && !grid && !poseEnabled)
            Alignment.check(getWindow(),guides,capture.stats(),main);
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        sensors.start();
        sensorHandler=new Handler(sensors.getLooper());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        unit = Math.min(dm.widthPixels / 1280f, dm.heightPixels / 680f);
        invertedMount = getIntent().getBooleanExtra("inverted", false);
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
        TextView debug=label(" DEBUG  0.9.1 ",13,MINT,true);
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
        skeleton=new PoseOverlay(this,unit);
        skeleton.contact=contact;
        skeleton.tracker=player;
        viewport.addView(skeleton);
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
        for(int i=0;i<values.length;i++){
            if (i>0) {
                View separator=new View(this);
                separator.setBackgroundColor(SOFT);
                metrics.addView(separator,px(1),px(46));
            }
            LinearLayout field=column();
            field.setGravity(Gravity.CENTER);
            captions[i]=label("",15,MUTED,false);
            field.addView(captions[i]);
            values[i]=label("—",30,i<2?MINT:INK,true);
            values[i].setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
            field.addView(values[i]);
            metrics.addView(field,new LinearLayout.LayoutParams(0,-1,1));
        }
        space(left,12);
        left.addView(metrics,-1,px(91));
        body.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        body.addView(new View(this),px(20),1);

        LinearLayout sidebar=column();
        sidebar.setBackground(box(PANEL,14));
        sidebar.setPadding(px(20),px(17),px(20),px(18));
        LinearLayout title=row();
        motion.sportsEnabled=true;
        face=new FaceStream(getAssets(),this::mouthEvent);
        trackingTab=button("玩家跟踪",()->selectPanel(0));
        faceTab=button("面部",()->selectPanel(1));
        cameraTab=button("采集设置",()->selectPanel(2));
        addChoice(title,trackingTab,0);
        addChoice(title,faceTab,1);
        addChoice(title,cameraTab,2);
        recoveryTab=button("恢复",()->selectPanel(3));
        addChoice(title,recoveryTab,3);
        for(TextView tab:new TextView[]{trackingTab,faceTab,cameraTab,recoveryTab})
            tab.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(14));
        sidebar.addView(title,-1,px(37));
        trackingPanel=makeTrackingPanel();
        sidebar.addView(trackingPanel,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout panel=cameraPanel=column();
        sidebar.addView(panel,new LinearLayout.LayoutParams(-1,0,1));
        facePanel=makeFacePanel();
        sidebar.addView(facePanel,new LinearLayout.LayoutParams(-1,0,1));
        recoveryPanel=makeRecoveryPanel();
        sidebar.addView(recoveryPanel,new LinearLayout.LayoutParams(-1,0,1));
        selectPanel(getIntent().getBooleanExtra("recovery",false)?3:0);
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
        toggle(panel,"实时骨骼",poseEnabled,(v,on) -> { poseEnabled=on; restart(); });
        scoreSwitch=toggle(panel,"关节分数",false,(v,on) -> { skeleton.scores=on; skeleton.invalidate(); });
        toggle(panel,"YUV 亮度分析",analyze,(v,on) -> { analyze=on; restart(); });
        correction=toggle(panel,"抵消相机旋转",correct,(v,on) -> { correct=on; render(); });
        toggle(panel,"倒装补偿  ·  180°",invertedMount,(v,on) -> {
            invertedMount=on;
            if(poseEnabled) restart(); else render();
        });
        toggle(panel,"水平镜像",mirror,(v,on) -> { mirror=on; render(); });
        toggle(panel,"构图辅助线",grid,(v,on) -> { grid=on; render(); });
        spacer(panel);
        note=label("",14,MUTED,false);
        panel.addView(note,-1,px(30));
        space(sidebar,10);
        LinearLayout actions=row();
        pauseBtn=button("",() -> { paused=!paused; restart(); });
        addChoice(actions,pauseBtn,0);
        TextView retry=button("重连相机",() -> {
            paused=false;
            requested=false;
            restart();
        });
        addChoice(actions,retry,1);
        sidebar.addView(actions,-1,px(48));
        body.addView(sidebar,px(350),-1);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout footer=row();
        telemetry=label("",14,MUTED,false);
        footer.addView(telemetry);
        spacer(footer);
        poseStatus=label("",14,MINT,false);
        footer.addView(poseStatus);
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

    final RecoveryStats recovery=new RecoveryStats();
    private LinearLayout recoveryPanel;
    private TextView recoveryTab,recoveryStatus,gapLabel,counts,mean,firstFrame,blocked,confirm,previewHint;
    private final TextView[] modes=new TextView[3];
    private int mode;
    private ImageView thumb;
    private Bitmap bitmap;
    private long shown=-1;
    private final int[] crop=new int[4*Motion.UpperBody.WIDTH*Motion.UpperBody.HEIGHT];
    private final FramingSampler scene=new FramingSampler(new Motion.FramingPreview(){
        public boolean needed(){
            return recoveryPanel.getVisibility()==View.VISIBLE && (mode==0 || !recovery.turn.active());
        }
        public void onPreview(int[] argb,int width,int height,long t){showImage(argb,width,height,t);}
    });
    private void clearImage(){
        if(bitmap!=null)bitmap.eraseColor(0);
        if(thumb!=null)thumb.setImageDrawable(null);
        bitmap=null;
        shown=-1;
        scene.reset();
    }
    private void showImage(int[] argb,int w,int h,long t){
        if(bitmap==null || bitmap.getWidth()!=w || bitmap.getHeight()!=h)
            bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        bitmap.setPixels(argb,0,w,0,0,w,h);
        thumb.setImageBitmap(bitmap);
        thumb.invalidate();
        shown=t;
    }
    private void frameInput(Motion.Frame f){
        recovery.frame(f);
        if(recovery.step!=dev.romlive.motion.PlayerRecovery.Step.ACTIVE){
            contact.reset();
            if(recovery.boundary==f.timeNs){
                appendEvent(f.playerId,recovery.outcome+" · 首帧",false);
                Log.i("RomRecovery","step="+recovery.step+" id="+f.playerId+" gapMs="+recovery.duration/1000000);
            }
        }
        if(skeleton.targets.length>0 && recovery.turn.active())contact.update(f,poseRows,player.baseline.torso);
        if(mode==0 || recoveryPanel.getVisibility()!=View.VISIBLE || !recovery.turn.active())return;
        if(mode==1 && f.upperBody!=null){
            f.upperBody.copyDetailArgb(crop);
            showImage(crop,f.upperBody.pixelWidth,f.upperBody.pixelHeight,f.timeNs);
        }else if(mode==2 && f.portrait!=null){
            f.portrait.copyDetailArgb(crop);
            showImage(crop,f.portrait.pixelWidth,f.portrait.pixelHeight,f.timeNs);
        }else clearImage();
        java.util.Arrays.fill(crop,0);
    }
    private void choosePreview(int choice){
        clearImage();
        mode=choice;
        for(int i=0;i<modes.length;i++)style(modes[i],mode==i);
        motion.playerView=recoveryPanel.getVisibility()!=View.VISIBLE || mode==0 ? Motion.PlayerView.OFF :
                mode==1?Motion.PlayerView.UPPER_BODY:Motion.PlayerView.HEAD;
    }
    private LinearLayout makeRecoveryPanel(){
        LinearLayout p=column(),choices=row(),actions=row();
        space(p,10);
        for(int i=0;i<3;i++){
            int j=i;
            modes[i]=button(new String[]{"找人取景","上半身","头图"}[i],()->choosePreview(j));
            addChoice(choices,modes[i],i);
        }
        p.addView(choices,-1,px(34));
        space(p,6);
        thumb=new ImageView(this);
        thumb.setBackground(box(0xff060a0f,8));
        thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        p.addView(thumb,new LinearLayout.LayoutParams(-1,0,1));
        previewHint=info(p,"",13,MUTED,23);
        recoveryStatus=info(p,"",19,MINT,31);
        gapLabel=info(p,"",15,INK,25);
        counts=info(p,"",15,INK,25);
        mean=info(p,"",15,MINT,25);
        firstFrame=info(p,"",14,GOLD,24);
        blocked=info(p,"",14,MUTED,24);
        space(p,6);
        confirm=button("确认返回",()->{recovery.turn.confirm();updatePanel();});
        addChoice(actions,confirm,0);
        addChoice(actions,button("清空统计",()->{recovery.clear();updatePanel();}),1);
        p.addView(actions,-1,px(37));
        return p;
    }
    private void updateRecovery(boolean on){
        if(recoveryPanel.getVisibility()!=View.VISIBLE)return;
        long now=SystemClock.elapsedRealtimeNanos();
        boolean waiting=recovery.turn.needsConfirmation(), gap=recovery.from>=0;
        boolean canConfirm=waiting && player.state==PlayerTracker.State.READY;
        String state=!on?"等待采集":gap?"短时中断":waiting?canConfirm?"举右手 1 秒或确认返回":"重新寻找玩家":
                recovery.turn.active()?"正常输入":"等待锁定";
        recoveryStatus.setText(state);
        recoveryStatus.setTextColor(on && recovery.turn.active()?MINT:GOLD);
        previewHint.setText(!on?"预览已停止":!recovery.turn.active()?"找人取景 · 头脚完整入画":
                shown<0?"当前帧无有效图像":modes[mode].getText()+(mirror?" · 镜像":" · 未镜像"));
        gapLabel.setText(gap?"中断  "+Math.max(0,(now-recovery.from)/1000000)+" / 800 ms":
                recovery.outcome+(recovery.duration>0?"    "+recovery.duration/1000000+" ms":""));
        counts.setText("中断 "+(recovery.completed()+(gap?1:0))+"   恢复 "+recovery.recovered+
                "   超时 "+recovery.timeouts+"   换锁 "+recovery.switches);
        mean.setText("自动恢复率  "+recovery.rate()+"     平均  "+recovery.mean());
        firstFrame.setText(recovery.boundary<0?"恢复首帧  —":"首帧仅定位 · "+recovery.boundary/1000000+" ms");
        blocked.setText("拦截 "+recovery.blocked+"   "+recovery.filtered);
        confirm.setEnabled(canConfirm);
        confirm.setAlpha(canConfirm?1f:.45f);
        confirm.setText(canConfirm?"确认返回  "+Math.round(recovery.turn.progress()*100)+"%":"确认返回");
    }
    private void resetInput(){
        recovery.disconnect();
        clearImage();
        motion.reset();
    }

    private void selectPanel(int tab) {
        recoveryPanel.setVisibility(tab==3?View.VISIBLE:View.GONE);
        style(recoveryTab,tab==3);
        choosePreview(mode);
        nextPanelUpdate=0;
        trackingPanel.setVisibility(tab==0?View.VISIBLE:View.GONE);
        facePanel.setVisibility(tab==1?View.VISIBLE:View.GONE);
        cameraPanel.setVisibility(tab==2?View.VISIBLE:View.GONE);
        style(trackingTab,tab==0);
        style(faceTab,tab==1);
        style(cameraTab,tab==2);
    }

    private LinearLayout makeFacePanel() {
        LinearLayout panel=column();
        spacer(panel);
        toggle(panel,"面部识别",face.enabled,(v,on)->{
            face.enable(on);
            updateFace();
        });
        faceStatus=info(panel,"",18,MINT,32);
        faceQuality=info(panel,"",14,MUTED,26);
        spacer(panel);
        info(panel,"嘴部开合   /   mouthOpenness",14,MUTED,24);
        mouth=info(panel,"",25,INK,39);
        openness=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        openness.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        panel.addView(openness,-1,px(16));
        faceEvent=info(panel,"等待嘴部事件",14,MINT,27);
        spacer(panel);
        info(panel,"头姿估算   /   角度",14,MUTED,24);
        yaw=info(panel,"",17,INK,30);
        pitch=info(panel,"",17,INK,30);
        roll=info(panel,"",17,INK,30);
        info(panel,"正值为向左转、抬头、向左歪",14,MUTED,26);
        spacer(panel);
        zero=button("正视镜头并闭嘴 · 设为零点",()->{
            face.expire(SystemClock.elapsedRealtimeNanos());
            if(!face.calibrate())
                Toast.makeText(this,"请正视镜头，闭嘴保持片刻",Toast.LENGTH_SHORT).show();
            updateFace();
        });
        panel.addView(zero,-1,px(40));
        return panel;
    }

    private void updateFace() {
        FaceSignals s=face.signals;
        boolean valid=Float.isFinite(s.mouthOpenness);
        faceStatus.setText(!face.enabled?"面部识别已关闭":paused?"已暂停":!poseEnabled?"请开启实时骨骼":
                !live || poseFailure!=null?"等待骨骼数据":face.hint);
        faceStatus.setTextColor(valid?MINT:GOLD);
        faceQuality.setText(valid?"人脸分数 "+Math.round(100*face.score)+"%    /    "+face.latency+" ms    /    "+
                (s.calibrated()?"已校零":"默认零点"):face.assisted?"鼻尖与双耳估算，嘴部事件暂停":"全身入镜，锁定 P1 后开始识别");
        String state=s.mouth==FaceSignals.Mouth.OPEN?"张嘴":s.mouth==FaceSignals.Mouth.CLOSED?"闭嘴":"确认中";
        mouth.setText(valid?String.format(Locale.US,"%.2f     %s",s.mouthOpenness,state):"—");
        openness.setProgress(valid?Math.round(100*s.mouthOpenness):0);
        yaw.setText("转头   headYaw      "+angle(s.headYaw));
        pitch.setText("俯仰   headPitch     "+(face.assisted?"≈ ":"")+angle(s.headPitch));
        roll.setText("歪头   headRoll       "+angle(s.headRoll));
        zero.setEnabled(valid);
        zero.setAlpha(valid?1f:.45f);
    }

    private static String angle(float v) {
        return Float.isFinite(v)?String.format(Locale.US,"%+.1f°",v):"—";
    }

    void mouthEvent(FaceSignals.Event event,int id,long time,float value) {
        int index=Motion.Action.MOUTH_OPEN.ordinal()+event.ordinal();
        if(!printActions || !enabledActions[index] || id!=player.id || player.state!=PlayerTracker.State.READY) return;
        if(!recovery.allow(id,time,ACTION_NAMES[index]))return;
        appendEvent(id,ACTION_NAMES[index],true);
        faceEvent.setText("最近  "+event+"   #"+id);
        Log.i("RomEvent",event+" player="+id+" mouthOpenness="+value+" timeNs="+time);
    }

    private TextView info(LinearLayout panel,String text,int size,int color,int height) {
        TextView v=label(text,size,color,true);
        v.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        panel.addView(v,-1,px(height));
        return v;
    }

    private LinearLayout makeTrackingPanel() {
        LinearLayout panel=column();
        spacer(panel);
        playerName=info(panel,"",23,MINT,35);
        playerHint=info(panel,"",15,INK,28);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        panel.addView(progress,-1,px(15));
        playerCounts=info(panel,"",15,MUTED,29);
        spacer(panel);
        head=info(panel,"头向参考  —",14,MUTED,26);
        baseSize=info(panel,"",16,INK,27);
        baseLegs=info(panel,"",16,INK,27);
        spacer(panel);
        toggle(panel,"骨骼平滑",true,(v,on)->{skeleton.smoothing=on; skeleton.invalidate();});
        toggle(panel,"仅显示主玩家",false,(v,on)->{skeleton.onlyPlayer=on; skeleton.invalidate();});
        toggle(panel,"打印动作事件",true,(v,on)->{printActions=on; applyActions();});
        spacer(panel);
        LinearLayout history=row();
        history.addView(label("最近事件",14,MUTED,true));
        spacer(history);
        actionFilter=button("",this::chooseActions);
        history.addView(actionFilter,px(148),px(30));
        panel.addView(history,-1,px(32));
        applyActions();
        for(int i=0;i<events.length;i++)
            events[i]=info(panel,i==0?"等待跟踪事件":"",14,i==0?INK:MUTED,23);
        spacer(panel);
        panel.addView(button("重新选人并校准",()->{
            minReceived=SystemClock.elapsedRealtimeNanos();
            resetInput();
            latest=null;
            skeleton.clearPlayer();
            values[3].setText("—");
            updatePanel();
        }),-1,px(40));
        return panel;
    }

    private void chooseActions() {
        boolean[] chosen=enabledActions.clone();
        new android.app.AlertDialog.Builder(this).setTitle("打印哪些动作事件")
                .setMultiChoiceItems(ACTION_NAMES,chosen,(d,i,on)->chosen[i]=on)
                .setNegativeButton("取消",null)
                .setPositiveButton("应用",(d,i)->{
                    System.arraycopy(chosen,0,enabledActions,0,chosen.length);
                    applyActions();
                }).show();
    }

    private void applyActions() {
        int count=0;
        for(boolean enabled:enabledActions) if(enabled) count++;
        actionFilter.setText("筛选动作  "+count+"/"+enabledActions.length+"  ›");
        boolean touch=printActions && enabledActions[Motion.Action.HAND_TOUCH.ordinal()];
        skeleton.targets=touch?TARGETS:new Motion.Target[0];
        // No SDK wrist targets. Only the visible Debug hand area dispatches HAND_TOUCH.
        contact.reset();
        skeleton.hit(null);
        motion.enable(printActions && count>0);
        skeleton.invalidate();
    }

    private void actionEvent(Motion.Event e) {
        if(!printActions || !enabledActions[e.action.ordinal()]) return;
        String hand=e.hand==Motion.Hand.NONE?"":e.hand==Motion.Hand.LEFT?"左手":"右手";
        String action=ACTION_NAMES[e.action.ordinal()];
        String text=e.action==Motion.Action.HAND_RAISE?hand+"举起":
                e.action==Motion.Action.HAND_TOUCH?hand+"触碰 "+e.targetId:action;
        if(!recovery.allow(e.playerId,e.timeNs,action))return;
        if(e.targetId!=null) skeleton.hit(e.targetId);
        appendEvent(e.playerId,text,true);
        Log.i("RomEvent",e.action+" player="+e.playerId+" hand="+e.hand+
                " target="+(e.targetId==null?"-":e.targetId)+" score="+Math.round(e.confidence*100)+
                " timeNs="+e.timeNs);
    }

    private void playerEvent(Motion.State state,int id,String reason) {
        recovery.tracking(state,id);
        if(state!=Motion.State.READY) {
            clearImage();
            skeleton.hit(null);
            contact.reset();
            face.reset();
        }
        appendEvent(id,reason,false);
        nextPanelUpdate=0;
        Log.i("RomPlayer",state+" "+reason+" #"+id);
    }

    private void appendEvent(int id,String reason,boolean action) {
        for(int i=events.length-1;i>0;i--) events[i].setText(events[i-1].getText());
        String text=android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+
                "    "+reason+(id==0?"":"   #"+id);
        events[0].setText(text);
        events[0].setTextColor(action?MINT:INK);
    }

    private void updatePanel() {
        updateFace();
        boolean on=live && poseEnabled && poseFailure==null;
        updateRecovery(on);
        String name;
        switch(player.state) {
            case CANDIDATE: name="确认候选人"; break;
            case CALIBRATING: name="校准中"; break;
            case READY: name="已锁定"; break;
            case HOLD: name="暂停跟踪"; break;
            default: name="寻找玩家";
        }
        String suffix=player.id==0?"":"    /    P1  #"+player.id;
        playerName.setText(on?name+suffix:paused?"已暂停":!poseEnabled?"实时骨骼已关闭":"等待推理");
        playerName.setTextColor(on && player.state==PlayerTracker.State.READY?MINT:GOLD);
        playerHint.setText(on?player.hint:!poseEnabled?"请在采集设置中开启实时骨骼":
                paused?"继续采集后自动选人":"等待相机和骨骼数据");
        progress.setProgress(on?player.progress:0);
        boolean fresh=on && latest!=null && SystemClock.elapsedRealtimeNanos()-latest.received<PoseOverlay.MAX_NS;
        int others=fresh?latest.data.length/PoseEngine.STRIDE-(player.offset>=0 && player.id>0?1:0):0;
        playerCounts.setText("主玩家  "+(fresh && player.id>0 && player.offset>=0?player.valid+"/17":"—")+
                "    /    其他候选  "+(fresh?String.valueOf(others):"—"));
        PlayerTracker.Baseline b=player.baseline;
        Motion.Frame f=motion.frame;
        head.setText(!fresh || f==null || !Float.isFinite(f.headTurn)?"头向参考  —":
                "头向参考  "+(Math.abs(f.headTurn)<.25f?"正面":f.headTurn>0?"偏左":"偏右")+
                "    /    倾斜 "+Math.round(f.eyeTiltDegrees)+"°");
        baseSize.setText(b==null?"肩宽  —       躯干  —":"肩宽  "+num(b.width)+"       躯干  "+num(b.torso));
        baseLegs.setText(b==null?"髋高  —       膝角  —":"髋高  "+num(b.hipHeight)+"       膝角  "+num(b.knee)+"°");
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
        parent.addView(v,-1,px(40));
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
        note.setText(poseEnabled?"RKNN    /    640 × 640    /    17 点":analyze?"YUV 420   /   JNI 亮度采样":"仅预览   /   分析已关闭");
        scoreSwitch.setEnabled(poseEnabled);
        scoreSwitch.setAlpha(poseEnabled?1:.4f);
        for(int i=0;i<5;i++) captions[i].setText((poseEnabled?POSE_NAMES:CAMERA_NAMES)[i]);
        fit();
        scheduleCheck();
    }
    private void scheduleCheck() {
        main.removeCallbacks(verify);
        if(live && analyze && !grid && !poseEnabled) main.postDelayed(verify,1000);
    }

    private void fit() {
        int w=viewport.getWidth(),h=viewport.getHeight();
        if(w==0 || h==0) return;
        Size s=SIZES[resolution];
        // On this board TextureView applies the external HAL's sensor orientation.
        // Mount correction is independent of the HAL orientation and screen-space mirror.
        int rotation=(invertedMount?180:0)-(correct?sensorDegrees:0);
        boolean swap=rotation%180!=0;
        boolean portrait=(sensorDegrees+rotation)%180!=0;
        float ratio=portrait?(float)s.getHeight()/s.getWidth():(float)s.getWidth()/s.getHeight();
        int tw=Math.min(w,Math.round(h*ratio)), th=Math.min(h,Math.round(w/ratio));
        thumb.setScaleX(mirror?-1:1);
        texture.setRotation(rotation);
        texture.setScaleX(mirror && !swap?-1:1);
        texture.setScaleY(mirror && swap?-1:1);
        center(texture,swap?th:tw,swap?tw:th);
        center(guides,tw,th);
        center(skeleton,tw,th);
        skeleton.transform(correct?0:sensorDegrees,mirror);
    }
    private void center(View child,int width,int height) {
        if(child.getLayoutParams().width!=width || child.getLayoutParams().height!=height)
            child.setLayoutParams(new FrameLayout.LayoutParams(width,height,Gravity.CENTER));
    }

    private final Runnable displayFrame=new Runnable() {
        public void run() {
            LivePose pipeline=capture.stats().pose;
            if(!foreground || !live || pipeline==null || poseFailure!=null) return;
            pipeline.displayRequested=recoveryPanel.getVisibility()==View.VISIBLE;
            LivePose.Result result=pipeline.poll();
            long now=SystemClock.elapsedRealtimeNanos();
            try {
                if(result!=null && result.received>=minReceived && now-result.received<PoseOverlay.MAX_NS)
                    pose(result);
                else if(latest!=null && now-latest.received>=PoseOverlay.MAX_NS)
                    motion.expire(now);
            }finally{pipeline.release(result);}
            if(shown>=0 && now-shown>=250_000_000L)clearImage();
            face.expire(now);
            if(now>=nextPanelUpdate) {
                updatePanel();
                nextPanelUpdate=now+150_000_000L;
            }
            skeleton.postOnAnimation(this);
        }
    };

    private void pose(LivePose.Result result) {
        latest=result;
        poseRows=result.rows;
        motion.update(result.data,result.rows,result.received,result.pixels(),result.display());
        scene.offer(result.pixels(),result.rows,result.received,result.display());
        face.request(capture.stats(),invertedMount,player,result.rows);
        if(player.state==PlayerTracker.State.READY) {
            trackedFrames++;
            if(player.valid==17) completeFrames++;
        }
        validJoints=0;
        for(int p=0;p<result.data.length;p+=PoseEngine.STRIDE) {
            for(int i=p+5;i<p+PoseEngine.STRIDE;i+=3) {
                if(PoseMap.valid(result.data,i,result.rows)) validJoints++;
            }
        }
        skeleton.show(result);
    }
    @Override public void poseError(String reason) {
        poseFailure=reason;
        latest=null;
        skeleton.show(null);
        resetInput();
        updatePanel();
        poseStatus.setTextColor(GOLD);
        poseStatus.setText("推理失败 · "+reason+" · 请重连");
    }
    @Override public void state(String text,boolean active) {
        live=active;
        skeleton.removeCallbacks(displayFrame);
        if(active && poseEnabled) skeleton.postOnAnimation(displayFrame);
        scheduleCheck();
        badge.setText(active?"●  LIVE":paused?"Ⅱ  PAUSED":"●  CAMERA");
        badge.setTextColor(active?MINT:GOLD);
        message.setText(text);
        message.setVisibility(active?View.GONE:View.VISIBLE);
        if(!active) {
            face.reset();
            latest=null;
            resetInput();
            trackedFrames=completeFrames=0;
            skeleton.show(null);
            poseFailure=null;
            poseStatus.setTextColor(MINT);
            poseStatus.setText(paused?"采集已暂停":poseEnabled?"等待实时推理":"相机模式");
            for(TextView v:values) v.setText("—");
            stream.setText("USB   /   "+SIZES[resolution]);
        }
        updatePanel();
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

    @Override public void deviceError() {
        // External Camera HAL can time out while the UVC device remains connected.
        // Only explicit restart/resume replenishes this budget.
        if(!foreground || paused || retries>=2) return;
        retries++;
        state("相机设备异常  ·  正在重连 "+retries+"/2",false);
        main.removeCallbacks(reopen);
        main.postDelayed(reopen,1000L*retries);
    }
    private void restart() {
        retries=0;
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
        capture.open(SIZES[resolution],FPS[rate],analyze,poseEnabled,invertedMount,true);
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
        skeleton.removeCallbacks(displayFrame);
        main.removeCallbacks(verify);
        main.removeCallbacks(tick);
        main.removeCallbacks(reopen);
        skeleton.show(null);
        resetInput();
        capture.close();
        super.onPause();
    }
    @Override protected void onDestroy() {
        face.close();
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
                values[2].setText(analyze && fresh && stats.gapMs>0?num(stats.gapMs):"—");
                values[3].setText(analyze && fresh && stats.y>=0?num(stats.y):"—");
                values[4].setText(analyze && fresh?num(100.0*(repeats-previousRepeats)/(images-previousImages)):"—");
                boolean stalled=stats.preview==previousPreview || ((analyze || poseEnabled) && !fresh);
                badge.setText(stalled?"●  等待帧":"●  LIVE");
                badge.setTextColor(stalled?GOLD:MINT);
                String camera="preview="+values[0].getText()+" yuv="+num((images-previousImages)/seconds)+
                        " gapMs="+values[2].getText()+" meanY="+values[3].getText()+
                        " repeatPct="+values[4].getText();
                if(poseEnabled && stats.pose!=null) camera+=poseStats(stats.pose,seconds);
                Log.i("RomLive",camera);
            }
            if(stats.pose!=null && (!live || stats!=previous)) {
                prevDone=stats.pose.completed.get();
                prevValid=stats.pose.withPeople.get();
                prevSubmitted=stats.pose.submitted.get();
                prevDropped=stats.pose.replaced.get();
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

    private String poseStats(LivePose network,double seconds) {
        int done=network.completed.get(), human=network.withPeople.get();
        int submitted=network.submitted.get(), dropped=network.replaced.get();
        boolean fresh=latest!=null && SystemClock.elapsedRealtimeNanos()-latest.received<PoseOverlay.MAX_NS;
        int people=fresh?latest.data.length/PoseEngine.STRIDE:0;
        values[1].setText(num((done-prevDone)/seconds));
        values[2].setText(fresh?String.valueOf(people):"—");
        boolean primary=fresh && player.id>0 && player.offset>=0;
        values[3].setText(primary?player.valid+"/17":"—");
        values[4].setText(fresh?num(latest.inferMs):"—");
        if(poseFailure==null) {
            poseStatus.setText(!fresh?"等待推理帧":(people==0?"等待入镜":"骨骼识别中")+
                    "   /   预处理 "+num(latest.prepMs)+" ms   /   绘制前 P95 "+skeleton.percentile(.95)+" ms");
        }
        if(analyze) note.setText("YUV "+num((capture.stats().images.get()-previousImages)/seconds)+
                " FPS   /   亮度 "+num(capture.stats().y));
        String log=" pose="+values[1].getText()+" people="+people+" joints="+(fresh?validJoints+"/"+people*17:"—")+
                " inferMs="+values[4].getText()+" submit="+num((submitted-prevSubmitted)/seconds)+
                " humanFPS="+num((human-prevValid)/seconds)+" detected="+human+" total="+done+
                " replaced="+(dropped-prevDropped)+" drawn="+skeleton.drawn()+
                " drawP50="+skeleton.percentile(.50)+" drawP95="+skeleton.percentile(.95)+
                " state="+player.state+" track="+player.id+" primaryJoints="+(primary?player.valid:0)+
                " readyFrames="+trackedFrames+" completeFrames="+completeFrames+
                (fresh?" prepMs="+num(latest.prepMs)+" waitMs="+num(latest.waitMs)+" drawMs="+num(skeleton.ageMs):"");
        prevDone=done;
        prevValid=human;
        prevSubmitted=submitted;
        prevDropped=dropped;
        return log;
    }
}
