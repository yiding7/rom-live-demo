#include "../app/cpp/pose_decode.h"
#include <cassert>
#include <iostream>

int main() {
    std::array<std::vector<float>,4> buffers;
    std::array<const float*,4> heads;
    for(int h=0;h<3;++h) {
        int cells=pose::grids[h]*pose::grids[h];
        buffers[h].assign(65*cells,-100);
        heads[h]=buffers[h].data();
    }
    buffers[3].resize(51*pose::anchors);
    heads[3]=buffers[3].data();
    assert(pose::decode(heads).empty());
    auto add=[&](int head,int x,int y,float score,float marker){
        int grid=pose::grids[head], area=grid*grid, index=y*grid+x;
        int offset=head==0?0:(head==1?6400:8000);
        for(int j=0;j<4;j++) buffers[head][(16*j+3)*area+index]=100;
        buffers[head][64*area+index]=score;
        for(int j=0;j<51;j++) buffers[3][j*pose::anchors+offset+index]=marker+j;
    };
    add(0,12,12,4,100);
    add(0,13,12,2,200); // overlaps the higher-score box
    add(1,20,18,3,300);
    add(2,17,16,1,400);
    auto result=pose::decode(heads);
    assert(result.size()==3);
    assert(result[0].box.x1==76 && result[0].box.x2==124);
    assert(result[0].points[0]==100 && result[1].points[50]==350 && result[2].points[50]==450);
    assert(result[2].box.anchor==8337);
    std::array<std::vector<int8_t>,3> quantized;
    std::vector<_Float16> joints(buffers[3].begin(),buffers[3].end());
    pose::MixedHeads raw{};
    raw.keypoints=joints.data();
    for(int i=0;i<3;i++) {
        raw.scales[i]=1.f;
        raw.zeros[i]=i-2;
        for(float v:buffers[i]) quantized[i].push_back(static_cast<int8_t>(v+raw.zeros[i]));
        raw.logits[i]=quantized[i].data();
    }
    auto mixed=pose::decodeHeads(raw);
    assert(mixed.size()==result.size());
    for(size_t i=0;i<result.size();++i) {
        assert(mixed[i].points==result[i].points);
        assert(mixed[i].box.score==result[i].box.score);
        assert(mixed[i].box.anchor==result[i].box.anchor);
    }
    std::cout<<"PASS: empty, DFL, NMS, keypoint indices across 3 heads\n";
}
