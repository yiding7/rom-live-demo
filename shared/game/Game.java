package com.xeo;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.util.Log;

/** Separate APK, shared permissions, navigation and lifecycle. */
abstract class Game extends Shell {
    // Current USB mount delivers upright YUV. Horizontal mirroring stays in the display layer.
    static final boolean INVERTED_MOUNT=false;
    static final int MENU_SCREEN=0,LIVE=1,RESULT=2,ERROR=3;
    int screen,selection,exitChoice;
    String[] options;
    String name,subtitle,summary="",detail="";
    Bitmap art;
    GLSurfaceView gl;
    boolean running;
    private boolean hasMenu;
    // The default entry screen is the game menu. Direct-entry games such
    // as Super Me override enter() to start capture without showing one.
    @Override void enter(){hasMenu=true;}
    void setup() {
        art=bitmap("cover.jpg");
        gl=new GLSurfaceView(this);
        gl.setEGLContextClientVersion(3);
        gl.setPreserveEGLContextOnPause(true);
        init();
        root.addView(gl,0,new android.widget.FrameLayout.LayoutParams(-1,-1));
    }
    abstract void init();
    abstract void begin();
    abstract void connect();
    abstract void disconnect();
    abstract void drawLive(Canvas c);
    void liveKey(int k){}
    void liveTap(float x,float y){}
    void start(){
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA},1); return;
        }
        exitChoice=0;
        screen=LIVE;begin();open();
    }
    void open(){if(active && screen==LIVE && !running){running=true;connect();}}
    float gaze(){return 0;}
    @Override void eyeFrame(){eye.state.frame(screen==LIVE,screen==RESULT,gaze(),SystemClock.elapsedRealtime());}
    void close(){
        // Some guest games set RESULT directly and never call results().
        if(screen==RESULT && active)eyeFrame();
        if(running){running=false;disconnect();}
    }
    void error(String reason){
        Log.w("XeoGame",reason);
        if(screen==LIVE){screen=ERROR;exitChoice=0;close();}
    }
    void results(String title,String line){
        summary=title;detail=line;exitChoice=0;screen=RESULT;close();sound("win");
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] values){
        super.onRequestPermissionsResult(request,names,values);
        if(values.length>0 && values[0]==0)start();else {screen=ERROR;exitChoice=0;}
    }
    @Override protected void onPause(){close();gl.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();gl.onResume();open();}
    void returnToMenu(){
        // disconnect() distinguishes ending a round from suspending a live one.
        screen=MENU_SCREEN;
        exitChoice=0;
        close();
    }
    @Override void back(){
        if(hasMenu && screen!=MENU_SCREEN){
            returnToMenu();
            sound("back");
            return;
        }
        close();
        if(isTaskRoot()){
            Intent i=getPackageManager().getLaunchIntentForPackage("com.xeo.launcher");
            if(i!=null)startActivity(i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        super.back();
    }
    @Override void paint(Canvas c){
        if(screen==LIVE){drawLive(c);return;}
        cover(c,art,720,405,1440,810,0);
        p.setShader(new LinearGradient(0,0,1370,0,new int[]{0xff120b37,0xee180d44,0x10000022},new float[]{0,.32f,.83f},Shader.TileMode.CLAMP));
        rect(c,0,0,1440,810,0,WHITE);p.setShader(null);
        logo(c,86,61,139,0,WHITE);
        if(screen==MENU_SCREEN) {
            text(c,name,375,233,74,WHITE);
            text(c,subtitle,375,305,23,0xffefe7ff);
            for(int i=0;i<options.length;i++)pill(c,options[i],375,396+79*i,424,selection==i);
        } else {
            boolean fail=screen==ERROR;
            rect(c,128,180,1184,473,52,0xf01b133e);
            text(c,fail?"Camera unavailable":summary,720,301,62,WHITE);
            text(c,fail?"Allow camera access and check the USB connection.":detail,720,402,27,WHITE);
            pill(c,fail?"Retry":"Play Again",535,533,306,exitChoice==0);
            pill(c,"Game Menu",905,533,306,exitChoice==1);
        }
        text(c,screen==MENU_SCREEN?"Back  /  Lobby":"Back  /  Game Menu",161,763,19,0xddeeeeff);
    }
    @Override void key(int k){
        if(screen==LIVE){liveKey(k);return;}
        if(k==OK){
            sound("ok");
            if(screen==MENU_SCREEN || exitChoice==0)start();
            else returnToMenu();
        }else if(k!=MENU){
            sound("move");
            if(screen==MENU_SCREEN)selection=Math.floorMod(selection+((k==UP || k==LEFT)?-1:1),options.length);
            else exitChoice^=1;
        }
    }
    @Override void tap(float x,float y){
        if(screen==LIVE){liveTap(x,y);return;}
        if(y>710 && x<270){back();return;}
        if(screen==MENU_SCREEN){
            int n=Math.round((y-396)/79);
            if(n<0 || n>=options.length || Math.abs(x-375)>215)return;
            selection=n;
        }else{
            if(Math.abs(y-533)>48 || Math.abs(x-720)>350)return;
            exitChoice=x<720?0:1;
        }
        key(OK);
    }
    @Override void hover(float x,float y) {
        if(screen==MENU_SCREEN){
            int n=Math.round((y-396)/79);
            if(n>=0 && n<options.length && Math.abs(x-375)<215 && selection!=n){selection=n;sound("move");}
        }else if(screen!=LIVE && Math.abs(y-533)<48 && Math.abs(x-720)<350){
            int n=x<720?0:1;
            if(n!=exitChoice){exitChoice=n;sound("move");}
        }
    }
}
