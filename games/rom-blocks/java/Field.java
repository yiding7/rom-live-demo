package com.xeo;

/** 10 columns, 20 visible rows, 2 hidden rows above them. */
final class Field {
    static final int COLS=10,VISIBLE=20,HIDDEN=2,ROWS=VISIBLE+HIDDEN;
    final int[][] cells=new int[ROWS][COLS];
    int get(int x,int y){
        if(x<0 || x>=COLS || y>=ROWS) return 255;
        if(y<0) return 0;
        return cells[y][x];
    }
    boolean collides(int kind,int rot,int px,int py){
        int[] cell=Shapes.CELL[kind][rot];
        for(int i=0;i<8;i+=2) if(get(px+cell[i],py+cell[i+1])!=0) return true;
        return false;
    }
    /** @return true when every cell locked above the visible field */
    boolean lock(int kind,int rot,int px,int py){
        boolean hidden=true;
        int[] cell=Shapes.CELL[kind][rot];
        for(int i=0;i<8;i+=2){
            int x=px+cell[i], y=py+cell[i+1];
            if(y>=0 && y<ROWS && x>=0 && x<COLS) cells[y][x]=kind+1;
            if(y>=HIDDEN) hidden=false;
        }
        return hidden;
    }
    int clearLines(){
        int n=0,write=0;
        int[][] kept=new int[ROWS][];
        for(int y=0;y<ROWS;y++){
            boolean full=true;
            for(int x=0;x<COLS;x++) if(cells[y][x]==0){full=false;break;}
            if(full) n++; else kept[write++]=cells[y];
        }
        if(n==0) return 0;
        for(int y=0;y<n;y++) cells[y]=new int[COLS];
        for(int i=0;i<write;i++) cells[n+i]=kept[i];
        return n;
    }
}
