package com.xeo;

/** The selected category stays active when focus moves to Manage Apps. */
final class LibraryFocus {
    enum Row { CARDS, TAB, MANAGE }
    Row row=Row.CARDS;

    void vertical(boolean up){
        if(!up)row=Row.CARDS;
        else if(row==Row.CARDS)row=Row.TAB;
    }

    int horizontal(int tab,int count,int delta){
        int next=Math.floorMod((row==Row.MANAGE?count:tab)+delta,count+1);
        row=next==count?Row.MANAGE:Row.TAB;
        return next==count?tab:next;
    }
}
