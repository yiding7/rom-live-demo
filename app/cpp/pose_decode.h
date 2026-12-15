#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <vector>

namespace pose {
constexpr int side = 640, anchors = 8400, joints = 17;
constexpr int grids[] = {80, 40, 20};
struct Box { float x1, y1, x2, y2, score; int anchor; };
struct Person { Box box; std::array<float, joints * 3> points{}; };

inline float iou(const Box& a, const Box& b) {
    float w = std::max(0.f, std::min(a.x2,b.x2) - std::max(a.x1,b.x1));
    float h = std::max(0.f, std::min(a.y2,b.y2) - std::max(a.y1,b.y1));
    float sum = (a.x2-a.x1)*(a.y2-a.y1) + (b.x2-b.x1)*(b.y2-b.y1);
    return w*h / std::max(1e-6f,sum-w*h);
}

// Expectation of the 16-bin distribution for one distance from the anchor.
inline float distance(const float* p, int plane) {
    float peak = p[0];
    for (int k=1;k<16;++k) peak=std::max(peak,p[k*plane]);
    float weight=0, total=0;
    for (int k=0;k<16;++k) {
        float w=std::exp(p[k*plane]-peak);
        weight+=w;
        total+=k*w;
    }
    return total/weight;
}

// NCHW heads [1,65,H,W] followed by decoded [1,17,3,8400] in model pixels.
template <typename Read>
inline std::vector<Person> decodeHeads(Read read) {
    std::vector<Box> boxes;
    int base=0;
    for(int head=0;head<3;++head) {
        int grid=grids[head], plane=grid*grid, stride=side/grid;
        for(int j=0;j<plane;++j) {
            float logit=read(head,64*plane+j);
            if(!std::isfinite(logit) || logit < -1.0986123f) continue; // probability < 0.25
            float x=j%grid+0.5f, y=j/grid+0.5f;
            auto edge=[&](int n) {
                float distribution[16];
                for(int k=0;k<16;++k) distribution[k]=read(head,(16*n+k)*plane+j);
                return distance(distribution,1);
            };
            Box b{(x-edge(0))*stride,(y-edge(1))*stride,
                  (x+edge(2))*stride,(y+edge(3))*stride,
                  1.f/(1.f+std::exp(-logit)),base+j};
            if (b.x2>b.x1 && b.y2>b.y1) boxes.push_back(b);
        }
        base+=plane;
    }
    std::stable_sort(boxes.begin(),boxes.end(),[](const Box& a,const Box& b){return a.score>b.score;});
    std::vector<Person> result;
    for(const Box& b:boxes) {
        if(std::any_of(result.begin(),result.end(),[&](const Person& kept){return iou(b,kept.box)>0.45f;}))
            continue;
        Person person{b};
        for(int k=0;k<joints*3;++k) person.points[k]=read(3,k*anchors+b.anchor);
        result.push_back(person);
        if(result.size()==16) break;
    }
    return result;
}

inline std::vector<Person> decode(const std::array<const float*,4>& data) {
    return decodeHeads([&](int i,int j){return data[i][j];});
}

// Dequantize only the anchors needed for DFL and the joints that survive NMS.
struct MixedHeads {
    const int8_t* logits[3];
    float scales[3];
    int zeros[3];
    const _Float16* keypoints;
    float operator()(int i,int j) const {
        if(i==3) return float(keypoints[j]);
        return (int(logits[i][j])-zeros[i])*scales[i];
    }
};
} // namespace pose
