package com.xeo;

import dev.romlive.motion.Motion;

/** Visual continuity only. Never grants ownership or changes input eligibility. */
final class PortraitState {
    static final long MAX_AGE=600_000_000L, HOLD_AGE=220_000_000L;
    private long lastGood=-1,lastFrame=-1,hold=-1;
    private int owner;
    private float x,y;
    float position=Float.NaN;

    void reset(){
        owner=0;lastGood=lastFrame=hold=-1;
        position=Float.NaN;
    }
    void pause(int id,long now){
        if(id<=0 || id!=owner){reset();return;}
        if(hold<0)hold=now;
        position=Float.NaN;
    }
    boolean holding(long now){return hold>=0 && visible(now);}
    boolean visible(long now){
        return lastGood>=0 && now>=lastGood && now-lastGood<MAX_AGE &&
                (hold<0 || now-hold<HOLD_AGE);
    }
    boolean samePlayer(int id){return owner==id && id>0;}
    boolean update(Motion.Frame f,Motion.PlayerView view){
        if(!samePlayer(f.playerId))reset();
        if(f.playerId<=0 || f.timeNs<=lastFrame)return false;
        owner=f.playerId;
        long t=f.timeNs;
        hold=-1;
        float hip=1-(f.x(11)+f.x(12))*.5f;
        if(!Float.isFinite(position) || !Float.isFinite(hip))position=hip;
        else position+=(hip-position)*(1-(float)Math.exp(-(t-lastFrame)/65_000_000.));
        lastFrame=t;
        if(view==Motion.PlayerView.OFF){lastGood=-1;return false;}
        if(view==Motion.PlayerView.UPPER_BODY){
            // The passing arm is the action the player wants to see.
            if(f.upperBody==null)return false;
            lastGood=t;
            return true;
        }
        Motion.Portrait p=f.portrait;
        if(p==null)return false;
        // During a shot, a wrist or the forearm may cover both eyes even on a valid crop.
        if(crossesFace(f,7,p) || crossesFace(f,8,p))return false;
        if(lastGood>=0 && t-lastGood<130_000_000L &&
                Math.hypot((x-p.x)*16/9,y-p.y)>.14)return false;
        x=p.x;y=p.y;lastGood=t;
        return true;
    }
    private static boolean crossesFace(Motion.Frame f,int elbow,Motion.Portrait p){
        int wrist=elbow+2;
        if(f.score(wrist)<.45f)return false;
        float dx=(f.x(wrist)-p.x)*16/9,dy=f.y(wrist)-p.y;
        float radius=Math.abs(f.x(5)-f.x(6))*16/9*.29f;
        if(!Float.isFinite(radius))radius=.055f;
        radius=Math.max(.038f,Math.min(.095f,radius));
        if(f.score(elbow)>=.45f){
            float vx=(f.x(elbow)-f.x(wrist))*16/9,vy=f.y(elbow)-f.y(wrist);
            float u=Math.max(0,Math.min(1,-(vx*dx+vy*dy)/Math.max(1e-6f,vx*vx+vy*vy)));
            dx+=vx*u;dy+=vy*u;
        }
        return dx*dx+dy*dy<radius*radius;
    }
}
