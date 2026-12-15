package com.xeo;

import android.graphics.Path;
import java.util.regex.*;

/** Command subset in the supplied logo. Keep the original even-odd contours. */
final class Mark {
    static Path path(String d) {
        Matcher tokens=Pattern.compile("[A-Za-z]|-?[0-9]+(?:[.][0-9]+)?").matcher(d);
        Path out=new Path();
        char op=' ';
        float x=0,y=0,tx=0,ty=0;
        while(tokens.find()) {
            if(Character.isLetter(tokens.group().charAt(0))){
                op=tokens.group().charAt(0);
                if(op=='Z') out.close();
                if(op!='s') tx=ty=0;
                continue;
            }
            float a=number(tokens);
            switch(op) {
                case 'M':out.moveTo(x=a,y=next(tokens));break;
                case 'H':out.lineTo(x=a,y);break;
                case 'v':out.lineTo(x,y+=a);break;
                case 'h':out.lineTo(x+=a,y);break;
                case 'l':out.lineTo(x+=a,y+=next(tokens));break;
                case 'c':case 's':
                    float bx=op=='c'?a:tx,by=op=='c'?next(tokens):ty;
                    float cx=op=='c'?next(tokens):a,cy=next(tokens),ex=next(tokens),ey=next(tokens);
                    out.rCubicTo(bx,by,cx,cy,ex,ey);
                    x+=ex;y+=ey;tx=ex-cx;ty=ey-cy;break;
                default:throw new IllegalArgumentException("SVG "+op);
            }
        }
        return out;
    }
    private static float number(Matcher m){return Float.parseFloat(m.group());}
    private static float next(Matcher m){if(!m.find()) throw new IllegalArgumentException();return number(m);}
}
