package com.xeo;

import dev.romlive.motion.Motion.Frame;
import android.graphics.Canvas;

// Compile-time declarations for the SHA-pinned Half Duel APK. Only the
// back() override is linked into the real activity, never these classes.
class Game {
    native void back();
    native void close();
    native int sound(String cue);
}
final class HalfDuelGame extends Game {
    Match match;
    long received;
    int screen;
    @Override void back(){
        if(screen==0){super.back();return;}
        screen=0;
        close();
        sound("back");
    }
    android.graphics.Bitmap art;
    native void cover(Canvas c,android.graphics.Bitmap image,float x,float y,float w,float h,float radius);
    native void drawLive(Canvas c);
    native void mirror(float x,float y,float width,float height);
    native void rect(Canvas c,float x,float y,float width,float height,float radius,int color);
    native void text(Canvas c,String s,float x,float y,float size,int color);
}
final class Match {
    enum Phase { JOIN, COUNT, LIVE, DONE }
    enum Pose { LOST, REST, OPEN, LID }
    static final class Seat {
        boolean joined;
        long first, seen, last;
        int score;
        float progress;
        Pose pose;
        native void reset();
        native void input(long ns, Pose pose, boolean raised);
    }
    Seat[] seat;
    Phase phase;
    Balloons balloons;
    Swarm swarm;
    Players players;
    float count;
    long lostAt;
    double elapsed;
    boolean paused;
    Match(int seconds, long seed) {}
    static native Match balloonMatch(long seed);
    static native Match buzzMatch(long seed);
    native void frames(Frame left, Frame right);
    native void step(long now, float dt);
    native void pause();
}
final class Players {
    static final class Body { Frame frame; float width; Body(Frame f, float confidence, int shirt) {} }
    static final class Slot {
        Body anchor, current, last;
        native void clear();
    }
    Slot[] seats;
    native void sample(Body[] people, long ns, Match match);
}
final class Gestures {
    static native Match.Pose read(Frame f);
    static native boolean join(Frame f);
}
final class Balloons {
    static final class Pump {
        int pressure;
        native boolean ready();
        native void calibrate(Frame f);
        native void resetPose();
        native void discard();
    }
    Pump[] pumps;
    static native boolean visible(Frame f);
}
final class Swarm {
    boolean tooClose;
    static native boolean visible(Frame f);
    static native boolean apart(Frame a, Frame b);
    native void clear();
    native void locate(Frame a, Frame b);
}
