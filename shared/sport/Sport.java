package com.xeo;

import android.graphics.*;
import dev.romlive.motion.*;
import java.util.Arrays;

/** Turns, tracking, countdown and simulation share one monotonic foreground clock. */
abstract class Sport extends Game implements Motion.Listener {
    final Arena arena=new Arena();
    private MotionCamera camera;
    private Motion.State tracking=Motion.State.SEARCH;
    private float countdown;
    private boolean handoff;
    int players,player;
    float offset,drop;
    final int[] scores=new int[4];
    String message="";
    float messageTime;
    String instruction;
    int best;
    @Override void init(){
        arena.prepare(this);
        configure();
        gl.setRenderer(arena);
        gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        camera=MotionCamera.create(this,true,new Motion.Options(false,true,true),this);
    }
    abstract void configure();
    abstract void newGame();
    abstract void advance(float delta);
    abstract void inputs(Motion.Event event);
    abstract void overlay(Canvas canvas);
    @Override void begin(){
        player=0;players=selection+1;handoff=false;countdown=2.5f;messageTime=0;
        Arrays.fill(scores,0);
        synchronized(arena){newGame();}
    }
    @Override void connect(){
        tracking=Motion.State.SEARCH;
        countdown=2.5f;
        gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        camera.start();
    }
    @Override void disconnect(){
        camera.stop();
        gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_WHEN_DIRTY);
    }
    @Override protected void onDestroy(){
        camera.close();
        synchronized(arena){arena.release();}
        super.onDestroy();
    }
    @Override public void onError(String reason){error(reason);}
    @Override public void onTracking(Motion.State state,int id,String reason){
        tracking=state;
        if(state!=Motion.State.READY){countdown=Math.max(countdown,1.1f);offset=drop=0;}
    }
    @Override public void onFrame(Motion.Frame f){offset=f.lateral;drop=f.drop;}
    @Override public void onAction(Motion.Event e){
        if(active && running && !handoff && tracking==Motion.State.READY && countdown<=0)
            synchronized(arena){inputs(e);}
    }
    void notice(String label,boolean positive){
        message=label;messageTime=1.15f;sound(positive?"ok":"miss");
    }
    void nextPlayer(){
        player=(player+1)%players;
        if(players>1){handoff=true;countdown=2.5f;}
    }
    String playerStats(int i){return "P"+(i+1)+"    "+scores[i];}
    void standings(){
        int high=0;
        for(int s:scores)high=Math.max(high,s);
        String winners="",line="";
        Integer[] order={0,1,2,3};
        Arrays.sort(order,0,players,(a,b)->Integer.compare(scores[b],scores[a]));
        for(int rank=0;rank<players;rank++){
            int i=order[rank];
            String who="P"+(i+1);
            if(scores[i]==high)winners+=(winners.isEmpty()?"":" + ")+who;
            line+=(rank>0?"      ":"")+playerStats(i);
        }
        results(players==1?"Score   "+high:winners.contains("+")?"Tie    "+winners:winners+" wins!",line);
    }
    @Override void liveKey(int k){
        if(k==OK && handoff){
            handoff=false;messageTime=0;camera.resetPlayer();sound("ok");
        }
    }
    @Override void liveTap(float x,float y){if(handoff)liveKey(OK);}
    int promptOffset(){return 0;}
    @Override void drawLive(Canvas c){
        boolean tracked=tracking==Motion.State.READY;
        if(tracked && !handoff){
            if(countdown>0)countdown-=dt;
            else synchronized(arena){advance(dt);arena.time+=dt;}
        }
        if(screen!=LIVE)return;
        overlay(c);
        if(handoff || !tracked || countdown>0) {
            c.save();c.translate(0,promptOffset());
            rect(c,300,304,840,190,38,0xee141030);
            String prompt=handoff?"Player "+(player+1)+"   /   Press OK to start":
                    tracked?"Ready   "+Math.max(1,(int)Math.ceil(countdown)):
                    tracking==Motion.State.CALIBRATING?"Stand still":
                    tracking==Motion.State.HOLD?"Tracking paused":"Step into the center";
            if(handoff && messageTime>0)pill(c,message,720,238,360,true);
            text(c,prompt,720,368,42,WHITE);
            text(c,tracked || handoff?instruction:"Keep your head and both feet in view",720,437,23,ACCENT);
            c.restore();
        }else if(messageTime>0){
            messageTime-=dt;
            pill(c,message,720,238,360,true);
        }
        if(tracked && !handoff && countdown<=0)text(c,instruction,720,768,21,WHITE);
    }
    void hud(Canvas c,String left,String center,String right) {
        rect(c,35,26,1370,76,30,0xe3181238);
        text(c,left,210,64,26,WHITE);text(c,center,720,64,33,ACCENT);text(c,right,1220,64,25,WHITE);
        rect(c,330,738,780,58,29,0xc3161237);
    }
}
