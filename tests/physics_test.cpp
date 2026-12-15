#include "../shared/physics/world.cpp"
#include <iostream>

int main(){
    World roll(false,0),miss(false,0),basket(true,0),wide(true,0);
    roll.launch(0,.053f*10.3f/17.2f,0,-10.3f);
    miss.launch(.38f,.5f,0,-10.f);
    float t=1.03f;
    float vy=1.33f/t+4.905f*(t+.00833f);
    basket.launch(0,0,vy,-5/t);
    wide.launch(0,.8f,vy,-5/t);
    for(int i=0;i<216;i++){
        roll.step(1.f/60);miss.step(1.f/60);basket.step(1.f/60);wide.step(1.f/60);
    }
    std::cout<<"pins="<<__builtin_popcount(roll.down)<<" gutter="<<miss.down
             <<" basket="<<basket.made<<" wide="<<wide.made<<std::endl;
    return !roll.down || miss.down || !basket.made || wide.made;
}
