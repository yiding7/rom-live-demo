#pragma once
#include <stdint.h>
#include <string.h>
#include <stdlib.h>
#include <math.h>

namespace xeo {
static const char version[] = "0.1.0";
// Keep the six protocol-1 tracking codes stable for Hoop Rush.
enum Mode { Idle, Search, Candidate, Calibrating, Ready, Hold,
            Welcome, WifiWait, WifiConnecting, Thanks, Download, Record, Showcase,
            Browse, Celebrate };
enum Effect { None, Shot, Score, Streak, Miss, Finish };

struct Eye {
    Mode mode = Idle;
    Effect effect = None;
    int look = 0, vertical = 0, value = 0;
    bool boot = true, pressed = false;
    uint32_t pressStart = 0;
    bool online = false;
    uint32_t last = 0, entered = 0, started = 0, sequence = 0;
    uint32_t events = 0;
    char line[48];
    unsigned used = 0;

    void change(Mode next, uint32_t now) {
        if (mode != next) {
            mode = next;
            entered = now;
            effect = None;
            look = vertical = value = 0;
        }
    }
    void button(bool down,uint32_t now) {
        if(down==pressed)return;
        pressed=down;
        if(down){pressStart=now;return;}
        if(now-pressStart<40 || now-pressStart>1200 || (online && mode!=Showcase))return;
        boot=false;
        change(mode==Showcase?Idle:Showcase,now);
    }
    void tick(uint32_t now) {
        if (mode==Welcome && now-entered>=2125) change(Idle,now);
        if ((mode==Thanks && now-entered>=2600) || (mode==Celebrate && now-entered>=2750))
            change(Ready,now);
        if (online && now-last >= 3000) {
            online = false;
            if (mode != Showcase) change(Idle, now);
            used = 0;
        }
        const unsigned duration[] = {0,650,790,1050,650,920};
        if (effect != None && now-started >= duration[effect]) effect = None;
    }
    void number(Mode next,const char *arg,long limit,uint32_t now) {
        if (*arg<'0' || *arg>'9') return;
        char *end;
        long v=strtol(arg,&end,10);
        if (*end || v>limit) return;
        change(next,now);
        value=int(v);
        last=now;
    }
    // Only answer explicit queries. Animation never waits for a USB host.
    enum Reply { Silent, Hello, Pong };
    Reply feed(char c, uint32_t now) {
        if (c == '\r') return Silent;
        if (c != '\n') {
            if (c < 32 || c > 126 || used >= sizeof(line)-1) used = sizeof(line);
            else line[used++] = c;
            return Silent;
        }
        unsigned n = used;
        used = 0;
        if (!n || n >= sizeof(line)) return Silent;
        line[n] = 0;
        if (!strcmp(line,"HELLO 1")) {
            if (mode==Showcase || now>=2125) boot=false;
            online = true;
            sequence = 0;
            last = now;
            change(Idle,now);
            effect = None;
            return Hello;
        }
        if (!online) return Silent;
        if (!strcmp(line,"PING")) { last = now; return Pong; }
        const char *states[] = {"IDLE","SEARCH","CANDIDATE","CALIBRATING","READY","HOLD",
                                "WELCOME","WIFI_WAIT","WIFI_CONNECTING","THANKS"};
        if (!strncmp(line,"STATE ",6)) {
            if (!strcmp(line+6,"BROWSE")) { change(Browse,now); last=now; }
            if (!strcmp(line+6,"GAME")) { change(Ready,now); last=now; }
            if (!strcmp(line+6,"CELEBRATE")) { change(Celebrate,now); last=now; }
            for (unsigned i=0;i<sizeof(states)/sizeof(*states);i++) if (!strcmp(line+6,states[i])) {
                change(Mode(i),now);
                last = now;
            }
        } else if (!strcmp(line,"SHOWCASE")) {
            boot=false;
            change(Showcase,now);
            entered=last=now;
        } else if (!strncmp(line,"DOWNLOAD ",9)) {
            number(Download,line+9,100,now);
        } else if (!strncmp(line,"RECORD ",7)) {
            number(Record,line+7,999999,now);
        } else if (mode == Ready && !strncmp(line,"LOOK ",5)) {
            char *end;
            long x = strtol(line+5,&end,10);
            if (end == line+5 || x < -100 || x > 100) return Silent;
            long y=0;
            if (*end==' ') {
                const char *arg=end+1;
                y=strtol(arg,&end,10);
                if (end==arg || y < -100 || y>100) return Silent;
            }
            if (*end == 0) {
                look = int(x);
                vertical = int(y);
                last = now;
            }
        } else if (!strncmp(line,"EVENT ",6)) {
            char *number = strchr(line+6,' ');
            if (!number) return Silent;
            *number++ = 0;
            if (*number < '0' || *number > '9') return Silent;
            char *end;
            unsigned long id = strtoul(number,&end,10);
            if (*end || id <= sequence || id > 2147483647UL) return Silent;
            const char *names[] = {"","SHOT","SCORE","STREAK","MISS","FINISH"};
            for (int i=1;i<=Finish;i++) if (!strcmp(line+6,names[i])) {
                sequence = id;
                if ((mode == Ready && i != Finish) || (mode == Idle && i == Finish)) {
                    effect = Effect(i);
                    started = last = now;
                    events++;
                }
            }
        }
        return Silent;
    }
};

// The installation reel is opt-in. Never invent purchases, downloads or records
// during normal boot or when the host drops out.
struct Scene {
    Mode mode;
    uint32_t ms;
    int value, x, y;
};
inline Scene scene(const Eye &e,uint32_t now) {
    if (e.boot && now<2125 && (e.mode==Idle || e.mode==Browse)) return {Welcome,now,0,0,0};
    if (e.effect==Finish) return {Celebrate,now-e.started,0,0,0};
    if (e.mode!=Showcase) return {e.mode,now-e.entered,e.value,e.look,e.vertical};
    uint32_t t=(now-e.entered)%19625;
    if(t<2125)return {Welcome,t,0,0,0};
    if(t<3750)return {Idle,t-2125,0,0,0};
    if(t<5625)return {WifiWait,t-3750,0,0,0};
    if(t<7500)return {WifiConnecting,t-5625,0,0,0};
    if(t<10500)return {Browse,t-7500,0,0,0};
    if(t<13100)return {Thanks,t-10500,0,0,0};
    if(t>=16875)return {Celebrate,t-16875,0,0,0};
    t-=13100;
    return {Ready,t,0,t<900?-85:t<1750?76:t<2450?30:0,t<900?-35:t<1750?15:t<2450?-60:0};
}
} // namespace xeo

#include "Painter.h"
