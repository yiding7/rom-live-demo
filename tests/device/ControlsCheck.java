package dev.romlive.debug;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.hardware.camera2.CameraManager;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.util.concurrent.FutureTask;
import java.util.function.BooleanSupplier;

/** Foreground hardware smoke test. Requires the external Camera 0 and CAMERA permission. */
public final class ControlsCheck extends Instrumentation {
    private MainActivity main;
    private volatile boolean available;
    private final CameraManager.AvailabilityCallback camera=new CameraManager.AvailabilityCallback() {
        @Override public void onCameraAvailable(String id) { if("0".equals(id)) available=true; }
        @Override public void onCameraUnavailable(String id) { if("0".equals(id)) available=false; }
    };

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        int status=Activity.RESULT_CANCELED;
        CameraManager manager=getTargetContext().getSystemService(CameraManager.class);
        manager.registerAvailabilityCallback(camera,new Handler(Looper.getMainLooper()));
        try {
            Intent open=new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            main=(MainActivity)startActivitySync(open);
            exercise();
            status=Activity.RESULT_OK;
            result.putString("summary","PASS hand-area A+B face controls actions sizes scores mirror YUV preview pause reconnect retries self-test");
        } catch(Throwable e) {
            Log.e("ControlsCheck","failure",e);
            result.putString("error",e.toString());
        } finally {
            manager.unregisterAvailabilityCallback(camera);
            finish(status,result);
        }
    }

    private static TextView find(View v,String text) {
        if(v.getVisibility()!=View.VISIBLE) return null;
        if(v instanceof TextView && ((TextView)v).getText().toString().contains(text)) return (TextView)v;
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++) {
                TextView match=find(g.getChildAt(i),text);
                if(match!=null) return match;
            }
        }
        return null;
    }
    private static TextView find(Activity activity,String text) {
        return find(activity.getWindow().getDecorView(),text);
    }
    private void click(String text) throws Exception {
        FutureTask<Boolean> action=new FutureTask<>(()->{
            TextView target=find(main,text);
            if(target==null || !target.isEnabled()) return false;
            if(target instanceof Switch) {
                Switch control=(Switch)target;
                boolean before=control.isChecked();
                control.performClick();
                return before!=control.isChecked();
            }
            return target.performClick();
        });
        runOnMainSync(action);
        if(!action.get()) throw new AssertionError("Could not activate "+text);
        Log.i("ControlsCheck","clicked "+text);
    }
    private void await(String label,BooleanSupplier condition) throws Exception {
        long end=SystemClock.elapsedRealtime()+20000;
        do {
            FutureTask<Boolean> test=new FutureTask<>(condition::getAsBoolean);
            runOnMainSync(test);
            if(test.get()) return;
            SystemClock.sleep(100);
        } while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError("Timeout waiting for "+label);
    }
    private void live(String size) throws Exception {
        await(size,()->!available && find(main,"●  LIVE")!=null && find(main,"绘制前 P95")!=null
                && find(main,size)!=null);
        SystemClock.sleep(1500);
    }
    private void checkEvents() throws Exception {
        // Exercise the production UI listener while the camera is released.
        FutureTask<Boolean> test=new FutureTask<>(()->{
            MotionProcessor motion=main.motion;
            long t=0;
            float[] stand=PlayerTrackerTest.person(320);
            for(int i=0;i<85;i++) motion.update(stand,360,t+=20_000_000L);
            main.mouthEvent(FaceSignals.Event.MOUTH_OPEN,motion.tracker.id,t,.8f);
            if(find(main,"张嘴")==null) return false;
            find(main,"打印动作事件").performClick();
            main.mouthEvent(FaceSignals.Event.MOUTH_CLOSE,motion.tracker.id,t,.05f);
            if(find(main,"闭嘴")!=null) return false;
            find(main,"打印动作事件").performClick();
            main.mouthEvent(FaceSignals.Event.MOUTH_CLOSE,motion.tracker.id,t,.05f);
            if(find(main,"闭嘴")==null) return false;
            float[] left=stand.clone();
            left[33]=170;
            for(int i=0;i<20;i++) motion.update(left,360,t+=20_000_000L);
            if(find(main,"左手举起")==null) return false;
            find(main,"打印动作事件").performClick();
            float[] right=stand.clone();
            right[36]=170;
            for(int i=0;i<20;i++) motion.update(right,360,t+=20_000_000L);
            if(find(main,"右手举起")!=null) return false;
            find(main,"打印动作事件").performClick();
            for(int i=0;i<20;i++) motion.update(stand,360,t+=20_000_000L);
            // Wrists stay 43 px from target centers (radius 27 px), hands reach the rims.
            left[32]=392; left[33]=277;
            left[35]=248; left[36]=277;
            for(int i=0;i<8;i++) motion.update(left,360,t+=20_000_000L);
            if(find(main,"左手触碰 A")==null || find(main,"右手触碰 B")==null) return false;
            for(int side:new int[]{1,-1}) {
                for(int x=5;x<=50;x+=5) motion.update(PlayerTrackerTest.person(320+side*x),360,t+=20_000_000L);
                for(int i=0;i<15;i++) motion.update(PlayerTrackerTest.person(320+side*50),360,t+=20_000_000L);
                if(find(main,side>0?"左移":"右移")==null) return false;
                for(int x=45;x>=0;x-=5) motion.update(PlayerTrackerTest.person(320+side*x),360,t+=20_000_000L);
            }
            float[] bent=stand.clone();
            for(int i=0;i<13;i++) bent[6+3*i]+=36;
            bent[44]+=44; bent[47]-=44;
            for(int i=0;i<20;i++) motion.update(bent,360,t+=20_000_000L);
            boolean ok=find(main,"下蹲")!=null;
            motion.reset();
            return ok;
        });
        runOnMainSync(test);
        if(!test.get()) throw new AssertionError("Action output");
    }
    // Check the face input against the raw Y plane without saving an image.
    private void checkTexture() throws Exception {
        java.lang.reflect.Field cameraField=MainActivity.class.getDeclaredField("capture");
        java.lang.reflect.Field textureField=MainActivity.class.getDeclaredField("texture");
        cameraField.setAccessible(true);
        textureField.setAccessible(true);
        Capture capture=(Capture)cameraField.get(main);
        TextureView texture=(TextureView)textureField.get(main);
        Capture.Stats stats=capture.stats();
        android.graphics.Bitmap raw=android.graphics.Bitmap.createBitmap(720,1280,android.graphics.Bitmap.Config.ARGB_8888);
        runOnMainSync(()->{
            stats.latestGrid=null;
            stats.requestGrid=true;
            texture.getBitmap(raw);
        });
        await("Y grid",()->stats.latestGrid!=null);
        android.graphics.Bitmap small=android.graphics.Bitmap.createScaledBitmap(
                android.graphics.Bitmap.createBitmap(raw,108,192,504,896),32,32,false);
        java.lang.reflect.Method compare=Alignment.class.getDeclaredMethod("compare",int[].class,android.graphics.Bitmap.class);
        compare.setAccessible(true);
        compare.invoke(null,stats.latestGrid,small);
        raw.recycle();
        small.recycle();
    }
    private void exercise() throws Exception {
        live("1280 × 720");
        checkTexture();
        click("面部");
        click("面部识别");
        await("face off",()->find(main,"面部识别已关闭")!=null);
        click("面部识别");
        click("玩家跟踪");
        click("打印动作事件"); click("打印动作事件");
        await("actions",()->find(main,"10/10")!=null);
        click("骨骼平滑"); click("仅显示主玩家");
        click("重新选人并校准");
        live("1280 × 720");
        click("骨骼平滑"); click("仅显示主玩家");
        click("采集设置");
        click("关节分数"); click("水平镜像");
        click("360p"); live("640 × 360");
        click("1080p"); live("1920 × 1080");
        click("1200p"); live("1920 × 1200");
        click("720p"); live("1280 × 720");
        click("水平镜像"); click("关节分数");
        click("实时骨骼");
        await("luma",()->find(main,"●  LIVE")!=null && find(main,"分析 FPS")!=null);
        SystemClock.sleep(2200);
        click("YUV 亮度分析");
        await("preview only",()->find(main,"●  LIVE")!=null && find(main,"仅预览")!=null);
        SystemClock.sleep(1500);
        click("实时骨骼"); live("1280 × 720");
        click("YUV 亮度分析"); live("1280 × 720");
        click("暂停采集");
        await("release",()->available && find(main,"相机已释放")!=null);
        click("玩家跟踪");
        checkEvents();
        click("采集设置");
        click("继续采集"); live("1280 × 720");
        click("重连相机"); live("1280 × 720");
        click("玩家跟踪");
        await("player panel",()->find(main,"最近事件")!=null);

        // Exercise the UI callback and retry limit without provoking a physical USB failure.
        for(int n=1;n<=2;n++) {
            String attempt="重连 "+n+"/2";
            runOnMainSync(main::deviceError);
            await(attempt,()->find(main,attempt)!=null);
            live("1280 × 720");
        }
        runOnMainSync(main::deviceError);
        SystemClock.sleep(500);
        await("bounded retries",()->find(main,"●  LIVE")!=null);
        ActivityMonitor monitor=addMonitor(PoseActivity.class.getName(),null,false);
        click("骨骼自检");
        Activity pose=waitForMonitorWithTimeout(monitor,5000);
        if(pose==null) throw new AssertionError("No self-test page");
        await("300 static runs",()->available && find(pose,"300 / 300 次输出通过校验")!=null);
        runOnMainSync(pose::finish);
        live("1280 × 720");
    }
}
