package com.xeo;

import android.graphics.Canvas;
import dev.romlive.motion.Motion;

/**
 * One player. The SDK tracks a single body, so there is no side-by-side match.
 * Camera frames stay in memory. Sport stops the camera when the round or the menu ends.
 */
public final class RomBlocksGame extends Sport {
    private static final String JOIN="Hold your right hand at shoulder height for 1 second";
    private static final String PLAY="Step to move. Raise both hands, then lower one to turn or both to slam.";
    private static final String REST="Raise both hands overhead to resume";
    private static final int[] COLOR={0,0xffff4fa3,0xffb8ff3d,0xff35e3ff,0xffff8a3d,0xff9a6bff,0xffff5a5a,0xffffe86b,0xff7b8499};
    private RomSession session;
    private BeatAudio tune;
    private long startHold,lastNs,firstNs,owner;
    private boolean joined,fresh;
    private float lateral,leftU,rightU,wrists,sampleT,lastSample;
    private boolean leftSeen,rightSeen;
    private float shake,press,flash,pop;
    private String popText="";
    private int streak;
    private float lastSlam=-99;
    void configure(){
        playerBadge=true;
        name="Rom Blocks"; subtitle="1 player";
        options=new String[]{"Start"};
        instruction=JOIN;
        tune=new BeatAudio();
    }
    @Override boolean joining(){return session!=null && !joined;}
    void newGame(){
        session=new RomSession(1+(int)(System.nanoTime()&0xffff));
        session.play.dropAnim=0.10f;
        joined=false; fresh=false; startHold=lastNs=firstNs=owner=0; lastSample=0; streak=0; lastSlam=-99;
        shake=press=flash=pop=0; popText="";
        instruction=JOIN;
        tune.hold(true); tune.rewind(); tune.bpm=BeatMark.bpm(1);
        arena.scene=a->a.camera(0,1.15f,3.4f,0,.9f,0,52,0xff14081f);
    }
    @Override void disconnect(){
        super.disconnect();
        if(tune!=null) tune.hold(true);
    }
    @Override protected void onDestroy(){
        if(tune!=null) tune.close();
        super.onDestroy();
    }
    @Override public void onTracking(Motion.State state,int id,String reason){
        super.onTracking(state,id,reason);
        boolean changed=owner!=0 && id!=owner;
        if(state!=Motion.State.READY || changed){
            tune.hold(true);
            startHold=0; fresh=false;
            if(session!=null){session.arms.clearPending(); session.lane.clearConfirm();}
        }
        if(changed){
            joined=false;
            if(session!=null) session.arms.reset();
            instruction=JOIN;
        }
        owner=id;
    }
    @Override void onRecovery(Motion.Frame baseline,boolean confirmed){
        startHold=0; fresh=false; lateral=baseline.lateral;
        if(session!=null){
            session.arms.clearPending();
            session.lane.rebuild(baseline.lateral);
        }
        if(confirmed && !joined) join();
    }
    private void join(){
        joined=true; fresh=false; startHold=0;
        if(session!=null){
            session.arms.reset();
            session.lane.rebuild(lateral);
        }
        instruction=PLAY;
    }
    @Override public void onFrame(Motion.Frame f){
        super.onFrame(f);
        if(!inputActive() || f.playerId!=owner || session==null){
            if(tune!=null) tune.hold(true);
            fresh=false;
            return;
        }
        if(lastNs>0 && (f.timeNs<lastNs || f.timeNs-lastNs>=150_000_000L)) startHold=0;
        lastNs=f.timeNs;
        lateral=f.lateral;
        readHands(f);
        if(firstNs==0) firstNs=f.timeNs;
        sampleT=(f.timeNs-firstNs)/1e9f;
        if(!joined){
            fresh=false;
            if(f.score(10)<.5f || f.score(6)<.5f || !(f.y(10)<=f.y(6))){startHold=0; return;}
            if(startHold==0) startHold=f.timeNs;
            if(f.timeNs-startHold>=1_000_000_000L) join();
            return;
        }
        fresh=true;
    }
    private void readHands(Motion.Frame f){
        leftSeen=rightSeen=false; leftU=rightU=wrists=0;
        if(f.score(5)<.4f || f.score(6)<.4f) return;
        float sw=span(f,5,6);
        if(!(sw>0.02f)) return;
        float sy=(f.y(5)+f.y(6))*.5f;
        leftSeen=seen(f,9); rightSeen=seen(f,10);
        if(leftSeen) leftU=(sy-f.y(9))/sw;
        if(rightSeen) rightU=(sy-f.y(10))/sw;
        if(leftSeen && rightSeen) wrists=span(f,9,10)/sw;
    }
    private static boolean seen(Motion.Frame f,int joint){
        return f.score(joint)>=.4f && !Float.isNaN(f.x(joint)) && !Float.isNaN(f.y(joint));
    }
    private static float span(Motion.Frame f,int a,int b){
        float dx=(f.x(a)-f.x(b))*(16f/9f), dy=f.y(a)-f.y(b);
        return (float)Math.hypot(dx,dy);
    }
    void inputs(Motion.Event event){}
    void advance(float dt){
        if(session==null || session.play.over) return;
        boolean tracking=inputActive();
        boolean simulating=joined && tracking && !session.arms.resting;
        if(tune!=null) tune.hold(!simulating);
        if(!joined) return;
        if(fresh){
            float step=Math.min(.25f,Math.max(.001f,sampleT-lastSample));
            if(lastSample<=0) step=1f/30f;
            float now=tune.available?tune.seconds():session.clock();
            int before=session.beat.combo;
            session.steer(simulating,lateral,now,step);
            session.hands(tracking,leftU,rightU,leftSeen,rightSeen,wrists,sampleT,now);
            if(session.beat.combo>before && session.beat.recent>0){
                if(tune!=null) tune.blip();
                if(pop<=0){pop=.7f; popText=session.beat.combo>1?"ON BEAT  x"+session.beat.combo:"ON BEAT";}
            }
            session.beat.recent=0;
            lastSample=sampleT; fresh=false;
        }
        int score=session.play.score;
        session.frame(simulating,dt);
        if(session.play.over){
            if(tune!=null) tune.hold(true);
            results("Score    "+session.play.score,"Lines "+session.play.lines+"    /    level "+session.play.level);
            return;
        }
        if(tune!=null) tune.bpm=BeatMark.bpm(session.play.level);
        if(session.play.fxSlam){
            float now=tune==null?session.clock():tune.seconds();
            streak=now-lastSlam<2.2f?Math.min(4,streak+1):1;
            lastSlam=now;
            if(tune!=null) tune.slam();
            shake=10f*(1f+.2f*(streak-1));
            press=.3f; flash=1f; pop=.85f;
            popText=streak>1?"SLAM  x"+streak:"SLAM";
            session.play.fxSlam=false;
        }
        if(session.play.fxClear){
            pop=.9f; popText="+"+session.play.fxScore;
            if(tune!=null) tune.blip();
            session.play.fxClear=false;
        }
        if(session.play.score==score && session.arms.resting) instruction=REST;
        else if(joined && !session.arms.resting) instruction=PLAY;
    }
    void overlay(Canvas c){
        if(session==null) return;
        RomPlay play=session.play;
        float pulse=tune==null?0:tune.pulse();
        int lamp=tune==null?0:tune.lamp();
        hud(c,"Lv  "+play.level,""+play.score,"Lines  "+play.lines);
        for(int i=0;i<4;i++) dot(c,640+i*46f,118,i==lamp?8+5*pulse:4,i==lamp?0xff35e3ff:0x33ffffff);
        shake=Math.max(0,shake-dt*28); press=Math.max(0,press-dt*3.2f);
        flash=Math.max(0,flash-dt*3.4f); pop=Math.max(0,pop-dt*1.3f);
        float wobble=(float)Math.cos((tune==null?0:tune.seconds())*15*Math.PI*2);
        float cell=26, left=548+wobble*shake*.35f, top=146+press*cell+shake*.55f;
        float width=cell*10, height=cell*20;
        rect(c,left-18,top-18,width+36,height+36,22,((int)(28+78*pulse)<<24)|0x35e3ff);
        rect(c,left-10,top-10,width+20,height+20,16,0xf012081c);
        for(int y=Field.HIDDEN;y<Field.ROWS;y++) for(int x=0;x<Field.COLS;x++){
            int v=play.field.cells[y][x];
            if(v!=0) block(c,left+x*cell,top+(y-Field.HIDDEN)*cell,cell-3,COLOR[v],false);
        }
        if(play.cur!=null){
            draw(c,play.cur,play.cur.x,play.ghostY(),left,top,cell,true);
            draw(c,play.cur,play.cur.x,play.visualY(),left,top,cell,false);
        }
        if(flash>0) rect(c,left-10,top-10,width+20,height+20,16,((int)(110*flash)<<24)|0xffffe7a0);
        float nx=left+width+36, ny=top;
        rect(c,nx,ny,92,250,16,0xcc120818);
        text(c,"NEXT",nx+46,ny+28,16,0xff9ad8ff);
        for(int i=0;i<4;i++) mini(c,play.queue[i],nx+18,ny+46+i*50);
        if(pop>0) text(c,popText,left+width/2,top+78,popText.startsWith("SLAM")?40:32,WHITE);
        dot(c,left+width/2,top+height+34,8,session.arms.armed()?0xffb8ff3d:0x44ffffff);
        if(!joined && inputActive()){
            rect(c,462,528,840,112,28,0xee24164a);
            text(c,JOIN,882,568,26,WHITE);
            rect(c,522,604,720,16,8,0x55000000);
            if(startHold>0) rect(c,522,604,720*clamp((lastNs-startHold)/1e9f),16,8,ACCENT);
        }else if(session.arms.resting){
            rect(c,300,528,840,96,24,0xee24164a);
            text(c,REST,720,566,26,WHITE);
            rect(c,420,596,600*clamp(session.arms.resumeProgress()),12,6,0xffb8ff3d);
        }
    }
    private void draw(Canvas c,RomPlay.Piece piece,int originX,float originY,float left,float top,float cell,boolean ghost){
        int[] shape=Shapes.CELL[piece.kind][piece.rot];
        for(int i=0;i<8;i+=2){
            float y=originY+shape[i+1];
            if(y<Field.HIDDEN) continue;
            block(c,left+(originX+shape[i])*cell,top+(y-Field.HIDDEN)*cell,cell-3,COLOR[piece.kind+1],ghost);
        }
    }
    private void mini(Canvas c,int kind,float x,float y){
        int[] shape=Shapes.CELL[kind][0];
        for(int i=0;i<8;i+=2) block(c,x+shape[i]*12,y+shape[i+1]*12,10,COLOR[kind+1],false);
    }
    private void block(Canvas c,float x,float y,float size,int color,boolean ghost){
        if(ghost){rect(c,x,y,size,size,5,0x33ffffff); return;}
        rect(c,x,y,size,size,5,color);
        rect(c,x+2,y+2,size-4,Math.max(3,size*.28f),3,0x66ffffff);
    }
}
