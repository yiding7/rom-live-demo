package dev.romlive.debug;

/** A local approximation for upward pitch only. Never supplies mouth or other axes. */
final class PitchAssist {
    private float offset=Float.NaN;
    private long reference=-1;

    void clear() { reference=-1; offset=Float.NaN; }

    // Signed perpendicular nose height above the ear line in ear-span units.
    // Divide by an approximate nose lever arm; constrain off-axis and implausible poses.
    static float angle(float[] d,int rows) {
        if(!PoseMap.valid(d,5,rows) || !PoseMap.valid(d,14,rows) || !PoseMap.valid(d,17,rows))
            return Float.NaN;
        float dx=d[14]-d[17],dy=d[15]-d[18],span2=dx*dx+dy*dy;
        if(dx<12 || Math.abs(dy)>dx) return Float.NaN;
        float nx=d[5]-(d[14]+d[17])*.5f,ny=d[6]-(d[15]+d[18])*.5f;
        if(Math.abs(dx*nx+dy*ny)>.25f*span2) return Float.NaN;
        float sine=(dy*nx-dx*ny)/(.7f*span2);
        return Math.abs(sine)>.97f?Float.NaN:(float)Math.toDegrees(Math.asin(sine));
    }

    void observe(long time,float angle,float pitch,float yaw) {
        if(!Float.isFinite(angle) || Math.abs(yaw)>25 || Math.abs(pitch)>40) return;
        float delta=pitch-angle;
        if(Math.abs(delta)>30) return;
        offset=reference<0 || time-reference>2_000_000_000L?delta:.8f*offset+.2f*delta;
        reference=time;
    }

    float estimate(long time,float angle) {
        float pitch=angle+offset;
        if(reference<0 || time-reference>2_000_000_000L || !(pitch>=10 && pitch<=70))
            return Float.NaN;
        return pitch;
    }
}
