package com.xeo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.*;
import android.util.Log;

/** Foreground scene publisher. Only the Launcher service talks to the USB device. */
final class EyeUsb implements ServiceConnection {
    static final int UPDATE=1;
    private static final String HOME="com.xeo.launcher";
    final EyeState state=new EyeState();
    private final Context context;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::publish;
    private boolean active,bound;
    private Messenger service;

    EyeUsb(Context app){context=app;}

    void resume(){
        if(active)return;
        active=true;
        state.resume(HOME.equals(context.getPackageName()),SystemClock.elapsedRealtime());
        Intent intent=new Intent().setClassName(HOME,"com.xeo.EyeService");
        try{
            bound=context.bindService(intent,this,Context.BIND_AUTO_CREATE);
        }catch(SecurityException unavailable){
            Log.w("XeoEye","Launcher connection unavailable");
        }
        main.post(tick);
    }
    void pause(){
        if(!active)return;
        active=false;
        main.removeCallbacks(tick);
        state.pause();
        Log.i("XeoCube",context.getPackageName()+" IDLE 0");
        if(bound)context.unbindService(this);
        bound=false;
        service=null;
    }
    void destroy(){pause();}

    @Override public void onServiceConnected(ComponentName name,IBinder binder){
        if(!active)return;
        service=new Messenger(binder);
        state.resetTransport();
    }
    @Override public void onServiceDisconnected(ComponentName name){service=null;}
    private void publish(){
        if(!active)return;
        EyeState.Update update=state.poll(SystemClock.elapsedRealtime());
        if(update!=null){
            // Keep the existing Mac relay usable when the Eye is plugged into the Mac.
            Log.i("XeoCube",context.getPackageName()+" "+update.report);
            if(service!=null){
                Message msg=Message.obtain(null,UPDATE);
                msg.getData().putString("scene",update.report);
                try{service.send(msg);}catch(RemoteException disconnected){service=null;}
            }
        }
        main.postDelayed(tick,20);
    }
}
