package com.xeo;

import android.app.*;
import android.os.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.Log;
import android.view.KeyEvent;
import dev.romlive.motion.Motion;
import java.util.concurrent.FutureTask;

/** Standalone instrumentation. Exercise the real simulation without claiming the camera. */
public final class Check extends Instrumentation {
    private String type;
    @Override public void onCreate(Bundle args){super.onCreate(args);type=args.getString("game");start();}
    private void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private void checkResultBack(Game game){
        int selected=game.selection;
        game.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK));
        game.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK));
        check(game.screen==Game.MENU_SCREEN && !game.isFinishing(),"Back skipped game menu");
        check(!game.running && game.selection==selected,"menu retained round or lost selection");
    }
    private static Motion.Event event(Motion.Action action){
        return new Motion.Event(action,Motion.Hand.RIGHT,null,1,SystemClock.elapsedRealtimeNanos(),1,
                .47f,.45f,0,.52f);
    }
    private void checkView(Shell game){
        // Synthetic two-color image, rendered off screen. Never reads the camera or user settings.
        PlayerBadge badge=new PlayerBadge(game);
        badge.setView(Motion.PlayerView.UPPER_BODY);
        int w=Motion.UpperBody.WIDTH,h=Motion.UpperBody.HEIGHT;
        int[] pixels=new int[w*h];
        for(int i=0;i<pixels.length;i++)pixels[i]=(i%w<w/2)?0xff00ff00:0xffff0000;
        Bitmap out=Bitmap.createBitmap(262,238,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);
        long t=SystemClock.elapsedRealtimeNanos();
        badge.update(new Motion.Frame(1,t,360,new float[56],0,0,null,new Motion.UpperBody(.5f,.5f,pixels)));
        badge.draw(canvas,0,true,0,0,1);
        check(out.getPixel(31,40)==0xffff0000 && out.getPixel(230,156)==0xff00ff00,"upper body mirror");
        badge.update(new Motion.Frame(2,t+1,360,new float[56]));
        badge.draw(canvas,1,true,0,0,1);
        check(out.getPixel(31,40)!=0xffff0000,"previous player leaked");
        badge.setView(Motion.PlayerView.OFF);
        out.recycle();
        if(game instanceof Sport){
            FramingView preview=new FramingView(game,((Sport)game)::needsFraming);
            check(!preview.needed(),"menu must not request camera frames");
            Bitmap frame=Bitmap.createBitmap(1440,810,Bitmap.Config.ARGB_8888);
            Canvas target=new Canvas(frame);
            final int base=0xff69708a;
            frame.eraseColor(base);
            preview.onPreview(pixels,w,h,SystemClock.elapsedRealtimeNanos());
            preview.draw(target,"Stand inside the frame",false,StanceFrame.SEARCH);
            check(frame.getPixel(195,620)==0xffff0000 && frame.getPixel(261,620)==0xff00ff00,"preview mirror");
            check(frame.getPixel(720,405)==base,"game background covered");
            check(frame.getPixel(100,620)!=0xffff0000 && frame.getPixel(100,620)!=base,"outside matte");
            check(frame.getPixel(175,525)==StanceFrame.SEARCH,"search bracket");
            frame.eraseColor(base);
            preview.onPreview(pixels,w,h,SystemClock.elapsedRealtimeNanos());
            preview.draw(target,"Stand inside the frame",true,StanceFrame.ALIGN);
            check(frame.getPixel(680,416)==0xffff0000 && frame.getPixel(760,416)==0xff00ff00,"pause mirror");
            int backdrop=frame.getPixel(30,30);
            check(backdrop!=base && backdrop!=0xff120e2b,"pause preserves dim game");
            preview.clear();
            frame.eraseColor(0);
            preview.draw(target,"Stand inside the frame",false,StanceFrame.SEARCH);
            check(frame.getPixel(195,620)!=0xffff0000,"preview not cleared");
            preview.onPreview(pixels,w,h,SystemClock.elapsedRealtimeNanos()-300_000_000L);
            frame.eraseColor(0);
            preview.draw(target,"Stand inside the frame",false,StanceFrame.SEARCH);
            check(frame.getPixel(195,620)!=0xffff0000,"stale preview");
            frame.eraseColor(base);
            StanceFrame.draw(target,544,426,352,396,StanceFrame.READY);
            StanceFrame.draw(target,896,426,352,396,StanceFrame.ALIGN);
            check(frame.getPixel(440,252)==StanceFrame.READY && frame.getPixel(790,252)==StanceFrame.ALIGN,
                    "independent seat brackets");
            check(frame.getPixel(544,426)==base && frame.getPixel(896,426)==base,"seat centers clear");
            frame.recycle();
        }
        Log.i("XeoCheck","PASS upper body mirror and owner change");
    }
    // This APK also tests games that do not include Performer. Resolve it only in Juggle Pop.
    private void checkJuggle(Sport game) throws Exception {
        java.lang.reflect.Field inputField=Sport.class.getDeclaredField("guest");
        inputField.setAccessible(true);
        PlayerSession input=(PlayerSession)inputField.get(game);
        float[] raw=new float[56];
        for(int j:new int[]{5,6,9,10,11,12}){
            raw[5+j*3]=j%2==0?280:360;
            raw[6+j*3]=j>10?390:j>6?265:290;
            raw[7+j*3]=1;
        }
        for(int mode=0;mode<2;mode++){
            game.selection=mode;
            game.screen=Game.LIVE;
            game.begin();
            game.running=true;
            try{
                Object pose=game.getClass().getDeclaredField("playerPose").get(game);
                java.lang.reflect.Field joined=pose.getClass().getDeclaredField("joined");
                java.lang.reflect.Field frozen=pose.getClass().getDeclaredField("frozen");
                input.onTracking(Motion.State.READY,1,"test");
                for(int t=0;t<=1000;t+=50)input.onFrame(new Motion.Frame(1,t*1000000L,360,raw));
                check(joined.getBoolean(pose),"join");
                input.onTracking(Motion.State.HOLD,1,"test");
                check(joined.getBoolean(pose) && frozen.getBoolean(pose),"brief pause");
                input.onTracking(Motion.State.READY,1,"test");
                input.onFrame(new Motion.Frame(1,1500000000L,360,raw));
                check(joined.getBoolean(pose) && !frozen.getBoolean(pose),"resume");
                input.onPlayerLost(1);
                input.onTracking(Motion.State.SEARCH,1,"test");
                input.onTracking(Motion.State.READY,2,"test");
                for(int t=3000;t<4000;t+=50)input.onFrame(new Motion.Frame(2,t*1000000L,360,raw));
                check(!joined.getBoolean(pose) && !input.ready(),"old player inherited");
                input.onFrame(new Motion.Frame(2,4000000000L,360,raw));
                check(joined.getBoolean(pose) && input.ready(),"second confirmation required");
            }finally{
                game.running=false;
                game.screen=Game.MENU_SCREEN;
                input.reset(false);
            }
        }
    }
    @Override public void onStart(){
        Bundle out=new Bundle();
        try {
            if("View".equals(type)){
                FutureTask<Void> test=new FutureTask<>(()->{
                    checkView(new Shell(){
                        void paint(Canvas canvas){}
                        void key(int key){}
                        void tap(float x,float y){}
                    });
                    return null;
                });
                runOnMainSync(test);test.get();
                out.putString("summary","PASS upper body mirror and owner change");
                finish(Activity.RESULT_OK,out);
                return;
            }
            Sport game=(Sport)startActivitySync(new Intent().setClassName(getTargetContext(),"com.xeo."+type)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(Shell.INTRO_MS+Shell.FADE_IN_MS+100);
            FutureTask<Void> view=new FutureTask<>(()->{checkView(game);return null;});
            runOnMainSync(view);view.get();
            if("JugglePopGame".equals(type)){
                FutureTask<Void> test=new FutureTask<>(()->{checkJuggle(game);return null;});
                runOnMainSync(test);test.get();
                out.putString("summary","PASS Juggle Pop both modes, HOLD, recovery, new owner, one confirmation, framing");
                finish(Activity.RESULT_OK,out);
                return;
            }
            runOnMainSync(()->{
                game.selection=game.options.length-1;
                game.screen=Game.LIVE;
                game.gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY);
                game.begin();
                game.onTracking(Motion.State.READY,1,"test");
                // The short Frame constructor supplies NaN controls. Use a centered, standing player.
                game.onFrame(new Motion.Frame(1,SystemClock.elapsedRealtimeNanos(),360,new float[56],0,0));
            });
            SystemClock.sleep(3700);
            Log.i("XeoCheck","ready "+type);
            if(type.equals("Bowling") || type.equals("Hoops")){
                runOnMainSync(()->{
                    synchronized(game.arena){
                        game.inputs(event(type.equals("Bowling")?Motion.Action.BOWL_RELEASE:Motion.Action.SHOT_RELEASE));
                    }
                });
                SystemClock.sleep(type.equals("Bowling")?4800:2200);
            }else SystemClock.sleep(3200);
            FutureTask<String> result=new FutureTask<>(()->{
                game.silent=true; // Fast-forwarded rolls should not trigger a burst of simultaneous cues.
                synchronized(game.arena){
                    boolean bowling=type.equals("Bowling"),dash=type.equals("Dash");
                    int shots=0;
                    if(dash){
                        android.content.SharedPreferences prefs=game.getPreferences(0);
                        boolean hasBest=prefs.contains("best");
                        int saved=prefs.getInt("best",0);
                        game.offset=-1;game.inputs(event(Motion.Action.JUMP));
                        for(int i=0;i<18000 && game.screen==Game.LIVE;i++)game.advance(1f/60);
                        if(hasBest)prefs.edit().putInt("best",saved).apply();
                        else prefs.edit().remove("best").apply();
                    }else{
                        game.begin();
                        for(;shots<100 && game.screen==Game.LIVE;shots++){
                            game.liveKey(Shell.OK);
                            int turn=game.player;
                            game.inputs(event(bowling?Motion.Action.BOWL_RELEASE:Motion.Action.SHOT_RELEASE));
                            // A real handoff pauses the clock until the next player confirms.
                            for(int i=0;i<(bowling?425:170) && game.screen==Game.LIVE && game.player==turn;i++)
                                game.advance(1f/60);
                        }
                        for(int i=0;i<game.players;i++)check(game.scores[i]>0,"no scoring "+type+" "+i);
                        if(!bowling)check(game.scores[0]==game.scores[1] && game.scores[1]==game.scores[2],"centered shots diverged");
                        check(game.summary.contains("Tie"),"expected equal scores after "+shots+" releases: "+game.summary+" "+game.detail);
                        if(bowling)check(shots>=40 && shots<=84 && game.scores[0]<=300,"rolls "+shots);
                    }
                    check(game.screen==Game.RESULT,"did not finish "+type);
                    checkResultBack(game);
                    return "PASS "+type+" releases="+shots+" "+game.summary+" "+game.detail;
                }
            });
            runOnMainSync(result);out.putString("summary",result.get());
            SystemClock.sleep(500);finish(Activity.RESULT_OK,out);
        }catch(Throwable e){Log.e("XeoCheck","test",e);out.putString("error",e.toString());finish(Activity.RESULT_CANCELED,out);}
    }
}
