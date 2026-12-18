package com.xeo;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import dev.romlive.motion.Motion;
import dev.romlive.motion.MotionCamera;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.json.JSONArray;

/**
 * XEO 0.2.0 adapter. Shell owns the splash, gamepad, letterboxing and lifecycle.
 * A single ROM camera supplies pose snapshots, never full video. The same offline
 * flight scene runs in WKWebView on the Mac. No network permission is required.
 */
public final class AngryMeGame extends Shell implements Motion.Listener {
    private WebView scene;
    private MotionCamera camera;
    private boolean wanted, startedCamera, takingPhoto, asking, destroyed, loaded;
    private boolean joined;
    private final PositionGuide guide=new PositionGuide();
    private final FramingView framing=new FramingView(this,this::needsFraming);
    private boolean needsFraming(){
        return active && startedCamera && (state!=Motion.State.READY || (!takingPhoto && !joined));
    }
    private int owner;
    private long lastPortrait;
    private Motion.State state = Motion.State.SEARCH;

    @Override void enter() { root.post(this::loadScene); }
    private void loadScene() {
        if(destroyed)return;
        try {
            String html;
            try (InputStream in = getAssets().open("flight.json")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf,0,n);
                JSONArray lines = new JSONArray(out.toString(StandardCharsets.UTF_8.name()));
                StringBuilder doc = new StringBuilder();
                for(int i=0;i<lines.length();++i) doc.append(lines.getString(i)).append('\n');
                html = doc.toString();
            }
            scene = new WebView(this);
            WebSettings cfg = scene.getSettings();
            cfg.setJavaScriptEnabled(true);
            cfg.setMediaPlaybackRequiresUserGesture(false);
            cfg.setAllowFileAccess(false);
            cfg.setAllowContentAccess(false);
            cfg.setBlockNetworkLoads(true);
            cfg.setCacheMode(WebSettings.LOAD_NO_CACHE);
            scene.setBackgroundColor(Color.rgb(17,42,69));
            scene.addJavascriptInterface(new Controls(),"FlapHost");
            scene.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView w,android.webkit.WebResourceRequest r){return true;}
                @Override public void onPageFinished(WebView w,String url){loaded=true;}
            });
            root.addView(scene,-1,-1);
            scene.loadDataWithBaseURL("https://flap.invalid/",html,"text/html","UTF-8",null);
            hud.bringToFront();
        } catch(Exception e) {
            android.util.Log.e("AngryMe","Unable to open the bundled scene",e);
            if (scene!=null) scene.setVisibility(View.GONE);
            hud.setVisibility(View.VISIBLE);
            scene=null;hud.invalidate();
        }
    }
    @Override void paint(Canvas c) {
        if(scene==null)text(c,"Angry Me   /   正在载入或 WebView 不可用   /   Loading or WebView unavailable",720,405,30,WHITE);
    }
    @Override void afterPaint(Canvas c){
        if(!startedCamera || !active)return;
        if(!takingPhoto)guide.update(state==Motion.State.READY,now);
        if(needsFraming()){
            if(takingPhoto || !guide.waiting() || guide.warning(now) || state==Motion.State.CALIBRATING){
                String cue=state==Motion.State.READY?"Hold both hands at your chest":
                        state==Motion.State.CALIBRATING?"Stand straight and hold still":PositionGuide.CENTER;
                String advice=takingPhoto?null:guide.cue(now);
                boolean paused=!takingPhoto && guide.paused(now);
                framing.draw(c,advice!=null && !paused?advice:cue,paused,FramingView.accent(state,advice));
            }
        }else{
            framing.clear();
            if(!takingPhoto)FramingView.banner(this,c,guide.cue(now));
        }
    }
    private void js(String source){
        if(!destroyed && scene!=null)scene.evaluateJavascript(source,null);
    }
    private void input(String payload){ js("window.nativeInput && window.nativeInput("+payload+")"); }
    @Override void key(int k){if(loaded)input("{status:'pad',code:"+k+"}");}
    @Override void tap(float x,float y){
        if(loaded)js("window.flapTap && window.flapTap("+x+","+y+")");
    }
    @Override void back(){
        stopCapture();
        if(isTaskRoot()){
            Intent home=getPackageManager().getLaunchIntentForPackage("com.xeo.launcher");
            if(home!=null)startActivity(home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        super.back();
    }
    private final class Controls {
        @JavascriptInterface public void send(String command){
            runOnUiThread(()->{
                if(destroyed)return;
                if("joined".equals(command)){if(startedCamera)joined=true;return;}
                if("join".equals(command)){joined=false;return;}
                if("stop".equals(command)){stopCapture();return;}
                if(!"photo".equals(command)&&!"motion".equals(command))return;
                wanted=true;
                takingPhoto="photo".equals(command);
                if(takingPhoto)guide.reset();
                if(active)beginCapture();
            });
        }
    }
    private void beginCapture(){
        if(!wanted||startedCamera||asking||destroyed||!active)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            asking=true;
            requestPermissions(new String[]{Manifest.permission.CAMERA},71);
            return;
        }
        try{
            if(camera==null)camera=MotionCamera.create(this,Game.INVERTED_MOUNT,new Motion.Options(false,true,true,true),this,framing);
            state=Motion.State.SEARCH;owner=0;lastPortrait=0;
            startedCamera=true;camera.start();
        }catch(RuntimeException ex){onError("open");}
    }
    private void stopCapture(){
        framing.clear();guide.reset();joined=false;
        wanted=takingPhoto=false;owner=0;state=Motion.State.SEARCH;
        if(startedCamera){startedCamera=false;if(camera!=null)camera.stop();}
    }
    @Override public void onRequestPermissionsResult(int id,String[] names,int[] values){
        super.onRequestPermissionsResult(id,names,values);
        if(id!=71)return;
        asking=false;
        if(!wanted)return;
        if(values.length>0 && values[0]==PackageManager.PERMISSION_GRANTED)beginCapture();
        else {stopCapture();input("{status:'error',reason:'denied'}");}
    }
    @Override public void onTracking(Motion.State next,int id,String reason){
        if(!startedCamera)return;
        if(next==Motion.State.HOLD && id==owner)input("{ready:false,hold:true}");
        else if(next!=Motion.State.READY||id!=owner)input("{ready:false}");
        state=next;owner=id;
    }
    @Override public void onPlayerLost(int id){
        if(id==owner){owner=0;state=Motion.State.SEARCH;input("{ready:false}");}
    }
    @Override public void onAction(Motion.Event ignored) {}
    @Override public void onError(String reason){
        stopCapture();input("{status:'error',reason:'unavailable'}");
    }
    private String portrait(Motion.Portrait p){
        int size=p.pixelWidth;
        int[] buffer=new int[size*size];
        p.copyDetailArgb(buffer);
        Bitmap bitmap=Bitmap.createBitmap(buffer,size,size,Bitmap.Config.ARGB_8888);
        Arrays.fill(buffer,0);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG,92,out);
        bitmap.recycle();
        return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
    }
    @Override public void onFrame(Motion.Frame f){
        if(!active || !startedCamera || state!=Motion.State.READY || f.playerId!=owner)return;
        guide.observe(f);
        StringBuilder data=new StringBuilder("{ready:true,id:").append(f.playerId)
            .append(",t:").append(f.timeNs/1e9).append(",j:[");
        for(int i=5;i<=10;i++){
            if(i!=5)data.append(',');
            float x=f.x(i),y=f.y(i),confidence=f.score(i);
            if(!Float.isFinite(x+y+confidence))data.append("[0,0,0]");
            else data.append('[').append(x*16f/9f).append(',').append(y).append(',').append(confidence).append(']');
        }
        data.append(']');
        if(takingPhoto&&f.portrait!=null&&f.timeNs-lastPortrait>=83000000L){
            lastPortrait=f.timeNs;data.append(",pic:'").append(portrait(f.portrait)).append("'");
        }
        input(data.append('}').toString());
    }
    @Override protected void onPause(){
        if(!asking){
            input("{status:'inactive'}");stopCapture();
            if(scene!=null)scene.onPause();
        }
        super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();
        if(scene!=null){scene.onResume();input("{status:'available'}");}
        if(wanted)beginCapture();
    }
    @Override protected void onDestroy(){
        destroyed=true;stopCapture();
        if(camera!=null)camera.close();
        if(scene!=null){
            scene.removeJavascriptInterface("FlapHost");root.removeView(scene);scene.destroy();scene=null;hud.invalidate();
        }
        super.onDestroy();
    }
}
