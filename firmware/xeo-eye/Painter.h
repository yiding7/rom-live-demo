#pragma once
#include <initializer_list>
#include "ScoreFont.h"
#include <stdio.h>

namespace xeo {
using Color=uint16_t;
constexpr Color rgb(unsigned hex) {
    return ((hex>>8)&0xf800)|((hex>>5)&0x7e0)|((hex>>3)&31);
}
constexpr Color mint=rgb(0x55ffe0), ice=rgb(0xdfffff), gold=rgb(0xffc23c);
constexpr Color cream=rgb(0xfff7b9), lilac=rgb(0xc3a0ff), navy=rgb(0x090f21);
constexpr float pi=3.14159265f;
inline int clampInt(int x,int lo,int hi){return x<lo?lo:x>hi?hi:x;}
inline float smooth(float x){
    if(x<=0)return 0;
    if(x>=1)return 1;
    return x*x*(3-2*x);
}
inline float pop(uint32_t t,float duration){
    float u=t/duration;
    if(u>=1)return 1;
    u-=1;
    return 1+u*u*(2.65f*u+1.65f);
}
inline Color mix(Color a,Color b,int f){
    unsigned r=((a&0xf800)*(256-f)+(b&0xf800)*f)>>8;
    unsigned blue=((a&31)*(256-f)+(b&31)*f)>>8;
    unsigned g=((a&0x07e0)*(256-f)+(b&0x07e0)*f)>>8;
    return (r&0xf800)|(g&0x07e0)|blue;
}

struct Painter {
    Color pixels[160*160];
    int gaze=0,up=0;
    uint32_t seed=0,blinkAt=0,previous=0;
    Mode prior=Idle;
    void init(uint32_t s){seed=s;}

    // C3 has no hardware FPU. Keep subpixel coordinates in Q8 for the inner loops.
    static int root(unsigned n){
        if(!n)return 0;
        unsigned r=1u<<((33-__builtin_clz(n))/2);
        for(int i=0;i<4;i++)r=(r+n/r)>>1;
        return int(r);
    }
    void span(int y,float left,float right,Color c,int alpha=256){
        spanQ(y,int(left*256),int(right*256),c,alpha);
    }
    void spanQ(int y,int left,int right,Color c,int alpha=256){
        if(y<0 || y>=160 || left>=40960 || right<=0 || right<=left || alpha<=0)return;
        int a=clampInt(left,0,40959),b=clampInt(right,0,40960);
        Color *p=pixels+y*160;
        int l=a>>8,r=b>>8;
        if(l==r){p[l]=mix(p[l],c,(b-a)*alpha/256);return;}
        p[l]=mix(p[l],c,(256-(a&255))*alpha/256);
        if(alpha==256)for(int i=l+1;i<r;i++)p[i]=c;
        else for(int i=l+1;i<r;i++)p[i]=mix(p[i],c,alpha);
        if(b&255)p[r]=mix(p[r],c,(b&255)*alpha/256);
    }
    void box(float x,float y,float w,float h,float radius,Color top,Color bottom,int alpha=256){
        boxQ(int(x*256),int(y*256),int(w*128),int(h*128),int(radius*256),top,bottom,alpha);
    }
    void boxQ(int x,int y,int hw,int hh,int radius,Color top,Color bottom,int alpha=256){
        if(hw<64 || hh<64)return;
        for(int j=(y-hh)>>8;j<=(y+hh)>>8;j++){
            int d=j*256+128-y,edge=hh-abs(d);
            if(edge<=0)continue;
            int a=hw;
            if(edge<radius)a+=root(edge*(2*radius-edge))-radius;
            Color c=top==bottom?top:mix(top,bottom,128*(hh+d)/hh);
            spanQ(j,x-a,x+a,c,edge<256?(edge*alpha)>>8:alpha);
        }
    }
    void dot(float x,float y,float r,Color c,int alpha=256){
        box(x,y,r*2,r*2,r,c,c,alpha);
    }
    void orb(float x,float y,float r,Color a,Color b){
        box(x,y,r*2,r*2,r,a,b);
    }
    void glow(int x,int y,int r,Color c,int alpha){
        if(!r || alpha<=0)return;
        int rr=r*r, scale=(1<<24)/rr;
        Color palette[257];
        for(int i=0;i<=alpha;i++)palette[i]=mix(0,c,i);
        for(int j=clampInt(y-r,0,159);j<=clampInt(y+r,0,159);j++){
            int w2=rr-(j-y)*(j-y),w=root(w2);
            Color *p=pixels+j*160;
            for(int i=clampInt(x-w,0,159);i<=clampInt(x+w,0,159);i++){
                int d=w2-(i-x)*(i-x);
                if(d<=0)continue;
                int f=d*scale>>16, strength=(f*f*alpha)>>16;
                p[i]=p[i]?mix(p[i],c,strength):palette[strength];
            }
        }
    }
    void ring(int x,int y,int radius,int thick,Color tint,int alpha=256){
        int a=radius-thick;
        for(int i=-radius;i<radius;i++){
            int s=(2*i+1)*(2*i+1);
            int outer=root((4*radius*radius-s)<<14),inner=s<4*a*a?root((4*a*a-s)<<14):0;
            spanQ(y+i,x*256-outer,x*256-inner,tint,alpha);
            spanQ(y+i,x*256+inner,x*256+outer,tint,alpha);
        }
    }
    // Zero is twelve o'clock, increasing clockwise.
    void arc(float x,float y,float r,float a,float b,float weight,Color from,Color to){
        int n=int(r*(b-a)*.72f)+1;
        int cx=int(x*256),cy=int(y*256),rad=int(weight*128);
        int dx=int(256*r*sinf(a)),dy=int(-256*r*cosf(a));
        int sn=int(32768*sinf((b-a)/n)+.5f),cs=int(32768*cosf((b-a)/n)+.5f);
        for(int i=0;i<=n;i++){
            Color c=mix(from,to,256*i/n);
            boxQ(cx+dx,cy+dy,rad,rad,rad,c,c);
            int nx=(dx*cs-dy*sn+16384)>>15;
            dy=(dy*cs+dx*sn+16384)>>15;
            dx=nx;
        }
    }
    void star(int x,int y,int radius,Color a,Color b){
        if(radius<2)return;
        for(int i=-radius;i<radius;i++){
            int f=256-abs(2*i+1)*128/radius;
            int w=radius*f*(49+((207*f*f)>>16))>>8;
            spanQ(y+i,x*256-w,x*256+w,mix(a,b,(i+radius)*128/radius));
        }
    }
    void twinkle(int x,int y,int size,float phase,Color c){
        int r=int(size*(.59f+.41f*sinf(phase)));
        glow(x,y,r+6,c,67);
        star(x,y,r,0xffff,c);
    }
    void welcome(uint32_t ms){
        float t=ms*.001f, scale=pop(ms,620);
        int r=int(45*scale+2*sinf(4*t));
        glow(80,80,72,mint,42+int(20*sinf(4*t)));
        if(ms<940)ring(80,80,19+int(59*smooth(ms/940.f)),2,mint,int(164*(1-smooth(ms/940.f))));
        star(80,80,r,ice,rgb(0x18dacf));
        star(80,80,r*2/3,0xffff,rgb(0x82ffea));
        const int x[]={133,39,115},y[]={46,101,126};
        for(int i=0;i<3;i++){
            float u=smooth((int(ms)-110-90*i)/380.f);
            if(u>0)twinkle(80+int((x[i]-80)*u),80+int((y[i]-80)*u),i==0?13:10,t*5+i*2,lilac);
        }
    }
    void sleepEye(float t,bool hold){
        // A single curved eyelid with tapered tips and a soft, breathing underglow.
        float breath=.5f+.5f*sinf(t*2.35f);
        int y=68+int(5*breath);
        Color tint=hold?lilac:mint;
        int thickness=int(256*(5+2*breath));
        for(int i=-64;i<64;i++){
            int f=16384-(2*i+1)*(2*i+1);
            int center=256*y+42*root(f*4),width=thickness*f>>14;
            for(int j=(center>>8)-17;j<=(center>>8)+17;j++){
                int d=abs(j*256+128-center);
                int a=clampInt(((width+256-d)*224)>>8,0,224);
                if(!a)a=clampInt(((4096-d)*6*f)>>22,0,96);
                if(a)pixels[j*160+i+80]=mix(0,d*100<width*45?ice:tint,a);
            }
        }
        if(hold)for(int i=0;i<2;i++)box(72+i*16,58,8,27,4,ice,lilac);
    }
    void wifi(bool wait,uint32_t ms){
        float t=ms*.001f;
        int x=wait?67:80,y=wait?103:111;
        float wave=(ms%930)/185.f;
        for(int i=0;i<4;i++){
            float light=wait?0:1-smooth(fabsf(wave-i-.4f)/1.5f);
            Color c=wait?rgb(0xa4b9d2):mix(rgb(0x124948),mint,int(light*256));
            if(i==0){glow(x,y,19,c,96);dot(x,y,7,c);}
            else{
                int r=7+17*i;
                arc(x,y,r,-.87f,.87f,9,c,c);
                if(light>.45f)arc(x,y,r,-.86f,.86f,3,mix(c,ice,150),c);
            }
        }
        if(wait){
            int cy=93+int(4*sinf(5*t));
            glow(119,cy,26,gold,66);
            arc(119,cy-8,10,-1.21f,pi,6,cream,gold);
            box(119,cy+5,6,11,3,gold,gold);
            dot(119,cy+19,3.8f,gold);
        }
    }
    void heart(uint32_t ms){
        float beat=ms*.001f;
        float pulse=pop(ms,360)*(1+.065f*sinf(beat*9));
        int size=int(46*pulse);
        if(size<3)return;
        glow(80,81,70,rgb(0xff2174),92);
        Color shades[160];
        for(int j=0;j<160;j++)
            shades[j]=mix(rgb(0xffabd9),rgb(0xff1263),clampInt((j-74+size*7/10)*148/size,0,256));
        // Two lobes meeting a smoothly tapered point.
        for(int i=-size;i<size;i++){
            float x=fabsf((i+.5f)/size);
            float a=74-size*(.13f+.51f*sqrtf(4*x*(1-x)));
            float b=74+size*(1.02f-.98f*x+.09f*sinf(pi*x)-.17f*x*x*x*x*x*x);
            int top=int(a*256),bottom=int(b*256);
            for(int j=top>>8;j<=(bottom>>8);j++){
                int strength=clampInt((j+1)*256-top,0,256);
                if((j+1)*256>bottom)strength=bottom-j*256;
                Color &px=pixels[j*160+i+80];
                px=strength==256?shades[j]:mix(px,shades[j],strength);
            }
        }
        arc(80-size*.5f,74-size*.13f,size*.34f,-1.4f,-.17f,3.5f,0xffff,rgb(0xffd1ec));
        twinkle(127,43,11,beat*6,cream);
        twinkle(37,111,8,beat*6+2,lilac);
    }
    void thanks(uint32_t ms){
        if(ms>=1510){heart(ms-1510);return;}
        float t=ms*.001f;
        float drop=smooth((t-.65f)/.65f);
        int y=int(63+drop*102-11*sinf(4*t));
        int r=int(48*pop(ms,425)*(1-.42f*drop));
        int w=int(r*(1-.67f*sinf(drop*pi)));
        glow(80,82,74,gold,54);
        box(80,126,129,36,18,rgb(0x735281),navy);
        box(80,116,79,10,5,0,0);
        if(w>1){
            for(int i=-r;i<r && y+i<117;i++){
                float half=w*sqrtf(1-((i+.5f)*(i+.5f))/(r*r));
                span(y+i,80-half,80+half,mix(cream,rgb(0xf78a00),(i+r)*128/r));
                if(half>5)span(y+i,85-half,75+half,mix(rgb(0xffefa1),gold,(i+r)*128/r));
            }
            if(y+w*.52f<117){
                star(80,y,int(w*.52f),rgb(0xb25100),rgb(0xe28b08));
                if(r>30 && w==r){
                    arc(80,y,r-6,-1.29f,-.32f,3,cream,0xffff);
                    twinkle(80-int(.75f*r),y-int(.58f*r),9,t*9,cream);
                }
            }
        }
        box(80,121,85,5,2,rgb(0xd4c1ff),lilac);
        if(t>.94f)twinkle(116,106,12,15*t,cream);
    }
    // Three moving game covers and page dots mark the launcher.
    void browse(uint32_t ms){
        const Color tops[]={rgb(0xbe83ff),rgb(0x55ffe0),rgb(0xffac72)};
        const Color bases[]={rgb(0x4620d0),rgb(0x006fb8),rgb(0xc62567)};
        int page=(ms/1650)%3;
        float slide=smooth((int(ms%1650)-1040)/610.f);
        glow(80,74,77,mix(tops[page],tops[(page+1)%3],int(slide*256)),68);
        for(int i=-1;i<=2;i++){
            int item=(page+i+3)%3;
            float d=i-slide;
            int x=80+int(d*81);
            if(x<-32 || x>192)continue;
            float scale=1-.29f*smooth(fabsf(d));
            float y=74+7*(1-scale);
            box(x,y,76*scale,82*scale,18*scale,ice,tops[item]);
            box(x,y,72*scale,78*scale,16*scale,tops[item],bases[item]);
            if(item==0){
                box(x,y,56*scale,30*scale,15*scale,0xffff,ice);
                box(x-12*scale,y,16*scale,5*scale,2*scale,bases[0],bases[0]);
                box(x-12*scale,y,5*scale,16*scale,2*scale,bases[0],bases[0]);
                dot(x+9*scale,y+3,3.5f*scale,bases[0]);
                dot(x+17*scale,y-3,3.5f*scale,bases[0]);
            }else if(item==1){
                star(x,int(y),int(28*scale),0xffff,cream);
            }else{
                orb(x,y,24*scale,cream,gold);
                for(int j:{-1,1})
                    arc(x+j*35*scale,y,28*scale,j>0?-2.24f:.9f,j>0?-.9f:2.24f,3*scale,bases[2],bases[2]);
                box(x,y,48*scale,3*scale,scale,bases[2],bases[2]);
            }
        }
        for(int i=0;i<3;i++){
            float weight=i==page?1-slide:(i==(page+1)%3?slide:0);
            Color c=mix(rgb(0x65587e),ice,int(weight*256));
            box(58+22*i,134,7+10*weight,7,3.5f,c,c);
        }
    }
    void download(int amount,uint32_t ms){
        glow(80,80,60,rgb(0x6346ff),94);
        ring(80,80,73,9,rgb(0x142439));
        float a=2*pi*amount/100;
        if(amount>0)arc(80,80,68,0,a,9,rgb(0x9655ff),rgb(0x13dfed));
        int x=80+int(68*sinf(a)),y=80-int(68*cosf(a));
        glow(x,y,14,mint,112);dot(x,y,5,ice);
        box(80,80,80,80,21,rgb(0xc692ff),rgb(0x329bff));
        box(80,81,77,77,20,rgb(0x992aff),rgb(0x2345dc));
        int cy=80+int(2*sinf(ms*.005f));
        if(amount==100){
            for(int i=0;i<=15;i++)dot(58+i,cy+i,4,ice);
            for(int i=0;i<=28;i++)dot(73+i,cy+15-i,4,ice);
            return;
        }
        box(80,cy,59,32,16,0xffff,rgb(0xc3edff));
        Color blue=rgb(0x4828ba);
        box(67,cy,17,5,2,blue,blue);box(67,cy,5,17,2,blue,blue);
        dot(90,cy+3,3.5f,blue);dot(98,cy-3,3.5f,blue);
    }
    void glyph(const uint8_t *mask,int w,int h,int cx,int cy,int scaledWidth,Color c){
        int height=h*scaledWidth/w;
        for(int row=0;row<height;row++){
            int y=cy+row-height/2;
            if(y<0 || y>=160)continue;
            for(int i=0;i<scaledWidth;i++){
                int x=cx+i-scaledWidth/2;
                if(x<0 || x>=160)continue;
                int k=(row*h/height)*w+i*w/scaledWidth;
                int a=(k&1)?(mask[k/2]&15):(mask[k/2]>>4);
                if(a)pixels[y*160+x]=mix(pixels[y*160+x],c,a*17);
            }
        }
    }
    void record(int score,uint32_t ms){
        float t=ms*.001f;
        glow(80,75,78,gold,42);
        if(score<0 || ms<1480){
            float k=pop(ms,465)*(score<0?1:1-smooth((t-1.27f)/.21f));
            if(k<.05f)return;
            float y=79+3*sinf(t*5);
            if(ms<730)ring(80,80,15+int(smooth(t/.73f)*62),2,gold,int((1-smooth(t/.73f))*170));
            for(int dir:{-1,1}){
                arc(80+dir*28*k,y-14*k,20*k,dir>0?0:pi,dir>0?pi:2*pi,6*k,cream,gold);
            }
            box(80,y+29*k,10*k,28*k,3*k,rgb(0xd97b0f),gold);
            box(80,y+44*k,53*k,10*k,5*k,cream,rgb(0xe99212));
            orb(80,y-11*k,32*k,rgb(0xfff495),rgb(0xff9512));
            box(80,y-22*k,64*k,32*k,3*k,cream,rgb(0xffc242));
            box(80,y-38*k,73*k,8*k,4*k,0xffff,gold);
            star(80,int(y-10*k),int(k*19),rgb(0xbd5c09),rgb(0xfa9e14));
            twinkle(28,93,12,7*t,cream);twinkle(123,38,14,7*t+2,cream);
            twinkle(119,113,9,7*t+4,cream);
        }else{
            char number[9];
            snprintf(number,sizeof(number),"%d",score);
            int n=strlen(number),width=n>=6?22:26,step=n>=6?19:22;
            int x=80-(n*step+(n>3?9:0))/2, y=66+int(8*(1-smooth((ms-1480)/180.f)));
            for(int i=0;i<n;i++){
                if(i>0 && n-i==3){
                    glyph(digits[10],26,42,x+4,y,width,gold);
                    x+=9;
                }
                glyph(digits[number[i]-'0'],26,42,x+step/2,y,width,cream);
                x+=step;
            }
            glyph(recordText,68,26,80,103,68,gold);
            twinkle(80,30,9,t*5,cream);
            box(34,103,16,2,1,gold,gold);
            box(126,103,16,2,1,gold,gold);
        }
    }
    void play(const Scene &s,Effect effect,uint32_t now,int dt){
        if(effect==Score || effect==Streak || effect==Finish){
            sleepEye(now*.004f,false);
            // Reverse the eyelid's curvature for a smile.
            for(int i=0;i<80*160;i++){
                int j=(159-i/160)*160+i%160;
                Color c=pixels[i];pixels[i]=pixels[j];pixels[j]=c;
            }
            twinkle(40,44,12,now*.013f,cream);
            twinkle(118,111,13,now*.012f,lilac);
            if(effect==Streak){twinkle(117,36,14,now*.016f,cream);twinkle(41,114,12,now*.009f,cream);}
            return;
        }
        int blink=0;
        if(int32_t(now-blinkAt)>=0){
            if(now-blinkAt<205)blink=100-abs(int(now-blinkAt)-102)*100/102;
            else{
                seed=seed*1664525+1013904223;
                blinkAt=now+3100+seed%3400;
            }
        }
        int dx=s.x*24/100,dy=s.y*22/100;
        if(s.mode==Search)dx=int(23*sinf(now*.003f));
        if(effect==Shot)dy=-23;
        if(effect==Miss){dy=13;blink=55;}
        int gain=clampInt(dt*3,1,240);
        gaze+=(dx*256-gaze)*gain/256;
        up+=(dy*256-up)*gain/256;
        float x=80+gaze/256.f,y=80+up/256.f;
        int r=s.mode==Candidate?32:27;
        orb(80,80,68,rgb(0x526b80),rgb(0x121a2f));
        orb(80,80,65,rgb(0x0a0e1c),rgb(0x254150));
        orb(80,80,56,rgb(0xd9fcfb),rgb(0x57859a));
        orb(x,y,r+4,rgb(0x254758),rgb(0x58ffda));
        orb(x,y,r,rgb(0x030512),rgb(0x143043));
        dot(x-9,y-11,9,0xffff);
        dot(x+11,y+7,4,ice);
        if(s.mode==Calibrating)
            arc(80,80,71,0,2*pi*smooth(s.ms/1000.f),5,lilac,mint);
        if(blink>0)shutter(100-blink);
    }
    void shutter(int amount){
        for(int row=0;row<160;row++){
            int d=abs(row-80);
            if(d*100>=72*amount){
                memset(pixels+row*160,0,160*sizeof(Color));
            }else{
                int w=int(73*sqrtf(1-d*100.f/(72*amount)));
                memset(pixels+row*160,0,(80-w)*sizeof(Color));
                memset(pixels+row*160+80+w,0,(80-w)*sizeof(Color));
            }
        }
        if(amount<14)box(80,80,108,6,3,ice,mint);
    }

    void draw(const Eye &e,uint32_t now){
        Scene s=scene(e,now);
        if(s.mode!=prior){
            gaze=up=0;
            blinkAt=now+2150;
            prior=s.mode;
        }
        int dt=int(now-previous>80?80:now-previous);
        previous=now;
        memset(pixels,0,sizeof(pixels));
        switch(s.mode){
            case Welcome:welcome(s.ms);break;
            case Idle:
                if(e.effect==Finish)play(s,e.effect,now,dt);
                else sleepEye(s.ms*.001f,false);
                break;
            case Hold:sleepEye(s.ms*.001f,true);break;
            case WifiWait:case WifiConnecting:wifi(s.mode==WifiWait,s.ms);break;
            case Thanks:thanks(s.ms);break;
            case Browse:browse(s.ms);break;
            case Celebrate:record(-1,s.ms);break;
            case Download:download(s.value,s.ms);break;
            case Record:record(s.value,s.ms);break;
            default:play(s,e.effect,now,dt);break;
        }
        if(e.mode==Showcase && s.ms<145 && s.mode!=Welcome && s.mode!=Record && s.mode!=Thanks)
            shutter(int(100*smooth(s.ms/145.f)));
    }
};
} // namespace xeo
