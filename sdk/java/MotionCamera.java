package dev.romlive.motion;

import android.content.Context;
import dev.romlive.debug.CameraInput;

/** Android entry point. Call on the main thread. Host owns permission and lifecycle. */
public interface MotionCamera extends AutoCloseable {
    static MotionCamera create(Context context,boolean inverted,Motion.Listener listener) {
        return new CameraInput(context,inverted,listener);
    }
    static MotionCamera create(Context context,boolean inverted,Motion.Options options,Motion.Listener listener) {
        return new CameraInput(context,inverted,listener,options);
    }
    static MotionCamera create(Context context,boolean inverted,Motion.Options options,Motion.Listener listener,
                               Motion.FramingPreview preview) {
        return new CameraInput(context,inverted,listener,options,preview);
    }
    default boolean calibrateFace(){return false;}
    void start();
    void stop();
    void resetPlayer();
    void setTargets(Motion.Target... targets);
    long processedFrames();
    @Override void close();
}
