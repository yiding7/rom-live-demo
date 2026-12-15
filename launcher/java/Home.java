package com.xeo;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.Toast;
import java.util.*;

public final class Home extends Shell {
    private static final String[] TABS={"All Games","Party","Sports","Action","My Apps"};
    private static final int[] TX={436,598,730,868,1010};
    private static final String[] GAMES={"Prism Party","Strike Club","Hoop Rush","Sky Dash"};
    private static final String[] IDS={"prism-party","strike-club","hoop-rush","sky-dash"};
    private static final String[] COUNT={"1–4 PLAYERS","1–4 PLAYERS","1–3 PLAYERS","1 PLAYER"};
    private static final int[] TYPE={1,2,2,3};
    private static final int[] TOP={0xff6534e5,0xffe63669,0xffff7138,0xff008ae8,0xff116bab};
    private static final int[] BOTTOM={0xff291476,0xff6b103e,0xff912a44,0xff1639a9,0xff20316b};
    private static final class Card {
        int theme;
        String title,component,tag;
        Bitmap art;
        Intent launch;
    }
    private final ArrayList<Card> gallery=new ArrayList<>(),apps=new ArrayList<>();
    private final Card[] games=new Card[4];
    private SharedPreferences prefs;
    private int tab,index,choice,listStart,hoverSide;
    private boolean manage,gear,opening;
    private long transition,hoverTime;
    private float hx,hy,travel;
    private int oldA=TOP[0],oldB=BOTTOM[0];
    private final BroadcastReceiver changes=new BroadcastReceiver(){
        public void onReceive(Context c,Intent intent){refresh();}
    };
    @Override void setup() {
        prefs=getPreferences(0);
        for(int i=0;i<4;i++) {
            Card card=games[i]=new Card();
            card.theme=i; card.title=GAMES[i]; card.tag=TABS[TYPE[i]].toUpperCase(Locale.US)+"    /    "+COUNT[i];
            card.art=bitmap(IDS[i]+".jpg");
        }
        tab=prefs.getInt("tab",0);
        IntentFilter f=new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
        if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(changes,f,Context.RECEIVER_EXPORTED);
        else registerReceiver(changes,f);
    }
    @Override protected void onResume(){super.onResume(); opening=false;hoverSide=0;refresh();}
    @Override protected void onDestroy(){unregisterReceiver(changes);super.onDestroy();}
    private void refresh() {
        apps.clear();
        PackageManager pm=getPackageManager();
        for(int i=0;i<4;i++) {
            String name="com.xeo.games."+IDS[i].replace("-","");
            games[i].launch=pm.getLaunchIntentForPackage(name);
        }
        Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:pm.queryIntentActivities(q,0)) {
            ActivityInfo a=r.activityInfo;
            if(!a.exported || a.packageName.equals(getPackageName()) || a.packageName.startsWith("com.xeo.games.")) continue;
            Card card=new Card(); card.theme=4;
            card.launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.packageName,a.name);
            card.component=card.launch.getComponent().flattenToString();
            card.title=r.loadLabel(pm).toString();card.tag="MY APPS";
            card.art=Bitmap.createBitmap(180,180,Bitmap.Config.ARGB_8888);
            Drawable d=r.loadIcon(pm);d.setBounds(0,0,180,180);d.draw(new Canvas(card.art));
            apps.add(card);
        }
        apps.sort(Comparator.comparing(a->a.title));
        choice=Math.min(choice,apps.size()+1);
        reveal();
        list();
    }
    private boolean included(Card c){return prefs.getBoolean(c.component,false);}
    private int tabs(){for(Card c:apps) if(included(c))return 5;return 4;}
    private void list() {
        if(tab>=tabs())tab=0;
        gallery.clear();
        for(int i=0;i<4;i++) if(tab==0 || TYPE[i]==tab)gallery.add(games[i]);
        if(tab==4) for(Card c:apps)if(included(c))gallery.add(c);
        index=Math.min(gallery.size()-1,prefs.getInt("pick"+tab,0));
        travel=0;hoverSide=0;
    }
    private Card current(){return gallery.get(index);}
    private void select(int row,int delta){
        gear=false; hoverSide=0;
        if(row==tab && (delta==0 || gallery.size()<2))return;
        oldA=TOP[current().theme];oldB=BOTTOM[current().theme];transition=now;
        if(row!=tab){tab=row;list();sound("row");}
        else {index=Math.floorMod(index+delta,gallery.size());travel=delta;sound("move");}
        prefs.edit().putInt("tab",tab).putInt("pick"+tab,index).apply();
    }
    private void go(){
        if(opening)return;
        Card card=current();
        if(card.launch==null){sound("back");Toast.makeText(this,"Coming Soon",Toast.LENGTH_SHORT).show();return;}
        try {
            Intent i=new Intent(card.launch);
            if(card.theme!=4)i.setFlags(0);
            else i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.putExtra("xeo",true);
            sound("launch");opening=true;startActivity(i);
        } catch(ActivityNotFoundException|SecurityException e) {
            opening=false;refresh();Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();
        }
    }
    private void menu(){manage=true;choice=listStart=0;gear=false;hoverSide=0;sound("ok");}
    private void toggle() {
        if(choice==0){manage=false;sound("back");}
        else if(choice==1){silent=!silent;prefs.edit().putBoolean("mute",silent).apply();sound("ok");}
        else {
            Card card=apps.get(choice-2);
            prefs.edit().putBoolean(card.component,!included(card)).apply();list();
        }
    }
    @Override void back() { if(manage || gear){manage=gear=false;sound("back");}else if(!getIntent().hasCategory(Intent.CATEGORY_HOME))super.back(); }
    @Override void key(int k) {
        if(manage){
            if(k==MENU)back();
            else if(k==OK)toggle();
            else {choice=Math.floorMod(choice+((k==UP || k==LEFT)?-1:1),apps.size()+2);reveal();sound("move");}
        } else if(k==MENU || (k==OK && gear))menu();
        else if(k==OK)go();
        else if(k==UP && tab==0 && !gear){gear=true;sound("row");}
        else if(gear){gear=false;sound("row");}
        else if(k==UP || k==DOWN)select(Math.floorMod(tab+(k==UP?-1:1),tabs()),0);
        else select(tab,k==LEFT?-1:1);
    }
    private int first(){return listStart;}
    private void reveal(){
        int item=choice-2;
        listStart=Math.max(0,Math.min(Math.max(item-6,Math.min(listStart,item)),apps.size()-7));
    }
    private int entry(float x,float y) {
        if(x<355 || x>1085 || y<132)return 0;
        if(y>694 && y<768 && x>963)return -2;
        if(y>694 && y<768 && x<476)return -3;
        if(y>=147 && y<=207)return 1;
        if(y<225 || y>694)return -1;
        int i=(int)((y-225)/68);
        return i>=0 && i<7 && first()+i<apps.size()?first()+i+2:-1;
    }
    private int side(float x,float y){return y>=237 && y<=508?(x<394?-1:x>1046?1:0):0;}
    @Override void hover(float x,float y) {
        if(Math.hypot(x-hx,y-hy)<4)return;
        hx=x;hy=y;
        if(manage){int k=entry(x,y);if(k>=0 && x>=355 && x<=1085 && k!=choice) {choice=k;sound("move");} return;}
        gear=x>1300 && y<119;
        int dir=side(x,y);
        if(dir!=hoverSide){hoverSide=dir;hoverTime=now;}
    }
    @Override void tap(float x,float y){
        if(manage){
            int n=entry(x,y);
            if(n>=0){choice=n;toggle();}
            else if(n<=-2 && apps.size()>7){
                listStart=Math.max(0,Math.min(apps.size()-7,listStart+(n==-2?7:-7)));
                choice=listStart+2;
            }
            return;
        }
        if(y<122){
            if(x>1290)menu();
            else for(int i=0;i<tabs();i++)if(Math.abs(x-TX[i])<(i==0?82:65))select(i,0);
        } else if(y<550 && Math.abs(x-720)>326)select(tab,x<720?-1:1);
        else if((Math.abs(x-720)<=325 && y>=155 && y<=560) || (Math.abs(x-720)<147 && y>674 && y<766))go();
    }
    private final android.animation.ArgbEvaluator blend=new android.animation.ArgbEvaluator();
    private int mix(int a,int b,float f){return (Integer)blend.evaluate(f,a,b);}
    private void background(Canvas c,int a,int b){
        p.setShader(new LinearGradient(920,50,530,810,a,b,Shader.TileMode.CLAMP));
        rect(c,0,0,1440,810,0,WHITE);p.setShader(null);
        float u=(float)Math.sin(now*.00065)*12;
        dot(c,1230,-320+u,710,0x16ffffff);
        dot(c,95,950+u,640,0x15ef53ff);
        ring(c,-94,199+u,307,45,0x287affff);
        ring(c,1403,619-u,445,90,0x1eff879b);
        for(int i=0;i<28;i++){
            float x=(i*431+41)%1440,y=(i*273+143)%755+u*(i%3-1);
            if(y<110 || (x>420 && x<1020) || (y>458 && y<560))continue;
            c.save();c.rotate(i*21+u,x,y);
            int col=new int[]{0xffffb956,0xff22e7ec,0xfffa82d3,0xffd2d7ff}[i%4];
            if(i%3==0)ring(c,x,y,8+i%16,7,col);
            else rect(c,x,y,10,18+i%22,6,col);
            c.restore();
        }
    }
    private void tile(Canvas c,Card card,float d){
        float dist=Math.abs(d),f=clamp(1-dist),w=400+208*f,h=w*.625f;
        float x=720+d*555,y=361-9*f;
        if(Math.abs(x-720)>960)return;
        rect(c,x-w/2-4,y-h/2+13,w+8,h+8,39,0x36080028);
        if(f>.2f)rect(c,x-w/2-7,y-h/2-7,w+14,h+14,41,WHITE);
        if(card.theme==4){
            rect(c,x-w/2,y-h/2,w,h,34,0xfff3f7ff);
            cover(c,card.art,x,y,h*.64f,h*.64f,32);
        }else cover(c,card.art,x,y,w,h,34);
        if(f<1)rect(c,x-w/2,y-h/2,w,h,34,((int)(65*(1-f))<<24)|0x140a3a);
        if(card.launch==null){
            rect(c,Math.max(20,x-w/2+16),y-h/2+16,151,35,18,0xd51b1244);
            text(c,"Coming Soon",Math.max(95,x-w/2+91),y-h/2+33,18,WHITE);
        }
        if(dist>=.96f && dist<1.2f)text(c,shorten(card.title,21),x,y+h/2+34,29,WHITE);
    }
    private String shorten(String s,int n){return s.length()<=n?s:s.substring(0,n-1)+"…";}
    @Override void paint(Canvas c){
        if(!manage && hoverSide!=0 && now-hoverTime>=100 && now-transition>=245)select(tab,hoverSide);
        Card item=current();int i=item.theme;float f=ease((now-transition)/240f);
        background(c,mix(oldA,TOP[i],f),mix(oldB,BOTTOM[i],f));
        logo(c,54,42,148,0,WHITE);
        for(int j=0;j<tabs();j++){
            if(tab==j)rect(c,TX[j]-(j==0?85:63),39,j==0?170:126,53,27,WHITE);
            text(c,TABS[j],TX[j],65,22,tab==j?DARK:WHITE);
        }
        dot(c,1350,65,33,gear?MINT:0x30ffffff);
        for(int j=-1;j<=1;j++) {
            int ink=gear?DARK:WHITE;
            rect(c,1336,63+9*j,28,3,2,ink);dot(c,j==0?1356:1344,65+9*j,4,ink);
        }
        int n=gallery.size();
        if(n>1) {
            for(int j=-2;j<=2;j++)if(j!=0)tile(c,gallery.get(Math.floorMod(index+j,n)),j+travel*(1-f));
            for(int sign:new int[]{-1,1}){
                dot(c,720+sign*349,355,26,0x55ffffff);arrow(c,720+sign*349,355,sign>0?0:180,WHITE);
            }
        }
        tile(c,item,travel*(1-f));
        text(c,shorten(item.title,25),720,601,55,WHITE);
        text(c,item.tag,720,650,19,0xffeee6ff);
        boolean play=item.launch!=null;
        rect(c,585,687,270,70,35,play?MINT:0xffeae2ff);
        text(c,play?"Play":"Coming Soon",play?734:720,722,30,DARK);
        if(play){Path tri=new Path();tri.moveTo(663,710);tri.lineTo(663,734);tri.lineTo(682,722);tri.close();p.setColor(DARK);c.drawPath(tri,p);}
        if(manage)panel(c);
    }
    private void panel(Canvas c) {
        c.drawColor(0xba10082c);
        rect(c,345,49,750,713,38,0xff24194a);
        text(c,"Manage Apps",720,100,38,WHITE);
        pill(c,"Done",1000,97,115,choice==0);
        for(int j=-1;j<7;j++) {
            if(j>=0 && first()+j>=apps.size())break;
            int y=j<0?177:256+j*68;
            boolean sel=choice==(j<0?1:first()+j+2);
            Card a=j<0?null:apps.get(first()+j);
            rect(c,381,y-30,678,60,17,sel?WHITE:0x20ffffff);
            if(a!=null)cover(c,a.art,425,y,44,44,10);
            text(c,a==null?"Sound Effects":shorten(a.title,24),648,y,22,sel?DARK:WHITE);
            text(c,a==null?(silent?"Off":"On"):included(a)?"Remove":"Add",968,y,21,sel?0xff6737cb:MINT);
        }
        if(apps.size()>7){arrow(c,410,728,-90,WHITE);arrow(c,1020,728,90,WHITE);}
        text(c,"Changes only affect your XEO library",720,726,18,0xffd5caff);
    }
}
