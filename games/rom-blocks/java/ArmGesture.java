package com.xeo;

/**
 * Both hands above the head arm the piece. One lowered hand rotates.
 * Both lowered hands slam. Easy rest is hands together at the chest for about two seconds.
 */
final class ArmGesture {
    static final int ROT_L=1,ROT_R=2,DROP=3,REST=4,RESUME=5;
    static final float UP_ENTER=0.80f,UP_EXIT=0.55f,DOWN_ENTER=0.10f,DOWN_EXIT=0.30f;
    static final float DOWN_CONFIRM=0.05f,WINDOW=0.20f,REARM=0.10f;
    static final float REST_HOLD=2f,RESUME_HOLD=0.6f,REST_MIN=0f,REST_MAX=0.5f,REST_REACH=0.75f;
    private static final int UP=0,MID=1,DOWN=2,UNKNOWN=3,COOL=0,READY=1,WAIT=2;
    private final Hand left=new Hand(), right=new Hand();
    private int phase=COOL,pending;
    private float upT,pendT,restT,resumeT,lastT=-1;
    private int upN,restN,resumeN;
    boolean resting;
    final int[] out=new int[4];
    int count;
    boolean armed(){return phase==READY && !resting;}
    float restProgress(){return resting?1:Math.min(1,restT/REST_HOLD);}
    float resumeProgress(){return Math.min(1,resumeT/RESUME_HOLD);}
    void clearPending(){
        phase=COOL; pending=0; upT=pendT=restT=resumeT=0; upN=restN=resumeN=0;
        left.reset(); right.reset(); lastT=-1;
    }
    void reset(){
        clearPending();
        resting=false;
    }
    int update(float leftU,float rightU,boolean leftSeen,boolean rightSeen,float wrists,float time){
        float gap=lastT<0?1f/30f:Math.max(0.001f,time-lastT);
        float dt=Math.min(0.25f,gap);
        lastT=time;
        count=0;
        if(!leftSeen || !rightSeen || gap>=0.15f){
            clearPending();
            return 0;
        }
        left.step(leftU,leftSeen,dt,gap);
        right.step(rightU,rightSeen,dt,gap);
        boolean bothUp=left.state==UP && right.state==UP;
        boolean bothDown=left.state==DOWN && right.state==DOWN;
        boolean restPose=leftSeen && rightSeen && inRest(left.u) && inRest(right.u) && wrists<=REST_REACH;
        if(!resting){
            if(restPose){
                if(restN==0 || gap>0.12f){restT=0; restN=1;}
                else{restT+=Math.min(dt,0.05f); restN++;}
                if(restN>=2 && restT>=REST_HOLD){resting=true; resumeT=0; resumeN=0; push(REST);}
            }else{restT=0; restN=0;}
        }else if(bothUp && leftSeen && rightSeen){
            if(resumeN==0 || gap>0.12f){resumeT=0; resumeN=1;}
            else{resumeT+=Math.min(dt,0.05f); resumeN++;}
            if(resumeN>=2 && resumeT>=RESUME_HOLD){
                resting=false; phase=COOL; upT=0; upN=0; push(RESUME);
            }
        }else{resumeT=0; resumeN=0;}
        if(!resting){
            if(phase==COOL){
                if(bothUp && leftSeen && rightSeen){
                    if(upN==0 || gap>0.12f){upT=0; upN=1;}
                    else{upT+=Math.min(dt,0.05f); upN++;}
                    if(upN>=2 && upT>=REARM) phase=READY;
                }else{upT=0; upN=0;}
            }else if(phase==READY){
                if(!bothUp && (left.state==DOWN || right.state==DOWN)){
                    if(bothDown){push(DROP); phase=COOL; upT=0; upN=0;}
                    else{phase=WAIT; pending=left.state==DOWN?ROT_L:ROT_R; pendT=0;}
                }
            }else{
                pendT+=dt;
                if(bothDown){push(DROP); phase=COOL; upT=0; upN=0; pending=0;}
                else if(pendT>=WINDOW){
                    boolean still=pending==ROT_L?left.state==DOWN:right.state==DOWN;
                    if(still) push(pending);
                    phase=COOL; upT=0; upN=0; pending=0;
                }
            }
        }
        return count;
    }
    private static boolean inRest(float u){return u>=REST_MIN && u<=REST_MAX;}
    private void push(int action){if(count<out.length) out[count++]=action;}
    private static final class Hand {
        float u,downT,lost;
        int state=UNKNOWN,downN;
        void reset(){u=downT=lost=0; state=UNKNOWN; downN=0;}
        void step(float target,boolean seen,float dt,float gap){
            if(!seen){
                lost+=dt; downT=0; downN=0;
                if(lost>0.8f) state=UNKNOWN;
                return;
            }
            lost=0;
            u+=0.6f*(target-u);
            int raw=raw(state,u);
            if(raw==DOWN){
                if(downN==0 || gap>0.12f){downT=0; downN=1;}
                else{downT+=Math.min(dt,0.05f); downN++;}
                if(downN>=2 && downT>=DOWN_CONFIRM) state=DOWN;
                else if(state!=DOWN) state=MID;
            }else{
                downT=0; downN=0; state=raw;
            }
        }
        private static int raw(int prev,float u){
            if(prev==UP) return u<UP_EXIT?(u<DOWN_ENTER?DOWN:MID):UP;
            if(prev==DOWN) return u>DOWN_EXIT?(u>UP_ENTER?UP:MID):DOWN;
            if(u>UP_ENTER) return UP;
            if(u<DOWN_ENTER) return DOWN;
            return MID;
        }
    }
}
