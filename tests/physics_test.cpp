#include "../shared/physics/world.cpp"
#include <iostream>
#include <cstdlib>

void check(bool value,const char* message){
    if(!value){std::cerr<<message<<std::endl;std::exit(1);}
}
int bit(World::Contact c){return 1<<(10+c);}
float bowl(float spin,float speed,bool gutter=false){
    World w(false,0);
    w.launch(gutter?.38f:0,gutter?.58f:.053f*speed/17.2f,0,-speed,spin);
    int sounds=0,hits=0;
    float time=0,impactX=0;
    for(int i=0;i<324;i++){
        w.step(1.f/60);
        sounds|=w.cues;
        if(w.cues&bit(World::PIN_HIT)){
            time=i/60.f;impactX=w.objects[0]->getWorldTransform().getOrigin().x();hits++;
        }
    }
    if(gutter)check((sounds&bit(World::GUTTER)) && !hits && !w.down,"gutter");
    else {
        check(w.down && hits==1 && (sounds&bit(World::CLATTER)),"pin impacts");
        check(time>=2.3f && time<3.7f,"roll timing");
        std::cout<<"speed="<<speed<<" contact="<<time<<" x="<<impactX<<" pins="<<__builtin_popcount(w.down)<<std::endl;
    }
    return impactX;
}
int shot(float x,float depth,bool expected){
    World w(true,0);
    float t=1.03f;
    w.launch(0,x/t,1.33f/t+4.905f*(t+.00833f),-(5+depth)/t);
    int sounds=0,nets=0;
    for(int i=0;i<120;i++){
        w.step(1.f/60);
        sounds|=w.cues;
        if(w.cues&(bit(World::NET)|bit(World::CLEAN)))nets++;
    }
    check(w.made==expected && nets==int(expected),"score and one net cue per basket");
    return sounds;
}
int main(){
    float left=bowl(1,6.24f),right=bowl(-1,6.24f);
    check(right-left>.08f,"spin must change the line");
    bowl(0,5.15f);bowl(0,7.25f);bowl(0,6,true);
    int clean=shot(0,0,true);
    check((clean&bit(World::CLEAN)) && !(clean&(bit(World::RIM)|bit(World::BOARD))),"clean swish");
    int bank=shot(0,.12f,true);
    check((bank&bit(World::RIM)) && (bank&bit(World::NET)) && !(bank&bit(World::CLEAN)),"rim and net");
    int miss=shot(.38f,.22f,false);
    check((miss&bit(World::BOARD)) && (miss&bit(World::FLOOR)),"board and bounce");
    std::cout<<"PASS spin, slide, gutter, rack, clean swish, rim, board and floor"<<std::endl;
}
