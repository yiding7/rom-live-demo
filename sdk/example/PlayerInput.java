package demo.consumer;

import android.content.Context;
import dev.romlive.motion.Motion;
import dev.romlive.motion.MotionCamera;
import dev.romlive.motion.PlayerRecovery;

/** Create on the main thread. Call start after camera permission, stop on pause, close on destroy. */
public final class PlayerInput implements AutoCloseable {
    public interface Game {
        void setActive(boolean ready);
        default void resetTrajectory(Motion.Frame baseline) {}
        void hitTarget(String id, Motion.Hand hand);
        void action(Motion.Action action, Motion.Hand hand);
        void cameraError(String reason);
    }

    private final MotionCamera camera;
    private final PlayerRecovery recovery=new PlayerRecovery();
    private final Game game;

    public PlayerInput(Context context,Game game) {
        this.game=game;
        camera=MotionCamera.create(context,false,new Motion.Listener() {
            @Override public void onTracking(Motion.State state,int playerId,String reason) {
                recovery.onTracking(state,playerId);
                if(!recovery.active())game.setActive(false);
            }
            @Override public void onPlayerLost(int id) {
                recovery.onPlayerLost(id);
                game.setActive(false);
            }
            @Override public void onFrame(Motion.Frame frame) {
                PlayerRecovery.Step step=recovery.onFrame(frame);
                if(step==PlayerRecovery.Step.RESUMED || step==PlayerRecovery.Step.CONFIRMED)
                    game.resetTrajectory(frame);
                game.setActive(step==PlayerRecovery.Step.ACTIVE);
            }
            @Override public void onAction(Motion.Event e) {
                if(!recovery.allows(e))return;
                if(e.action==Motion.Action.HAND_TOUCH) game.hitTarget(e.targetId,e.hand);
                else game.action(e.action,e.hand);
            }
            @Override public void onError(String reason) {
                game.setActive(false);
                recovery.suspend();
                game.cameraError(reason);
            }
        });
        // At default mirror, x=.68 in the upright sensor view appears at .32 on screen.
        camera.setTargets(new Motion.Target("A",.68f,.38f,.075f),
                          new Motion.Target("B",.32f,.38f,.075f));
    }

    public void start() { camera.start(); }
    public void stop() { recovery.suspend(); game.setActive(false); camera.stop(); }
    public boolean confirm() { return recovery.confirm(); }
    public void reset() { recovery.reset(); game.setActive(false); camera.resetPlayer(); }
    @Override public void close() { recovery.reset(); game.setActive(false); camera.close(); }
}
