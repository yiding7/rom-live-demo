package dev.romlive.debug;

import java.nio.ByteBuffer;

/** Owned I420 companion to one pooled inference input. Never holds an Android Image. */
final class DisplayFrame {
    static final int WIDTH=1280,HEIGHT=720;
    final ByteBuffer yuv=ByteBuffer.allocateDirect(WIDTH*HEIGHT*3/2);
    final boolean inverted;

    DisplayFrame(boolean inverted){this.inverted=inverted;}

    // Input coordinates exclude the vertical model padding.
    void crop(float left,float top,float width,float height,int[] argb,int w,int h){
        render(yuv,inverted,2*left,2*top,2*width,2*height,argb,w,h);
    }

    private static native void render(ByteBuffer source,boolean inverted,float left,float top,
                                      float width,float height,int[] argb,int w,int h);
}
