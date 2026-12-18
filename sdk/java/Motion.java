package dev.romlive.motion;

/** Public, Android-independent callback types. Times are monotonic nanoseconds. */
public final class Motion {
    private Motion() {}
    public enum State { SEARCH, CANDIDATE, CALIBRATING, READY, HOLD }
    public enum Action { HAND_RAISE, HAND_TOUCH, SQUAT, MOVE_LEFT, MOVE_RIGHT, MOUTH_OPEN, MOUTH_CLOSE, JUMP, BOWL_RELEASE, SHOT_RELEASE }
    public enum Hand { NONE, LEFT, RIGHT }
    /** Optional single-player image accompanying a READY frame. */
    public enum PlayerView { OFF, HEAD, UPPER_BODY }
    /** Optional framing aid, independent of READY poses. The borrowed pixels include bystanders.
     * Draw on the main thread during the callback only. Never store or transmit the scene. */
    public interface FramingPreview {
        boolean needed();
        /** Upright, unmirrored ARGB, without model padding. Cleared on return. */
        void onPreview(int[] argb,int width,int height,long timeNs);
    }
    public interface Listener {
        default void onTracking(State state,int playerId,String reason) {}
        /** A lock timed out. Never emitted for stop, reset or a transient HOLD. */
        default void onPlayerLost(int playerId) {}
        default void onFrame(Frame frame) {}
        default void onFace(Face face) {}
        void onAction(Event event);
        default void onError(String reason) {}
    }

    /** Features are opt-in. The original create overload retains 0.1 wrist semantics. */
    public static final class Options {
        public final boolean face,handArea,sports,portrait;
        public final PlayerView playerView;
        public Options(boolean face,boolean handArea,boolean sports){
            this(face,handArea,sports,false);
        }
        public Options(boolean face,boolean handArea,boolean sports,boolean portrait){
            this(face,handArea,sports,portrait?PlayerView.HEAD:PlayerView.OFF);
        }
        public Options(boolean face,boolean handArea,boolean sports,PlayerView playerView){
            this.playerView=java.util.Objects.requireNonNull(playerView);
            this.portrait=playerView==PlayerView.HEAD;
            this.face=face;this.handArea=handArea;this.sports=sports;
        }
    }
    public static final class Face {
        public final int playerId;
        public final long timeNs;
        public final float mouthOpenness,headYaw,headPitch,headRoll,score;
        public final boolean assisted;
        public Face(int id,long t,float mouth,float yaw,float pitch,float roll,float score,boolean assisted){
            playerId=id;timeNs=t;mouthOpenness=mouth;headYaw=yaw;headPitch=pitch;
            headRoll=roll;this.score=score;this.assisted=assisted;
        }
    }

    /** Upright unmirrored coordinates, radius in fractions of image height. */
    public static final class Target {
        public final String id;
        public final float x,y,radius;
        public Target(String id,float x,float y,float radius) {
            if(id==null || id.isEmpty() || !(x>=0 && x<=1 && y>=0 && y<=1 && radius>0 && radius<=1))
                throw new IllegalArgumentException("Invalid touch target");
            this.id=id; this.x=x; this.y=y; this.radius=radius;
        }
    }

    /** One pulse per activation. Confidence is the weakest contributing joint score. */
    public static final class Event {
        public final Action action;
        public final Hand hand;
        public final String targetId;
        public final int playerId;
        public final long timeNs;
        public final float confidence;
        /** For releases only. Coordinates are camera-relative. Direction is positive to player's right. */
        public final float x,y,direction,strength;
        public Event(Action action,Hand hand,String targetId,int playerId,long timeNs,float confidence) {
            this(action,hand,targetId,playerId,timeNs,confidence,Float.NaN,Float.NaN,Float.NaN,Float.NaN);
        }
        public Event(Action action,Hand hand,String targetId,int playerId,long timeNs,float confidence,
                     float x,float y,float direction,float strength) {
            this.x=x;this.y=y;this.direction=direction;this.strength=strength;
            this.action=action; this.hand=hand; this.targetId=targetId;
            this.playerId=playerId; this.timeNs=timeNs; this.confidence=confidence;
        }
    }

    // Keep the original copy contract even for games with inlined 0.3.0 dimensions.
    private static void copyStandard(int[] pixels,int[] dst,int w,int h){
        if(pixels.length==w*h)System.arraycopy(pixels,0,dst,0,w*h);
        else for(int j=0,k=0;j<h;j++)for(int i=0;i<w;i++)
            dst[k++]=pixels[(2*j+1)*2*w+2*i+1];
    }

    /** Upright unmirrored head crop. Its containing Frame supplies the ID and timestamp. */
    public static final class Portrait {
        public static final int SIZE=64;
        public final float x,y;
        public final int pixelWidth,pixelHeight;
        private final int[] pixels;
        /** Takes ownership of standard or double-resolution ARGB pixels. */
        public Portrait(float x,float y,int[] argb){
            int scale=argb.length==SIZE*SIZE?1:2;
            pixelWidth=SIZE*scale;
            pixelHeight=SIZE*scale;
            if(argb.length!=pixelWidth*pixelHeight)throw new IllegalArgumentException("Portrait size");
            this.x=x;this.y=y;pixels=argb;
        }
        public void copyArgb(int[] dst){copyStandard(pixels,dst,SIZE,SIZE);}
        /** Copies pixelWidth * pixelHeight pixels without downsampling. */
        public void copyDetailArgb(int[] dst){System.arraycopy(pixels,0,dst,0,pixels.length);}
    }

    /** Upright unmirrored shoulder/hip-anchored view. The center is normalized to the active image. */
    public static final class UpperBody {
        public static final int WIDTH=192,HEIGHT=144;
        public final float x,y;
        public final int pixelWidth,pixelHeight;
        private final int[] pixels;
        /** Takes ownership of standard or double-resolution ARGB pixels. */
        public UpperBody(float x,float y,int[] argb){
            int scale=argb.length==WIDTH*HEIGHT?1:2;
            pixelWidth=WIDTH*scale;
            pixelHeight=HEIGHT*scale;
            if(argb.length!=pixelWidth*pixelHeight)throw new IllegalArgumentException("Upper body size");
            this.x=x;this.y=y;pixels=argb;
        }
        public void copyArgb(int[] dst){copyStandard(pixels,dst,WIDTH,HEIGHT);}
        /** Copies pixelWidth * pixelHeight pixels without downsampling. */
        public void copyDetailArgb(int[] dst){System.arraycopy(pixels,0,dst,0,pixels.length);}
    }

    /** Immutable COCO-17 snapshot. Hidden joints have NaN coordinates and zero confidence. */
    public static final class Frame {
        public final int playerId;
        public final long timeNs;
        public final float headTurn, eyeTiltDegrees;
        /** Body offset in shoulder widths and hip drop in torso lengths, relative to READY. */
        public final float lateral,drop;
        /** Null unless requested and this frame has a reliable crop. */
        public final Portrait portrait;
        /** Only available with PlayerView.UPPER_BODY. Never contains a prior frame. */
        public final UpperBody upperBody;
        private final float[] xyz=new float[51];

        public Frame(int id,long time,int rows,float[] filtered) {
            this(id,time,rows,filtered,Float.NaN,Float.NaN);
        }
        public Frame(int id,long time,int rows,float[] filtered,float lateral,float drop) {
            this(id,time,rows,filtered,lateral,drop,null);
        }
        public Frame(int id,long time,int rows,float[] filtered,float lateral,float drop,Portrait portrait) {
            this(id,time,rows,filtered,lateral,drop,portrait,null);
        }
        public Frame(int id,long time,int rows,float[] filtered,float lateral,float drop,Portrait portrait,UpperBody upperBody) {
            this.upperBody=upperBody;
            this.portrait=portrait;
            this.lateral=lateral;this.drop=drop;
            playerId=id;
            timeNs=time;
            for(int i=0;i<51;i+=3) {
                float score=filtered[i+7];
                xyz[i]=score>0?filtered[i+5]/640:Float.NaN;
                xyz[i+1]=score>0?(filtered[i+6]-(640-rows)/2)/rows:Float.NaN;
                xyz[i+2]=score;
            }
            float dx=filtered[8]-filtered[11], dy=filtered[9]-filtered[12];
            float span2=dx*dx+dy*dy;
            boolean eyes=score(1)>=.5f && score(2)>=.5f && dx>0 && span2>=64;
            eyeTiltDegrees=eyes?(float)Math.toDegrees(Math.atan2(dy,dx)):Float.NaN;
            float nx=filtered[5]-(filtered[8]+filtered[11])*.5f;
            float ny=filtered[6]-(filtered[9]+filtered[12])*.5f;
            // Approximate lateral turn, positive towards the player's own left. Not yaw in degrees.
            headTurn=eyes && score(0)>=.5f?Math.max(-1,Math.min(1,2*(nx*dx+ny*dy)/span2)):Float.NaN;
        }
        public float x(int joint) { return xyz[3*joint]; }
        public float y(int joint) { return xyz[3*joint+1]; }
        public float score(int joint) { return xyz[3*joint+2]; }
    }
}
