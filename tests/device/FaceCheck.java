package dev.romlive.debug;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.*;
import android.view.TextureView;
import android.content.Intent;
import android.util.Size;
import java.util.concurrent.FutureTask;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import java.io.InputStream;

/** Runs both packaged models against the pinned sample. Does not open a camera. */
public final class FaceCheck extends Instrumentation {
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    // Put the bundled image into a paused TextureView, simulating the HAL's
    // quarter-turn and a 16:9 sensor. No real player or event is injected into the app.
    private void checkStream(Bitmap image,float[] people,int p,FaceSignals.Sample ref) throws Exception {
        MainActivity main=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                .putExtra("paused",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        java.lang.reflect.Field field=MainActivity.class.getDeclaredField("texture");
        field.setAccessible(true);
        TextureView view=(TextureView)field.get(main);
        PlayerTracker player=new PlayerTracker((s,id,why)->{});
        player.state=PlayerTracker.State.READY;
        player.id=1;
        player.offset=p;
        System.arraycopy(people,p,player.filtered,0,PlayerTracker.STRIDE);
        FaceStream stream=new FaceStream(main.getAssets(),(event,id,time,value)->{});
        try {
            for(int retry=0;retry<20;retry++) {
                FutureTask<Boolean> task=new FutureTask<>(()->{
                    if(!view.isAvailable()) return false;
                    Canvas c=view.lockCanvas();
                    if(c==null) return false;
                    c.translate(0,c.getHeight());
                    c.scale(c.getWidth()/360f,c.getHeight()/640f);
                    c.rotate(-90);
                    c.translate(0,-140);
                    c.drawBitmap(image,0,0,null);
                    view.unlockCanvasAndPost(c);
                    stream.offer(view,new Size(1280,720),90,player,360);
                    return Float.isFinite(stream.signals.headYaw);
                });
                runOnMainSync(task);
                if(task.get()) break;
                SystemClock.sleep(110);
            }
            FutureTask<Float> yaw=new FutureTask<>(()->stream.signals.headYaw);
            runOnMainSync(yaw);
            if(!(Math.abs(yaw.get()-ref.headYaw)<8)) throw new AssertionError("TextureView "+yaw.get());
        } finally {
            runOnMainSync(()->{ stream.close(); main.finish(); });
        }
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try(InputStream in=getTargetContext().getAssets().open("bus.jpg");
            PoseEngine body=new PoseEngine(getTargetContext().getAssets());
            FaceEngine face=new FaceEngine(getTargetContext().getAssets())) {
            Bitmap sample=BitmapFactory.decodeStream(in);
            float[] people=body.run(PoseEngine.rgb(sample));
            PoseEngine.checkSample(people);
            int found=0;
            FaceEngine.Crop best=null;
            int index=-1;
            for(int p=0;p<people.length;p+=PoseEngine.STRIDE) {
                FaceEngine.Crop crop=FaceEngine.Crop.from(people,p,640);
                if(crop==null) continue;
                FaceSignals.Sample s=face.run(sample,crop,0);
                Log.i("FaceCheck","sample crop="+crop.cx+","+crop.cy+" side="+crop.side+
                        (s==null?" rejected":" score="+s.score+" ratio="+s.ratio+" angles="+
                         s.headYaw+","+s.headPitch+","+s.headRoll));
                if(s!=null) { found++; best=crop; index=p; }
            }
            if(best==null || found<2) throw new AssertionError("No valid face in sample");
            FaceSignals.Sample reference=face.run(sample,best,0);
            float[] bodyPoints=java.util.Arrays.copyOfRange(people,index,index+PoseEngine.STRIDE);
            FaceEngine.Crop backup=FaceEngine.Crop.recovery(bodyPoints,640,best);
            bodyPoints[8]=100; bodyPoints[11]=90;
            bodyPoints[9]=bodyPoints[12]=70;
            FaceEngine.Crop bad=FaceEngine.Crop.from(bodyPoints,0,640);
            if(bad==null || face.run(sample,bad,0)!=null ||
                    face.detect(sample,bad,backup,0)==null) throw new AssertionError("crop retry");
            for(int rotation:new int[]{90,180,270}) {
                Matrix m=new Matrix();
                m.setRotate(-rotation);
                Bitmap rotated=Bitmap.createBitmap(sample,0,0,640,640,m,false);
                FaceSignals.Sample s=face.run(rotated,best,rotation);
                Log.i("FaceCheck","rotation "+rotation+" "+(s==null?"invalid":s.headYaw+" "+s.ratio));
                // Check the mapping independently of interpolation and neural network noise.
                float[] center={best.cx,best.cy,best.cx+best.side/2,best.cy};
                m.mapPoints(center);
                RectF bounds=new RectF(0,0,640,640);
                m.mapRect(bounds);
                for(int i=0;i<4;i+=2) { center[i]-=bounds.left; center[i+1]-=bounds.top; }
                best.transform(640,640,rotation).mapPoints(center);
                if(Math.hypot(center[0]-96,center[1]-96)>.001 ||
                   Math.hypot(center[2]-192,center[3]-96)>.001)
                    throw new AssertionError("crop transform "+rotation);
                if(s==null || Math.abs(reference.headYaw-s.headYaw)>2 ||
                        Math.abs(reference.headPitch-s.headPitch)>2 ||
                        Math.abs(reference.headRoll-s.headRoll)>2 ||
                        Math.abs(reference.ratio-s.ratio)>.01f)
                    throw new AssertionError("rotated inference "+rotation);
                rotated.recycle();
            }
            Bitmap empty=Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888);
            if(face.run(empty,best,0)!=null) throw new AssertionError("Face on blank");
            long t=SystemClock.elapsedRealtime();
            for(int i=0;i<50;i++) if(face.run(sample,best,0)==null) throw new AssertionError("lost face");
            float avg=(SystemClock.elapsedRealtime()-t)/50f;
            checkStream(sample,people,index,reference);
            result.putString("summary","PASS sample faces="+found+" retry rotations blank preview 50/50 avgMs="+avg);
            finish(Activity.RESULT_OK,result);
        } catch(Throwable e) {
            Log.e("FaceCheck","failure",e);
            result.putString("error",e.toString());
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
