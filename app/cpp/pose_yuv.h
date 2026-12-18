#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>
#if defined(__ARM_NEON)
#include <arm_neon.h>
#endif

namespace pose {
struct Plane {
    const uint8_t* base;
    int64_t capacity;
    int row, pixel;
    bool covers(int w, int h) const {
        return base && row>0 && pixel>0 && int64_t(h-1)*row+int64_t(w-1)*pixel<capacity;
    }
};

#if defined(__ARM_NEON)
inline uint8x8x3_t rgb8(int16x8_t l,int16x8_t d,int16x8_t e,bool inverted) {
    auto clip=[](int32x4_t lo,int32x4_t hi) {
        return vqmovun_s16(vcombine_s16(vrshrn_n_s32(lo,8),vrshrn_n_s32(hi,8)));
    };
    auto lo=vmull_n_s16(vget_low_s16(l),298);
    auto hi=vmull_n_s16(vget_high_s16(l),298);
    uint8x8x3_t rgb;
    rgb.val[0]=clip(vmlal_n_s16(lo,vget_low_s16(e),409),vmlal_n_s16(hi,vget_high_s16(e),409));
    rgb.val[1]=clip(vmlal_n_s16(vmlal_n_s16(lo,vget_low_s16(d),-100),vget_low_s16(e),-208),
                    vmlal_n_s16(vmlal_n_s16(hi,vget_high_s16(d),-100),vget_high_s16(e),-208));
    rgb.val[2]=clip(vmlal_n_s16(lo,vget_low_s16(d),516),vmlal_n_s16(hi,vget_high_s16(d),516));
    if(inverted) for(auto& c:rgb.val) c=vrev64_u8(c);
    return rgb;
}

// 720p maps exactly to one output pixel per 2x2 block. Match the scalar
// nearest-neighbor path even for VU order and a final row with no padding.
inline void halfRow(const uint8_t* y,const uint8_t* u,const uint8_t* v,
                    int chromaStep,bool inverted,uint8_t* dst) {
    auto offset=[](uint8x8_t samples,int bias) {
        return vsubq_s16(vreinterpretq_s16_u16(vmovl_u8(samples)),vdupq_n_s16(bias));
    };
    for(int i=0;i<640;i+=8) {
        auto pair=vld2_u8(y+2*i);
        auto l=offset(pair.val[inverted?0:1],16);
        int16x8_t d,e;
        if(chromaStep==1) {
            d=offset(vld1_u8(u+i),128);
            e=offset(vld1_u8(v+i),128);
        } else {
            bool uv=(u+1==v);
            auto chroma=vld2_u8((uv?u:v)+2*i);
            d=offset(chroma.val[uv?0:1],128);
            e=offset(chroma.val[uv?1:0],128);
        }
        auto rgb=rgb8(l,d,e,inverted);
        vst3_u8(dst+3*(inverted?632-i:i),rgb);
    }
}
#endif

// All supported capture modes are landscape. Scale to 640 wide and center vertically.
// Only the output buffer survives Image.close(). Mirror is deliberately display-only.
inline int packRGB(Plane y, Plane u, Plane v, int w, int h, bool inverted,
                   uint8_t* dst, int64_t size) {
    constexpr int n=640;
    if (!dst || size<n*n*3 || w<=0 || h<=0 || w>8192 || h>w || (w|h)%2 ||
        !y.covers(w,h) || !u.covers(w/2,h/2) || !v.covers(w/2,h/2)) return 0;
    const int rows=(n*h+w/2)/w;
    if (!rows) return 0;
    const int top=(n-rows)/2;
    std::memset(dst,114,top*n*3);
    std::memset(dst+(top+rows)*n*3,114,(n-top-rows)*n*3);
    int xs[n];
    for (int i=0;i<n;i++) {
        int x=(2*i+1)*w/(2*n);
        xs[i]=inverted?w-1-x:x;
    }
    auto clip=[](int value) {return static_cast<uint8_t>(std::clamp((value+128)>>8,0,255));};
    for(int j=0;j<rows;j++) {
        int source=(2*j+1)*h/(2*rows);
        if(inverted) source=h-1-source;
        auto* yy=y.base+int64_t(source)*y.row;
        auto* uu=u.base+int64_t(source/2)*u.row;
        auto* vv=v.base+int64_t(source/2)*v.row;
        uint8_t* rgb=dst+(top+j)*n*3;
#if defined(__ARM_NEON)
        if(w==1280 && h==720 && y.pixel==1 && u.pixel==v.pixel &&
           (u.pixel==1 || (u.pixel==2 && (uu+1==vv || vv+1==uu)))) {
            halfRow(yy,uu,vv,u.pixel,inverted,rgb);
            continue;
        }
#endif
        for(int i=0;i<n;i++) {
            int x=xs[i];
            // BT.601 video range, plane order defined by YUV_420_888.
            int c=298*(yy[int64_t(x)*y.pixel]-16);
            int d=uu[int64_t(x/2)*u.pixel]-128;
            int e=vv[int64_t(x/2)*v.pixel]-128;
            *rgb++=clip(c+409*e);
            *rgb++=clip(c-100*d-208*e);
            *rgb++=clip(c+516*d);
        }
    }
    return rows;
}
} // namespace pose
