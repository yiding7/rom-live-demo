package com.xeo;

/** On-beat score exists only for the beat style. Other styles stay at zero. */
final class BeatMark {
    static final float WINDOW=0.14f,MOVE_LATE=0.10f,TURN_LATE=0.28f,DROP_LATE=0.22f;
    static final int MOVE=5,TURN=15,DROP=50;
    final String style;
    int combo,recent,lastId=Integer.MIN_VALUE;
    private float lastAct=-99;
    BeatMark(String style){this.style=style;}
    void reset(){combo=recent=0; lastId=Integer.MIN_VALUE; lastAct=-99;}
    int award(String action,float time,float bpm,float latency){
        recent=0;
        if(!"beat".equals(style) || bpm<=0) return 0;
        float beat=60f/bpm;
        if(lastAct>=-1 && time-lastAct>6*beat) combo=0;
        float heard=time-latency;
        float phase=heard/beat;
        int id=Math.round(phase);
        float delta=(phase-id)*beat;
        boolean on=Math.abs(delta)<=WINDOW;
        if(!on){
            if(!"move".equals(action)) combo=0;
            return 0;
        }
        if(id==lastId) return 0;
        lastId=id;
        lastAct=time;
        combo++;
        float mult=1f+0.25f*Math.min(combo,8);
        int base="move".equals(action)?MOVE:"rotate".equals(action)?TURN:DROP;
        recent=Math.round(base*mult);
        return recent;
    }
    static float latency(String action){
        return "move".equals(action)?MOVE_LATE:"rotate".equals(action)?TURN_LATE:DROP_LATE;
    }
    static float bpm(int level){
        float k=Math.min(1,(level-1)/15f);
        return 116f+(152f-116f)*k;
    }
}
