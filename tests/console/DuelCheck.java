package com.xeo;

import dev.romlive.motion.Motion;
import static com.xeo.Match.Phase.*;

/** Synthetic 20 Hz camera stream. All game code comes from the installed APK. */
public final class DuelCheck {
    static long now = 1_000_000_000L;
    static Match m;
    static int inward;
    static boolean hideHips, crop;

    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label + " @" + now + " phase=" + m.phase +
                " joined=" + m.seat[0].joined + "," + m.seat[1].joined);
    }

    static Players.Body body(int i, boolean raised) {
        float[] raw = new float[56];
        for (int j = 0; j < 17; j++) {
            raw[5 + j*3] = (i == 0 ? 480 - inward : 160 + inward) + (j % 2 == 0 ? -32 : 32);
            raw[6 + j*3] = j < 5 ? 130 : j < 7 ? 220 : j == 10 && raised ? 145 : j < 11 ? 330 : 395;
            raw[7 + j*3] = crop && (j<5 || j>12) ? 0 : hideHips && i == 0 && (j == 11 || j == 12) ? 0 : 1;
        }
        return new Players.Body(new Motion.Frame(i, now, 640, raw), .95f, 0x445566);
    }

    static void feed(int ticks, int missing, int raised) {
        while (ticks-- > 0) {
            now += 50_000_000L;
            Players.Body a = missing == 0 ? null : body(0, raised == 0);
            Players.Body b = missing == 1 ? null : body(1, raised == 1);
            m.players.sample(ticks % 2 == 0 ? new Players.Body[]{a,b} : new Players.Body[]{b,a}, now, m);
            DuelRecovery.step(m, now, .05f);
        }
    }

    static boolean ready(int i) {
        return m.seat[i].joined && (m.balloons == null || m.balloons.pumps[i].ready());
    }

    static void run(Match match, String name) {
        m = match;
        // At 10 Hz with 80 ms inference latency, the render clock can lead the
        // previous capture by 180 ms despite a continuous stream.
        for (int i = 0; i < 6; i++) {
            now += 100_000_000L;
            DuelRecovery.step(m, now + 80_000_000L, .1f);
            m.players.sample(new Players.Body[]{body(0, true), body(1, false)}, now, m);
        }
        now += 50_000_000L;
        feed(18, 1, 0);
        check(ready(0) && !ready(1), "independent join and calibration");
        Players.Body first = m.players.seats[0].anchor;
        feed(28, -1, 1);
        check(m.phase == COUNT && first != null && m.players.seats[0].anchor == first, "lock");
        float count = m.count;
        feed(8, 0, -1);
        check(m.phase == COUNT && ready(0) && ready(1) && count == m.count, "count gap");
        feed(65, -1, -1);
        crop = true;
        double before = m.elapsed;
        feed(50, -1, -1);
        check(m.phase == LIVE && m.elapsed > before + 2, "missing head and legs still playable");
        crop = false;
        for (int i = 0; i < 2; i++) {
            int other = 1 - i;
            check(m.phase == LIVE, "live");
            Players.Body anchor = m.players.seats[other].anchor;
            double time = m.elapsed;
            m.seat[other].score = 7;
            if (m.balloons != null) m.balloons.pumps[other].pressure = 4;
            feed(10, i, -1);
            check(m.phase == LIVE && ready(i) && ready(other) && m.elapsed == time, "short gap");
            feed(1, -1, -1);
            check(m.elapsed == time && m.seat[other].score == 7, "first recovery frame");
            feed(2, -1, -1);
            check(m.elapsed > time, "automatic resume");
            time = m.elapsed;
            feed(30, i, -1);
            check(m.phase == LIVE && ready(i) && ready(other), "warning before pause");
            check(DuelRecovery.cue(m, i).contains("Center") && DuelRecovery.cue(m, other).equals("Ready"), "side cue");
            feed(12, i, -1);
            check(m.phase == JOIN && !ready(i) && ready(other), "only missing side expires");
            check(m.players.seats[i].anchor == null && m.players.seats[other].anchor == anchor, "identity");
            if (m.balloons != null) check(!m.balloons.pumps[i].ready() &&
                    m.balloons.pumps[other].pressure == 4, "pump state");
            feed(24, -1, -1);
            check(!ready(i) && ready(other) && m.elapsed == time, "no silent substitution");
            feed(28, -1, i);
            check(m.phase == COUNT && ready(i) && ready(other) &&
                    m.players.seats[other].anchor == anchor && m.seat[other].score == 7, "rejoin");
            feed(65, -1, -1);
        }
        DuelRecovery.stale(m);
        DuelRecovery.step(m, now += 400_000_000L, .1f);
        check(m.phase == LIVE && ready(0) && ready(1), "late callback");
        feed(3, -1, -1);
        check(m.phase == LIVE && ready(0) && ready(1), "camera resumed");
        if (m.swarm != null) {
            inward = 40;
            feed(2, -1, -1);
            inward = 80;
            feed(4, -1, -1);
            check(m.swarm.tooClose && m.phase == LIVE, "brief proximity");
            feed(40, -1, -1);
            check(m.phase == JOIN && ready(0) && ready(1), "stand apart without rejoining");
            inward = 40;
            feed(2, -1, -1);
            inward = 0;
        }
        if (m.balloons != null) {
            hideHips = true;
            feed(42, -1, -1);
            check(m.phase == JOIN && ready(0) && ready(1), "partial pose preserves calibration");
            hideHips = false;
        }
        feed(25, -1, -1);
        check(m.phase == LIVE && ready(0) && ready(1), "position restored");
        m.pause();
        check(m.phase == JOIN && !ready(0) && !ready(1), "manual pause");
        feed(25, -1, 0);
        feed(90, -1, 1);
        check(m.phase == LIVE, "restart");
        DuelRecovery.step(m, now += 2_050_000_000L, .2f);
        check(m.phase == JOIN && !ready(0) && !ready(1), "both gone");
        System.out.println("PASS Half Duel " + name);
    }

    public static void main(String[] args) {
        run(new Match(60, 42L), "catch");
        run(Match.balloonMatch(42L), "balloons");
        run(Match.buzzMatch(42L), "buzz");
    }
}
