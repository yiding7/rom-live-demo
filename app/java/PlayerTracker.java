package dev.romlive.debug;

import dev.romlive.motion.PlayerRecovery;

import java.util.Arrays;

/** Single foreground player, in unmirrored, upright model pixels. One owner (the UI thread). */
final class PlayerTracker {
    static final int STRIDE=5+17*3;
    static final long STALE=PlayerRecovery.GAP_NS, LOST=PlayerRecovery.TIMEOUT_NS;
    private static final long LOCK=500_000_000L, STAND=1_000_000_000L;
    enum State { SEARCH, CANDIDATE, CALIBRATING, READY, HOLD }
    interface Events { void change(State state,int id,String event); }
    private final Events events;
    State state=State.SEARCH;
    String hint="请站到画面中央，让头和脚入镜";
    int id, offset=-1, valid, progress;
    Baseline baseline;
    final float[] filtered=new float[STRIDE];
    private final boolean[] initialized=new boolean[17];
    private final float[][] samples=new float[5][128];
    private int serial, count;
    private Body previous;
    private long lastFrame=-1, seen, started;
    private float speedX, speedY;
    private boolean ambiguous, contested;

    PlayerTracker(Events events) { this.events=events; }

    static float knee(float[] joints,int hip) { return Body.angle(joints,hip); }

    static final class Baseline {
        final float center, width, torso, hipHeight, knee;
        Baseline(float[][] values,int n) {
            center=median(values[0],n);
            width=median(values[1],n);
            torso=median(values[2],n);
            hipHeight=median(values[3],n);
            knee=median(values[4],n);
        }
        private static float median(float[] a,int n) {
            Arrays.sort(a,0,n);
            return (a[(n-1)/2]+a[n/2])*.5f;
        }
    }

    private static final class Body {
        final int index, valid;
        final float x,y,width,torso,hipHeight,knee,l,t,r,b;
        final boolean core,full,standing;
        Body(float[] data,int p,int rows) {
            index=p;
            int mask=0;
            for(int j=0;j<17;j++) if(PoseMap.valid(data,p+5+j*3,rows)) mask|=1<<j;
            valid=Integer.bitCount(mask);
            l=data[p]; t=data[p+1]; r=data[p+2]; b=data[p+3];
            int shoulder=p+5+3*5, hip=p+5+3*11;
            x=mid(data,hip);
            y=mid(data,hip+1);
            width=distance(data,shoulder,shoulder+3);
            torso=distance(x-mid(data,shoulder),y-mid(data,shoulder+1));
            hipHeight=mid(data,hip+13)-y;
            int required=(1<<5)|(1<<6)|(1<<11)|(1<<12);
            core=(mask&required)==required && width>8 && torso>15 && r>l && b>t;
            full=core && (mask&31)!=0 && (mask&(3<<15))==(3<<15) && valid>=10;
            float left=angle(data,hip), right=angle(data,hip+3);
            knee=(left+right)/2;
            standing=full && (mask&(3<<13))==(3<<13) && Math.min(left,right)>145
                    && hipHeight>torso && y-mid(data,shoulder+1)>.8f*torso;
        }
        private static float mid(float[] d,int a) { return (d[a]+d[a+3])*.5f; }
        private static float distance(float[] d,int a,int b) { return distance(d[a]-d[b],d[a+1]-d[b+1]); }
        private static float distance(float x,float y) { return (float)Math.hypot(x,y); }
        private static float angle(float[] d,int hip) {
            int knee=hip+6, foot=knee+6;
            float length=distance(d,hip,knee)*distance(d,foot,knee);
            if(length<1) return 0;
            float dot=(d[hip]-d[knee])*(d[foot]-d[knee])+(d[hip+1]-d[knee+1])*(d[foot+1]-d[knee+1]);
            return (float)Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,dot/length))));
        }
        float overlap(Body other) {
            float area=Math.max(0,Math.min(r,other.r)-Math.max(l,other.l))*
                       Math.max(0,Math.min(b,other.b)-Math.max(t,other.t));
            return area/Math.max(1,(r-l)*(b-t)+(other.r-other.l)*(other.b-other.t)-area);
        }
    }

    private void change(State next,String reason) {
        if(state==next) return;
        state=next;
        events.change(state,id,reason);
    }

    void reset() {
        clear("结束跟踪");
        lastFrame=-1;
    }

    private void clear(String reason) {
        change(State.SEARCH,reason);
        previous=null;
        contested=false;
        baseline=null;
        id=count=valid=progress=0;
        speedX=speedY=0;
        offset=-1;
        Arrays.fill(initialized,false);
        hint="请站到画面中央，让头和脚入镜";
    }

    // Also called when inference stalls, so the last player cannot remain ready indefinitely.
    void expire(long now) {
        if(previous==null) return;
        if(now-seen>=LOST) clear("超时释放");
        else if(now-seen>=STALE) missing("等待有效帧");
    }

    private void missing(String reason) {
        if(id==0) {
            clear("候选消失");
        } else {
            offset=-1;
            valid=progress=count=0;
            Arrays.fill(initialized,false);
            change(State.HOLD,"暂停跟踪");
        }
        hint=reason;
    }

    private Body choose(float[] data,int rows,long now) {
        Body best=null;
        float bestCost=Float.MAX_VALUE,second=Float.MAX_VALUE;
        boolean finding=previous==null;
        float dt=(now-seen)/1e9f;
        boolean fullBody=false;
        int compatible=0;
        ambiguous=false;
        for(int p=0;p<data.length;p+=STRIDE) {
            Body b=new Body(data,p,rows);
            float cost;
            if(finding) {
                if(!b.full) continue;
                fullBody=true;
                if(Math.abs(b.x-320)>160 || b.torso<rows*.10f) continue;
                float area=Math.min(1,(b.r-b.l)*(b.b-b.t)/(640*rows*.25f));
                cost=Math.abs(b.x-320)/160f+.025f*(17-b.valid)-.22f*area;
            } else {
                if(!b.core || (id==0 && (!b.full || Math.abs(b.x-320)>160))) continue;
                float scale=previous.torso;
                float ratio=b.torso/scale;
                float width=b.width/previous.width;
                if(ratio<.64f || ratio>1.55f || width<.52f || width>1.75f) continue;
                if(Math.hypot(b.x-previous.x,b.y-previous.y)<1.6f*scale) compatible++;
                float horizon=Math.min(dt,.12f);
                float dx=(b.x-previous.x-speedX*horizon)/scale;
                float dy=(b.y-previous.y-speedY*horizon)/scale;
                float distance=(float)Math.hypot(dx,dy);
                float overlap=b.overlap(previous);
                if(distance>Math.min(.75f,.28f+dt*4) || overlap<.12f) continue;
                cost=distance+.40f*(1-overlap)+.55f*Math.abs(ratio-1)+.24f*Math.abs(width-1);
                if(cost>1.05f) continue;
            }
            if(cost<bestCost) {
                second=bestCost;
                bestCost=cost;
                best=b;
            } else second=Math.min(second,cost);
        }
        ambiguous=best!=null && second-bestCost<(finding?.12f:.22f);
        // A merged detection immediately after a tie could belong to either person.
        // Require two plausible separate bodies before allowing the old ID to resume.
        if(id!=0 && ambiguous) contested=true;
        if(contested && compatible<2) ambiguous=true;
        if(finding) hint=data.length==0?"请站到画面中央，让头和脚入镜":
                fullBody?"请靠近画面中央":"请让头、肩、髋和双脚入镜";
        return ambiguous?null:best;
    }

    void update(float[] data,int rows,long now) {
        if(now<=lastFrame) return;
        lastFrame=now;
        expire(now);
        Body b=choose(data,rows,now);
        if(b==null) {
            if(ambiguous) missing("多人接近，请稍微分开");
            else if(previous!=null) missing("暂时丢失，请回到原位");
            return;
        }
        float dt=(now-seen)/1e9f;
        if(previous==null) {
            started=now;
            change(State.CANDIDATE,"发现候选");
        } else if(state!=State.HOLD) {
            speedX=.6f*speedX+.4f*(b.x-previous.x)/dt;
            speedY=.6f*speedY+.4f*(b.y-previous.y)/dt;
        } else {
            speedX=speedY=0;
            contested=false;
            change(baseline==null?State.CALIBRATING:State.READY,"恢复跟踪");
        }
        previous=b;
        seen=now;
        offset=b.index;
        valid=b.valid;
        if(id==0) {
            progress=(int)Math.min(100,100*(now-started)/LOCK);
            hint="保持全身入镜";
            if(now-started<LOCK) return;
            id=++serial;
            change(State.CALIBRATING,"锁定主玩家");
        }
        smooth(data,b,rows,dt);
        if(baseline==null) calibrate(b,now);
        if(baseline!=null) {
            progress=100;
            hint=b.full?"站立基线已就绪":"局部遮挡，请保持全身入镜";
        }
    }

    private void calibrate(Body b,long now) {
        if(!b.standing) {
            count=progress=0;
            hint="请自然站直，露出双膝和双脚";
            return;
        }
        if(count>0 && (Math.abs(samples[0][0]-b.x)>.20f*b.width
                || Math.abs(samples[3][0]-b.hipHeight)>.15f*b.torso
                || Math.abs(samples[2][0]-b.torso)>.18f*b.torso)) count=0;
        if(count==0) started=now;
        if(count<samples[0].length) {
            samples[0][count]=b.x;
            samples[1][count]=b.width;
            samples[2][count]=b.torso;
            samples[3][count]=b.hipHeight;
            samples[4][count]=b.knee;
            count++;
        }
        hint="保持站立 1 秒，正在校准";
        progress=(int)Math.min(100,100*(now-started)/STAND);
        if(now-started>=STAND && count>=8) {
            baseline=new Baseline(samples,count);
            change(State.READY,"完成站立校准");
        }
    }

    // Exponential low-pass with a faster response to motion measured in torso lengths.
    private void smooth(float[] data,Body b,int rows,float dt) {
        for(int j=0;j<17;j++) {
            int i=5+j*3, raw=b.index+i;
            if(!PoseMap.valid(data,raw,rows)) {
                initialized[j]=false;
                filtered[i+2]=0;
                continue;
            }
            float x=data[raw], y=data[raw+1];
            if(initialized[j]) {
                float dx=x-filtered[i],dy=y-filtered[i+1];
                float motion=(float)Math.hypot(dx,dy)/b.torso;
                float tau=.064f/(1+64*motion*motion);
                float alpha=(float)(1-Math.exp(-dt/tau));
                x=filtered[i]+alpha*dx;
                y=filtered[i+1]+alpha*dy;
            }
            filtered[i]=x;
            filtered[i+1]=y;
            filtered[i+2]=data[raw+2];
            initialized[j]=true;
        }
    }
}
