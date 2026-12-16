package dev.romlive.debug;

import dev.romlive.motion.Motion;
import dev.romlive.motion.PlayerRecovery;
import static dev.romlive.motion.PlayerRecovery.Step.*;

/** Main-thread diagnostics. All intervals start at the last usable pose, never wall time. */
final class RecoveryStats {
    final PlayerRecovery turn=new PlayerRecovery();
    int recovered,timeouts,switches,blocked,oldId;
    long last=-1,from=-1,duration,total,boundary=-1;
    String outcome="等待主玩家",filtered="尚无拦截";
    PlayerRecovery.Step step=BLOCKED;

    void disconnect(){
        turn.reset();
        last=from=boundary=-1;
        step=BLOCKED;
        oldId=0;
        outcome="等待主玩家";
        duration=0;
    }
    void clear(){
        recovered=timeouts=switches=blocked=0;
        total=0;
        filtered="尚无拦截";
    }
    void tracking(Motion.State state,int id){
        if(state==Motion.State.HOLD && last>=0 && !turn.needsConfirmation() && from<0)from=last;
        if(state==Motion.State.READY && oldId>0 && oldId!=id){
            switches++;
            outcome="换锁  #"+oldId+" → #"+id;
            oldId=id;
            last=from=-1;
        }
        if(state!=Motion.State.READY)step=BLOCKED;
        turn.onTracking(state,id);
    }
    void lost(int id){
        if(id<=0 || turn.playerId()!=id)return;
        turn.onPlayerLost(id);
        if(last>=0){
            duration=PlayerRecovery.TIMEOUT_NS;
            timeouts++;
            outcome="超时释放  #"+id;
        }
        step=BLOCKED;
        last=from=-1;
    }
    void frame(Motion.Frame f){
        boolean waiting=turn.needsConfirmation();
        step=turn.onFrame(f);
        if(step==BLOCKED){
            if(!waiting && turn.needsConfirmation() && last>=0){
                duration=f.timeNs-last;
                timeouts++;
                outcome="断帧超时";
                last=from=-1;
            }
            return;
        }
        if(step==RESUMED || step==CONFIRMED){
            boundary=f.timeNs;
            if(step==RESUMED && last>=0){
                duration=f.timeNs-last;
                recovered++;
                total+=duration;
                outcome="自动恢复  #"+f.playerId;
            }else outcome="确认返回  #"+f.playerId;
        }else if(oldId==0)outcome="首次锁定  #"+f.playerId;
        oldId=f.playerId;
        last=f.timeNs;
        from=-1;
    }
    boolean allow(int id,long time,String name){
        if(step==ACTIVE && turn.active() && id==turn.playerId() && time>boundary)return true;
        blocked++;
        filtered=name+" · "+(time<=boundary?"首帧或旧事件":"等待有效输入");
        return false;
    }
    int completed(){return recovered+timeouts;}
    String rate(){return completed()==0?"—":Math.round(100f*recovered/completed())+"%";}
    String mean(){return recovered==0?"—":(total/recovered/1_000_000)+" ms";}
}
