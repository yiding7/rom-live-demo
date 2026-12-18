package com.xeo;

import android.graphics.*;
import dev.romlive.motion.Motion;

public final class FishGatesGame extends Sport {
    private static final String JOIN = "Hold your right hand at shoulder height for 1 second";
    private static final String PLAY = "Step to a gate   /   Squat to open   /   Stand to close";
    private static final int GOLD = 0xffffdc68;
    private static final int INK = 0xff07354b;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();
    private final int[] rescued = new int[2];
    private Bitmap pond, fish;
    private River river;
    private int owner;
    private long sample;
    private float celebration;

    void configure() {
        playerBadge = true;
        name = "Fish Gates";
        subtitle = "45 seconds each    /    Save the whole school for +2";
        options = new String[]{"Solo", "Two players   /   Take turns"};
        pond = bitmap("ras-pond.jpg");
        fish = bitmap("ras-fish.png");
    }

    void newGame() {
        java.util.Arrays.fill(rescued, 0);
        arena.scene = a -> a.camera(0,1,3,0,1,0,52,INK);
        resetRiver();
    }

    @Override boolean joining() { return river != null && !river.joined; }

    private void resetRiver() {
        river = new River();
        instruction = JOIN;
        owner = 0;
        celebration = 0;
    }

    @Override public void onTracking(Motion.State state, int id, String reason) {
        super.onTracking(state, id, reason);
        if (state != Motion.State.READY || owner != id) river.interrupt();
        owner = id;
    }

    @Override void onRecovery(Motion.Frame baseline, boolean confirmed) {
        river.interrupt();
        if (confirmed) {
            river.joined = true;
            instruction = PLAY;
        }
    }

    @Override public void onFrame(Motion.Frame f) {
        super.onFrame(f);
        if (!inputActive() || owner != f.playerId) {
            river.interrupt();
            return;
        }
        sample = android.os.SystemClock.elapsedRealtime();
        boolean raised = f.score(10) >= .5f && f.score(6) >= .5f && f.y(10) <= f.y(6);
        river.pose(f.timeNs, raised, f.lateral, River.depth(f));
        instruction = !river.joined ? JOIN : river.valid ? PLAY : "Step back until both feet are in view";
    }

    void inputs(Motion.Event event) {}

    void advance(float dt) {
        if (android.os.SystemClock.elapsedRealtime() - sample >= 150) {
            river.interrupt();
            instruction = "Tracking paused";
            return;
        }
        int saved = river.saved, bonus = river.bonus;
        river.advance(dt);
        if (river.saved > saved) sound(river.bonus > bonus ? "ok" : "pop");
        if (river.bonus > bonus) celebration = river.time + .9f;
        scores[player] = river.score();
        if (river.time < River.LIMIT) return;
        rescued[player] = river.saved;
        if (player + 1 < players) {
            notice("P1    " + scores[player] + " points", true);
            nextPlayer();
            resetRiver();
        } else if (players == 1) {
            results(scores[0] + " points", river.saved + " fish saved    /    " + river.bonus + " bonus points");
        } else standings();
    }

    @Override String playerStats(int i) {
        return "P" + (i+1) + "    " + scores[i] + " pts   (" + rescued[i] + " fish)";
    }

    private void swim(Canvas c, float x, float y, float height, float angle) {
        c.save();
        c.rotate(angle, x, y);
        bounds.set(x-height*.357f, y-height*.5f, x+height*.357f, y+height*.5f);
        c.drawBitmap(fish, null, bounds, brush);
        c.restore();
    }

    private void gate(Canvas c, int lane) {
        float x = 720 + lane * 355;
        boolean selected = river.lane == lane;
        boolean open = selected && river.open;
        int edge = selected ? GOLD : 0x66d8fffe;
        rect(c,x-149,120,298,460,46,selected ? 0x385effdb : 0x19103249);
        rect(c,x-149,143,5,369,3,edge);
        rect(c,x+144,143,5,369,3,edge);
        if (open) {
            for (int i = 0; i < 18; i++) {
                float phase = (river.time*1.65f + i*.37f) % 1;
                dot(c,x-102+i*12,525+phase*121,7-phase*5,0xb6c9fff6);
            }
        } else {
            rect(c,x-134,512,268,41,9,0xff63382b);
            rect(c,x-134,512,268,32,8,0xffc46a31);
            rect(c,x-134,512,268,7,4,0xffffbf6c);
        }
        for (int s : new int[]{-1,1}) {
            float post = x+s*131;
            rect(c,post-19,494,38,79,12,0xff613a30);
            rect(c,post-17,493,34,68,12,0xff99522c);
            dot(c,post,505,20,selected ? GOLD : 0xffefae63);
            dot(c,post,505,11,0xffb26938);
        }
        rect(c,x-105,572,210,51,25,selected ? GOLD : INK);
        String label = lane == 0 ? "CENTER" : lane < 0 ? "LEFT" : "RIGHT";
        text(c,selected ? (open ? "OPEN" : "SQUAT") : label,x,597,27,selected ? INK : WHITE);
    }

    private void school(Canvas c) {
        for (River.Fish f : river.fish) {
            float age = river.time - f.arrival;
            float x = 720 + f.lane*355;
            if (f.index == 0 && age < -1.75f && age > -2.55f) {
                float radius = 22 + (age+2.55f)*102;
                brush.setStyle(Paint.Style.STROKE);
                brush.setStrokeWidth(4);
                brush.setColor(0xaaffffe0);
                c.drawOval(x-radius,168-radius*.4f,x+radius,168+radius*.4f,brush);
                brush.setStyle(Paint.Style.FILL);
                brush.setColor(WHITE);
            }
            if (age < -1.92f || age > .9f) continue;
            x += (f.index % 2 == 0 ? -36 : 36);
            float wave = (float)Math.sin(age*7 + f.index);
            float y = 530 + age*225;
            float angle = wave*11;
            if (f.judged && !f.passed) {
                float turn = Math.min(1, age*3);
                angle += 180*turn;
                x += 55*(float)Math.sin(Math.PI*turn);
                y = 509-age*206;
            }
            if (f.passed) y += age*85;
            float scale = Math.min(1,Math.min((age+1.92f)*6,(.9f-age)*5));
            swim(c,x+wave*10,y,93*scale,angle);
            if (f.passed && age < .45f) text(c,"+1",x+43,518-age*124,32,GOLD);
        }
    }

    void overlay(Canvas c) {
        cover(c,pond,720,405,1440,810,0);
        for (int lane = -1; lane <= 1; lane++) gate(c,lane);
        school(c);
        if (celebration > river.time) text(c,"Full school +2",720+river.lane*355,672,33,GOLD);
        hud(c,"P" + (player+1) + "    " + river.score() + " pts",
            (int)Math.ceil(River.LIMIT-river.time) + " s",river.saved + " fish");
        if (!river.joined && inputActive()) {
            rect(c,448,637,906,92,30,INK);
            text(c,JOIN,901,670,28,WHITE);
            rect(c,651,699,500,10,5,0xff376479);
            rect(c,651,699,500*river.progress(),10,5,GOLD);
        }
    }

    @Override void paint(Canvas c) {
        if (screen != RESULT) {
            super.paint(c);
            return;
        }
        cover(c,pond,720,405,1440,810,0);
        float t = android.os.SystemClock.uptimeMillis()*.001f;
        int total = rescued[0] + (players == 2 ? rescued[1] : 0);
        for (int i = 0; i < total; i++) {
            double a = i*2.4 + t*(.22 + .03*(i%5));
            float x = 720 + (482+i%6*25)*(float)Math.cos(a);
            float y = 405 + (276+i%7*13)*(float)Math.sin(a);
            swim(c,x,y,48+i%4*7,(float)Math.toDegrees(a));
        }
        rect(c,240,204,960,403,54,0xf507354b);
        text(c,summary,720,303,62,GOLD);
        text(c,detail,720,400,30,WHITE);
        pill(c,"Play Again",535,533,306,exitChoice==0);
        pill(c,"Game Menu",905,533,306,exitChoice==1);
    }
}
