package demo.consumer;

import android.content.Context;
import dev.romlive.motion.Motion;
import dev.romlive.motion.MotionCamera;

/** Create on the main thread. Call start after camera permission, stop on pause, close on destroy. */
public final class PlayerInput implements AutoCloseable {
    public interface Game {
        void setActive(boolean ready);
        void hitTarget(String id, Motion.Hand hand);
        void action(Motion.Action action, Motion.Hand hand);
        void cameraError(String reason);
    }

    private final MotionCamera camera;

    public PlayerInput(Context context,Game game) {
        camera=MotionCamera.create(context,true,new Motion.Listener() {
            @Override public void onTracking(Motion.State state,int playerId,String reason) {
                game.setActive(state==Motion.State.READY);
            }
            @Override public void onAction(Motion.Event e) {
                if(e.action==Motion.Action.HAND_TOUCH) game.hitTarget(e.targetId,e.hand);
                else game.action(e.action,e.hand);
            }
            @Override public void onError(String reason) {
                game.setActive(false);
                game.cameraError(reason);
            }
        });
        // At default mirror, x=.68 in the upright sensor view appears at .32 on screen.
        camera.setTargets(new Motion.Target("A",.68f,.38f,.075f),
                          new Motion.Target("B",.32f,.38f,.075f));
    }

    public void start() { camera.start(); }
    public void stop() { camera.stop(); }
    public void reset() { camera.resetPlayer(); }
    @Override public void close() { camera.close(); }
}
