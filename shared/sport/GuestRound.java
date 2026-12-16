package com.xeo;

import java.lang.reflect.Field;

/**
 * Compatibility for two hash-pinned, source-less LIVE games. Their own HOLD
 * callbacks clear the hands, queued swings AND joined. Let them seed a new
 * frame before restoring just the join bit. Never copy a hand path or score.
 */
final class GuestRound {
    private final Object activity;
    private final Field round,joined;
    private Object paused;

    static GuestRound forGame(Object game){
        switch(game.getClass().getName()){
            case "com.xeo.CoastRallyGame":return new GuestRound(game,"m");
            case "com.xeo.FruitRushGame":return new GuestRound(game,"r");
            default:return null;
        }
    }
    private GuestRound(Object game,String field){
        activity=game;
        try{
            round=game.getClass().getDeclaredField(field);
            joined=round.getType().getDeclaredField("joined");
            round.setAccessible(true);
            joined.setAccessible(true);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    void clear(){paused=null;}
    void pause(){
        try{
            Object current=round.get(activity);
            if(current!=null && joined.getBoolean(current))paused=current;
        }catch(IllegalAccessException e){throw new IllegalStateException(e);}
    }
    void resume(boolean confirmed){
        try{
            Object current=round.get(activity);
            if(current!=null && (confirmed || current==paused))joined.setBoolean(current,true);
            clear();
        }catch(IllegalAccessException e){throw new IllegalStateException(e);}
    }
}
