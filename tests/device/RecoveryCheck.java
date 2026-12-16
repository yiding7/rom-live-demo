package dev.romlive.debug;

import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;
import java.util.concurrent.FutureTask;

/** Exercise only synthetic data. The activity starts paused and never opens a camera. */
public final class RecoveryCheck extends Instrumentation {
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    private static TextView find(View v,String text){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if(v instanceof TextView && ((TextView)v).getText().toString().equals(text))return (TextView)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                TextView child=find(group.getChildAt(i),text);
                if(child!=null)return child;
            }
        }
        return null;
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            MainActivity app=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("paused",true).putExtra("recovery",true));
            waitForIdleSync();
            FutureTask<Void> check=new FutureTask<>(()->{
                View root=app.getWindow().getDecorView();
                for(String label:new String[]{"玩家跟踪","面部","采集设置","恢复","找人取景","上半身","头图"}){
                    TextView tab=find(root,label);
                    if(tab==null || tab.getWidth()==0 || tab.getLineCount()>1)throw new AssertionError(label);
                    tab.performClick();
                }
                ByteBuffer rgb=ByteBuffer.allocateDirect(640*640*3);
                float[] pose=PlayerTrackerTest.person(320);
                for(int t=0;t<=1600;t+=50)app.motion.update(pose,360,t*1000000L,rgb);
                if(app.motion.frame.portrait==null)throw new AssertionError("head");
                find(root,"上半身").performClick();
                app.motion.expire(1800000000L);
                app.motion.update(pose,360,2100000000L,rgb);
                if(app.motion.frame.upperBody==null || app.recovery.recovered!=1 ||
                        app.recovery.allow(1,2100000000L,"test"))throw new AssertionError("resume");
                app.motion.expire(2900000000L);
                if(!app.recovery.rate().equals("50%"))throw new AssertionError("timeout");
                find(root,"清空统计").performClick();
                if(app.recovery.completed()!=0)throw new AssertionError("clear");
                app.finish();
                return null;
            });
            runOnMainSync(check);check.get();
            result.putString("summary","PASS recovery controls, head, upper body, 500 ms resume, timeout, clear");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable e){
            result.putString("error",e.toString());
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
