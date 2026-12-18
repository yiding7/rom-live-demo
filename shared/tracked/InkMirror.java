package com.xeo;

import android.view.Surface;
import android.view.SurfaceHolder;

/** Super Me Ink's independent camera layer. No bitmap or second GPU pass. */
final class InkMirror {
    static {System.loadLibrary("inkmirror");}
    static void post(SurfaceHolder holder,int[] pixels,int w,int h){
        draw(holder.getSurface(),pixels,w,h);
    }
    private static native void draw(Surface surface,int[] pixels,int w,int h);
}
