package dev.romlive.debug;

/** Map upright model pixels into normalized coordinates of the fitted preview. */
final class PoseMap {
    static boolean valid(float[] data,int index,int rows) {
        float y=data[index+1]-(640-rows)/2;
        return data[index+2]>=0.5f && data[index]>=0 && data[index]<640 && y>=0 && y<rows;
    }
    static void project(float x,float y,int rows,int degrees,boolean mirror,float[] out,int index) {
        float u=x/640f;
        float v=(y-(640-rows)/2)/rows;
        float a,b;
        switch (degrees) {
            case 0:   a=u;   b=v;   break;
            case 90:  a=1-v; b=u;   break;
            case 180: a=1-u; b=1-v; break;
            case 270: a=v;   b=1-u; break;
            default: throw new IllegalArgumentException("Rotation "+degrees);
        }
        out[index]=mirror?1-a:a;
        out[index+1]=b;
    }
}
