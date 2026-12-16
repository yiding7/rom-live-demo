package com.xeo;

import static com.xeo.LibraryFocus.Row.*;

public final class LibraryFocusTest {
    public static void main(String[] args){
        for(int count:new int[]{4,5})for(int start=0;start<count;start++){
            LibraryFocus nav=new LibraryFocus();
            nav.vertical(false);
            if(nav.row!=CARDS)throw new AssertionError("down from cards");
            nav.vertical(true);nav.vertical(true);
            if(nav.row!=TAB)throw new AssertionError("current tab");
            int tab=start;
            for(int i=start+1;i<count;i++){
                tab=nav.horizontal(tab,count,1);
                if(tab!=i || nav.row!=TAB)throw new AssertionError("right");
            }
            if(nav.horizontal(tab,count,1)!=tab || nav.row!=MANAGE)throw new AssertionError("manage");
            if(nav.horizontal(tab,count,1)!=0 || nav.row!=TAB)throw new AssertionError("wrap");
            if(nav.horizontal(0,count,-1)!=0 || nav.row!=MANAGE)throw new AssertionError("shortcut");
            if(nav.horizontal(0,count,-1)!=count-1 || nav.row!=TAB)throw new AssertionError("left");
            nav.vertical(false);
            if(nav.row!=CARDS)throw new AssertionError("return");
        }
        System.out.println("PASS Launcher navigation with and without My Apps");
    }
}
