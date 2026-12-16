package com.xeo;

final class Physics {
    static {System.loadLibrary("xeophysics");}
    // Match World::Contact in world.cpp. The ten low bits are pin or basket state.
    static final int SCORE=1023,RIM=1<<10,BOARD=1<<11,FLOOR=1<<12,PIN_HIT=1<<13,
            CLATTER=1<<14,GUTTER=1<<15,NET=1<<16,CLEAN=1<<17;
    static float gain(int result){return .42f+.52f*(float)Math.sqrt((result>>>20)/255f);}
    static native long create(boolean hoops,int missingPins);
    static native void launch(long world,float x,float vx,float vy,float vz,float spin);
    static native int update(long world,float dt,float[] poses);
    static native void destroy(long world);
}
