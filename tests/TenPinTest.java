package com.xeo;
public class TenPinTest {
    static void test(int score,int... rolls){
        TenPin game=new TenPin();
        for(int n:rolls)game.add(n);
        if(game.score()!=score || game.frame!=10)throw new AssertionError(game.score()+"/"+score);
    }
    public static void main(String[] args){
        test(0,new int[20]);
        test(300,10,10,10,10,10,10,10,10,10,10,10,10);
        test(150,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5,5);
        test(133,1,4,4,5,6,4,5,5,10,0,1,7,3,6,4,10,2,8,6);
        test(20,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,10,7,3);
        test(90,9,0,9,0,9,0,9,0,9,0,9,0,9,0,9,0,9,0,9,0);
        System.out.println("PASS bowling scoring and tenth-frame bonus");
    }
}
