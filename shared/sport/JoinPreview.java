package com.xeo;

import java.lang.reflect.Field;

/** Read-only join indicators for hash-pinned games without Java sources. */
final class JoinPreview {
    private final Object game;
    private final Field model,flag;
    JoinPreview(Object game){
        this.game=game;
        String field,property="joined";
        switch(game.getClass().getSimpleName()){
            case "BeatGame":case "DriftGame":case "FreezeGame":case "MochiGame":field="s";break;
            case "BagDodgeGame":case "CoastRallyGame":field="m";break;
            case "FruitRushGame":field="r";break;
            case "FloatFriendsGame":field="gesture";break;
            case "EverythingDrumsGame":field="s";property="playing";break;
            case "JugglePopGame":field="playerPose";break;
            case "RadioFitGame":field="session";break;
            case "PulsePunchGame":field=null;property="state";break;
            default:model=flag=null;return;
        }
        try{
            model=field==null?null:game.getClass().getDeclaredField(field);
            if(model!=null)model.setAccessible(true);
            flag=(model==null?game.getClass():model.getType()).getDeclaredField(property);
            flag.setAccessible(true);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    boolean joining(){
        if(flag==null)return false;
        try{
            if(model==null)return flag.getInt(game)==0 || flag.getInt(game)==3;
            Object round=model.get(game);
            return round!=null && !flag.getBoolean(round);
        }catch(IllegalAccessException e){throw new IllegalStateException(e);}
    }
}
