package com.xeo;
public class RoundTest {
    public static void main(String[] args){
        Round r=new Round();
        r.step(1.81f,0);
        if(r.points!=1 || r.target==0)throw new AssertionError("first catch");
        r.step(.01f,0);
        if(r.points!=1)throw new AssertionError("double score");
        r.step(1.79f,0);
        if(r.misses!=1 || r.chain!=0)throw new AssertionError("miss");
        for(int i=0;i<1900;i++)r.step(1/60f,r.target);
        if(r.remaining!=0 || r.points<15 || r.misses!=1)throw new AssertionError("round");
        int points=r.points;
        r.step(3,0);
        if(r.points!=points)throw new AssertionError("after end");
        System.out.println("PASS Star Scoop catches, misses, timeout");
    }
}
