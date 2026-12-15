package dev.romlive.debug;

import static dev.romlive.debug.FaceSignals.*;

public final class FaceSignalsTest {
    private static void check(boolean value) {
        if(!value) throw new AssertionError();
    }
    private static void near(float a,float b) { check(Math.abs(a-b)<.001f); }

    // Construct a face with an 80 px outer eye span in the camera coordinate system.
    private static float[] model(float yaw,float pitch,float roll,float ratio) {
        float[] m=new float[468*3];
        double a=Math.toRadians(-yaw), b=Math.toRadians(-pitch), c=Math.toRadians(roll);
        for(float[] point:new float[][]{{33,-40,0},{263,40,0},{10,0,-50},{152,0,90},
                {13,0,45},{14,0,45+80*ratio}}) {
            int i=3*(int)point[0];
            double x=point[1],y=point[2]*Math.cos(b),z=point[2]*Math.sin(b);
            double u=x*Math.cos(a)+z*Math.sin(a);
            m[i]=(float)(96+u*Math.cos(c)-y*Math.sin(c));
            m[i+1]=(float)(80+u*Math.sin(c)+y*Math.cos(c));
            m[i+2]=(float)(-x*Math.sin(a)+z*Math.cos(a));
        }
        return m;
    }

    public static void main(String[] args) {
        for(float sign:new float[]{1,-1}) {
            Sample s=measure(model(sign*25,sign*14,sign*18,.2f),.9f);
            near(s.headYaw,sign*25);
            near(s.headPitch,sign*14);
            near(s.headRoll,sign*18);
            near(s.ratio,.2f);
        }
        check(measure(model(0,0,0,0),.5f)==null);
        check(measure(new float[468*3],1)==null);
        check(measure(model(0,0,0,Float.NaN),1)==null);
        FaceSignals f=new FaceSignals();
        Sample closed=measure(model(2,-4,1,.02f),1);
        Sample open=measure(model(2,-4,1,.5f),1);
        long ms=1_000_000L;
        check(f.update(1,0,closed)==null && f.update(1,120*ms,closed)==null);
        check(f.calibrate());
        near(f.headPitch,0);
        near(f.mouthOpenness,0);
        check(f.update(1,220*ms,open)==null);
        check(f.update(1,320*ms,open)==Event.MOUTH_OPEN);
        near(f.mouthOpenness,1);
        check(f.update(1,420*ms,open)==null && !f.calibrate());
        Sample between=measure(model(2,-4,1,.11f),1);
        for(int i=5;i<=10;i++) check(f.update(1,i*100*ms,between)==null && f.mouth==Mouth.OPEN);
        check(f.update(1,1100*ms,closed)==null);
        check(f.update(1,1219*ms,closed)==null);
        check(f.update(1,1220*ms,closed)==Event.MOUTH_CLOSE);
        check(f.update(1,1320*ms,closed)==null);
        check(f.update(1,1420*ms,open)==null);
        check(f.update(1,1800*ms,open)==null && f.mouth==Mouth.UNKNOWN);
        check(f.update(1,1910*ms,open)==null && f.mouth==Mouth.OPEN);
        check(f.update(1,2000*ms,null)==null && Float.isNaN(f.headRoll));
        check(f.update(1,2100*ms,closed)==null && f.update(1,2220*ms,closed)==null);
        check(f.update(1,2320*ms,open)==null && f.update(2,2420*ms,open)==null);
        check(!f.calibrated() && f.mouth==Mouth.UNKNOWN);
        f.reset();
        check(Float.isNaN(f.mouthOpenness) && Float.isNaN(f.headYaw) && !f.calibrate());
        System.out.println("FaceSignals PASS angles, lip ratio, calibration, hysteresis, gaps, player switch");
    }
}
