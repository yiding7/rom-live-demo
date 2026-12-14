package dev.romlive.debug;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.media.Image;
import android.os.Handler;
import android.util.Log;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;

import java.nio.ByteBuffer;
import java.util.Locale;

// One low-resolution diagnostic per configuration. Compare the center 70% to avoid badges.
// Only a numerical orientation hypothesis and correlation coefficients go to logcat.
final class Alignment {
    private static final int N=32;
    static int[] lumaGrid(Image image,Image.Plane plane) {
        ByteBuffer bytes=plane.getBuffer();
        int[] y=new int[N*N];
        for(int i=0;i<N;i++) for(int j=0;j<N;j++) {
            int x=(int)((0.15+0.7*(j+0.5)/N)*image.getWidth());
            int row=(int)((0.15+0.7*(i+0.5)/N)*image.getHeight());
            y[i*N+j]=bytes.get(row*plane.getRowStride()+x*plane.getPixelStride()) & 255;
        }
        return y;
    }

    static void check(Window window, View bounds, Capture.Stats stats, Handler main) {
        int[] pos=new int[2];
        bounds.getLocationInWindow(pos);
        int w=bounds.getWidth(), h=bounds.getHeight();
        if(w<=0 || h<=0) return;
        Rect src=new Rect(pos[0],pos[1],pos[0]+w,pos[1]+h);
        src.inset(Math.round(w*.15f),Math.round(h*.15f));
        Bitmap preview=Bitmap.createBitmap(N,N,Bitmap.Config.ARGB_8888);
        stats.latestGrid=null;
        stats.requestGrid=true;
        try {
            PixelCopy.request(window,src,preview,status -> {
                if(status!=PixelCopy.SUCCESS) { preview.recycle(); return; }
                main.postDelayed(() -> {
                    int[] y=stats.latestGrid;
                    stats.latestGrid=null;
                    stats.requestGrid=false;
                    if(y!=null) compare(y,preview);
                    preview.recycle();
                },80);
            },main);
        } catch(IllegalArgumentException e) { preview.recycle(); }
    }

    private static void compare(int[] y,Bitmap preview) {
        int[] rgb=new int[N*N];
        preview.getPixels(rgb,0,N,0,0,N,N);
        double best=-2,next=-2;
        int code=0;
        for(int mode=0;mode<8;mode++) {
            double ab=0,aa=0,bb=0,a=0,b=0;
            for(int i=0;i<N;i++) for(int j=0;j<N;j++) {
                int x=j,row=i;
                for(int step=0;step<(mode%4);step++) {
                    int t=x; x=N-1-row; row=t;
                }
                if(mode>=4) x=N-1-x;
                int c=rgb[row*N+x];
                double l=y[i*N+j], r=.299*((c>>16)&255)+.587*((c>>8)&255)+.114*(c&255);
                a+=l; b+=r; aa+=l*l; bb+=r*r; ab+=l*r;
            }
            int n=N*N;
            double score=(n*ab-a*b)/Math.sqrt((n*aa-a*a)*(n*bb-b*b));
            if(!Double.isFinite(score)) continue;
            if(score>best) { next=best; best=score; code=mode; }
            else if(score>next) next=score;
        }
        Log.i("RomLive",String.format(Locale.US,
                "YUV->preview clockwise=%d mirrorX=%b corr=%.3f runnerUp=%.3f reliable=%b",
                (code%4)*90,code>=4,best,next,best>.75 && best-next>.10));
    }
}
