package demo.consumer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.*;
import dev.romlive.motion.MotionCamera;
import dev.romlive.motion.Motion;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;

/** No access to SDK internals. The paused host supplies foreground camera permission. */
public final class SdkCheck extends Instrumentation {
    private MotionCamera camera;
    private final AtomicReference<String> error=new AtomicReference<>();
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        Bundle result=new Bundle();
        int status=Activity.RESULT_CANCELED;
        try {
            Intent open=new Intent().setClassName(getTargetContext(),"dev.romlive.debug.MainActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("paused",true);
            startActivitySync(open);
            runOnMainSync(()->{
                camera=MotionCamera.create(getTargetContext(),true,new Motion.Options(true,true,true,true),new Motion.Listener() {
                    public void onAction(Motion.Event event) {}
                    public void onError(String message) { error.set(message); }
                });
                camera.setTargets(new Motion.Target("a",.68f,.38f,.075f));
            });
            String counts="";
            for(int i=0;i<2;i++) {
                runOnMainSync(camera::start);
                long end=SystemClock.elapsedRealtime()+12000;
                long frames=0;
                while(SystemClock.elapsedRealtime()<end && frames<100 && error.get()==null) {
                    SystemClock.sleep(100);
                    FutureTask<Long> n=new FutureTask<>(camera::processedFrames);
                    runOnMainSync(n);
                    frames=n.get();
                }
                if(frames<100 || error.get()!=null)
                    throw new AssertionError("frames="+frames+" camera error="+error.get());
                counts+=" "+frames;
                runOnMainSync(camera::resetPlayer);
                runOnMainSync(camera::stop);
                SystemClock.sleep(400);
            }
            result.putString("summary","PASS public camera API, no preview, start/stop frames"+counts);
            status=Activity.RESULT_OK;
        } catch(Throwable e) {
            result.putString("error",e.toString());
        } finally {
            if(camera!=null) runOnMainSync(camera::close);
            finish(status,result);
        }
    }
}
