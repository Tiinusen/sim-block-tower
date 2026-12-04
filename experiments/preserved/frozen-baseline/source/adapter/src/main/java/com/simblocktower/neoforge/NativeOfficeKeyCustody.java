package com.simblocktower.neoforge;

import com.simblocktower.foundation.business.OfficeBook;
import com.simblocktower.foundation.business.OfficeBook.*;
import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import java.util.*;

/** Candidate native key transfer under OfficeBook's existing durable action. No second
 * key registry, no native effect from journal planning, no retry after possible effect.
 * Endpoint proof is local to the two observed inventories, not a proof of global exclusivity.
 * Item registration, menu ingress, death/drop, save coupling and restart reconciliation
 * remain separate gates. Do not enable as an accepted product profile. */
public final class NativeOfficeKeyCustody implements AutoCloseable {
    private static final String MARKER="simblocktower:office_key";
    private static final int CAPACITY=32,MAX_SLOTS=256,PLAYER_MAIN=36;
    public enum State { PREPARING, WAIT_BEFORE, WAIT_AFTER, COMPLETING, CANCELLING, COMPLETE, CANCELLED, REJECTED, AMBIGUOUS, COMMITTED_CHANGED }
    public enum Observation { BEFORE, AFTER, UNAVAILABLE_OR_CONFLICT }
    private final ServerFoundationRuntime rt;private final NativeStationPresence stations;private final Item carrier;private final UUID save;
    private final Thread owner=Thread.currentThread();private final LinkedHashMap<UUID,Request> requests=new LinkedHashMap<>();private boolean closed;
    public static final class Request {
        private final Thread owner=Thread.currentThread();private final KeyAction action;private final AcceptanceProof acceptance;
        private final AsyncCommandLane.Ticket<KeyAction> prepare;private AsyncCommandLane.Ticket<?> terminal;
        private State state=State.PREPARING;private boolean attempted,cancel;private long retryAt;private String reason="";
        private Request(KeyAction a,AcceptanceProof acceptance,AsyncCommandLane.Ticket<KeyAction> prepare){this.action=a;this.acceptance=acceptance;this.prepare=prepare;}
        public State state(){check();return state;}public String reason(){check();return reason;}public KeyAction action(){return action;}
        private void check(){if(Thread.currentThread()!=owner)throw new IllegalStateException("key request owner only");}
        /** Only known no-effect cancellation is admitted; never undo an observed native effect. */
        public boolean cancelBeforeEffect(){check();if(attempted||state!=State.PREPARING&&state!=State.WAIT_BEFORE)return false;cancel=true;return true;}
    }
    NativeOfficeKeyCustody(ServerFoundationRuntime rt,NativeStationPresence stations,Item carrier){
        this.rt=Objects.requireNonNull(rt);this.stations=Objects.requireNonNull(stations);this.carrier=Objects.requireNonNull(carrier);
        save=rt.root.saveIdentity.identity().orElseThrow();rt.root.offices.enablePreparedKeyActions();
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("key adapter owner only");}
    private String marker(KeyAction a){return save+":"+a.room()+":"+a.generation();}
    private ItemStack token(KeyAction a){var data=new CompoundTag();data.putString(MARKER,marker(a));var stack=new ItemStack(carrier);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));stack.set(DataComponents.MAX_STACK_SIZE,1);return stack;}
    private boolean marked(ItemStack stack,KeyAction a){var data=stack.get(DataComponents.CUSTOM_DATA);return data!=null&&data.copyTag().getString(MARKER).filter(marker(a)::equals).isPresent();}
    private boolean exact(ItemStack stack,KeyAction a){return stack.getCount()==1&&marked(stack,a)&&ItemResource.of(token(a)).equals(ItemResource.of(stack));}
    private record Slot(Container inventory,int index) {
        ItemStack stack(){return inventory.getItem(index);}
        ResourceHandler<ItemResource> handler(){return VanillaContainerWrapper.of(inventory);}
    }
    private record Endpoints(Slot from,Slot to){}
    private Slot playerSlot(KeySlot slot,UUID actor,UUID node){
        if(slot==null||slot.bodyGeneration()!=0||!slot.entity().equals(actor)||slot.slot()>=PLAYER_MAIN)return null;
        var p=stations.playerAt(actor,node);return p==null?null:slot(p.getInventory(),slot.slot());
    }
    private Slot bodySlot(KeySlot slot,UUID person,UUID node){
        if(slot==null||slot.bodyGeneration()<1)return null;var p=rt.root.people.person(person).orElse(null);
        if(p==null||!rt.root.people.authorizes(person,slot.entity(),slot.bodyGeneration()))return null;
        var body=stations.confirmedAt(person,node);return body==null||!body.getUUID().equals(slot.entity())?null:slot(body.getInventory(),slot.slot());
    }
    private static Slot slot(Container inventory,int i){int n=inventory.getContainerSize();return n>MAX_SLOTS||i>=n?null:new Slot(inventory,i);}
    private Endpoints endpoints(KeyAction a){
        var o=rt.root.offices.office(a.room()).orElse(null);if(o==null)return null;
        var layout=rt.root.reception.layout(o.layout().tower()).orElse(null);if(layout==null||!stations.coversReception(layout))return null;
        UUID rental=layout.rentalHandover(),returns=layout.returns();
        Slot from=null,to=null;
        switch(a.transfer()){
            case CHECKOUT -> to=playerSlot(a.to(),a.actor(),rental);
            case HANDOVER -> {from=playerSlot(a.from(),a.actor(),rental);to=bodySlot(a.to(),a.recipient(),rental);}
            case RETURN -> from=a.from().bodyGeneration()==0?playerSlot(a.from(),a.actor(),returns):bodySlot(a.from(),a.actor(),returns);
            case RECOVERY -> from=playerSlot(a.from(),a.actor(),returns);
        }
        if((a.from()!=null&&from==null)||(a.to()!=null&&to==null)||from!=null&&to!=null&&from.inventory()==to.inventory())return null;
        return new Endpoints(from,to);
    }
    /** Count every marked copy, even a malformed/stacked copy, in the bounded endpoint inventory. */
    private boolean sole(Slot slot,KeyAction a,boolean expected){
        if(slot==null)return true;int count=0;
        for(int i=0;i<slot.inventory().getContainerSize();i++)if(marked(slot.inventory().getItem(i),a))count++;
        return count==(expected?1:0)&&(expected?exact(slot.stack(),a):slot.stack().isEmpty());
    }
    private boolean state(Endpoints e,KeyAction a,boolean after){return e!=null&&sole(e.from(),a,!after)&&sole(e.to(),a,after);}
    private boolean current(KeyAction a,KeyObservation observed){return state(endpoints(a),a,observed==KeyObservation.AFTER);}
    /** Diagnostic only: observing endpoints after restart cannot establish historical no-effect
     * or certify that a token was not moved elsewhere. Never automatically resume old intents. */
    public Observation inspectPending(UUID room){owner();if(closed||!rt.root.healthy())return Observation.UNAVAILABLE_OR_CONFLICT;var a=rt.root.offices.keyAction(room).orElse(null);if(a==null)return Observation.UNAVAILABLE_OR_CONFLICT;
        return current(a,KeyObservation.BEFORE)?Observation.BEFORE:current(a,KeyObservation.AFTER)?Observation.AFTER:Observation.UNAVAILABLE_OR_CONFLICT;}
    /** Trusted server interaction/negotiation seam only. No client-supplied proof. */
    public Optional<Request> request(KeyAction a,AcceptanceProof acceptance){
        owner();Objects.requireNonNull(a);Objects.requireNonNull(acceptance);
        if(closed||!rt.root.healthy()||rt.lane.metrics().inFlight()||requests.size()>=CAPACITY||requests.containsKey(a.room())||rt.root.offices.keyAction(a.room()).isPresent()||!current(a,KeyObservation.BEFORE))return Optional.empty();
        var t=rt.lane.submit(()->rt.root.offices.planPrepareKeyAction(a,stations::qualified,stations,acceptance,this::current)).orElse(null);if(t==null)return Optional.empty();
        var r=new Request(a,acceptance,t);requests.put(a.room(),r);return Optional.of(r);
    }
    /** Existing native transaction: all source/destination changes are rolled back together
     * if a whole insert/extract cannot succeed. No second simulated inventory or drop. */
    private boolean transfer(KeyAction a){var e=endpoints(a);if(!state(e,a,false))return false;var key=ItemResource.of(token(a));
        try(var tx=Transaction.openRoot()){
            if(e.from()!=null&&e.from().handler().extract(e.from().index(),key,1,tx)!=1)return false;
            if(e.to()!=null&&e.to().handler().insert(e.to().index(),key,1,tx)!=1)return false;
            tx.commit();return true;
        }
    }
    /** One bounded action per existing runtime Post, round robin. Never append while merely
     * waiting on an observation, and never retry a potentially executed effect. */
    void advance(){owner();if(closed||requests.isEmpty())return;var entry=requests.entrySet().iterator().next();var r=entry.getValue();requests.remove(entry.getKey());requests.put(r.action.room(),r);
        try{if(!rt.root.healthy()){finish(r,State.AMBIGUOUS,"journal fenced");return;}switch(r.state){
            case PREPARING -> prepared(r);
            case WAIT_BEFORE -> before(r);
            case WAIT_AFTER -> after(r);
            case COMPLETING,CANCELLING -> ended(r);
            default -> throw new IllegalStateException("terminal request retained");
        }}catch(RuntimeException ex){finish(r,State.AMBIGUOUS,ex.toString());}}
    private void prepared(Request r){switch(r.prepare.state()){
        case QUEUED,PERSISTING -> {}
        case SUCCEEDED -> {r.state=State.WAIT_BEFORE;before(r);}
        case REJECTED -> finish(r,State.REJECTED,r.prepare.reason());
        case UNKNOWN -> finish(r,State.AMBIGUOUS,r.prepare.reason());
    }}
    private void before(Request r){var a=r.action;if(rt.lane.metrics().inFlight()||(!r.cancel&&rt.posts()<r.retryAt))return;
        if(r.cancel){if(!current(a,KeyObservation.BEFORE))return;var t=rt.lane.submit(()->rt.root.offices.planCancelKeyAction(a,(v,w)->!r.attempted&&w==KeyObservation.NO_EFFECT&&current(v,w))).orElse(null);if(t!=null){r.terminal=t;r.state=State.CANCELLING;}return;}
        if(!rt.root.offices.keyActionReady(a,stations::qualified,stations,r.acceptance,this::current))return;
        // From here even an exception may follow a native effect. Never re-run it.
        r.attempted=true;if(!transfer(a)){if(!current(a,KeyObservation.BEFORE)){finish(r,State.AMBIGUOUS,"transaction rollback observation failed");return;}r.attempted=false;r.retryAt=Math.addExact(rt.posts(),20);r.reason="WAIT_NATIVE_TRANSACTION";return;}
        r.state=State.WAIT_AFTER;after(r);
    }
    private void after(Request r){var a=r.action;if(rt.lane.metrics().inFlight()||!rt.root.offices.keyActionCanComplete(a,stations::qualified,stations,r.acceptance,this::current))return;
        var t=rt.lane.submit(()->rt.root.offices.planCompleteKeyAction(a,stations::qualified,stations,r.acceptance,this::current)).orElse(null);if(t!=null){r.terminal=t;r.state=State.COMPLETING;}}
    private void ended(Request r){switch(r.terminal.state()){
        case QUEUED,PERSISTING -> {}
        case SUCCEEDED -> {if(r.state==State.CANCELLING)finish(r,State.CANCELLED,"");else if(current(r.action,KeyObservation.AFTER))finish(r,State.COMPLETE,"");else finish(r,State.COMMITTED_CHANGED,"native endpoints changed after completion admission; reconcile ordinary input");}
        case REJECTED -> {r.terminal=null;r.state=r.attempted?State.WAIT_AFTER:State.WAIT_BEFORE;}
        case UNKNOWN -> finish(r,State.AMBIGUOUS,r.terminal.reason());
    }}
    private void finish(Request r,State state,String reason){r.state=state;r.reason=reason;requests.remove(r.action.room(),r);}
    @Override public void close(){owner();if(closed)return;closed=true;for(var r:List.copyOf(requests.values()))finish(r,State.AMBIGUOUS,"shutdown; durable actions require explicit reconciliation");}
}
