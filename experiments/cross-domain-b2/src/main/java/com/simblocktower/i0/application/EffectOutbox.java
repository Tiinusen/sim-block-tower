package com.simblocktower.i0.application;
import com.simblocktower.i0.core.OperationId;
import java.util.*;
/** At-least-once transport, idempotency by OperationId at EACH receiving owner. */
public final class EffectOutbox {
    public enum State { PENDING, ACKNOWLEDGED }
    public record Effect(OperationId id,String receiver,String kind,String payload,State state) {
        public Effect { if(id==null||receiver==null||kind==null||payload==null||state==null)throw new IllegalArgumentException(); }
    }
    private final LinkedHashMap<OperationId,Effect> effects=new LinkedHashMap<>();
    public EffectOutbox(Collection<Effect> restored){for(Effect e:restored)effects.put(e.id(),e);}
    public boolean queue(OperationId id,String receiver,String kind,String payload){
        Effect requested=new Effect(id,receiver,kind,payload,State.PENDING);
        Effect old=effects.putIfAbsent(id,requested);
        if(old!=null&&!old.receiver().equals(receiver)||old!=null&&!old.kind().equals(kind)||
           old!=null&&!old.payload().equals(payload))throw new IllegalArgumentException("OPERATION_ID_REUSE");
        return old==null;
    }
    public List<Effect> pending(int max){
        if(max<0)throw new IllegalArgumentException();
        return effects.values().stream().filter(e->e.state()==State.PENDING).limit(max).toList();
    }
    public boolean acknowledge(OperationId id){
        Effect e=effects.get(id);
        if(e==null)return false;
        effects.put(id,new Effect(id,e.receiver(),e.kind(),e.payload(),State.ACKNOWLEDGED));return true;
    }
    public List<Effect> snapshot(){return List.copyOf(effects.values());}
}
