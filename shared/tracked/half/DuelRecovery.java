package com.xeo;

import dev.romlive.motion.Motion.Frame;
import android.graphics.Canvas;
import android.os.SystemClock;
import static com.xeo.Match.Phase.*;
import static com.xeo.Match.Pose.*;

/** Main-thread adapter. State belongs to the original Match and its two seats. */
final class DuelRecovery {
    private static final long FRAME_GAP = 320_000_000L;
    private static final long SEEDED = -2; // lostAt == -1 means continuous frames
    private static final long TIMEOUT = PositionGuide.PAUSE_MS * 1_000_000L;

    // A late camera callback or a brief loss must never act like a manual pause.
    static void stale(Match m) {
        hold(m, Math.max(m.seat[0].seen, m.seat[1].seen));
    }

    private static void hold(Match m, long now) {
        if (m.phase == DONE || m.lostAt >= 0) return;
        m.lostAt = Math.max(0, now);
        if (m.swarm != null) m.swarm.clear();
        if (m.balloons != null) for (Balloons.Pump pump : m.balloons.pumps) pump.discard();
        for (Match.Seat s : m.seat) s.pose = LOST;
    }

    private static void expire(Match m, int i, long now) {
        Match.Seat s = m.seat[i];
        if (!s.joined || now - s.seen < TIMEOUT) return;
        stale(m);
        s.reset();
        m.players.seats[i].clear();
        if (m.balloons != null) m.balloons.pumps[i].resetPose();
        if (m.phase != JOIN) m.paused = true;
        m.phase = JOIN;
        m.count = 3;
    }

    private static Match.Pose pose(Match m, Frame f) {
        if (m.swarm != null) return Swarm.visible(f) ? REST : LOST;
        if (m.balloons != null && !Balloons.visible(f)) return LOST;
        return Gestures.read(f);
    }

    private static void update(Match m, int i, Frame f, Match.Pose pose, boolean apart) {
        Match.Seat s = m.seat[i];
        if (pose == LOST || (!apart && !s.joined)) {
            if (!s.joined) s.reset();
            else {
                // Still matched by the original tracker, but outside the playable region.
                if (m.players.seats[i].current != null) s.seen = f.timeNs;
                s.pose = LOST;
            }
            return;
        }
        s.input(f.timeNs, pose, Gestures.join(f));
        if (s.joined && m.balloons != null) {
            Balloons.Pump pump = m.balloons.pumps[i];
            if (!pump.ready()) pump.calibrate(f);
        }
    }

    // Called after the original two independent, appearance-locked slot selections.
    static void frames(Match m, Frame a, Frame b) {
        if (m.phase == DONE) return;
        long now = a.timeNs;
        if (now != b.timeNs || now <= Math.max(m.seat[0].seen, m.seat[1].seen)) return;
        for (int i = 0; i < 2; i++) {
            Match.Seat s = m.seat[i];
            if (s.joined && now - s.seen >= FRAME_GAP) stale(m);
            expire(m, i, now);
        }
        Match.Pose left = pose(m, a), right = pose(m, b);
        boolean both = left != LOST && right != LOST;
        boolean apart = m.swarm == null || !both || Swarm.apart(a, b);
        if (m.swarm != null) m.swarm.tooClose = !apart;
        if (both && apart && m.phase == LIVE && m.lostAt < 0) {
            // Original scoring, pump and swipe handlers only see continuous, valid pairs.
            m.lostAt = -1;
            m.frames(a, b);
            return;
        }
        if (!both || !apart) hold(m, now);
        update(m, 0, a, left, apart);
        update(m, 1, b, right, apart);
        if (!both || !apart) {
            if (m.phase != JOIN && now - m.lostAt >= TIMEOUT) {
                // Show positioning cues without revoking either lock.
                if (m.phase != JOIN) m.paused = true;
                m.phase = JOIN;
                m.count = 1;
            }
            return;
        }
        // Only seed current positions on recovery. No score and no sweep across a gap.
        m.lostAt = m.phase == LIVE ? SEEDED : -1;
        if (m.swarm != null) m.swarm.locate(a, b);
        if (m.phase == JOIN && m.seat[0].joined && m.seat[1].joined) m.phase = COUNT;
    }

    static String cue(Match m, int i) {
        Match.Seat s = m.seat[i];
        Players.Slot slot = m.players.seats[i];
        if (m.swarm != null && m.swarm.tooClose) return "Move apart";
        Players.Body body = slot.current != null ? slot.current : slot.last;
        if (s.pose == LOST) {
            if (body != null && body.width > .20f) return PositionGuide.BACK;
            if (body != null && body.width < .058f) return PositionGuide.CLOSER;
            if (slot.current != null && m.balloons != null && !Balloons.visible(slot.current.frame))
                return "Keep your hips in view";
            return "Center yourself on your side";
        }
        if (!s.joined) return "Raise your right hand for 1 s";
        if (m.balloons != null && !m.balloons.pumps[i].ready()) return "Stand tall and hold still";
        return "Ready";
    }

    // Render using the game's existing mirrored camera buffer, including during
    // calibration and recovery. No second Camera2 session or retained bitmap.
    static void draw(HalfDuelGame game, Canvas c) {
        game.drawLive(c);
        Match m = game.match;
        if (game.screen != 1 || m == null || m.phase == DONE) return;
        long now = SystemClock.elapsedRealtimeNanos();
        boolean fresh = now - game.received < FRAME_GAP;
        boolean calibrating = m.phase == COUNT && m.balloons != null &&
                (!m.balloons.pumps[0].ready() || !m.balloons.pumps[1].ready());
        boolean panel = m.phase == JOIN || calibrating;
        if (panel) {
            // Buzz Off uses a full-screen camera as its playfield. Cover it so only
            // the single split preview is visible. Other modes retain the live arena.
            if (m.swarm != null) game.cover(c, game.art, 720, 405, 1440, 810, 0);
            game.rect(c, 0, 0, 1440, 810, 0, 0xa4120e2b);
            // The solid footer also covers the original bottom-center camera inset.
            game.rect(c, 346, 104, 748, 679, 34, 0xff181238);
            game.text(c, m.paused && m.phase == JOIN ? "Game paused" : "Two players", 720, 155, 40, -1);
            game.text(c, "Stand inside your frame", 720, 199, 24, 0xffd8c8ff);
            if (fresh) {
                game.mirror(368, 228, 704, 396);
                game.rect(c, 718, 228, 4, 396, 2, 0xcaffffff);
            } else game.text(c, "Waiting for camera…", 720, 426, 28, -1);
        } else if (m.lostAt < 0 || now - m.lostAt < PositionGuide.WARN_MS * 1_000_000L) return;
        for (int i = 0; i < 2; i++) {
            Match.Seat s = m.seat[i];
            if (!panel && s.pose != LOST && (m.swarm == null || !m.swarm.tooClose)) continue;
            String hint = fresh ? cue(m, i) : "Waiting for camera…";
            float x = panel ? 544 + i * 352 : 360 + i * 720;
            int accent = "Ready".equals(hint) ? StanceFrame.READY :
                    (s.pose == LOST && m.players.seats[i].current == null ? StanceFrame.SEARCH : StanceFrame.ALIGN);
            if (panel) {
                if (fresh) StanceFrame.draw(c, x, 426, 352, 396, accent);
                game.text(c, i == 0 ? "P1" : "P2", x, 660, 25, accent);
                game.text(c, hint, x, 702, 21, -1);
                if (!s.joined && s.progress > 0) {
                    game.rect(c, x-130, 737, 260, 6, 3, 0xff433961);
                    game.rect(c, x-130, 737, 260*Math.min(1,s.progress), 6, 3, accent);
                }
            } else {
                game.rect(c, x-227, 115, 454, 76, 22, 0xf6231d43);
                game.text(c, i == 0 ? "P1" : "P2", x-184, 153, 25, accent);
                game.text(c, hint, x+26, 153, 23, -1);
            }
        }
    }

    static void step(Match m, long now, float dt) {
        if (m.phase == DONE) return;
        for (int i = 0; i < 2; i++) {
            Match.Seat s = m.seat[i];
            // Seat.input checks the 150 ms gesture gap between capture timestamps.
            // Rendering also includes inference latency, so only check stream freshness here.
            if (s.seen < 0 || now - s.seen < FRAME_GAP) continue;
            if (!s.joined) s.reset();
            else stale(m);
            expire(m, i, now);
        }
        if (m.phase == JOIN || m.lostAt != -1) return;
        if (m.phase == COUNT && m.balloons != null &&
                (!m.balloons.pumps[0].ready() || !m.balloons.pumps[1].ready())) return;
        m.step(now, dt);
    }
}
