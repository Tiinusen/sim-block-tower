package com.simblocktower.neoforge;

import com.simblocktower.foundation.CanonicalMobilityScope;
import com.simblocktower.foundation.LiftCallSelection;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.foundation.lift.LiftTypes.Ticket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Disposable per-save bounded UI session, never a second ticket owner. The exact
 * source, actor object, nonce, offered options and fresh body evidence must survive
 * until the queued command actually plans. */
final class NativeLiftCalls implements AutoCloseable {
    private static final int LIMIT=64;
    private static final long TTL=600;
    private record Menu(ServerPlayer body,UUID nonce,long opened,LiftCallSelection.Offer offer){}
    private record Pending(ServerPlayer body,AsyncCommandLane.Ticket<Ticket> ticket){}
    private final ServerFoundationRuntime runtime;private final NativeLiftAccess lift;private final LiftCallSelection selection;
    private final Map<UUID,Menu> menus=new HashMap<>();private final Map<UUID,Pending> pending=new HashMap<>();private boolean closed;
    NativeLiftCalls(ServerFoundationRuntime runtime,NativeLiftAccess lift,CanonicalMobilityScope scope){this.runtime=runtime;this.lift=lift;selection=new LiftCallSelection(runtime.root,scope);}
    private void message(ServerPlayer p,String text){p.sendSystemMessage(Component.literal(text));}
    private boolean currentBody(ServerPlayer p){return !closed&&runtime.playerCarrier()!=null&&runtime.playerCarrier().body(p.getUUID())==p;}
    private boolean at(ServerPlayer p,UUID station){return currentBody(p)&&lift.callAnchor(p,station);}
    private boolean valid(Menu m){return currentBody(m.body())&&runtime.posts()-m.opened()<=TTL;}
    void open(ServerPlayer p,CellKey button){
        if(closed)return;var id=p.getUUID();menus.remove(id);
        if(!runtime.mobilityCurrent()||pending.containsKey(id)||menus.size()>=LIMIT||!currentBody(p)){message(p,"Lift unavailable. Try again when ready.");return;}
        var offer=selection.offer(id,button,runtime.port,s->at(p,s)).orElse(null);
        if(offer==null||!runtime.port.noBlockEntities(List.of(button))){message(p,"No available lift destinations. Stand at the call button and try again.");return;}
        var menu=new Menu(p,UUID.randomUUID(),runtime.posts(),offer);menus.put(id,menu);
        LiftCallNetwork.open(p,menu.nonce(),offer.choices().stream().map(c->new LiftCallNetwork.Floor(c.station(),c.floor(),c.height())).toList());
    }
    void choose(ServerPlayer p,UUID nonce,UUID destination){
        if(closed)return;var id=p.getUUID();var menu=menus.get(id);
        if(menu==null||menu.body()!=p||!menu.nonce().equals(nonce)||!valid(menu)||pending.containsKey(id)||pending.size()>=LIMIT){message(p,"Lift selection expired. Use the call button again.");return;}
        menus.remove(id);
        var ticket=runtime.lane.submit(()->{
            if(!valid(menu)||!runtime.mobilityCurrent()||!runtime.port.noBlockEntities(List.of(menu.offer().button().cell())))throw new IllegalArgumentException("current call observation required");
            return selection.planChoose(menu.offer(),destination,runtime.port,s->at(p,s),lift);
        }).orElse(null);
        if(ticket==null){message(p,"Lift busy. Use the call button again.");return;}
        pending.put(id,new Pending(p,ticket));
    }
    void advance(){
        if(closed)return;menus.values().removeIf(m->!valid(m));
        for(var p:List.copyOf(pending.values()))switch(p.ticket().state()){
            case QUEUED,PERSISTING->{}
            case SUCCEEDED->{if(currentBody(p.body()))message(p.body(),"Lift call accepted. Follow the queue.");pending.remove(p.body().getUUID());}
            case REJECTED,UNKNOWN->{if(currentBody(p.body()))message(p.body(),"Lift call unavailable. Use the call button again.");pending.remove(p.body().getUUID());}
        }
    }
    @Override public void close(){closed=true;menus.clear();pending.clear();}
}
