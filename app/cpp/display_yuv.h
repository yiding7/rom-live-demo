#pragma once
#include "pose_yuv.h"

namespace pose::display {
constexpr int width=1280, height=720, area=width*height, bytes=area*3/2;

// Copy only active pixels. Android may expose the same chroma storage as two
// interleaved planes, with no padding byte following the last sample.
inline bool copy420(Plane y,Plane u,Plane v,uint8_t* dst,int64_t size) {
    if(!dst || size<bytes || !y.covers(width,height) ||
       !u.covers(width/2,height/2) || !v.covers(width/2,height/2))return false;
    auto copy=[](Plane src,uint8_t* out,int w,int h) {
        for(int j=0;j<h;j++,out+=w) {
            const auto* in=src.base+int64_t(j)*src.row;
            if(src.pixel==1)std::memcpy(out,in,w);
            else if(src.pixel==2)for(int i=0;i<w;i++)out[i]=in[2*i];
            else for(int i=0;i<w;i++)out[i]=in[int64_t(i)*src.pixel];
        }
    };
    copy(y,dst,width,height);
    copy(u,dst+area,width/2,height/2);
    copy(v,dst+area+area/4,width/2,height/2);
    return true;
}

inline int32_t color(int y,int u,int v) {
    int c=298*(y-16),d=u-128,e=v-128;
    auto clip=[](int x){return std::clamp((x+128)>>8,0,255);};
    return 0xff000000u | clip(c+409*e)<<16 | clip(c-100*d-208*e)<<8 | clip(c+516*d);
}

// Rectangle in upright camera pixels. Mirror remains the game's responsibility.
inline void render(const uint8_t* src,bool inverted,float left,float top,float w,float h,
                   int32_t* out,int ow,int oh) {
    const auto* u=src+area;
    const auto* v=u+area/4;
    if(ow==width && oh==height && left==0 && top==0 && w==width && h==height) {
        for(int row=0;row<height;++row) {
            auto* y=src+row*width;
            int base=row/2*(width/2);
            auto* dst=out+(inverted?height-1-row:row)*width;
#if defined(__ARM_NEON)
            // Expand each chroma pair to two pixels. Android ARGB integers are
            // stored as B,G,R,A bytes on arm64. Keep every luma sample.
            for(int x=0;x<width;x+=16) {
                auto a=vld1_u8(u+base+x/2),b=vld1_u8(v+base+x/2);
                auto uu=vzip_u8(a,a),vv=vzip_u8(b,b);
                auto bias=[](uint8x8_t samples,int n){
                    return vsubq_s16(vreinterpretq_s16_u16(vmovl_u8(samples)),vdupq_n_s16(n));
                };
                for(int k=0;k<2;k++) {
                    int i=x+8*k;
                    auto rgb=rgb8(bias(vld1_u8(y+i),16),bias(uu.val[k],128),bias(vv.val[k],128),inverted);
                    uint8x8x4_t bgra={{rgb.val[2],rgb.val[1],rgb.val[0],vdup_n_u8(255)}};
                    vst4_u8(reinterpret_cast<uint8_t*>(dst+(inverted?width-8-i:i)),bgra);
                }
            }
#else
            for(int x=0;x<width;x+=2) {
                int a=u[base+x/2],b=v[base+x/2];
                dst[inverted?width-1-x:x]=color(y[x],a,b);
                dst[inverted?width-2-x:x+1]=color(y[x+1],a,b);
            }
#endif
        }
        return;
    }
    int columns[width];
    for(int i=0;i<ow;i++) {
        int x=std::clamp(int(left+(i+.5f)*w/ow),0,width-1);
        columns[i]=inverted?width-1-x:x;
    }
    for(int j=0;j<oh;j++) {
        int y=std::clamp(int(top+(j+.5f)*h/oh),0,height-1);
        if(inverted)y=height-1-y;
        for(int i=0;i<ow;i++) {
            int x=columns[i],c=(y/2)*(width/2)+x/2;
            *out++=color(src[y*width+x],u[c],v[c]);
        }
    }
}
} // namespace pose::display
