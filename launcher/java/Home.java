package com.xeo;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.Toast;
import java.util.*;
import static com.xeo.Catalog.*;
import static com.xeo.LibraryFocus.Row.*;

public final class Home extends Shell {
    private static final String[] TABS={"All Games","Party","Sports","Action","My Apps"};
    private static final int[] TX={436,598,730,868,1010};
    private static final int[] TOP={0xff612bb7,0xff8c378e,0xff6945bd,0xff363da2,0xff423176};
    private static final int[] BOTTOM={0xff130d28,0xff200f2e,0xff171028,0xff100f2c,0xff110d24};
    private static final class Card {
        int theme;
        String title,component,tag,holder;
        Bitmap art;
        Intent launch;
    }
    private final ArrayList<Card> gallery=new ArrayList<>(),apps=new ArrayList<>();
    private final Card[] games=new Card[GAMES.length];
    private SharedPreferences prefs;
    private int tab,index,choice,listStart,hoverSide;
    private final LibraryFocus focus=new LibraryFocus();
    private boolean manage,opening,musicOn;
    private int musicStream;
    private static final int FIRST_APP=3; // Done, Sound Effects, Music
    @Override String extraSounds(){return "lobby";}
    private void syncMusic(){
        if(active && ready && musicOn){
            if(musicStream==0)musicStream=startLobbyMusic();
        }else{
            stopSound(musicStream);
            musicStream=0;
        }
    }
    @Override void enter(){syncMusic();}
    @Override protected void onPause(){
        super.onPause();
        musicStream=0; // GameAudio drains the loop on pause.
    }
    private long transition,hoverTime;
    private float hx,hy,travel;
    private int oldA=TOP[0],oldB=BOTTOM[0];
    private final BroadcastReceiver changes=new BroadcastReceiver(){
        public void onReceive(Context c,Intent intent){refresh();}
    };
    @Override void setup() {
        prefs=getPreferences(0);
        musicOn=prefs.getBoolean("music",!silent);
        for(int i=0;i<games.length;i++) {
            Card card=games[i]=new Card();
            card.theme=i%4; card.title=GAMES[i]; card.tag=TAGS[i]; card.holder=HOLDERS[i];
            card.art=bitmap(ICONS[i]);
        }
        tab=prefs.getInt("tab",0);
        IntentFilter f=new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
        if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(changes,f,Context.RECEIVER_EXPORTED);
        else registerReceiver(changes,f);
    }
    @Override protected void onResume(){super.onResume(); opening=false;hoverSide=0;refresh();syncMusic();}
    @Override protected void onDestroy(){unregisterReceiver(changes);super.onDestroy();}
    private boolean registered(String name){
        for(int i=0;i<PACKAGES.length;i++){
            String pkg="com.xeo.games."+PACKAGES[i];
            if(name.equals(pkg) || (TRACKED[i] && name.equals(pkg+".tracked")) || name.equals(BOARD_PACKAGES[i]))return true;
        }
        return false;
    }
    private void refresh() {
        apps.clear();
        PackageManager pm=getPackageManager();
        for(int i=0;i<games.length;i++) {
            String name="com.xeo.games."+PACKAGES[i];
            Intent live=TRACKED[i]?pm.getLaunchIntentForPackage(name+".tracked"):null;
            Intent board=BOARD_PACKAGES[i]==null?null:pm.getLaunchIntentForPackage(BOARD_PACKAGES[i]);
            games[i].launch=board!=null?board:live!=null?live:pm.getLaunchIntentForPackage(name);
            games[i].tag=TAGS[i]+(live!=null?"    /    LIVE":"");
        }
        Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:pm.queryIntentActivities(q,0)) {
            ActivityInfo a=r.activityInfo;
            if(!a.exported || a.packageName.equals(getPackageName()) || registered(a.packageName)) continue;
            Card card=new Card(); card.theme=4;
            card.launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.packageName,a.name);
            card.component=card.launch.getComponent().flattenToString();
            card.title=r.loadLabel(pm).toString();card.tag="MY APPS";
            card.art=Bitmap.createBitmap(180,180,Bitmap.Config.ARGB_8888);
            Drawable d=r.loadIcon(pm);d.setBounds(0,0,180,180);d.draw(new Canvas(card.art));
            apps.add(card);
        }
        apps.sort(Comparator.comparing(a->a.title));
        choice=Math.min(choice,apps.size()+FIRST_APP-1);
        reveal();
        list();
    }
    private boolean included(Card c){return prefs.getBoolean(c.component,false);}
    private int tabs(){for(Card c:apps) if(included(c))return 5;return 4;}
    private void list() {
        if(tab>=tabs())tab=0;
        gallery.clear();
        for(int i=0;i<games.length;i++) if(tab==0 || (TYPE[i]&(1<<tab))!=0)gallery.add(games[i]);
        if(tab==4) for(Card c:apps)if(included(c))gallery.add(c);
        index=Math.min(gallery.size()-1,prefs.getInt("pick"+tab,0));
        travel=0;hoverSide=0;
    }
    private Card current(){return gallery.get(index);}
    private void select(int row,int delta){
        hoverSide=0;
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
    private void menu(){manage=true;choice=listStart=0;focus.row=MANAGE;hoverSide=0;sound("ok");}
    private void toggle() {
        if(choice==0){manage=false;sound("back");}
        else if(choice==1){mute(!silent);prefs.edit().putBoolean("mute",silent).putBoolean("music",musicOn).apply();sound("ok");}
        else if(choice==2){musicOn=!musicOn;prefs.edit().putBoolean("music",musicOn).apply();syncMusic();sound("ok");}
        else {
            Card card=apps.get(choice-FIRST_APP);
            prefs.edit().putBoolean(card.component,!included(card)).apply();list();
        }
    }
    @Override void back() {
        if(manage){manage=false;sound("back");}
        else if(focus.row!=CARDS){focus.row=CARDS;sound("back");}
        else if(!getIntent().hasCategory(Intent.CATEGORY_HOME))super.back();
    }
    @Override void key(int k) {
        if(manage){
            if(k==MENU)back();
            else if(k==OK)toggle();
            else {choice=Math.floorMod(choice+((k==UP || k==LEFT)?-1:1),apps.size()+FIRST_APP);reveal();sound("move");}
        } else if(k==MENU || (k==OK && focus.row==MANAGE))menu();
        else if(k==OK && focus.row==CARDS)go();
        else if(k==UP || k==DOWN || k==OK){
            hoverSide=0;
            LibraryFocus.Row old=focus.row;
            focus.vertical(k==UP);
            if(old!=focus.row)sound("row");
        }else{
            int delta=k==LEFT?-1:1;
            if(focus.row==CARDS)select(tab,delta);
            else{
                int next=focus.horizontal(tab,tabs(),delta);
                if(tab==next)sound("move");
                else select(next,0);
            }
        }
    }
    @Override void swipe(int k){
        if(manage){key(k);return;}
        focus.row=CARDS;
        if(k==UP || k==DOWN)select(Math.floorMod(tab+(k==UP?-1:1),tabs()),0);
        else key(k);
    }
    private int tabAt(float x,float y){
        if(y>=28 && y<=102)for(int i=0;i<tabs();i++)
            if(Math.abs(x-TX[i])<(i==0?82:65))return i;
        return -1;
    }
    private boolean manageAt(float x,float y){return x>=1156 && x<=1390 && y>=28 && y<=102;}
    private int first(){return listStart;}
    private void reveal(){
        int item=choice-FIRST_APP;
        listStart=Math.max(0,Math.min(Math.max(item-6,Math.min(listStart,item)),apps.size()-7));
    }
    private int entry(float x,float y) {
        if(x<355 || x>1085 || y<132)return 0;
        if(y>694 && y<768 && x>963)return -2;
        if(y>694 && y<768 && x<476)return -3;
        if(y>=147 && y<=207)return x<720?1:2;
        if(y<225 || y>694)return -1;
        int i=(int)((y-225)/68);
        return i>=0 && i<7 && first()+i<apps.size()?first()+i+FIRST_APP:-1;
    }
    private int side(float x,float y){return y>=237 && y<=508?(x<394?-1:x>1046?1:0):0;}
    @Override void hover(float x,float y) {
        if(Math.hypot(x-hx,y-hy)<4)return;
        hx=x;hy=y;
        if(manage){int k=entry(x,y);if(k>=0 && x>=355 && x<=1085 && k!=choice) {choice=k;sound("move");} return;}
        focus.row=manageAt(x,y)?MANAGE:CARDS;
        int dir=side(x,y);
        if(dir!=hoverSide){hoverSide=dir;hoverTime=now;}
    }
    @Override void tap(float x,float y){
        if(manage){
            int n=entry(x,y);
            if(n>=0){choice=n;toggle();}
            else if(n<=-2 && apps.size()>7){
                listStart=Math.max(0,Math.min(apps.size()-7,listStart+(n==-2?7:-7)));
                choice=listStart+FIRST_APP;
            }
            return;
        }
        focus.row=CARDS;hoverSide=0;
        if(y<122){
            int i=tabAt(x,y);
            if(manageAt(x,y))menu();
            else if(i>=0)select(i,0);
        } else if(y<550 && Math.abs(x-720)>326)select(tab,x<720?-1:1);
        else if((Math.abs(x-720)<=325 && y>=155 && y<=560) || (Math.abs(x-720)<147 && y>674 && y<766))go();
    }
    private final android.animation.ArgbEvaluator blend=new android.animation.ArgbEvaluator();
    private int mix(int a,int b,float f){return (Integer)blend.evaluate(f,a,b);}
    private void background(Canvas c,int a,int b){
        p.setShader(new RadialGradient(720,342,840,a,b,Shader.TileMode.CLAMP));
        rect(c,0,0,1440,810,0,WHITE);p.setShader(null);
        // Orbital traces around the artwork echo the X core, without competing with it.
        float u=(float)Math.sin(now*.00042)*9;
        c.save(); c.rotate(-15,720,385);
        p.setStyle(Paint.Style.STROKE);
        for(int j=0;j<4;j++){
            p.setStrokeWidth(j==0?30:1.6f);
            p.setColor(j==0?0x0e9068f0:0x38d9caff);
            c.drawOval(-180-j*62,111-j*25+u,1620+j*62,674+j*25+u,p);
        }
        p.setStyle(Paint.Style.FILL);c.restore();
        for(int j=0;j<68;j++){
            float x=(j*421+36)%1440,y=(j*173+73)%810+u*(j%3-1);
            if(y>124)dot(c,x,y,j%9==0?2.4f:1.2f,0x67e2d7ff);
        }
        rect(c,54,116,1332,1,0,0x26ffffff);
    }
    private void tile(Canvas c,Card card,float d){
        float dist=Math.abs(d),f=clamp(1-dist),w=400+208*f,h=w*.625f;
        float x=720+d*555,y=361-9*f;
        if(Math.abs(x-720)>960)return;
        rect(c,x-w/2-4,y-h/2+13,w+8,h+8,39,0x36080028);
        if(f>.2f && focus.row==CARDS){
            rect(c,x-w/2-11,y-h/2-11,w+22,h+22,34,0x779068f0);
            rect(c,x-w/2-4,y-h/2-4,w+8,h+8,27,WHITE);
        }
        if(card.theme==4){
            rect(c,x-w/2,y-h/2,w,h,34,0xfff3f7ff);
            cover(c,card.art,x,y,h*.64f,h*.64f,32);
        }else cover(c,card.art,x,y,w,h,23);
        if(f<1)rect(c,x-w/2,y-h/2,w,h,23,((int)(65*(1-f))<<24)|0x140a3a);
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
            boolean active=tab==j && focus.row==TAB;
            if(active)pill(c,TABS[j],TX[j],65,j==0?160:128,true);
            else{
                if(tab==j)rect(c,TX[j]-25,93,50,5,3,0xffc6afff);
                text(c,TABS[j],TX[j],65,23,tab==j?WHITE:0xced9dde3);
            }
        }
        boolean gear=focus.row==MANAGE;
        int ink=gear?DARK:WHITE;
        rect(c,1156,35,230,60,17,gear?WHITE:0x30ffffff);
        text(c,"Manage Apps",1293,65,22,ink);
        for(int j=-1;j<=1;j++) {
            rect(c,1180,63+9*j,28,3,2,ink);dot(c,j==0?1200:1188,65+9*j,4,ink);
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
        rect(c,582,684,276,76,23,0xff9068f0);
        rect(c,585,687,270,70,20,play?WHITE:0xffeae2ff);
        text(c,play?"Play":"Coming Soon",play?734:720,722,30,DARK);
        if(play){Path tri=new Path();tri.moveTo(663,710);tri.lineTo(663,734);tri.lineTo(682,722);tri.close();p.setColor(DARK);c.drawPath(tri,p);}
        if(item.holder!=null && !item.holder.isEmpty())text(c,"© "+item.holder,720,784,18,0xffe5dcff);
        if(manage)panel(c);
    }
    private void audioSetting(Canvas c,int left,String label,int index,boolean on){
        boolean selected=choice==index;
        rect(c,left,147,332,60,17,selected?WHITE:0x20ffffff);
        text(c,label,left+115,177,22,selected?DARK:WHITE);
        text(c,on?"On":"Off",left+274,177,21,selected?0xff6737cb:ACCENT);
    }
    private void panel(Canvas c) {
        c.drawColor(0xba10082c);
        rect(c,345,49,750,713,38,0xff24194a);
        text(c,"Manage Apps",720,100,38,WHITE);
        pill(c,"Done",1000,97,115,choice==0);
        audioSetting(c,381,"Sound Effects",1,!silent);
        audioSetting(c,727,"Music",2,musicOn);
        for(int j=0;j<7;j++) {
            if(first()+j>=apps.size())break;
            int y=256+j*68;
            boolean sel=choice==first()+j+FIRST_APP;
            Card a=apps.get(first()+j);
            rect(c,381,y-30,678,60,17,sel?WHITE:0x20ffffff);
            cover(c,a.art,425,y,44,44,10);
            text(c,shorten(a.title,24),648,y,22,sel?DARK:WHITE);
            text(c,included(a)?"Remove":"Add",968,y,21,sel?0xff6737cb:ACCENT);
        }
        if(apps.size()>7){arrow(c,410,728,-90,WHITE);arrow(c,1020,728,90,WHITE);}
        text(c,"Changes only affect your XEO library",720,726,18,0xffd5caff);
    }
}
