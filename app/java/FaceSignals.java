package dev.romlive.debug;

/** Debug only. Input is an upright, unmirrored 192 px Face Mesh crop, +Z away. */
final class FaceSignals {
    enum Event { MOUTH_OPEN, MOUTH_CLOSE }
    enum Mouth { UNKNOWN, CLOSED, OPEN }
    static final long MAX_GAP=250_000_000L;
    static final class Sample {
        final float ratio,headYaw,headPitch,headRoll,score;
        Sample(float ratio,float yaw,float pitch,float roll,float score) {
            this.ratio=ratio;
            headYaw=yaw;
            headPitch=pitch;
            headRoll=roll;
            this.score=score;
        }
    }

    // X follows the outer eye corners. Orthogonalize forehead -> chin against X
    // to recover Y, then Z = X cross Y. Angles describe the player's own motion.
    static Sample measure(float[] mesh,float score) {
        if(!(score>=.75f && score<=1)) return null;
        double[] x=delta(mesh,33,263),y=delta(mesh,10,152);
        double span=length(x);
        if(!(span>=28 && span<145 && length(y)>span && length(y)<3.6*span)) return null;
        for(int i=0;i<3;i++) x[i]/=span;
        double project=dot(x,y);
        for(int i=0;i<3;i++) y[i]-=project*x[i];
        double height=length(y);
        if(!(height>span)) return null;
        for(int i=0;i<3;i++) y[i]/=height;
        double zz=x[0]*y[1]-x[1]*y[0];
        if(!(zz>.35)) return null;
        float yaw=degrees(Math.asin(x[2]));
        float pitch=degrees(-Math.atan2(y[2],zz));
        float roll=degrees(Math.atan2(x[1],x[0]));
        // Normalize by outer eye span. Mouth width itself changes during a smile.
        float ratio=(float)(Math.max(0,dot(delta(mesh,13,14),y))/span);
        if(!Float.isFinite(ratio) || ratio>.85f) return null;
        return new Sample(ratio,yaw,pitch,roll,score);
    }

    private static double[] delta(float[] m,int a,int b) {
        return new double[]{m[b*3]-m[a*3],m[b*3+1]-m[a*3+1],m[b*3+2]-m[a*3+2]};
    }
    private static double dot(double[] a,double[] b) { return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]; }
    private static double length(double[] v) { return Math.sqrt(dot(v,v)); }
    private static float degrees(double r) { return (float)Math.toDegrees(r); }

    Mouth mouth=Mouth.UNKNOWN;
    float mouthOpenness,headYaw,headPitch,headRoll;
    private Sample neutral,filtered;
    private long last=-1,since=-1;
    private int player;

    FaceSignals() { reset(); }
    void reset() {
        player=0;
        neutral=null;
        missing();
    }
    void missing() {
        mouth=Mouth.UNKNOWN;
        last=since=-1;
        filtered=null;
        mouthOpenness=headYaw=headPitch=headRoll=Float.NaN;
    }
    boolean calibrated() { return neutral!=null; }
    boolean calibrate() {
        if(filtered==null || filtered.ratio>.09f || mouth!=Mouth.CLOSED) return false;
        neutral=filtered;
        compute();
        return true;
    }
    private void compute() {
        float closed=neutral==null?.015f:neutral.ratio;
        mouthOpenness=Math.min(1,Math.max(0,(filtered.ratio-closed)/.30f));
        headYaw=filtered.headYaw-(neutral==null?0:neutral.headYaw);
        headPitch=filtered.headPitch-(neutral==null?0:neutral.headPitch);
        headRoll=filtered.headRoll-(neutral==null?0:neutral.headRoll);
    }
    Event update(int id,long now,Sample s) {
        if(id!=player) { reset(); player=id; }
        if(s==null || id<=0) { missing(); return null; }
        if(last>=0 && now<=last) return null;
        if(now-last>MAX_GAP) missing();
        if(filtered==null) filtered=s;
        else {
            float a=1-(float)Math.exp(-(now-last)/60_000_000.0), b=1-a;
            filtered=new Sample(a*s.ratio+b*filtered.ratio,a*s.headYaw+b*filtered.headYaw,
                    a*s.headPitch+b*filtered.headPitch,a*s.headRoll+b*filtered.headRoll,s.score);
        }
        last=now;
        compute();
        boolean open=mouthOpenness>=.45f, closed=mouthOpenness<=.20f;
        if(!open && !closed || open && mouth==Mouth.OPEN || closed && mouth==Mouth.CLOSED) {
            since=-1;
            return null;
        }
        if(since<0) since=now;
        if(now-since<(open?100_000_000L:120_000_000L)) return null;
        Mouth previous=mouth;
        mouth=open?Mouth.OPEN:Mouth.CLOSED;
        since=-1;
        // Acquire a baseline silently, including after gaps or changes of player.
        if(previous==Mouth.UNKNOWN) return null;
        return open?Event.MOUTH_OPEN:Event.MOUTH_CLOSE;
    }
}
