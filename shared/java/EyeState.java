package com.xeo;

/** Main thread publishes a scene, USB worker samples it without touching the camera. */
final class EyeState {
    private String mode="IDLE",sent,event;
    private boolean first=true,wasLive;
    private int look,lastLook,sequence;
    private long until,nextLook,nextReport;

    synchronized void resume(boolean lobby,long now){
        set(lobby?"BROWSE":first?"THANKS":"GAME",now);
        first=false;
        resetTransport();
    }
    synchronized void pause(){
        set("IDLE",0);
        event=null;
    }
    private void set(String next,long now){
        if(next.equals(mode))return;
        mode=next;
        until=now+("THANKS".equals(next)?2600:"CELEBRATE".equals(next)?2750:0);
        look=0;
        event=null;
        nextLook=0;
    }
    synchronized void frame(boolean live,boolean result,float lateral,long now){
        if("IDLE".equals(mode))return;
        if(wasLive && result)set("CELEBRATE",now);
        if(!wasLive && live && "CELEBRATE".equals(mode))set("GAME",now);
        wasLive=live;
        look=live && Float.isFinite(lateral)?Math.max(-100,Math.min(100,Math.round(lateral*100))):0;
    }
    synchronized void event(String name){
        if("GAME".equals(mode) && wasLive)event=name;
    }
    // Reconstruct state in the Launcher. Never accept raw USB commands from a game.
    synchronized boolean receive(String report,boolean lobby,long now){
        if(report==null || report.length()>30)return false;
        String[] fields=report.split(" ",-1);
        if(fields.length<2 || fields.length>3)return false;
        String scene=fields[0];
        if(lobby){
            if(!"BROWSE 0".equals(report))return false;
        }else if(!"THANKS".equals(scene) && !"GAME".equals(scene) && !"CELEBRATE".equals(scene))return false;
        int value;
        try{value=Integer.parseInt(fields[1]);}catch(NumberFormatException bad){return false;}
        if(value< -100 || value>100 || (!"GAME".equals(scene) && value!=0))return false;
        if(fields.length==3){
            if(!"GAME".equals(scene))return false;
            switch(fields[2]){
                case "SHOT":case "SCORE":case "STREAK":case "MISS":break;
                default:return false;
            }
        }
        set(scene,now);
        look=value;
        if(fields.length==3)event=fields[2];
        return true;
    }

    synchronized void resetTransport(){
        sent=null;
        event=null;
        sequence=0;
        nextLook=nextReport=0;
    }

    // The ADB relay gets only the current scene, quantized gaze and optional shot.
    // Direct USB and the relay share the exact same transition and event decisions.
    static final class Update {
        final String report,wire;
        Update(String report,String wire){this.report=report;this.wire=wire;}
    }
    synchronized Update poll(long now){
        if(now>=until && ("THANKS".equals(mode) || "CELEBRATE".equals(mode)))set("GAME",now);
        boolean change=!mode.equals(sent);
        boolean move="GAME".equals(mode) && now>=nextLook && lastLook!=look;
        if(!change && !move && event==null && now<nextReport)return null;
        String wire="";
        if(change){
            sent=mode;
            wire="STATE "+mode+"\n";
            lastLook=0;
        }
        if(move || (change && "GAME".equals(mode) && look!=0)){
            lastLook=look;
            nextLook=now+50;
            wire+="LOOK "+look+"\n";
        }
        String report=mode+" "+lastLook;
        if(event!=null){
            wire+="EVENT "+event+" "+(++sequence)+"\n";
            report+=" "+event;
            event=null;
        }
        nextReport=now+750;
        return new Update(report,wire);
    }
}
