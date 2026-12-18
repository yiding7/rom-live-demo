package com.xeo;

/**
 * Single-well falling-block round. Line clears score 0/100/300/500/800 times the level.
 * Hard-drop distance adds 2 points per row. A second player is not simulated.
 */
final class RomPlay {
    static final int[] LINE={0,100,300,500,800};
    static final float START=0.9f,DECAY=0.9f,MIN_INTERVAL=0.2f;
    static final int LINES_PER_LEVEL=8,MAX_RESETS=15;
    static final float LOCK_START=1f,LOCK_MIN=0.6f,LOCK_LEVELS=12f,ENTRY=0.35f,LOCK_LIMIT=6f;
    final Field field=new Field();
    final int[] queue=new int[4];
    final Shapes.Bag bag;
    int score,lines,level=1,combo=-1,pieces,spawnId;
    boolean over;
    float elapsed,dropAnim;
    Piece cur;
    boolean dropping;
    float dropFrom,dropT;
    boolean fxSlam,fxClear;
    int fxDist,fxLines,fxScore;
    private float gravity,lockTimer,spawnTimer=0.5f,firstGround=-1;
    private int lockResets;
    private boolean grounded;
    RomPlay(int seed){
        bag=new Shapes.Bag(seed);
        for(int i=0;i<queue.length;i++) queue[i]=bag.next();
    }
    float interval(){return Math.max(MIN_INTERVAL,START*(float)Math.pow(DECAY,level-1));}
    float lockDelay(){
        float t=Math.min(1,(level-1)/LOCK_LEVELS);
        return LOCK_START+(LOCK_MIN-LOCK_START)*t;
    }
    static int linePoints(int cleared,int level,int combo){
        if(cleared<=0) return 0;
        int n=Math.min(4,cleared);
        return LINE[n]*level+(combo>0?50*combo*level:0);
    }
    void update(float dt){
        if(over) return;
        elapsed+=dt;
        if(dropping){
            dropT+=dt;
            if(dropT>=dropAnim) finishDrop();
            return;
        }
        if(cur==null){
            spawnTimer-=dt;
            if(spawnTimer<=0) spawn();
            return;
        }
        if(groundedNow()){
            if(!grounded) land();
            lockTimer+=dt;
            if(lockTimer>=lockDelay() || timedOut()) lock(false);
        }else{
            grounded=false;
            gravity+=dt;
            float step=interval();
            while(gravity>=step && !groundedNow()){gravity-=step;cur.y++;}
            if(groundedNow()) gravity=0;
        }
    }
    boolean move(int dx){
        if(cur==null || over || dropping) return false;
        if(field.collides(cur.kind,cur.rot,cur.x+dx,cur.y)) return false;
        cur.x+=dx;
        touch();
        return true;
    }
    /** @param dir 1 clockwise, -1 counter-clockwise */
    boolean rotate(int dir){
        if(cur==null || over || dropping) return false;
        int to=(cur.rot+dir+4)%4;
        int[] kick=Shapes.kick(cur.kind,cur.rot,to);
        for(int i=0;i<kick.length;i+=2){
            int x=cur.x+kick[i], y=cur.y+kick[i+1];
            if(!field.collides(cur.kind,to,x,y)){
                cur.rot=to; cur.x=x; cur.y=y;
                touch();
                return true;
            }
        }
        return false;
    }
    int ghostY(){
        if(cur==null) return 0;
        int y=cur.y;
        while(!field.collides(cur.kind,cur.rot,cur.x,y+1)) y++;
        return y;
    }
    boolean canDrop(){return cur!=null && !over && !dropping;}
    boolean hardDrop(){
        if(!canDrop()) return false;
        int from=cur.y;
        cur.y=ghostY();
        int dist=cur.y-from;
        score+=dist*2;
        fxDist=dist;
        if(dropAnim>0 && dist>0){
            dropping=true; dropFrom=from; dropT=0;
        }else finishDrop();
        return true;
    }
    float visualY(){
        if(cur==null) return 0;
        if(!dropping) return cur.y;
        float k=Math.min(1,dropT/Math.max(0.001f,dropAnim));
        return dropFrom+(cur.y-dropFrom)*k*k;
    }
    void addScore(int n){if(!over && n>0) score+=n;}
    private void finishDrop(){
        dropping=false;
        fxSlam=true;
        lock(true);
    }
    private void spawn(){
        int kind=queue[0];
        System.arraycopy(queue,1,queue,0,queue.length-1);
        queue[queue.length-1]=bag.next();
        Piece piece=new Piece(kind,3,0);
        if(field.collides(kind,0,piece.x,piece.y)){cur=piece; end(); return;}
        cur=piece;
        if(!field.collides(kind,0,piece.x,piece.y+1)) piece.y++;
        gravity=lockTimer=0; lockResets=0; grounded=false; firstGround=-1;
        spawnId++;
    }
    private boolean groundedNow(){return field.collides(cur.kind,cur.rot,cur.x,cur.y+1);}
    private void land(){
        boolean first=firstGround<0;
        grounded=true;
        if(first){firstGround=elapsed; lockTimer=0; lockResets=0;}
        else if(lockResets<MAX_RESETS && !timedOut()){lockTimer=0; lockResets++;}
    }
    private boolean timedOut(){return firstGround>=0 && elapsed-firstGround>=LOCK_LIMIT;}
    private void touch(){if(grounded && lockResets<MAX_RESETS && !timedOut()){lockTimer=0; lockResets++;}}
    private void lock(boolean hard){
        Piece piece=cur;
        boolean buried=field.lock(piece.kind,piece.rot,piece.x,piece.y);
        pieces++;
        cur=null;
        dropping=false;
        spawnTimer=ENTRY;
        if(buried){end(); return;}
        int cleared=field.clearLines();
        if(cleared>0){
            combo++;
            int gain=linePoints(cleared,level,combo);
            score+=gain;
            lines+=cleared;
            fxClear=true; fxLines=cleared; fxScore=gain;
            int next=1+lines/LINES_PER_LEVEL;
            if(next>level) level=next;
        }else combo=-1;
        if(hard) fxSlam=true;
    }
    private void end(){if(!over) over=true;}
    static final class Piece {
        final int kind;
        int rot,x,y;
        Piece(int kind,int x,int y){this.kind=kind; this.x=x; this.y=y;}
    }
}
