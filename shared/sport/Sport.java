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
    private final PlayerSeat seat=new PlayerSeat();
    boolean playerBadge;
    private boolean showPhoto;
    private Bitmap portrait;
    private int[] pixels;
    private float position=Float.NaN;
    private long photoTime;
    private static final int SIZE=Motion.Portrait.SIZE;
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
        showPhoto=playerBadge && getPreferences(0).getBoolean("photo",true);
        createCamera();
    }
    private void createCamera(){
        camera=MotionCamera.create(this,true,new Motion.Options(false,true,true,showPhoto),this);
    }
    private void togglePhoto(){
        showPhoto=!showPhoto;
        getPreferences(0).edit().putBoolean("photo",showPhoto).apply();
        camera.close();createCamera();sound("move");
    }
    void photoOption(Canvas c){
        if(playerBadge)pill(c,"Menu   /   Live portrait   "+(showPhoto?"On":"Off"),1200,754,384,false);
    }
    @Override void paint(Canvas c){
        super.paint(c);
        if(screen==MENU_SCREEN)photoOption(c);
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
        seat.clear();clearPhoto();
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
        if(playerBadge && screen==LIVE)seat.lost(seat.owner);
        else seat.clear();
        clearPhoto();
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
        if(!handoff){
            if(playerBadge)seat.tracking(state,id);
            else seat.owner=id;
        }
        if(state!=Motion.State.READY){
            countdown=Math.max(countdown,1.1f);offset=drop=0;clearPhoto();
        }
    }
    @Override public void onPlayerLost(int id){
        if(playerBadge && !handoff){seat.lost(id);clearPhoto();}
    }
    private void clearPhoto(){
        position=Float.NaN;
        if(portrait!=null){
            portrait.eraseColor(0);portrait=null;
            Arrays.fill(pixels,0);pixels=null;
        }
    }
    // Follow the same seat and re-entry rules as gameplay, including manual confirmation.
    @Override float gaze(){
        if(handoff || seat.returning || tracking!=Motion.State.READY || seat.owner<=0)return 0;
        return offset;
    }
    @Override public void onFrame(Motion.Frame f){
        if(handoff || tracking!=Motion.State.READY || f.playerId!=seat.owner)return;
        offset=f.lateral;drop=f.drop;
        if(!playerBadge)return;
        seat.confirm(f);
        if(showPhoto && !seat.returning && f.portrait!=null){
            if(portrait==null){
                portrait=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
                pixels=new int[SIZE*SIZE];
            }
            f.portrait.copyArgb(pixels);
            portrait.setPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
            photoTime=f.timeNs;
        }else clearPhoto();
        position=1-(f.x(11)+f.x(12))*.5f;
    }
    @Override public void onAction(Motion.Event e){
        if(active && running && !handoff && !seat.returning && e.playerId==seat.owner && tracking==Motion.State.READY && countdown<=0)
            synchronized(arena){inputs(e);}
    }
    void notice(String label,boolean positive){
        message=label;messageTime=1.15f;sound(positive?"ok":"miss");
    }
    void nextPlayer(){
        player=(player+1)%players;
        if(players>1){handoff=true;countdown=2.5f;seat.clear();clearPhoto();offset=drop=0;}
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
        }else if(k==OK && seat.returning && tracking==Motion.State.READY){
            seat.returning=false;sound("ok");
        }
    }
    @Override void liveTap(float x,float y){if(handoff || seat.returning)liveKey(OK);}
    int promptOffset(){return 0;}
    @Override void drawLive(Canvas c){
        boolean tracked=tracking==Motion.State.READY;
        if(tracked && !handoff && !seat.returning){
            if(countdown>0)countdown-=dt;
            else synchronized(arena){advance(dt);arena.time+=dt;}
        }
        if(screen!=LIVE)return;
        overlay(c);
        if(playerBadge)badge(c);
        if(handoff || seat.returning || !tracked || countdown>0) {
            c.save();c.translate(0,promptOffset());
            rect(c,300,304,840,190,38,0xee141030);
            String prompt=handoff?"Player "+(player+1)+"   /   Press OK to start":
                    seat.returning?"P"+(player+1)+(tracked?"   /   Ready to resume?":"   /   Return to the center"):
                    tracking==Motion.State.HOLD?"P"+(player+1)+"   /   Tracking paused":
                    tracked?"Ready   "+Math.max(1,(int)Math.ceil(countdown)):
                    tracking==Motion.State.CALIBRATING?"Stand still":
                    "Step into the center";
            if(handoff && messageTime>0)pill(c,message,720,238,360,true);
            text(c,prompt,720,368,42,WHITE);
            String help=tracked && seat.returning?"Hold your right hand up for 1 second or press OK":
                    tracked || handoff?instruction:"Keep your head and both feet in view";
            text(c,help,720,437,23,ACCENT);
            if(tracked && seat.returning)rect(c,470,468,500*clamp(seat.progress()),7,4,ACCENT);
            c.restore();
        }else if(messageTime>0){
            messageTime-=dt;
            pill(c,message,720,238,360,true);
        }
        if(tracked && !handoff && !seat.returning && countdown<=0)text(c,instruction,720,768,21,WHITE);
    }
    private void badge(Canvas c){
        if(portrait!=null && android.os.SystemClock.elapsedRealtimeNanos()-photoTime>=150_000_000L)clearPhoto();
        int color=tracking==Motion.State.READY && !handoff && !seat.returning?Arena.CYAN:Arena.GOLD;
        rect(c,35,669,262,116,38,0xee181238);
        dot(c,94,727,46,0xff42336a);
        if(portrait!=null && !seat.returning){
            c.save();c.scale(-1,1,94,727);
            cover(c,portrait,94,727,90,90,45);
            c.restore();
        }else{
            dot(c,94,714,13,ACCENT);
            rect(c,70,732,48,22,11,ACCENT);
        }
        ring(c,94,727,47,4,color);
        text(c,"P"+(player+1),214,707,31,WHITE);
        rect(c,160,746,108,6,3,0x70ffffff);
        rect(c,213,740,2,18,1,WHITE);
        if(Float.isFinite(position))dot(c,160+108*clamp(position),749,9,color);
    }
    void hud(Canvas c,String left,String center,String right) {
        rect(c,35,26,1370,76,30,0xe3181238);
        text(c,left,210,64,26,WHITE);text(c,center,720,64,33,ACCENT);text(c,right,1220,64,25,WHITE);
        rect(c,330,738,780,58,29,0xc3161237);
    }
}
