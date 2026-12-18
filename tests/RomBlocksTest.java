package com.xeo;

import java.util.Arrays;

public class RomBlocksTest {
    static void check(boolean ok,String what){
        if(!ok)throw new AssertionError(what);
    }
    private static float sample;
    static void pose(RomSession s,int frames,float left,float right){
        for(int i=0;i<frames;i++){
            sample+=1f/30;
            s.hands(true,left,right,true,true,.35f,sample,s.clock());
            s.frame(true,1f/30);
        }
    }
    public static void main(String[] args){
        RomSession s=new RomSession(5);
        s.frame(false,1);
        check(s.clock()==0 && s.play.cur==null,"blocked clock");
        s.frame(true,.51f);
        int x=s.play.cur.x;
        for(int i=0;i<30;i++)s.steer(true,1,i/30f,1f/30);
        check(s.play.cur.x==x+1,"one step per lean");
        s.lane.rebuild(1);
        for(int i=30;i<60;i++)s.steer(true,1,i/30f,1f/30);
        check(s.play.cur.x==x+1,"recovered lean");
        pose(s,10,1.3f,1.3f);
        pose(s,25,-1,1.3f);
        check(s.play.cur.rot==3,"single left rotation");
        pose(s,10,1.3f,1.3f);
        pose(s,4,-1,1.3f);
        s.hands(true,-1,0,true,false,0,sample+=1f/30,s.clock());
        pose(s,12,-1,1.3f);
        check(s.play.cur.rot==3,"lost wrist cancels pending turn");
        pose(s,10,1.3f,1.3f);
        pose(s,25,-1,-1);
        check(s.play.pieces==1 && s.play.cur!=null,"slam once");
        pose(s,75,.35f,.35f);
        float paused=s.clock();
        check(s.arms.resting,"rest");
        pose(s,15,1.3f,1.3f);
        check(s.arms.resting && paused==s.clock(),"music paused");
        pose(s,10,1.3f,1.3f);
        check(!s.arms.resting && s.clock()>paused,"resume on camera time");

        RomPlay p=new RomPlay(8);
        p.cur=new RomPlay.Piece(Shapes.I,3,0);
        int[] row=p.field.cells[Field.ROWS-1];
        Arrays.fill(row,1);
        Arrays.fill(row,3,7,0);
        int distance=p.ghostY();
        check(p.hardDrop() && !p.hardDrop() && p.lines==1 && p.score==100+distance*2,"clear and score once");
        for(int i=0;i<40 && !p.over;i++){p.update(1);p.hardDrop();}
        check(p.over && !p.move(1) && !p.rotate(1) && !p.hardDrop(),"top out");
        RomSession next=new RomSession(9);
        check(next.play.score==0 && !next.play.over && !next.arms.armed(),"new game");
        BeatMark beat=new BeatMark("beat");
        check(beat.award("drop",1,120,0)>0 && beat.award("move",1,120,0)==0,"one bonus per beat");
        System.out.println("PASS Rom Blocks movement, hands, recovery, rest, beat, lines and replay");
    }
}
