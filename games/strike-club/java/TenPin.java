package com.xeo;

import java.util.Arrays;

/** Record each player's rolls independently. Incomplete bonuses stay open until earned. */
final class TenPin {
    final int[] rolls=new int[21],marks=new int[10];
    final String[] notation=new String[10];
    TenPin(){Arrays.fill(notation,"");}
    int count,frame,attempt,remaining=10;
    boolean strike,spare;
    int add(int pins) {
        if(frame>=10 || pins<0 || pins>remaining)throw new IllegalArgumentException();
        strike=pins==10;
        spare=!strike && pins==remaining;
        notation[frame]+=(attempt==0?"":" ")+(strike?"X":spare?"/":pins==0?"-":String.valueOf(pins));
        rolls[count++]=pins;
        remaining-=pins;attempt++;
        if(frame<9){
            if(strike || attempt==2)finish();
        }else if(attempt==3 || (attempt==2 && rolls[count-2]!=10 && !spare))finish();
        else if(remaining==0)remaining=10;
        return score();
    }
    private void finish(){frame++;remaining=10;attempt=0;}
    int score(){
        int t=0,index=0;
        Arrays.fill(marks,-1);
        for(int j=0;j<10 && index<count;j++){
            boolean x=rolls[index]==10;
            if(index+1>=count)break;
            int sum=rolls[index]+rolls[index+1];
            if(x || sum==10){
                if(index+2>=count)break;
                sum+=rolls[index+2];
            }
            t+=sum;marks[j]=t;
            index+=x?1:2;
        }
        return t;
    }
}
