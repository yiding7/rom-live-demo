package com.xeo;

import android.graphics.*;
import dev.romlive.motion.*;
import java.util.Arrays;
import static dev.romlive.motion.Motion.PlayerView.*;

/** Turns, tracking, countdown and simulation share one monotonic foreground clock. */
abstract class Sport extends Game implements Motion.Listener {
    final Arena arena=new Arena();
    private MotionCamera camera;
    private Motion.State tracking=Motion.State.SEARCH;
    private float countdown;
    private boolean handoff;
    private final PlayerRecovery seat=new PlayerRecovery();
    private PlayerRecovery.Step step=PlayerRecovery.Step.BLOCKED;
    boolean inputActive(){return guest==null?seat.active() && step==PlayerRecovery.Step.ACTIVE:guest.playing();}
    /** Seed any game-specific hand paths here. Never score the recovery frame. */
    void onRecovery(Motion.Frame baseline,boolean confirmed){}
    boolean playerBadge;
    private PlayerSession guest;
    private boolean streaming;
    private final PlayerBadge badge=new PlayerBadge(this);
    private final FramingView framing=new FramingView(this,this::needsFraming);
    private final PositionGuide guide=new PositionGuide();
    private JoinPreview join;
    boolean joining(){return join!=null && join.joining();}
    boolean needsFraming(){
        return streaming && screen==LIVE && !handoff &&
                (!(guest==null?seat.active():guest.ready()) || joining());
    }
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
        // The original Creator Kit activities can override every callback without calling super.
        if(getPackageName().endsWith(".tracked"))
            guest=new PlayerSession(this,badge);
        if(guest!=null || getPackageName().endsWith(".board"))
            join=new JoinPreview(this);
        if((playerBadge || guest!=null) && getPreferences(0).getBoolean("photo",true))
            badge.setView(getPreferences(0).getBoolean("upperBody",true)?UPPER_BODY:HEAD);
        createCamera();
    }
    private void createCamera(){
        camera=MotionCamera.create(this,INVERTED_MOUNT,new Motion.Options(false,true,true,badge.view()),
                guest==null?this:guest,framing);
    }
    private void togglePhoto(){
        badge.setView(badge.view()==UPPER_BODY?HEAD:badge.view()==HEAD?OFF:UPPER_BODY);
        getPreferences(0).edit().putBoolean("photo",badge.enabled()).putBoolean("upperBody",badge.view()==UPPER_BODY).apply();
        camera.close();createCamera();sound("move");
    }
    @Override void afterPaint(Canvas c){
        if(streaming && screen==LIVE && !handoff){
            boolean visible=guest==null?tracking==Motion.State.READY:guest.visible();
            PositionGuide g=guest==null?guide:guest.guide;
            g.update(visible,now);
            if(needsFraming()){
                Motion.State state=guest==null?tracking:guest.state();
                boolean calibrating=state==Motion.State.CALIBRATING;
                String cue=g.cue(now);
                String help=visible?(joining()?"Follow the on-screen gesture":"Raise right hand or press OK"):
                        calibrating?"Stand still to calibrate":"Stand inside the frame";
                if(!g.waiting() || g.warning(now) || calibrating){
                    boolean paused=g.paused(now);
                    framing.draw(c,cue!=null && !paused?cue:help,paused,FramingView.accent(state,cue));
                }
                return;
            }
            FramingView.banner(this,c,g.cue(now));
        }
        framing.clear();
        if(guest==null)return;
        if(screen==LIVE && streaming)badge.single(c,guest,666);
        if(screen==MENU_SCREEN)photoOption(c);
    }
    @Override boolean consumeKey(int k){
        if(guest==null)return false;
        if(screen==MENU_SCREEN && k==MENU){togglePhoto();return true;}
        return screen==LIVE && k==OK && guest.confirm();
    }
    @Override boolean consumeTap(float x,float y){
        return guest!=null && screen==MENU_SCREEN && Math.abs(x-1200)<=192 && Math.abs(y-754)<=30 && consumeKey(MENU);
    }
    void photoOption(Canvas c){
        if(!playerBadge && guest==null)return;
        String label=badge.view()==UPPER_BODY?"Upper body":badge.view()==HEAD?"Head":"Icon";
        pill(c,"Menu   /   View    "+label,1200,754,384,false);
    }
    @Override void paint(Canvas c){
        super.paint(c);
        if(screen==MENU_SCREEN && guest==null)photoOption(c);
    }
    @Override void key(int k){
        if(playerBadge && screen==MENU_SCREEN && k==MENU)togglePhoto();
        else super.key(k);
    }
    @Override void tap(float x,float y){
        if(playerBadge && screen==MENU_SCREEN && Math.abs(x-1200)<=192 && Math.abs(y-754)<=30)togglePhoto();
        else super.tap(x,y);
    }
    abstract void configure();
    abstract void newGame();
    abstract void advance(float delta);
    abstract void inputs(Motion.Event event);
    abstract void overlay(Canvas canvas);
    @Override void begin(){
        seat.reset();guide.reset();badge.clear();
        if(guest!=null)guest.reset(false);
        player=0;players=selection+1;handoff=false;countdown=2.5f;messageTime=0;
        Arrays.fill(scores,0);
        synchronized(arena){newGame();}
    }
    @Override void connect(){
        tracking=Motion.State.SEARCH;
        countdown=2.5f;
        gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        streaming=true;
        camera.start();
    }
    @Override void disconnect(){
        streaming=false;
        guide.reset();
        framing.clear();
        if(guest!=null)guest.reset(screen==LIVE);
        if(screen==LIVE)seat.suspend();
        else seat.reset();
        badge.clear();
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
        if(guest==null && id!=seat.playerId())badge.clear();
        tracking=state;
        if(!handoff && guest==null)seat.onTracking(state,id);
        if(state==Motion.State.HOLD){
            badge.pause(id);offset=drop=0;
        }else if(state!=Motion.State.READY){
            countdown=Math.max(countdown,1.1f);offset=drop=0;badge.clear();
        }
    }
    @Override public void onPlayerLost(int id){
        if(!handoff && guest==null){seat.onPlayerLost(id);badge.clear();}
    }
    // Follow the same seat and re-entry rules as gameplay, including manual confirmation.
    @Override float gaze(){
        if(guest!=null)return guest.gaze();
        if(handoff || seat.needsConfirmation() || tracking!=Motion.State.READY || seat.playerId()<=0)return 0;
        return offset;
    }
    @Override public void onFrame(Motion.Frame f){
        if(handoff || tracking!=Motion.State.READY)return;
        if(guest==null){
            step=seat.onFrame(f);
            if(f.playerId==seat.playerId())guide.observe(f);
            if(step==PlayerRecovery.Step.BLOCKED)return;
            if(step!=PlayerRecovery.Step.ACTIVE)onRecovery(f,step==PlayerRecovery.Step.CONFIRMED);
            if(playerBadge)badge.update(f);
        }
        offset=f.lateral;drop=f.drop;
    }
    @Override public void onAction(Motion.Event e){
        if(active && running && !handoff && inputActive() && (guest!=null || seat.allows(e)) && countdown<=0)
            synchronized(arena){inputs(e);}
    }
    void notice(String label,boolean positive){
        message=label;messageTime=1.15f;sound(positive?"ok":"miss");
    }
    void nextPlayer(){
        player=(player+1)%players;
        if(players>1){handoff=true;countdown=2.5f;seat.reset();guide.reset();badge.clear();offset=drop=0;}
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
            handoff=false;messageTime=0;tracking=Motion.State.SEARCH;camera.resetPlayer();sound("ok");
        }else if(k==OK && seat.confirm()){
            sound("ok");
        }
    }
    @Override void liveTap(float x,float y){if(handoff || seat.needsConfirmation())liveKey(OK);}
    int promptOffset(){return 0;}
    @Override void drawLive(Canvas c){
        boolean tracked=tracking==Motion.State.READY;
        if(tracked && !handoff && inputActive()){
            if(countdown>0)countdown-=dt;
            else synchronized(arena){advance(dt);arena.time+=dt;}
        }
        if(screen!=LIVE)return;
        overlay(c);
        if(playerBadge && !needsFraming())badge.draw(c,player,tracked && !handoff && !seat.needsConfirmation(),35,badge.view()==UPPER_BODY?547:669,1);
        if(!handoff && !tracked)return; // FramingView owns acquisition and loss prompts.
        if(handoff || seat.needsConfirmation() || countdown>0) {
            c.save();c.translate(0,promptOffset());
            rect(c,300,304,840,190,38,0xee141030);
            String prompt=handoff?"Player "+(player+1)+"   /   Press OK to start":
                    seat.needsConfirmation()?"P"+(player+1)+"   /   Ready to resume?":
                    "Ready   "+Math.max(1,(int)Math.ceil(countdown));
            if(handoff && messageTime>0)pill(c,message,720,238,360,true);
            text(c,prompt,720,368,42,WHITE);
            String help=tracked && seat.needsConfirmation()?"Hold your right hand up for 1 second or press OK":
                    instruction;
            text(c,help,720,437,23,ACCENT);
            if(tracked && seat.needsConfirmation())rect(c,470,468,500*clamp(seat.progress()),7,4,ACCENT);
            c.restore();
        }else if(messageTime>0){
            messageTime-=dt;
            pill(c,message,720,238,360,true);
        }
        if(tracked && !handoff && !seat.needsConfirmation() && countdown<=0)text(c,instruction,720,768,21,WHITE);
    }
    void hud(Canvas c,String left,String center,String right) {
        rect(c,35,26,1370,76,30,0xe3181238);
        text(c,left,210,64,26,WHITE);text(c,center,720,64,33,ACCENT);text(c,right,1220,64,25,WHITE);
        rect(c,330,738,780,58,29,0xc3161237);
    }
}
