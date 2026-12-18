package com.xeo;

import android.graphics.Canvas;
import android.graphics.Paint;

/** UI-thread overlay in displayed (already mirrored) coordinates. No tracking or ownership logic. */
final class StanceFrame {
    static final int SEARCH=0xffd9caff, ALIGN=0xffffcf73, READY=0xff65f4ce;
    private static final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);

    // Bounds describe one camera lane. Leave the center unfiltered and shade peripheral detail.
    static void draw(Canvas c,float x,float y,float w,float h,int accent){
        float unit=h/216f;
        float half=Math.min(.29f*h,.42f*w);
        float top=y-h*.44f,bottom=y+h*.44f;
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0x70150936);
        c.drawRect(x-w/2,y-h/2,x-half,y+h/2,ink);
        c.drawRect(x+half,y-h/2,x+w/2,y+h/2,ink);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        // The faint head and shoulder outline disappears for gestures and confirmed players.
        if(accent==SEARCH){
            ink.setColor(0x97ffffff);
            ink.setStrokeWidth(1.5f*unit);
            c.drawCircle(x,y-62*unit,15*unit,ink);
            c.drawArc(x-32*unit,y-40*unit,x+32*unit,y+1*unit,185,170,false,ink);
        }
        for(int pass=0;pass<2;pass++){
            ink.setColor(pass==0?0x90110722:accent);
            ink.setStrokeWidth((pass==0?5.5f:3.2f)*unit);
            for(int i=-1;i<=1;i+=2){
                float edge=x+i*half;
                for(int j=-1;j<=1;j+=2){
                    float sy=j<0?top:bottom;
                    c.drawLine(edge,sy,edge-i*16*unit,sy,ink);
                    c.drawLine(edge,sy,edge,sy-j*16*unit,ink);
                }
            }
            c.drawLine(x-11*unit,bottom,x+11*unit,bottom,ink);
        }
    }
}
