package dev.romlive.debug;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;
import dev.romlive.motion.Motion;

final class PoseOverlay extends View {
    static final long MAX_NS=PlayerTracker.STALE;
    private static final int PLAYER=0xff65efc0, CANDIDATE=0xffffc47a, OTHER=0xb579b7e0;
    private static final int[] EDGES={0,1,0,2,1,3,2,4,5,6,5,7,7,9,6,8,8,10,5,11,6,12,11,12,
            11,13,13,15,12,14,14,16};
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] points=new float[34], rect=new float[4];
    private final boolean[] valid=new boolean[17];
    private final float scale;
    private final String[] percents=new String[101];
    private final Runnable expire=this::invalidate;
    private LivePose.Result frame;
    private int rotation;
    private boolean mirror;
    PlayerTracker tracker;
    HandContact contact;
    Motion.Target[] targets=new Motion.Target[0];
    private final java.util.Map<String,Long> flashes=new java.util.HashMap<>();
    void hit(String target) {
        if(target==null) flashes.clear();
        else flashes.put(target,SystemClock.elapsedRealtime()+280);
        invalidate();
    }
    boolean scores, onlyPlayer, smoothing=true;
    private final int[] ages=new int[502];
    private int count;
    double ageMs;
    private LivePose.Result lastDrawn;

    PoseOverlay(Context context,float unit) {
        super(context);
        scale=unit;
        pen.setTypeface(Typeface.DEFAULT_BOLD);
        for(int n=0;n<=100;n++) percents[n]=n+"%";
    }

    void transform(int rotation,boolean mirror) {
        this.rotation=rotation;
        this.mirror=mirror;
        invalidate();
    }

    void show(LivePose.Result result) {
        frame=result;
        removeCallbacks(expire);
        if(result!=null) {
            long remaining=MAX_NS-(SystemClock.elapsedRealtimeNanos()-result.received);
            postDelayed(expire,Math.max(1,remaining/1_000_000+1));
        } else {
            lastDrawn=null;
            ageMs=0;
            count=0;
            java.util.Arrays.fill(ages,0);
        }
        invalidate();
    }

    void clearPlayer() {
        frame=null;
        removeCallbacks(expire);
        invalidate();
    }

    int drawn() { return count; }
    int percentile(double fraction) {
        if(count==0) return 0;
        int target=(int)Math.ceil(count*fraction);
        for(int i=0;i<ages.length;i++) if((target-=ages[i])<=0) return i;
        return ages.length-1;
    }

    private void line(Canvas c,int a,int b,int color) {
        pen.setStrokeWidth(4.6f*scale);
        pen.setColor(0xbf071723);
        c.drawLine(points[2*a],points[2*a+1],points[2*b],points[2*b+1],pen);
        pen.setStrokeWidth(2.4f*scale);
        pen.setColor(color);
        c.drawLine(points[2*a],points[2*a+1],points[2*b],points[2*b+1],pen);
    }

    @Override protected void onDraw(Canvas c) {
        if(frame==null) return;
        long age=SystemClock.elapsedRealtimeNanos()-frame.received;
        if(frame!=lastDrawn) {
            lastDrawn=frame;
            ageMs=age/1e6;
            count++;
            ages[Math.min(ages.length-1,(int)Math.ceil(ageMs))]++;
        }
        if(age>MAX_NS) return;
        float[] data=frame.data;
        float w=getWidth(), h=getHeight();
        if(tracker!=null && tracker.state==PlayerTracker.State.READY) {
            if(contact!=null && targets.length>0) {
                for(HandContact.Hand hand:contact.hands) if(hand.visible()) {
                    float pad=(640-frame.rows)/2;
                    PoseMap.project(hand.x,hand.y+pad,frame.rows,rotation,mirror,rect,0);
                    PoseMap.project(hand.endX,hand.endY+pad,frame.rows,rotation,mirror,rect,2);
                    float diameter=2*hand.radius*Math.min(w,h)/frame.rows;
                    pen.setStrokeCap(Paint.Cap.ROUND);
                    pen.setStrokeWidth(diameter);
                    pen.setColor(0x7065efc0);
                    if(hand.endX==hand.x && hand.endY==hand.y)
                        c.drawCircle(rect[0]*w,rect[1]*h,diameter/2,pen);
                    else c.drawLine(rect[0]*w,rect[1]*h,rect[2]*w,rect[3]*h,pen);
                    pen.setStrokeCap(Paint.Cap.BUTT);
                    pen.setColor(PLAYER);
                    c.drawCircle(rect[2]*w,rect[3]*h,2.5f*scale,pen);
                }
            }
            for(Motion.Target target:targets) {
                PoseMap.project(target.x*640,(640-frame.rows)/2+target.y*frame.rows,
                        frame.rows,rotation,mirror,rect,0);
                float x=rect[0]*w,y=rect[1]*h,r=Math.min(w,h)*target.radius;
                boolean flash=SystemClock.elapsedRealtime()<flashes.getOrDefault(target.id,0L);
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(flash?PLAYER:0xb0091c28);
                c.drawCircle(x,y,r,pen);
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(2.5f*scale);
                pen.setColor(flash?0xffffffff:CANDIDATE);
                c.drawCircle(x,y,r,pen);
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(flash?0xff0b1016:0xffffffff);
                pen.setTextSize(18*scale);
                c.drawText(target.id,x-pen.measureText(target.id)/2,y+6*scale,pen);
            }
        }
        for(int p=0;p<data.length;p+=PoseEngine.STRIDE) {
            boolean chosen=tracker!=null && p==tracker.offset;
            boolean player=chosen && tracker.id>0;
            if(onlyPlayer && !player) continue;
            int color=player?PLAYER:chosen?CANDIDATE:OTHER;
            PoseMap.project(data[p],data[p+1],frame.rows,rotation,mirror,rect,0);
            PoseMap.project(data[p+2],data[p+3],frame.rows,rotation,mirror,rect,2);
            float l=Math.max(0,Math.min(rect[0],rect[2])*w);
            float r=Math.min(w,Math.max(rect[0],rect[2])*w);
            float t=Math.max(0,Math.min(rect[1],rect[3])*h);
            float b=Math.min(h,Math.max(rect[1],rect[3])*h);
            if(!(r>l && b>t)) continue;
            pen.setColor(color);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.3f*scale);
            c.drawRect(l,t,r,b,pen);
            pen.setStyle(Paint.Style.FILL);
            float labelWidth=(player?81:50)*scale;
            float x=Math.min(l,w-labelWidth), y=Math.max(21*scale,t);
            c.drawRoundRect(x,y-21*scale,x+labelWidth,y,3*scale,3*scale,pen);
            pen.setColor(0xff0b1016);
            pen.setTextSize(14*scale);
            String percent=percents[Math.round(data[p+4]*100)];
            c.drawText(player?"P1  "+percent:percent,x+7*scale,y-5*scale,pen);
            float[] pointsData=player && smoothing?tracker.filtered:data;
            int base=pointsData==data?p:0;
            for(int i=0;i<17;i++) {
                int j=base+5+3*i;
                PoseMap.project(pointsData[j],pointsData[j+1],frame.rows,rotation,mirror,points,2*i);
                valid[i]=PoseMap.valid(pointsData,j,frame.rows);
                points[2*i]*=w; points[2*i+1]*=h;
            }
            for(int i=0;i<EDGES.length;i+=2) {
                int a=EDGES[i],z=EDGES[i+1];
                if(valid[a] && valid[z]) line(c,a,z,color);
            }
            for(int i=0;i<17;i++) if(valid[i]) {
                float u=points[2*i],v=points[2*i+1];
                pen.setColor(0xff0b1016); c.drawCircle(u,v,4.2f*scale,pen);
                pen.setColor(color); c.drawCircle(u,v,2.9f*scale,pen);
                if(scores) {
                    float sx=Math.max(0,Math.min(w-36*scale,u+5*scale));
                    float sy=Math.max(16*scale,v-3*scale);
                    pen.setColor(0xce071723);
                    c.drawRect(sx,sy-16*scale,sx+36*scale,sy,pen);
                    pen.setColor(color);
                    pen.setTextSize(11*scale);
                    c.drawText(percents[Math.min(100,Math.round(data[p+7+i*3]*100))],
                            sx+3*scale,sy-3*scale,pen);
                }
            }
        }
    }
}
