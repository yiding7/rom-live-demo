#include "../firmware/xeo-eye/Eye.h"
#include <cassert>
#include <cstdio>
#include <string>

using namespace xeo;
Eye::Reply send(Eye &e,const std::string &s,uint32_t t=100) {
    for(char c:s) e.feed(c,t);
    return e.feed('\n',t);
}
int main(int argc,char **argv) {
    assert(mix(0,0xffff,128)==0x7bef);
    assert(mix(0,0xf800,129)==0x7800);
    Eye e;
    send(e,"STATE READY");
    assert(!e.online && e.mode==Idle);
    assert(send(e,"HELLO 1\r")==Eye::Hello);
    for(auto s:{"SEARCH","CANDIDATE","CALIBRATING","HOLD","READY"})
        send(e,std::string("STATE ")+s);
    assert(e.mode==Ready);
    send(e,"LOOK -98");
    send(e,"LOOK 101");
    send(e,"LOOK 23x");
    send(e,std::string(80,'a')+"STATE IDLE");
    assert(e.look==-98 && e.mode==Ready);
    send(e,"EVENT SHOT 1");
    send(e,"EVENT SCORE 2");
    send(e,"EVENT SHOT 1");
    send(e,"EVENT SCORE 2");
    assert(e.events==2 && e.effect==Score);
    e.tick(901);
    assert(e.effect==None);
    send(e,"STATE HOLD",1000);
    send(e,"EVENT SCORE 3",1100);
    send(e,"LOOK 50",1200);
    assert(e.effect==None && e.look==0);
    e.tick(4000);
    assert(!e.online && e.mode==Idle);
    send(e,"HELLO 1",0xffffff00u);
    send(e,"EVENT FINISH 1",0xffffff00u);
    assert(e.effect==Finish);
    e.tick(3000);
    assert(!e.online);
    Painter painter;
    painter.init(5);
    send(e,"HELLO 1",0);
    for(unsigned i=0;i<360;i++) {
        uint32_t t=i*33;
        const char *timeline[]={"STATE IDLE","STATE SEARCH","STATE CANDIDATE","STATE CALIBRATING",
            "STATE READY","LOOK 80","EVENT SHOT 1","EVENT SCORE 2","EVENT STREAK 3","EVENT MISS 4","STATE HOLD","STATE IDLE"};
        if(i%30==0) send(e,timeline[i/30],t);
        e.tick(t);
        painter.draw(e,t);
        assert(painter.pixels[0]==0);
    }
    Eye cube;
    assert(scene(cube,1000).mode==Welcome && scene(cube,2125).mode==Idle);
    cube.button(true,2300);
    cube.button(false,2400);
    assert(cube.mode==Showcase);
    cube.button(true,2500);
    cube.button(false,2600);
    assert(cube.mode==Idle);
    send(cube,"HELLO 1");
    send(cube,"STATE READY");
    send(cube,"LOOK -75 95");
    send(cube,"LOOK 35 101");
    assert(cube.look==-75 && cube.vertical==95);
    send(cube,"LOOK 51");
    assert(cube.vertical==0 && cube.look==51);
    send(cube,"DOWNLOAD 87");
    send(cube,"DOWNLOAD 101");
    send(cube,"DOWNLOAD -10");
    assert(cube.mode==Download && cube.value==87);
    send(cube,"RECORD 999999");
    send(cube,"RECORD 1000000");
    assert(cube.mode==Record && cube.value==999999);
    painter.draw(cube,2050);
    cube.tick(3101);
    assert(cube.mode==Idle);
    send(cube,"HELLO 1",0);
    send(cube,"SHOWCASE",0);
    FILE *file=argc>1?fopen(argv[1],"wb"):nullptr;
    if (argc>1) assert(file);
    int seen=0;
    for(unsigned i=0;i<589;i++) {
        uint32_t t=i*1000/30;
        cube.tick(t);
        Scene s=scene(cube,t);
        seen|=1<<s.mode;
        painter.draw(cube,t);
        assert(painter.pixels[0]==0);
        if(file) fwrite(painter.pixels,sizeof(painter.pixels),1,file);
    }
    for(auto mode:{Welcome,Idle,WifiWait,WifiConnecting,Browse,Thanks,Ready,Celebrate})
        assert(seen & (1<<mode));
    assert(scene(cube,19625).mode==Welcome);
    send(cube,"HELLO 1",20000);
    assert(cube.mode==Idle);
    send(cube,"STATE BROWSE",20010);
    assert(cube.mode==Browse);
    for(int i=0;i<5000;i+=17)painter.draw(cube,20010+i);
    send(cube,"STATE THANKS",25000);
    send(cube,"STATE THANKS",26100);
    cube.tick(27599);
    assert(cube.mode==Thanks);
    cube.tick(27600);
    assert(cube.mode==Ready);
    send(cube,"STATE CELEBRATE",28000);
    assert(cube.mode==Celebrate);
    cube.tick(30750);
    assert(cube.mode==Ready);
    send(cube,"STATE GAME",30800);
    assert(cube.mode==Ready);
    cube.tick(33800);
    assert(cube.mode==Idle);
    if (file) fclose(file);
    puts("Eye protocol, timeout, ordering and rendering PASS");
}
