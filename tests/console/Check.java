package com.xeo;

import android.app.*;
import android.os.*;
import android.content.Intent;
import android.util.Log;
import dev.romlive.motion.Motion;
import java.util.concurrent.FutureTask;

/** Standalone instrumentation. Exercise the real simulation without claiming the camera. */
public final class Check extends Instrumentation {
    private String type;
    @Override public void onCreate(Bundle args){super.onCreate(args);type=args.getString("game");start();}
    private void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static Motion.Event event(Motion.Action action){
        return new Motion.Event(action,Motion.Hand.RIGHT,null,1,SystemClock.elapsedRealtimeNanos(),1,
                .47f,.45f,0,.52f);
    }
    @Override public void onStart(){
        Bundle out=new Bundle();
        try {
            Sport game=(Sport)startActivitySync(new Intent().setClassName(getTargetContext(),"com.xeo."+type)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(2500);
            runOnMainSync(()->{
                game.selection=0;
                game.screen=Game.LIVE;
                game.begin();
                game.onTracking(Motion.State.READY,1,"test");
            });
            SystemClock.sleep(3700);
            Log.i("XeoCheck","ready "+type);
            SystemClock.sleep(3200);
            FutureTask<String> result=new FutureTask<>(()->{
                synchronized(game.arena){
                    boolean bowling=type.equals("Bowling"),dash=type.equals("Dash");
                    int shots=0;
                    if(dash){
                        game.offset=-1;game.inputs(event(Motion.Action.JUMP));
                        for(int i=0;i<18000 && game.screen==Game.LIVE;i++)game.advance(1f/60);
                    }else{
                        for(;shots<70 && game.screen==Game.LIVE;shots++){
                            game.inputs(event(bowling?Motion.Action.BOWL_RELEASE:Motion.Action.SHOT_RELEASE));
                            for(int i=0;i<(bowling?315:170) && game.screen==Game.LIVE;i++)game.advance(1f/60);
                        }
                        check(game.scores[0]>0,"no scoring "+type);
                        if(bowling)check(shots>=10 && shots<=21 && game.scores[0]<=300,"rolls "+shots);
                    }
                    check(game.screen==Game.RESULT,"did not finish "+type);
                    return "PASS "+type+" releases="+shots+" "+game.summary+" "+game.detail;
                }
            });
            runOnMainSync(result);out.putString("summary",result.get());
            SystemClock.sleep(500);finish(Activity.RESULT_OK,out);
        }catch(Throwable e){Log.e("XeoCheck","test",e);out.putString("error",e.toString());finish(Activity.RESULT_CANCELED,out);}
    }
}
