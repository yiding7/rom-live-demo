package com.xeo;
import android.graphics.*;
import dev.romlive.motion.Motion;
import java.util.Random;

public final class Party extends Game implements Motion.Listener {
    final PlayerBadge badge=new PlayerBadge(this);
    final PlayerSession session=new PlayerSession(this,badge);
    @Override float gaze(){return session.gaze();}
    @Override public void onError(String reason){error(reason);}
    @Override public void onAction(Motion.Event event){} // Team hits still come from the shared mask.
    @Override public void onTracking(Motion.State state,int id,String reason){
        if(state!=Motion.State.READY){
            stopSound(beat);beat=0;beatAt=elapsed;moved=false;
        }
    }
    @Override void paint(Canvas c){
        super.paint(c);
        if(screen==MENU_SCREEN)pill(c,"Menu   /   Live portrait   "+(badge.enabled()?"On":"Off"),1200,754,384,false);
        if(screen==LIVE && mirror.seen!=0){
            if(selection==0 || session.ready())badge.single(c,session,selection==0?24:602);
            if(selection==0)return;
            PositionGuide guide=session.guide;
            guide.update(session.visible(),now);
            if(!session.ready() && (!guide.waiting() || guide.warning(now) || session.state()==Motion.State.CALIBRATING)){
                boolean paused=guide.paused(now);
                if(paused)rect(c,0,0,1440,810,0,0x66120e2b);
                String cue=guide.cue(now);
                // The GL mirror already fills the scene. Keep the score and menu accessible.
                StanceFrame.draw(c,720,405,1440,676,FramingView.accent(session.state(),cue));
                if(paused){
                    pill(c,"Game paused",720,58,284,false);
                    pill(c,"Return to the center of the frame",720,757,555,false);
                }else pill(c,cue!=null?cue:session.prompt(),720,58,520,false);
            }else FramingView.banner(this,c,guide.cue(now));
        }
    }
    @Override void key(int k){
        if(screen==MENU_SCREEN && k==MENU){
            badge.setView(badge.enabled()?Motion.PlayerView.OFF:Motion.PlayerView.HEAD);
            getPreferences(0).edit().putBoolean("photo",badge.enabled()).apply();
            sound("move");
        }else if(screen==LIVE && k==OK && session.confirm())sound("ok");
        else super.key(k);
    }
    @Override void tap(float x,float y){
        if(screen==MENU_SCREEN && Math.abs(x-1200)<=192 && Math.abs(y-754)<=30)key(MENU);
        else super.tap(x,y);
    }
    private final String[] filters={"Stretch Up","Squish","Bubble World","Twister","Funny Mirror",
            "Kaleidoscope","Rainbow Trails","Pixel Pop","Jelly Dance","Neon Motion","Time Echo","Confetti Storm"};
    private final int[] colors={0xff44ecff,0xffff5bad,0xffffdf46,0xffac83ff,0xff78ff8b};
    private final Mirror mirror=new Mirror(this);
    private final byte[] mask=new byte[Mirror.W*Mirror.H];
    private final Random random=new Random();
    private final Orb[] orbs=new Orb[16];
    private final Particle[] dots=new Particle[280];
    private int filter,score,next,beat,target,retries;
    private float elapsed,shuffleTime,beatAt;
    private boolean shuffle,moved;
    private long sampled;
    private static class Orb {float x,y,r,speed;int color;}
    private static class Particle {float x,y,vx,vy,t;int color;}
    @Override void init(){
        badge.setView(getPreferences(0).getBoolean("photo",true)?Motion.PlayerView.HEAD:Motion.PlayerView.OFF);
        name="Prism Party";subtitle="Move together   /   1–4 players";
        options=new String[]{"Free Play","Bubble Burst","Color Rush","Freeze Party"};
        gl.setRenderer(mirror);
        gl.setRenderMode(android.opengl.GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        for(int i=0;i<dots.length;i++)dots[i]=new Particle();
        for(int i=0;i<orbs.length;i++)orbs[i]=new Orb();
    }
    private void spawn(Orb o,boolean initial){
        o.r=42+random.nextInt(28);o.x=90+random.nextInt(1260);o.y=initial?160+random.nextInt(555):900+random.nextInt(200);
        o.speed=60+random.nextInt(90);o.color=random.nextInt(5);
    }
    @Override void begin(){
        session.reset(false);
        for(Orb o:orbs)spawn(o,true);
        for(Particle q:dots)q.t=0;
        retries=0;score=0;elapsed=0;target=0;shuffleTime=0;beatAt=0;moved=false;
        mirror.mode=selection==0?filter:-1;
    }
    @Override void connect(){mirror.start();}
    @Override void disconnect(){session.reset(screen==LIVE);mirror.stop();stopSound(beat);beatAt=elapsed;}
    @Override void liveKey(int k){
        if(selection!=0)return;
        if(k==OK || k==MENU){shuffle=!shuffle;shuffleTime=0;sound("ok");}
        else cycle(k==LEFT || k==UP?-1:1);
    }
    private void cycle(int d){
        filter=Math.floorMod(filter+d,filters.length);mirror.mode=filter;shuffleTime=0;sound("move");
    }
    @Override void liveTap(float x,float y){
        if(y>714 && x<250){back();return;}
        if(selection==0)liveKey(x>1080?OK:x<720?LEFT:RIGHT);
    }
    private boolean touched(float x,float y,float r){
        int hits=0;
        for(int j=Math.max(0,(int)((y-r)/22.5));j<36 && j*22.5<y+r;j++)
            for(int i=Math.max(0,(int)((x-r)/22.5));i<64 && i*22.5<x+r;i++)
                if(mask[j*64+i]!=0 && Math.hypot(i*22.5+11-x,j*22.5+11-y)<r && ++hits>=4)return true;
        return false;
    }
    private void burst(float x,float y,int count){
        for(int i=0;i<count;i++){
            Particle q=dots[next++%dots.length];
            q.x=x;q.y=y;q.vx=random.nextFloat()*500-250;q.vy=random.nextFloat()*480-340;
            q.color=colors[random.nextInt(5)];q.t=.5f+random.nextFloat()*.4f;
        }
    }
    @Override void drawLive(Canvas c){
        if(mirror.seen==0){c.drawColor(DARK);text(c,"Opening camera…",720,405,40,WHITE);return;}
        if(now-mirror.seen>1500){
            if(retries++<2){session.reset(true);mirror.stop();mirror.start();}
            else error("Stream stopped");
            return;
        }
        mirror.poll();
        if(selection!=0 && !session.ready()){
            pill(c,"Game Menu",135,758,212,false);
            pill(c,"Team   "+score,160,63,240,true);
            pill(c,(int)Math.ceil(30-elapsed)+" s",1290,63,190,false);
            sampled=mirror.read(mask);
            return;
        }
        elapsed+=dt;shuffleTime+=dt;
        if(selection==0 && shuffle && shuffleTime>=15)cycle(1);
        long stamp=mirror.read(mask);
        boolean fresh=sampled!=stamp && now-stamp<150;
        sampled=stamp;
        int count=0;
        for(int i=0;i<mask.length;i++)if(mask[i]!=0) {
            count++;
            if(selection==0 && fresh && (filter==6 || filter==7 || filter==11) && random.nextInt(12)==0)
                burst((i%64)*22.5f+11,(i/64)*22.5f+11,filter==11?5:1);
        }
        if(selection==1 || (selection==0 && filter==2))for(Orb o:orbs) {
            o.y-=dt*o.speed;
            if(o.y< -o.r)spawn(o,false);
            int col=colors[o.color];
            dot(c,o.x,o.y,o.r,0x55ffffff);
            ring(c,o.x,o.y,o.r,6,col);
            dot(c,o.x-o.r*.35f,o.y-o.r*.42f,o.r*.17f,WHITE);
            if(fresh && touched(o.x,o.y,o.r)){burst(o.x,o.y,22);spawn(o,false);score++;sound("pop");}
        }
        String prompt="";
        if(selection==2){
            int hit=-1;
            for(int i=0;i<5;i++){
                float x=220+250*i,y=340+135*(i%2);
                dot(c,x,y,92,colors[i]);ring(c,x,y,92,5,WHITE);
                if(i==target && fresh && touched(x,y,92))hit=i;
            }
            if(hit>=0){burst(220+250*hit,340+135*(hit%2),40);target=(hit+1+random.nextInt(4))%5;score++;sound("pop");}
            prompt="Touch this color";
            dot(c,930,132,30,colors[target]);
        }
        if(selection==3) {
            float phase=elapsed%6;
            if(phase<4 && elapsed>=beatAt){beat=sound("beat");beatAt=elapsed+1.99f;}
            if(phase>=4){stopSound(beat);beatAt=elapsed;beat=0;}
            prompt=phase<4?"Dance!":"Freeze!";
            if(phase<4 && count>40 && phase>=dt)moved=true;
            if(phase>4.35 && count>62)moved=false;
            if((int)(elapsed/6)>(int)((elapsed-dt)/6)){
                if(moved){score+=10;burst(720,330,120);sound("ok");}
                moved=false;
            }
        }
        for(Particle q:dots)if(q.t>0){
            q.t-=dt;q.x+=q.vx*dt;q.y+=q.vy*dt;q.vy+=620*dt;
            c.save();c.rotate(460*q.t,q.x,q.y);rect(c,q.x,q.y,12,21,filter==7?0:5,q.color);c.restore();
        }
        if(selection!=0 && elapsed>=30){results("Team Score   "+score,options[selection]+"    /    30 seconds");return;}
        pill(c,"Game Menu",135,758,212,false);
        if(selection==0){
            rect(c,468,718,504,78,39,0xd51e1142);
            text(c,filters[filter],720,757,32,WHITE);
            arrow(c,515,757,180,ACCENT);arrow(c,925,757,0,ACCENT);
            pill(c,"Auto Shuffle   "+(shuffle?"On":"Off"),1250,758,312,shuffle);
        }else{
            pill(c,"Team   "+score,160,63,240,true);pill(c,(int)Math.ceil(30-elapsed)+" s",1290,63,190,false);
            if(!prompt.isEmpty())pill(c,prompt,720,132,340,false);
        }
    }
}
