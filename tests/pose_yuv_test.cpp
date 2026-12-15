#include "../app/cpp/pose_yuv.h"
#include <cassert>
#include <iostream>
#include <vector>

using pose::Plane;
using pose::packRGB;
constexpr int n=640;
using Bytes=std::vector<uint8_t>;

void check(int w, int h, int pixel, bool vu) {
    const int yr=w+16, cr=w/2*pixel+12;
    Bytes y(yr*h,0), chroma(cr*h,0), rgb(3*n*n+2,99);
    uint8_t* first=chroma.data();
    uint8_t* second=first+(pixel==2?1:cr*h/2);
    if(vu) std::swap(first,second);
    for(int row=0;row<h;++row) for(int x=0;x<w;++x) {
        // Red, green, blue and white in four quadrants.
        int q=(x>=w/2)+2*(row>=h/2);
        static constexpr uint8_t colors[][3]={{81,90,240},{145,54,34},{41,240,110},{235,128,128}};
        y[row*yr+x]=colors[q][0];
        first[(row/2)*cr+(x/2)*pixel]=colors[q][1];
        second[(row/2)*cr+(x/2)*pixel]=colors[q][2];
    }
    Plane yp{y.data(),int64_t((h-1)*yr+w),yr,1};
    int64_t end=(h/2-1)*cr+(w/2-1)*pixel+1;
    Plane up{first,end,cr,pixel},vp{second,end,cr,pixel};
    for(bool inverted:{false,true}) {
        int rows=packRGB(yp,up,vp,w,h,inverted,rgb.data()+1,rgb.size()-2);
        assert(rows==(h==1200?400:360));
        assert(rgb.front()==99 && rgb.back()==99);
        const int top=(640-rows)/2;
        for(int j=0;j<n;++j) for(int i=0;i<n;++i) {
            auto* color=&rgb[1+(j*n+i)*3];
            if (j<top || j>=top+rows) {
                assert(color[0]==114 && color[1]==114 && color[2]==114);
                continue;
            }
            int quadrant=2*(j>=320)+(i>=320);
            if(inverted) quadrant=3-quadrant;
            for(int channel=0;channel<3;channel++)
                assert((quadrant==3 || quadrant==channel)?color[channel]>=252:color[channel]<=3);
        }
    }
    auto rejects=[&] {return packRGB(yp,up,vp,w,h,true,rgb.data(),rgb.size())==0;};
    --up.capacity; assert(rejects()); ++up.capacity;
    --vp.capacity; assert(rejects()); ++vp.capacity;
    --yp.capacity; assert(rejects()); ++yp.capacity;
    assert(!packRGB(yp,up,vp,w,h,false,rgb.data(),n*n*3-1));
    assert(!packRGB(yp,up,vp,w,h-1,false,rgb.data(),rgb.size()));

    if(w==1280) {
        // Force the scalar path with a second, strided copy of the same luma.
        Bytes spread(2*y.size()), reference(n*n*3);
        for(size_t i=0;i<y.size();i++) spread[2*i]=y[i]=uint8_t(i*61+i/yr);
        for(size_t i=0;i<chroma.size();i++) chroma[i]=uint8_t(i*37+i/cr);
        Plane strided{spread.data(),int64_t(spread.size()),2*yr,2};
        for(bool inverted:{false,true}) {
            assert(packRGB(strided,up,vp,w,h,inverted,reference.data(),reference.size())==360);
            assert(packRGB(yp,up,vp,w,h,inverted,rgb.data()+1,rgb.size()-2)==360);
            assert(std::equal(reference.begin(),reference.end(),rgb.begin()+1));
        }
    }
}
int main() {
    for(int p:{1,2}) for(bool vu:{true,false}) {
        check(640,360,p,vu); check(1280,720,p,vu);
        check(1920,1080,p,vu); check(1920,1200,p,vu);
    }
    std::cout<<"PASS: 4 modes, planar/interleaved UV and VU, stride, 180, padding, bounds\n";
}
