package com.xeo;

import android.app.Activity;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import java.io.*;

/** One 1440x810 logical surface. Input and painting use the same letterbox transform. */
public abstract class Shell extends Activity {
    static final int WHITE=-1, DARK=0xff151339, ACCENT=0xffd8c8ff;
    static final int LEFT=21, RIGHT=22, UP=19, DOWN=20, OK=23, MENU=82;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final RectF box=new RectF();
    final Path clip=new Path();
    private final Path[] mark=new Path[5];
    private final Path temp=new Path();
    private final Matrix spin=new Matrix();
    private GameAudio cues;
    private Typeface title,normal;
    FrameLayout root;
    View hud;
    long now,started,prev;
    float dt;
    boolean active,ready,silent;
    EyeUsb eye;
    private int hat,repeat;
    private long repeatAt;
    private float downX,downY,zoom=1,ox,oy;
    private boolean brandPlayed;


    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        eye=new EyeUsb(getApplicationContext());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        title=font("Outfit",800);
        normal=font("Geist",650);
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("mark")))) {
            for(int i=0;i<5;i++) mark[i]=Mark.path(r.readLine());
        } catch(IOException e) { throw new IllegalStateException(e); }
        cues=new GameAudio(getAssets(),extraSounds(),getPackageName());
        silent=getPreferences(0).getBoolean("mute",false);
        hud=new View(this) {
            @Override public void onDraw(Canvas c) {
                zoom=Math.min(getWidth()/1440f,getHeight()/810f);
                ox=(getWidth()-1440*zoom)/2; oy=(getHeight()-810*zoom)/2;
                c.save(); c.translate(ox,oy); c.scale(zoom,zoom);
                frame(c);
                c.restore();
                if(active) postInvalidateOnAnimation();
            }
        };
        root.addView(hud,-1,-1);
        setContentView(root);
        setup();
    }
    private Typeface font(String name,int weight) {
        return new Typeface.Builder(getAssets(),name+"-VariableFont_wght.ttf")
                .setFontVariationSettings("'wght' "+weight).setWeight(weight).build();
    }
    Bitmap bitmap(String file) {
        try(InputStream in=getAssets().open(file)) {return BitmapFactory.decodeStream(in);}
        catch(IOException e) {throw new IllegalStateException(e);}
    }
    String extraSounds(){return "";}
    void mute(boolean value){silent=value;if(silent)cues.mixer.fadeEffects();}
    int startLobbyMusic(){return cues.mixer.play("lobby",CueMixer.LOBBY_LEVEL,1,true);}
    int sound(String name) {return cue(name,.74f,1,false);}
    int cue(String name,float volume,float pitch,boolean loop){
        if(silent)return 0;
        int stream=cues.mixer.play(name,volume,pitch,loop);
        if(stream>0 && !extraSounds().isEmpty())android.util.Log.i("XeoAudio","playing "+name);
        if(stream==0)android.util.Log.w("XeoAudio","Playback unavailable: "+name);
        return stream;
    }
    void volume(int stream,float gain){if(stream!=0)cues.mixer.volume(stream,gain);}
    void stopSound(int id) { if(id!=0) cues.mixer.stop(id); }
    void setup() {}
    void enter() {}
    abstract void paint(Canvas c);
    // Optional common UI for games that own their entire paint/key/tap implementation.
    void afterPaint(Canvas c){}
    void eyeFrame(){}
    boolean consumeKey(int k){return false;}
    boolean consumeTap(float x,float y){return false;}
    abstract void key(int k);
    abstract void tap(float x,float y);
    void swipe(int k){key(k);}
    void hover(float x,float y) {}
    void back() { sound("back"); finish(); }
    static final int SETTLED_MS=1900, HOLD_MS=1250, FADE_OUT_MS=210, FADE_IN_MS=240;
    static final int INTRO_MS=SETTLED_MS+HOLD_MS+FADE_OUT_MS;
    private void frame(Canvas c) {
        now=SystemClock.elapsedRealtime();
        if(started==0)started=now; // Count visible frames from the first draw, regardless of setup time.
        dt=Math.min(.06f,(now-prev)/1000f); prev=now;
        long t=now-started;
        if(!ready) {
            if(!brandPlayed && t>=250 && t<INTRO_MS){sound("brand"); brandPlayed=true;}
            if(t<INTRO_MS) { intro(c,t); return; }
            ready=true; enter();
        }
        if(repeat!=0 && now>repeatAt) {key(repeat); repeatAt=now+175;}
        int saved=c.save();
        paint(c);
        c.restoreToCount(saved);
        afterPaint(c);
        if(active)eyeFrame();
        if(t<INTRO_MS+FADE_IN_MS) c.drawColor((int)((INTRO_MS+FADE_IN_MS-t)*255/FADE_IN_MS)<<24);
    }
    static float clamp(float a){return Math.max(0,Math.min(1,a));}
    static float ease(float a){a=clamp(a);return a*a*(3-2*a);}
    void logo(Canvas c,float x,float y,float w,float angle,int color) {
        c.save(); c.translate(x,y); c.scale(w/136,w/136); c.translate(-22,-68.5f);
        spin.setRotate(angle,43.85f,90.35f);
        mark[0].transform(spin,temp);
        temp.addPath(mark[1]); temp.setFillType(Path.FillType.EVEN_ODD);
        p.setColor(color); c.drawPath(temp,p);
        for(int i=2;i<5;i++){mark[i].setFillType(Path.FillType.EVEN_ODD); c.drawPath(mark[i],p);}
        c.restore();
    }
    void intro(Canvas c,long t) {
        c.drawColor(Color.BLACK);
        float phase=ease((t-450)/1200f);
        float v=clamp((t-(SETTLED_MS-250))/250f);
        float wave=1-(1-v)*(1-v);
        float angle=720*phase+5*(float)Math.sin(2*Math.PI*v)*(1-v);
        float fade=1-ease((t-SETTLED_MS-HOLD_MS)/(float)FADE_OUT_MS);
        float a=ease((t-120)/310f)*fade;
        // Let the burst coast while the mark stays completely still.
        float hold=clamp((t-SETTLED_MS)/(float)HOLD_MS);
        float drift=hold*(2-hold);
        for(int i=0;i<92;i++) {
            double r=i*2.39996+phase*2.4+.04*drift;
            float dist=130+(i*43%400)*(1-.86f*ease(t/700f))+wave*(i*9%535)+drift*(14+i%31);
            float x=566+(float)Math.cos(r)*dist,y=405+(float)Math.sin(r)*dist;
            float clearance=Math.max(Math.abs(x-720)-240,Math.abs(y-405)-88);
            if(clearance<=0)continue;
            p.setColor(i%3==0?0xff65edff:i%3==1?0xffa578ff:0xffff7db9);
            float glow=180*(1-v)+v*(85+i%4*12)*(1-.62f*drift);
            p.setAlpha((int)(glow*ease(t/300f)*ease(clearance/18)*fade));
            c.drawCircle(x,y,(1+i%3)*(1-.23f*v),p);
            p.setStrokeWidth(2);
            float tail=phase*(1-phase)*65;
            c.drawLine(x,y,x+tail*(float)Math.sin(r),y-tail*(float)Math.cos(r),p);
        }
        if(v>0 && v<1) ring(c,566,405,70+wave*540,4,((int)(120*(1-v))<<24)|0x956cff);
        logo(c,493,332,454,angle,((int)(255*a)<<24)|0xffffff);
    }
    void rect(Canvas c,float x,float y,float w,float h,float r,int col) {
        p.setColor(col);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
    }
    void dot(Canvas c,float x,float y,float r,int col){p.setColor(col);c.drawCircle(x,y,r,p);}
    void ring(Canvas c,float x,float y,float r,float width,int col) {
        p.setColor(col); p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
        c.drawCircle(x,y,r,p);p.setStyle(Paint.Style.FILL);
    }
    void text(Canvas c,String s,float x,float y,float size,int color) {
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(size>=28?title:normal);
        p.setTextSize(size); p.setColor(color);
        c.drawText(s,x,y-(p.ascent()+p.descent())*.5f,p);
    }
    void pill(Canvas c,String s,float x,float y,float w,boolean on) {
        rect(c,x-w/2,y-30,w,60,17,on?WHITE:0xd522173d);
        text(c,s,x,y,23,on?0xff5526a3:WHITE);
    }
    void cover(Canvas c,Bitmap image,float x,float y,float w,float h,float radius) {
        c.save();
        box.set(x-w/2,y-h/2,x+w/2,y+h/2);
        clip.reset(); clip.addRoundRect(box,radius,radius,Path.Direction.CW); c.clipPath(clip);
        float s=Math.max(w/image.getWidth(),h/image.getHeight()),a=s*image.getWidth()/2,b=s*image.getHeight()/2;
        box.set(x-a,y-b,x+a,y+b);
        p.setColor(WHITE); c.drawBitmap(image,null,box,p); c.restore();
    }
    void arrow(Canvas c,float x,float y,float degrees,int color) {
        c.save(); c.rotate(degrees,x,y); p.setColor(color);p.setStrokeWidth(4);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x-5,y-10,x+5,y,p);c.drawLine(x+5,y,x-5,y+10,p);
        p.setStrokeCap(Paint.Cap.BUTT);c.restore();
    }
    private void fullscreen(){
        getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    @Override public void onWindowFocusChanged(boolean b){super.onWindowFocusChanged(b);if(b) fullscreen();}
    @Override protected void onResume(){super.onResume();fullscreen();active=true;eye.resume();cues.resume();hud.invalidate();}
    @Override protected void onPause(){active=false;eye.pause();repeat=hat=0;cues.pause();super.onPause();}
    @Override protected void onDestroy(){eye.destroy();cues.close();super.onDestroy();}
    @Override public void onBackPressed(){back();}
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k=e.getKeyCode();
        switch(k) {
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_SPACE: k=OK; break;
            case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_BUTTON_Y: k=MENU; break;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE: k=4; break;
            case LEFT:case RIGHT:case UP:case DOWN:case OK:case MENU:case 4:break;
            default:return super.dispatchKeyEvent(e);
        }
        if(e.getAction()==KeyEvent.ACTION_DOWN && e.getRepeatCount()==0) {
            if(k==4) back(); else if(ready) {
                if(k>=UP && k<=RIGHT){repeat=k; repeatAt=now+410;}
                if(!consumeKey(k))key(k);
            }
        } else if(e.getAction()==KeyEvent.ACTION_UP && k==repeat) repeat=0;
        return true;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if(!ready)return true;
        if(e.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            float x=e.getAxisValue(MotionEvent.AXIS_HAT_X), y=e.getAxisValue(MotionEvent.AXIS_HAT_Y);
            int k=x>.5?RIGHT:x<-.5?LEFT:y>.5?DOWN:y<-.5?UP:0;
            if(k!=hat) {hat=repeat=k;repeatAt=now+410;if(k!=0) key(k);}
        } else if(e.getActionMasked()==MotionEvent.ACTION_SCROLL) key(e.getAxisValue(MotionEvent.AXIS_VSCROLL)>0?LEFT:RIGHT);
        else if(e.getActionMasked()==MotionEvent.ACTION_HOVER_MOVE) hover((e.getX()-ox)/zoom,(e.getY()-oy)/zoom);
        return true;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if(!ready)return true;
        float x=(e.getX()-ox)/zoom,y=(e.getY()-oy)/zoom;
        if(e.getActionMasked()==0){downX=x;downY=y;}
        if(e.getActionMasked()==1) {
            float dx=x-downX,dy=y-downY;
            if(Math.max(Math.abs(dx),Math.abs(dy))>56)
                swipe(Math.abs(dx)>Math.abs(dy)?(dx<0?RIGHT:LEFT):(dy<0?DOWN:UP));
            else if(!consumeTap(x,y))tap(x,y);
        }
        return true;
    }
}
