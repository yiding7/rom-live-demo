package com.xeo;

import dev.romlive.motion.MotionCamera;

// Compile-time declarations for the pinned Ink submission. GameDex imports
// only back(), keeping the original fields and all lifecycle methods.
class Game {
    int screen;
    native void back();
    native int sound(String name);
}
class Lobby { int step; }
class Match { int phase; Lobby lobby; }
class SuperMeInkGame extends Game {
    Match m;
    MotionCamera camera;
    native void begin();

    @Override void back(){
        // Ink's first menu is itself camera-driven. Keep the stream open
        // while returning from a second choice, tutorial, round or ranking.
        if(screen==1 && camera!=null && (m.phase!=0 || m.lobby.step!=0)){
            begin();
            camera.resetPlayer();
            sound("back");
            return;
        }
        super.back();
    }
}
