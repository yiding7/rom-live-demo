package com.xeo;

import java.util.ArrayList;
import java.util.List;
import dev.romlive.motion.Motion;

final class River {
    static final float LIMIT = 45;
    static final float SPACING = .30f;
    final List<Fish> fish = new ArrayList<>();
    float time;
    int lane, saved, bonus;
    boolean open, joined, valid;
    private long raised = -1, last = -1;

    static final class Fish {
        final int lane, index, count;
        final float arrival;
        boolean passed, judged;
        Fish(int lane, int index, int count, float arrival) {
            this.lane = lane;
            this.index = index;
            this.count = count;
            this.arrival = arrival;
        }
    }

    River() {
        int[] route = {0,-1,1,0,1,-1,0,-1,1,0,-1,0,1,-1,0};
        float arrival = 3.6f;
        for (int group = 0; group < route.length; group++) {
            int count = 3 + group % 3;
            for (int i = 0; i < count; i++) {
                fish.add(new Fish(route[group], i, count, arrival + SPACING * i));
            }
            arrival += 3.45f - .105f * group;
        }
    }

    void interrupt() {
        raised = last = -1;
        valid = open = false;
        lane = 0;
    }

    float progress() {
        return raised < 0 ? 0 : Math.min(1, (last - raised) / 1e9f);
    }

    // SDK drop uses hips and ankles. A stale drop can remain finite if an ankle is lost.
    static float depth(Motion.Frame f) {
        return visible(f, 11) && visible(f, 12) && visible(f, 15) && visible(f, 16)
            ? f.drop : Float.NaN;
    }

    private static boolean visible(Motion.Frame f, int joint) {
        return f.score(joint) >= .5f && Float.isFinite(f.y(joint));
    }

    void pose(long now, boolean handUp, float lateral, float depth) {
        if (now <= last || now - last >= 150_000_000L) interrupt();
        last = now;
        if (!joined) {
            if (!handUp) raised = -1;
            else if (raised < 0) raised = now;
            joined = progress() >= 1;
            if (!joined) return;
        }
        valid = Float.isFinite(lateral) && Float.isFinite(depth);
        if (!valid) {
            open = false;
            return;
        }
        // Separate entry and release thresholds keep the gate stable near a boundary.
        if (lateral >= .52f) lane = 1;
        else if (lateral <= -.52f) lane = -1;
        else if (lane * lateral < .29f) lane = 0;
        open = depth >= (open ? .11f : .20f);
    }

    int score() { return saved + bonus; }

    void advance(float seconds) {
        if (!joined || !valid || time >= LIMIT || seconds <= 0) return;
        time = Math.min(LIMIT, time + seconds);
        for (int i = 0; i < fish.size(); i++) {
            Fish f = fish.get(i);
            if (f.arrival > time) break;
            if (f.judged) continue;
            f.judged = true;
            f.passed = open && lane == f.lane;
            if (!f.passed) continue;
            saved++;
            if (f.index == f.count - 1) {
                boolean complete = true;
                for (int j = i - f.index; j < i; j++) complete &= fish.get(j).passed;
                if (complete) bonus += 2;
            }
        }
    }
}
