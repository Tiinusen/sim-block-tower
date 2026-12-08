package com.simblocktower.neoforge;

import com.simblocktower.foundation.CanonicalMobilityScope;
import com.simblocktower.foundation.LiftCallSelection;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.foundation.journal.Transition;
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
    private record Pending(ServerPlayer body,UUID nonce,AsyncCommandLane.Ticket<Ticket> ticket){}
    private record Opening(ServerPlayer body,long requested,AsyncCommandLane.Ticket<Optional<LiftCallSelection.Offer>> ticket){}
    private final ServerFoundationRuntime runtime;private final NativeLiftAccess lift;private final LiftCallSelection selection;
    private final Map<UUID,Menu> menus=new HashMap<>();private final Map<UUID,Pending> pending=new HashMap<>();
    private final Map<UUID,Opening> opening=new HashMap<>();private boolean closed;
    NativeLiftCalls(ServerFoundationRuntime runtime,NativeLiftAccess lift,CanonicalMobilityScope scope){this.runtime=runtime;this.lift=lift;selection=new LiftCallSelection(runtime.root,scope);}
    private void message(ServerPlayer p,String text){p.sendSystemMessage(Component.literal(text));}
    private boolean currentBody(ServerPlayer p){return !closed&&runtime.playerCarrier()!=null&&runtime.playerCarrier().body(p.getUUID())==p;}
    private boolean at(ServerPlayer p,UUID station){return currentBody(p)&&lift.callAnchor(p,station);}
    private boolean valid(Menu m){return currentBody(m.body())&&runtime.posts()-m.opened()<=TTL;}
    void open(ServerPlayer p,CellKey button){
        if(closed)return;var id=p.getUUID();
        // Interaction callbacks may occur between append and ACK. Never read an
        // uncommitted root or discard a click merely because the lane is busy.
        if(opening.containsKey(id))return;
        if(pending.containsKey(id)){message(p,"Lift request is being checked.");return;}
        menus.remove(id);
        if(menus.size()+opening.size()>=LIMIT||!currentBody(p)||!runtime.root.healthy()){message(p,"Lift is not in service.");return;}
        long requested=runtime.posts();
        var ticket=runtime.lane.submit(()->planOpen(p,button,requested)).orElse(null);
        if(ticket==null){message(p,"Lift request queue is busy. Try again.");return;}
        opening.put(id,new Opening(p,requested,ticket));
    }
    private Transition<Optional<LiftCallSelection.Offer>> planOpen(ServerPlayer p,CellKey button,long requested){
        if(!currentBody(p)||runtime.posts()-requested>TTL||!runtime.mobilityCurrent()||!runtime.port.noBlockEntities(List.of(button)))return Transition.done(Optional.empty());
        return Transition.done(selection.browse(p.getUUID(),button,runtime.port,s->at(p,s)));
    }
    private void deliver(Opening request,Optional<LiftCallSelection.Offer> result){
        var p=request.body();if(!currentBody(p)||runtime.posts()-request.requested()>TTL)return;
        var offer=result.orElse(null);
        if(offer==null){message(p,"No reachable lift destinations. Stand at the call button and try again.");return;}
        var menu=new Menu(p,UUID.randomUUID(),runtime.posts(),offer);menus.put(p.getUUID(),menu);
        LiftCallNetwork.open(p,menu.nonce(),offer.choices().stream().map(c->new LiftCallNetwork.Floor(c.station(),c.floor(),c.height())).toList());
    }
    private void advanceOpening(){
        for(var request:List.copyOf(opening.values()))switch(request.ticket().state()){
            case QUEUED,PERSISTING->{}
            case SUCCEEDED->{opening.remove(request.body().getUUID());deliver(request,request.ticket().value());}
            case REJECTED,UNKNOWN->{opening.remove(request.body().getUUID());if(currentBody(request.body()))message(request.body(),"Lift request could not be checked. Try again.");}
        }
    }
    void choose(ServerPlayer p,UUID nonce,UUID destination){
        if(closed)return;var id=p.getUUID();var menu=menus.get(id);
        if(Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_LIFT_CALL_CHOOSE post="+runtime.posts()+" player="+id+" nonce="+nonce+" to="+destination);
        if(menu==null||menu.body()!=p||!menu.nonce().equals(nonce)||!valid(menu)||pending.containsKey(id)||pending.size()>=LIMIT){message(p,"Lift selection expired. Use the call button again.");return;}
        menus.remove(id);
        var ticket=runtime.lane.submit(()->{
            if(!valid(menu)||!runtime.mobilityCurrent()||!runtime.port.noBlockEntities(List.of(menu.offer().button().cell())))throw new IllegalArgumentException("current call observation required");
            return selection.planChoose(menu.offer(),destination,runtime.port,s->at(p,s),lift);
        }).orElse(null);
        if(ticket==null){message(p,"Lift busy. Use the call button again.");return;}
        pending.put(id,new Pending(p,nonce,ticket));
    }
    void advance(){
        if(closed)return;menus.values().removeIf(m->!valid(m));advanceOpening();
        for(var p:List.copyOf(pending.values()))switch(p.ticket().state()){
            case QUEUED,PERSISTING->{}
            case SUCCEEDED->{acknowledged(p);pending.remove(p.body().getUUID());}
            case REJECTED,UNKNOWN->{if(Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_LIFT_CALL_REJECT post="+runtime.posts()+" state="+p.ticket().state()+" reason="+p.ticket().reason());if(currentBody(p.body()))message(p.body(),"Lift call unavailable. Use the call button again.");pending.remove(p.body().getUUID());}
        }
    }
    private void acknowledged(Pending p){
        var t=p.ticket().value();
        if(Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_LIFT_CALL_ACK post="+runtime.posts()+" player="+t.person()+" nonce="+p.nonce()+" service="+t.service()+" from="+t.from()+" to="+t.to()+" order="+t.order());
        if(currentBody(p.body()))message(p.body(),"Lift call accepted. Follow the queue.");
    }
    @Override public void close(){closed=true;menus.clear();opening.clear();pending.clear();}
}
