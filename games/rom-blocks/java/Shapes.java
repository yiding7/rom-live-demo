package com.xeo;

/** Seven four-cell blocks and generic wall kicks. Cells are [x,y] with y downward. */
final class Shapes {
    static final int I=0,O=1,T=2,S=3,Z=4,J=5,L=6,N=7;
    static final int[][][] CELL={
        {{0,1,1,1,2,1,3,1},{2,0,2,1,2,2,2,3},{0,2,1,2,2,2,3,2},{1,0,1,1,1,2,1,3}},
        {{1,0,2,0,1,1,2,1},{1,0,2,0,1,1,2,1},{1,0,2,0,1,1,2,1},{1,0,2,0,1,1,2,1}},
        {{1,0,0,1,1,1,2,1},{1,0,1,1,2,1,1,2},{0,1,1,1,2,1,1,2},{1,0,0,1,1,1,1,2}},
        {{1,0,2,0,0,1,1,1},{1,0,1,1,2,1,2,2},{1,1,2,1,0,2,1,2},{0,0,0,1,1,1,1,2}},
        {{0,0,1,0,1,1,2,1},{2,0,1,1,2,1,1,2},{0,1,1,1,1,2,2,2},{1,0,0,1,1,1,0,2}},
        {{0,0,0,1,1,1,2,1},{1,0,2,0,1,1,1,2},{0,1,1,1,2,1,2,2},{1,0,1,1,0,2,1,2}},
        {{2,0,0,1,1,1,2,1},{1,0,1,1,1,2,2,2},{0,1,1,1,2,1,0,2},{0,0,1,0,1,1,1,2}}
    };
    // Wall kicks, y flipped downward. Index is from*4+to, values are x,y pairs.
    private static final int[][] J_KICK=new int[16][], I_KICK=new int[16][];
    static {
        put(J_KICK,0,1, 0,0,-1,0,-1,-1,0,2,-1,2);
        put(J_KICK,1,0, 0,0,1,0,1,1,0,-2,1,-2);
        put(J_KICK,1,2, 0,0,1,0,1,1,0,-2,1,-2);
        put(J_KICK,2,1, 0,0,-1,0,-1,-1,0,2,-1,2);
        put(J_KICK,2,3, 0,0,1,0,1,-1,0,2,1,2);
        put(J_KICK,3,2, 0,0,-1,0,-1,1,0,-2,-1,-2);
        put(J_KICK,3,0, 0,0,-1,0,-1,1,0,-2,-1,-2);
        put(J_KICK,0,3, 0,0,1,0,1,-1,0,2,1,2);
        put(I_KICK,0,1, 0,0,-2,0,1,0,-2,1,1,-2);
        put(I_KICK,1,0, 0,0,2,0,-1,0,2,-1,-1,2);
        put(I_KICK,1,2, 0,0,-1,0,2,0,-1,-2,2,1);
        put(I_KICK,2,1, 0,0,1,0,-2,0,1,2,-2,-1);
        put(I_KICK,2,3, 0,0,2,0,-1,0,2,-1,-1,2);
        put(I_KICK,3,2, 0,0,-2,0,1,0,-2,1,1,-2);
        put(I_KICK,3,0, 0,0,1,0,-2,0,1,2,-2,-1);
        put(I_KICK,0,3, 0,0,-1,0,2,0,-1,-2,2,1);
    }
    private static void put(int[][] table,int from,int to,int... xy){table[from*4+to]=xy;}
    static int[] kick(int kind,int from,int to){
        if(kind==O) return new int[]{0,0};
        int[] row=(kind==I?I_KICK:J_KICK)[from*4+to];
        return row==null?new int[]{0,0}:row;
    }
    static final class Bag {
        private final int[] queue=new int[7];
        private int n;
        private int state;
        Bag(int seed){state=seed;}
        int next(){
            if(n==0){
                for(int i=0;i<N;i++) queue[i]=i;
                for(int i=N-1;i>0;i--){
                    int j=(int)Math.floor(random()*(i+1));
                    int swap=queue[i]; queue[i]=queue[j]; queue[j]=swap;
                }
                n=N;
            }
            return queue[--n];
        }
        private double random(){
            state=state+0x6d2b79f5;
            int t=state;
            t=(t^(t>>>15))*(t|1);
            t^=t+((t^(t>>>7))*(t|61));
            return ((t^(t>>>14))&0xffffffffL)/4294967296.0;
        }
    }
}
