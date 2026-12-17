package com.xeo;

import java.util.Random;
import static java.lang.Math.*;

/** Pure simulation. World distances in metres, aim and rendered impacts in 1440x810 coordinates. */
final class Archery {
    static final String[] BOW={"复合弓","中国弓","清弓","苏格兰长弓"};
    static final String[] TIP={"靶头","破甲锥","宽刃","钝击"};
    static final int[] CAP={28,24,21,20}, ARMOR={-8,15,-10,-20}, SPEED={0,-1,-3,-2};
    static final double[] DAMAGE={.7,.8,1.6,.5}, WIND={1,.9,1.25,1};
    static final class Bow {
        final int pounds,k;
        final double sigma,slope,lock,growth,v,dv,fatigue,wind;
        Bow(int pounds,double sigma,double slope,double lock,double growth,int v,int dv,int k,double fatigue,double wind){
            this.pounds=pounds;this.sigma=sigma;this.slope=slope;this.lock=lock;this.growth=growth;
            this.v=v;this.dv=dv;this.k=k;this.fatigue=fatigue;this.wind=wind;
        }
    }
    static final Bow[][] BOWS={
        {new Bow(50,.16,.4,.85,.01,53,33,42,.001,.6),new Bow(60,.20,.4,.80,.02,58,37,46,.004,.6),new Bow(70,.24,.4,.75,.03,63,41,50,.006,.6)},
        {new Bow(30,.26,.55,.45,.05,36,24,44,.008,1),new Bow(40,.30,.55,.4,.06,40,26,48,.010,1),new Bow(50,.34,.55,.35,.075,44,28,52,.013,1)},
        {new Bow(40,.30,.6,.43,.065,31,22,50,.013,.8),new Bow(55,.34,.6,.38,.075,34,24,56,.016,.8),new Bow(70,.38,.6,.33,.085,37,26,62,.020,.8)},
        {new Bow(60,.41,.75,.27,.08,40,32,56,.017,.8),new Bow(80,.45,.75,.22,.09,44,35,60,.020,.8),new Bow(100,.49,.75,.18,.1,48,38,64,.024,.8)}
    };
    static final class Target {
        final int type,life,armor;
        final float y,d,r;
        float x,hp,velocity,pin,bleed;
        Target(int type,float x,float y,float d,float r,int life,int armor){
            this.type=type;this.x=x;this.y=y;this.d=d;this.r=r;this.life=life;hp=life;this.armor=armor;
        }
        float scale(){return r/(type==3?.60f:type==1?.20f:.25f);}
    }
    final Random random;
    final int bow;
    final Bow spec;
    final int[] stock;
    int act,wave,shots,kills,combo,score,wall=100,tip,misses,hits,fired;
    Target[] targets;
    boolean interlude,over,won,drawing,blocked,weak;
    float x=720,y=390,p,raw,peak,cam,hold,fatigue,cooldown,wind,time,roar,ram,stun;
    float impactX,impactY,flash,flight,duration,feedback,slow;
    String note="";
    Archery(int bow,int level,Random random){
        this.bow=bow;this.random=random;spec=BOWS[bow][level];
        stock=new int[]{CAP[bow]-18,10,6,2};
        if(stock[0]<3){stock[0]++;stock[1]--;}
        nextAct();
    }
    void load(int[] arrows){
        if(fired!=0 || arrows.length!=4 || arrows[0]<0 || arrows[1]<0 || arrows[1]>10 ||
           arrows[2]<0 || arrows[2]>6 || arrows[3]<0 || arrows[3]>4 ||
           arrows[0]+arrows[1]+arrows[2]+arrows[3]!=CAP[bow])throw new IllegalArgumentException("Quiver");
        System.arraycopy(arrows,0,stock,0,4);
        if(stock[tip]==0)cycle(1);
    }
    int total(){return stock[0]+stock[1]+stock[2]+stock[3];}
    int quota(){return max(7,round(CAP[bow]*.35f));}
    String grade(){return score>=3200?"S":score>=2400?"A":score>=1600?"B":"C";}
    void nextAct(){
        if(over || (act>0 && !interlude))return;
        interlude=false;act++;wind=time=feedback=0;cancel();
        if(act==1){
            shots=3;
            targets=new Target[]{new Target(0,720,392,10,89,1,0),new Target(0,400,430,15,72,1,0),new Target(0,1040,368,20,61,1,0)};
        }else{
            int refill=min(4,CAP[bow]-total());
            int points=min(refill,10-stock[1]);
            stock[1]+=points;stock[0]+=refill-points;
            if(act==2){
                shots=quota()+refill;tip=2;newWave();
            }else{
                shots=total();tip=1;ram=12;roar=25;
                targets=new Target[]{new Target(3,720,393,9,174,660,50)};
            }
            if(stock[tip]==0)cycle(1);
        }
    }
    void newWave(){
        cancel();wave++;time=0;wind=random.nextFloat()*6-3;
        targets=new Target[]{new Target(1,390,455,6,57,60,0),new Target(1,1060,455,7,57,60,0),
                new Target(2,720,420,8,74,90,25)};
        targets[0].velocity=570;targets[1].velocity=-570;
    }
    void cycle(int dir){
        if(drawing || flight>0 || over)return;
        for(int i=0;i<4;i++){
            tip=(tip+dir+4)%4;
            if(stock[tip]>0)return;
        }
    }
    void cancel(){drawing=false;raw=p=peak=cam=hold=0;}
    void pull(float amount){
        if(over || interlude || shots<=0 || cooldown>0 || flight>0 || blocked)return;
        drawing=true;raw=max(0,min(1,amount));
        p=max(0,raw-max(0,peak-peakLimit())*.35f);
    }
    float peakLimit(){return 1.3f*max(.35f,1-.06f*(spec.pounds-BOWS[bow][1].pounds));}
    void say(String s){note=s;feedback=1.15f;}
    void lower(){
        cancel();blocked=true;cooldown=.4f;say("降弓 · 收回双手重拉");
    }
    double sigma(){
        return spec.sigma*(.75+spec.slope*p)*(1+spec.growth*max(0,hold-spec.lock))*
                (1+spec.fatigue*fatigue)*(tip==0?.9:1)*(misses>=3?.8:1);
    }
    float drift(Target t){
        return (float)(wind*pow(t.d/30,1.5)*.8*spec.wind*WIND[tip]*t.scale());
    }
    boolean charging(){return act==3 && roar<=2.5f;}
    boolean open(int i){return stun>0 || (i==2 && charging()) || ((int)(time/3))%3==i;}
    static final float[] WX={-66,66,0},WY={-59,-59,83};
    void loose(){
        if(!drawing || blocked || interlude || over || shots==0)return;
        stock[tip]--;shots--;fired++;weak=false;
        double error=tan(toRadians(random.nextGaussian()*sigma()));
        // All colliders are ordered by depth. A penetrating shot retains its direction.
        int through=(bow==3?1:0)+(tip==1?1:0);
        float power=1;
        boolean hit=false;
        impactX=x;impactY=p<.30f?670:y;
        float distance=targets[0].d;
        if(p>=.30f)for(Target t:targets){
            if(t.hp<=0)continue;
            float ix=x+drift(t),iy=y+(float)(error*t.d*t.scale());
            if(!hit){impactX=ix;impactY=iy;}
            float dx=ix-t.x,dy=iy-t.y;
            double off=hypot(dx,dy)/t.r;
            boolean core=false,critical=false;
            float part=1;
            if(t.type==3){
                for(int i=0;i<3;i++)if(open(i) && hypot(dx-WX[i],dy-WY[i])<=t.scale()*.08){
                    critical=true;core=i==2;part=3;break;
                }
                double limb=hypot(abs(dx)-193,dy-80)/87;
                if(!critical && off>1 && limb<=1){part=1.5f;off=limb;}
            }
            if(off>1)continue;
            if(!hit){
                combo++;hits++;misses=0;hit=true;distance=t.d;impactX=ix;impactY=iy;
                double mult=combo>=8?3:combo>=5?2:combo>=3?1.5:1;
                score+=round(100*(1-off)*mult);
            }
            boolean pierced=p*(spec.k+ARMOR[tip])>=t.armor;
            float damage=(float)((20+30*p)*part*DAMAGE[tip]*(pierced?1:.35)*power);
            if(t.type!=0)t.hp-=damage;
            if(t.hp<=0 && act==2)kills++;
            if(critical){weak=true;score+=150;slow=.2f;}
            if(pierced && tip==2)t.bleed=3;
            if(pierced && bow==2)t.pin=1.2f;
            if(tip==3)t.pin=max(t.pin,.8f);
            say(critical?"弱点  +150":!pierced?"弹开":t.type==0?"命中":t.hp<=0?"击杀":"击穿  −"+round(damage));
            if(charging() && (core || tip==3)){
                roar=25;stun=3;say("打断 · 弱点全开");
            }else if(act==3 && tip==3)stun=max(stun,.8f);
            if(!pierced || through--<=0)break;
            power*=.6f;
        }
        if(!hit){combo=0;misses++;say(p<.30?"空放":"脱靶");}
        duration=flight=distance/(float)(spec.v+spec.dv*p+SPEED[tip]);
        cooldown=bow==1?.25f:.10f;
        cancel();
    }
    void tick(float dt){
        if(over || interlude)return;
        feedback-=dt;cooldown-=dt;flash-=dt;
        if(slow>0){slow-=dt;dt*=.3f;}
        time+=dt;
        if(drawing){
            if(raw>=.6f && raw<.85f)peak+=dt;
            if(raw<.6f)peak=0;
            cam=raw>=.5f && raw<=.75f?cam+dt:0;
            pull(raw);
            if(p>=.85f){hold+=dt;fatigue+=dt;}else hold=0;
            if(hold>2 || (bow==0 && cam>.6f) || (raw>=.6f && p<=0))lower();
        }
        if(flight>0){
            flight-=dt;
            if(flight>0)return;
            flash=.4f;
            if(stock[tip]==0)cycle(1);
        }
        if(act==1){
            if(shots==0)interlude=true;
            else if(shots==1)wind=1;
            return;
        }
        int alive=0;
        for(Target t:targets){
            if(t.hp<=0)continue;
            if(t.bleed>0){
                t.hp-=5*min(t.bleed,dt);t.bleed-=dt;
                if(t.hp<=0){if(act==2)kills++;continue;}
            }
            alive++;
            if(t.pin>0)t.pin-=dt;
            else if(t.velocity!=0){
                t.x+=t.velocity*dt;
                if(t.x<285 || t.x>1155){t.x=max(285,min(1155,t.x));t.velocity*=-1;}
            }
        }
        if(act==2){
            if(alive==0 || time>=20 || shots==0){
                wall-=5*alive;
                if(wave<3 && shots>0)newWave();
                else{
                    wall-=15*(3-wave);cancel();
                    if(kills>=6)interlude=true;else over=true;
                }
            }
        }else{
            if(alive==0){over=won=true;score+=200*total();return;}
            if(stun>0)stun-=dt;
            else{
                if((ram-=dt)<=0){ram+=12;wall-=10;say("冲撞  −10");}
                if((roar-=dt)<=0){roar+=25;wall-=15;cancel();cooldown=2;say("山岳咆哮  −15");}
            }
            if(wall<=0 || shots==0)over=true;
        }
    }
}
