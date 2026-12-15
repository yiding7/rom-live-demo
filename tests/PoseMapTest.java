package dev.romlive.debug;

public final class PoseMapTest {
    public static void main(String[] args) {
        float[] xy=new float[2];
        float[] wrist={320,140,.5f};
        if(!PoseMap.valid(wrist,0,360)) throw new AssertionError("Threshold rejected");
        for(float[] invalid:new float[][]{{0,139,1},{0,500,1},{-1,320,1},{640,320,1},
                {320,320,.499f},{320,320,Float.NaN},{Float.NaN,320,1}}) {
            if(PoseMap.valid(invalid,0,360)) throw new AssertionError("Invalid joint accepted");
        }
        for(int rows:new int[]{360,400}) for(int angle:new int[]{0,90,180,270}) {
            for(boolean mirror:new boolean[]{false,true}) {
                for(float u:new float[]{0,.13f,.5f,1}) for(float v:new float[]{0,.73f,.5f,1}) {
                    // Project with the app, then invert independently about the viewport center.
                    PoseMap.project(640*u,(640-rows)/2+rows*v,rows,angle,mirror,xy,0);
                    double x=(mirror?1-xy[0]:xy[0])-.5, y=xy[1]-.5;
                    double theta=Math.toRadians(angle);
                    double recoveredU=x*Math.cos(theta)+y*Math.sin(theta)+.5;
                    double recoveredV=y*Math.cos(theta)-x*Math.sin(theta)+.5;
                    if(Math.abs(u-recoveredU)>1e-5 || Math.abs(v-recoveredV)>1e-5)
                        throw new AssertionError("Incorrect map at "+angle+"°");
                }
                PoseMap.project(320,0,rows,angle,mirror,xy,0);
                if(xy[0]>=0 && xy[0]<=1 && xy[1]>=0 && xy[1]<=1)
                    throw new AssertionError("Padding entered viewport");
            }
        }
        System.out.println("PASS: landscape, 16:10, rotations, mirror, corners and letterbox");
    }
}
