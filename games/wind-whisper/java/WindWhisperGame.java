package com.xeo;

import android.graphics.*;
import android.view.KeyEvent;
import android.view.MotionEvent;
import dev.romlive.motion.Motion;
import java.util.Random;
import static java.lang.Math.*;
import static com.xeo.Archery.*;

public final class WindWhisperGame extends Sport {
    static final int INK=0xff102831,GLASS=0xe7102831,GOLD=0xffffd480,RED=0xffe54c2e,JADE=0xff73edce;
    private Bitmap pass;
    private boolean editing;
    private int row;
    private int[] arrows={10,10,6,2};
    private static final int[] LIMIT={28,10,6,4};
    private static final String[] STYLE={"速射流","破甲流","控制流","均衡"};
    private static final int[][] PRESET={{16,8,0,4},{4,10,4,2},{5,9,3,4},{10,10,6,2}};
    private static final int[] PRESET_BOW={0,3,2,0};
    private int style=3;
    private Archery a;
    private BowHands hands;
    private int bow,level=1,owner,creak;
    private boolean pointer,accepted,locked,late;
    private float startY;
    private final Path path=new Path();
    private final Random random=new Random();
    private static final String[] HINT={"拉满弓，瞄准红心","锁定环收拢时松手","注意风向，逆风修正准星"};

    void configure(){
        name="Wind Whisper";subtitle="风语者 · 关山";
        options=new String[]{"体感守关","鼠标 / 触屏"};
        playerBadge=true;instruction="右手举至肩高，保持一秒";
        pass=bitmap("pass.jpg");
    }
    @Override void start(){
        pointer=selection==1;
        if(!pointer){super.start();return;}
        exitChoice=0;screen=LIVE;begin();open();
    }
    @Override void connect(){if(!pointer)super.connect();}
    @Override void disconnect(){
        accepted=false;
        if(a!=null)hands.reset(a);
        if(!pointer)super.disconnect();
    }
    void newGame(){
        players=1;owner=creak=0;accepted=locked=late=false;
        a=new Archery(bow,level,random);a.load(arrows);hands=new BowHands();hands.joined=pointer;
        instruction="右手举至肩高，保持一秒";
    }
    @Override String extraSounds(){return "loose wood metal creak";}
    void inputs(Motion.Event event){}
    @Override public void onTracking(Motion.State state,int id,String reason){
        super.onTracking(state,id,reason);
        if(a!=null && (state!=Motion.State.READY || owner!=id))hands.reset(a);
        owner=id;
    }
    @Override void onRecovery(Motion.Frame baseline,boolean confirmed){
        hands.reset(a);
        if(confirmed)hands.joined=true;
    }
    @Override public void onFrame(Motion.Frame f){
        super.onFrame(f);
        if(!active || !running || pointer || !accepted || !inputActive() || f.playerId!=owner)return;
        int count=a.fired,tip=a.tip,act=a.act;
        hands.sample(a,f);
        if(count!=a.fired)sound("loose");
        if(tip!=a.tip || act!=a.act)sound("move");
    }
    @Override boolean joining(){return !pointer && hands!=null && (!hands.joined || a.interlude);}
    @Override void drawLive(Canvas c){
        if(pointer){advance(dt);if(screen==LIVE)overlay(c);}
        else super.drawLive(c);
    }
    void advance(float dt){
        accepted=true;
        if(!hands.joined)return;
        float flight=a.flight;
        a.tick(dt);
        if(a.flight<=0 && flight>0)cue(a.misses>0?"miss":a.weak?"beat":a.act==1?"wood":"metal",.85f,a.weak?.7f:1,false);
        if(!a.drawing){creak=0;locked=late=false;}
        else{
            if(a.p*5>creak){creak++;cue("creak",.32f,.65f+.65f*a.p,false);}
            if(!locked && a.p>=.85f){locked=true;sound("ok");}
            if(!late && a.hold>a.spec.lock){late=true;cue("beat",.45f,.55f,false);}
        }
        if(a.over)finishRound(a.won?"关山守住了":a.act==2?"风谷失守":a.wall<=0?"城墙失守":"箭袋已空");
    }
    private int saveRecord(){
        int record=max(a.score,getPreferences(0).getInt("record",0));
        getPreferences(0).edit().putInt("record",record).apply();
        return record;
    }
    private void finishRound(String title){
        int record=saveRecord();
        results(title+"   /   "+a.grade()+"   "+a.score,"命中  "+a.hits+" / "+a.fired+"      击杀  "+a.kills+"      城墙  "+max(0,a.wall)+"      本机最高  "+record);
    }
    @Override void back(){
        if(editing){editing=false;return;}
        if(screen==LIVE && a.fired>0)saveRecord();
        super.back();
    }
    private void selectBow(int b){
        bow=b;style=3;
        arrows=new Archery(bow,level,random).stock;
    }
    private void edit(int step){
        if(row==0){
            style=floorMod(style+step,4);bow=PRESET_BOW[style];level=1;arrows=PRESET[style].clone();
        }else if(row==4)editing=false;
        else if(arrows[row]+step>=0 && arrows[row]+step<=LIMIT[row] && arrows[0]>=step){
            arrows[row]+=step;arrows[0]-=step;
        }
        sound("move");
    }
    @Override void key(int k){
        if(editing){
            if(k==UP || k==DOWN)row=floorMod(row+(k==UP?-1:1),5);
            else if(k==OK || k==LEFT || k==RIGHT)edit(k==LEFT?-1:1);
            return;
        }
        if(screen==MENU_SCREEN && k==DOWN && selection==1){editing=true;row=0;return;}
        if(screen==MENU_SCREEN && (k==LEFT || k==RIGHT)){
            selectBow(floorMod(bow+(k==LEFT?-1:1),4));sound("move");
        }else super.key(k);
    }
    @Override void liveKey(int k){
        if(k==OK && a.interlude && (pointer || inputActive())){a.nextAct();hands.reset(a);sound("ok");}
        else if(k==LEFT || k==RIGHT){a.cycle(k==LEFT?-1:1);sound("move");}
        else super.liveKey(k);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        if(ready && screen==MENU_SCREEN && e.getAction()==0 && e.getRepeatCount()==0){
            if(k>=8 && k<=11){selectBow(k-8);return true;}
            if(k==70 || k==81 || k==69){level=floorMod(level+(k==69?-1:1),3);return true;}
        }
        return super.dispatchKeyEvent(e);
    }
    @Override void tap(float x,float y){
        if(editing){
            int i=Math.round((y-271)/80);
            if(x>=410 && x<=1030 && i>=0 && i<=4){row=i;edit(x<720?-1:1);}
            return;
        }
        if(screen==MENU_SCREEN && x>=160 && x<590 && y>=650 && y<=722){editing=true;row=0;return;}
        if(screen==MENU_SCREEN && y>=515 && y<623 && x<660){
            if(x<450)selectBow((bow+1)%4);else level=(level+1)%3;
            sound("move");return;
        }
        if(screen==LIVE && a.interlude){liveKey(OK);return;}
        super.tap(x,y);
    }
    @Override void hover(float x,float y){
        if(screen==LIVE && pointer && !a.drawing){a.x=x;a.y=y;}
        else super.hover(x,y);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(!ready || screen!=LIVE || !pointer || a.interlude)return super.dispatchTouchEvent(e);
        float scale=min(hud.getWidth()/1440f,hud.getHeight()/810f);
        float x=720+(e.getX()-hud.getWidth()/2f)/scale,y=405+(e.getY()-hud.getHeight()/2f)/scale;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(y>680 && x>900){liveKey(RIGHT);return true;}
                startY=e.getY();a.blocked=false;a.x=x;a.y=y;a.pull(0);break;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                if(!a.drawing)break;
                a.x=x;a.pull((e.getY()-startY)/200);
                if(e.getActionMasked()==MotionEvent.ACTION_UP){a.loose();sound("loose");}
                break;
            case MotionEvent.ACTION_CANCEL:a.cancel();break;
        }
        return true;
    }
    @Override void paint(Canvas c){
        if(screen!=MENU_SCREEN){super.paint(c);return;}
        cover(c,art,720,405,1440,810,0);
        p.setShader(new LinearGradient(0,0,995,0,new int[]{INK,0xec102831,0x00102831},new float[]{0,.37f,1},Shader.TileMode.CLAMP));
        rect(c,0,0,1440,810,0,WHITE);p.setShader(null);
        logo(c,66,54,122,0,WHITE);
        text(c,"W I N D    W H I S P E R",324,175,24,GOLD);
        text(c,subtitle,322,248,69,WHITE);
        text(c,"一人一弓    /    靶场    ·    风谷    ·    关山",325,311,21,0xffcde2df);
        for(int i=0;i<2;i++){
            rect(c,163,364+79*i,424,64,12,selection==i?GOLD:GLASS);
            text(c,options[i],375,396+79*i,26,selection==i?INK:WHITE);
        }
        rect(c,163,534,275,60,10,GLASS);rect(c,450,534,137,60,10,GLASS);
        text(c,"‹   "+BOW[bow]+"   ›",300,564,23,GOLD);
        text(c,BOWS[bow][level].pounds+" 磅  +",519,564,22,GOLD);
        text(c,"左右换弓   /   + − 换磅数   /   箭袋 "+CAP[bow]+" 支",376,629,19,WHITE);
        rect(c,163,657,424,53,10,GLASS);text(c,"配置箭袋   ·   预设与配比    ›",375,683,21,GOLD);
        if(editing){
            rect(c,352,88,736,618,24,0xfa102831);
            text(c,BOW[bow]+"   "+BOWS[bow][level].pounds+" 磅    /    箭袋 "+CAP[bow],720,152,33,GOLD);
            text(c,"靶头自动补齐   × "+arrows[0],720,208,22,WHITE);
            for(int i=0;i<5;i++){
                int y=271+i*80;
                rect(c,410,y-30,620,60,12,i==row?GOLD:0xff203e49);
                String label=i==0?"预设    "+STYLE[style]:i==4?"完成":TIP[i]+"     "+arrows[i]+" / "+LIMIT[i];
                text(c,i==4?label:"‹          "+label+"          ›",720,y,24,i==row?INK:WHITE);
            }
            text(c,"上下选择   /   左右调整   /   Back 返回",720,657,19,JADE);
        }
        text(c,"© Oscar Xu",720,763,19,WHITE);
        text(c,"Back  /  Home",161,763,19,WHITE);photoOption(c);
    }
    void overlay(Canvas c){
        c.save();
        if(a.flight>0)c.translate(0,6*a.flight/a.duration);
        cover(c,pass,720,405,1460,832,0);
        for(int i=0;i<52;i++){
            float x=(i*397+now%20000*(.035f+a.wind*.008f))%1440;
            dot(c,x,(i*199+now%20000*.081f)%810,i%3+1,0xbaffffff);
        }
        for(int i=a.targets.length-1;i>=0;i--){
            Target t=a.targets[i];
            if(t.hp>0)target(c,t);
        }
        bow(c);
        if(a.flight>0){
            float f=1-a.flight/a.duration;
            float x=720+(a.impactX-720)*f,y=795+(a.impactY-795)*f;
            line(c,x,y,x+(720-a.impactX)*.17f,y+(795-a.impactY)*.17f,6,GOLD);
        }else if(a.flash>0){
            if(a.weak && a.flash>.32)c.drawColor(0x88ffffff);
            for(int i=0;i<14;i++){
                float r=(.4f-a.flash)*(100+i*12);
                dot(c,a.impactX+r*(float)cos(i*2.4),a.impactY+r*(float)sin(i*2.4),a.flash*9,GOLD);
            }
        }
        c.restore();
        rect(c,34,25,1372,70,15,GLASS);
        text(c,a.act==1?"壹   /   靶 场":a.act==2?"贰   /   风 谷    "+a.wave+" / 3":"叁   /   关 山",202,60,26,GOLD);
        text(c,"城墙  "+max(0,a.wall),446,55,21,WHITE);
        rect(c,373,76,146,5,2,0xff43606a);rect(c,373,76,max(0,a.wall)*1.46f,5,2,JADE);
        text(c,a.act==2?"击杀 "+a.kills+" / 6    "+(int)ceil(20-a.time)+" s":a.act==3?"关山之主   "+max(0,(int)ceil(a.targets[0].hp)):"训练   "+(3-a.shots)+" / 3",720,60,24,WHITE);
        text(c,"连击  "+a.combo,995,60,22,WHITE);
        text(c,"得分   "+a.score,1258,60,25,GOLD);
        rect(c,1132,111,274,45,10,GLASS);
        text(c,"风  "+(a.wind<0?"◀  ":a.wind>0?"▶  ":"")+round(abs(a.wind)*10)/10f+" m/s",1269,134,20,WHITE);
        rect(c,1348,228,34,314,14,GLASS);
        rect(c,1357,535-300*a.p,16,300*a.p,7,a.p>=.85?JADE:GOLD);
        for(float m:new float[]{.6f,.85f})line(c,1341,535-m*300,1389,535-m*300,3,WHITE);
        rect(c,1102,678,304,105,15,GLASS);
        text(c,"‹   "+TIP[a.tip]+"   × "+a.stock[a.tip]+"   ›",1254,710,25,GOLD);
        text(c,"本幕 "+a.shots+"    /    箭袋 "+a.total(),1254,753,20,WHITE);
        String hint=a.act==1?HINT[min(2,3-a.shots)]:a.act==2?"宽刃射疾行兽，破甲锥攻石甲":"瞄准发光弱点，钝击可打断咆哮";
        if(a.charging())hint="咆哮蓄力  "+(int)ceil(a.roar)+"   ·   射击胸口！";
        if(a.misses>=3)hint="辅助开启  ·  小金点为预计落点";
        if(!hands.joined)hint="右手举至肩高，保持一秒";
        rect(c,316,686,770,108,14,GLASS);
        text(c,hint,701,718,25,GOLD);
        instruction=pointer?"瞄准后按住下拖 200 像素，松手发射   /   滚轮或点右下换箭":
                !hands.joined?"站到中央，举右手加入":!hands.nocked?"胸前合手搭箭   /   举高右手换箭":"左手调高低，转头瞄准，双手拉开后右手快速回收";
        if(pointer)text(c,instruction,701,761,20,WHITE);
        if(a.feedback>0 && a.flight<=0){
            rect(c,564,126,312,52,12,GLASS);text(c,a.note,720,152,25,a.misses==0?GOLD:WHITE);
        }
        // Keep the beginning of the join progress bar clear of the framing preview.
        if(hands.raised>0 && !a.interlude)rect(c,451,740,500*clamp((hands.last-hands.raised)/1e9f),4,2,JADE);
        if(hands.joined && !a.interlude)reticle(c);
        if(a.interlude){
            rect(c,323,214,794,367,24,0xf5102831);
            text(c,a.act==1?"靶场完成":"风谷守住了",720,283,44,GOLD);
            text(c,"命中 "+a.hits+" / "+a.fired+"     击杀 "+a.kills+"     得分 "+a.score,720,359,25,WHITE);
            text(c,a.act==1?"下一幕  ·  三波异兽，累计击杀六只":"下一幕  ·  击败关山之主，守住城墙",720,425,24,JADE);
            text(c,"补给 +"+min(4,CAP[bow]-a.total())+"    /    "+(pointer?"点击继续":"举右手一秒或按 OK 继续"),720,515,26,GOLD);
        }
    }
    private void reticle(Canvas c){
        float x=a.x,y=a.y;
        if(a.misses>=3)dot(c,x+a.drift(a.targets[0]),y,6,GOLD);
        float radius=late?22+min(39,a.hold*24):a.p>=.85?33-18*clamp(a.hold/(float)a.spec.lock):51-a.p*21;
        ring(c,x,y,radius,7,0x99102831);ring(c,x,y,radius,3,late?RED:a.p>=.85?WHITE:GOLD);
        dot(c,x,y,6,INK);dot(c,x,y,3,WHITE);
        for(int i=0;i<4;i++){
            c.save();c.rotate(90*i,x,y);line(c,x+radius-4,y,x+radius+11,y,3,WHITE);c.restore();
        }
    }
    private void line(Canvas c,float x,float y,float u,float v,float w,int color){
        p.setStrokeWidth(w);p.setColor(color);c.drawLine(x,y,u,v,p);
    }
    private void bow(Canvas c){
        c.save();c.translate(720+(a.x-720)*.23f,671+(a.y-390)*.12f);
        c.rotate(-11);
        float flex=56*a.p;
        for(int side=-1;side<=1;side+=2){
            c.save();c.scale(side,1);
            path.reset();path.moveTo(0,0);path.cubicTo(145,-65,236,30+flex,355-flex,22+flex);
            path.quadTo(380-flex,22+flex,397-flex,6+flex);
            p.setStyle(Paint.Style.STROKE);p.setColor(INK);p.setStrokeWidth(24);c.drawPath(path,p);
            p.setColor(0xffac542e);p.setStrokeWidth(15);c.drawPath(path,p);
            p.setColor(GOLD);p.setStrokeWidth(4);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
            line(c,397-flex,6+flex,0,44+2.4f*flex,3,WHITE);dot(c,397-flex,6+flex,7,GOLD);
            c.restore();
        }
        rect(c,-54,-15,108,30,9,INK);
        for(int i=-3;i<=3;i++)line(c,i*14-5,-14,i*14+5,14,4,GOLD);
        if(a.flight<=0){
            line(c,0,44+2.4f*flex,0,-82+flex,8,INK);
            line(c,0,44+2.4f*flex,0,-82+flex,3,GOLD);
            arrow(c,0,-82+flex,-90,WHITE);
        }
        c.restore();
    }
    private void target(Canvas c,Target t){
        c.save();c.translate(t.x,t.y);
        float r=t.r;
        box.set(-r*1.15f,r*1.12f,r*1.15f,r*1.43f);p.setColor(0x55102831);c.drawOval(box,p);
        if(t.type==0){
            for(int i=-1;i<=1;i+=2)line(c,0,0,i*r*.55f,r*1.32f,13,INK);
            dot(c,0,0,r+6,INK);dot(c,0,0,r,0xffffeac2);dot(c,0,0,r*.77f,RED);
            dot(c,0,0,r*.55f,WHITE);dot(c,0,0,r*.34f,RED);dot(c,0,0,r*.13f,GOLD);
            rect(c,-49,-r-56,98,36,9,GLASS);text(c,(int)t.d+" m",0,-r-38,21,WHITE);
        }else{
            if(t.type==3){
                for(int i=-1;i<=1;i+=2){
                    dot(c,i*193,80,87,INK);ring(c,i*193,80,73,7,0xff486775);
                    for(int j=-1;j<=1;j++)line(c,i*193+j*32,109,i*201+j*32,156,14,GOLD);
                }
            }
            float tremor=t.type==1 && t.pin<=0?3*(float)sin(a.time*19):0;
            c.translate(0,tremor);c.scale(r/100,r/100);
            int stone=t.type==1?0xff9e3927:0xff355665;
            dot(c,0,0,100,INK);
            for(int side=-1;side<=1;side+=2){
                c.save();c.scale(side,1);
                polygon(c,stone,0,-94,62,-79,106,-19,79,56,0,95);
                polygon(c,INK,41,-53,108,-119,91,-34,69,-4);
                polygon(c,GOLD,48,-60,97,-105,72,-47);
                polygon(c,0xff60818a,0,-82,51,-73,85,-52,16,-31);
                polygon(c,INK,8,-37,75,-52,50,-11,21,-14);
                polygon(c,t.type==3?0xff668793:GOLD,21,-32,60,-42,47,-26,31,-24);
                polygon(c,INK,0,2,50,7,33,50,0,55);
                polygon(c,WHITE,27,9,43,7,35,36);
                polygon(c,GOLD,54,22,88,4,69,39,41,54);
                c.restore();
            }
            polygon(c,INK,-22,-12,22,-12,0,6);
            if(t.type==3)for(int i=0;i<3;i++){
                if(!a.open(i))continue;
                float x=WX[i]/1.74f,y=WY[i]/1.74f;
                dot(c,x,y,19,0x88ff6d12);dot(c,x,y,13,RED);ring(c,x,y,13,2,GOLD);dot(c,x,y,6,WHITE);
            }
            c.scale(100/r,100/r);
            rect(c,-r,-r-26,r*2,10,4,INK);rect(c,-r,-r-26,r*2*t.hp/t.life,10,4,t.pin>0?JADE:RED);
        }
        c.restore();
    }
    private void polygon(Canvas c,int color,float... points){
        path.reset();path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
}
