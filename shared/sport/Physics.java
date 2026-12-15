package com.xeo;

final class Physics {
    static {System.loadLibrary("xeophysics");}
    static native long create(boolean hoops,int missingPins);
    static native void launch(long world,float x,float vx,float vy,float vz);
    static native int update(long world,float dt,float[] poses);
    static native void destroy(long world);
}
