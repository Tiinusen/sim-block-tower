package com.simblocktower.foundation.business;

import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Stream;

/** Registered treasury marker and exact controlled withdrawal. No blanket vanilla chest surveillance. */
public final class TreasuryAccess {
    public enum MarkerState { ACTIVE, QUARANTINED }
    public record Marker(TowerId tower,CellKey cell,long generation,MarkerState state){
        public Marker{Objects.requireNonNull(tower);Objects.requireNonNull(cell);Objects.requireNonNull(state);if(generation<1)throw new IllegalArgumentException("marker generation");}
    }
    public record Request(UUID id,TowerId tower,long markerGeneration,UUID player,long accountRevision,List<Slice> selection,CellKey lastPosition){
        public Request{Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(player);Objects.requireNonNull(lastPosition);selection=List.copyOf(selection);if(markerGeneration<1||accountRevision<0||selection.isEmpty()||selection.size()>256)throw new IllegalArgumentException("withdrawal request");}
    }
    public record Transfer(Request request,CellKey marker,Coins amount,boolean theft){public Transfer{Objects.requireNonNull(request);Objects.requireNonNull(marker);Objects.requireNonNull(amount);if(amount.value()==0)throw new IllegalArgumentException("zero withdrawal");}}
    @FunctionalInterface public interface MarkerProof {boolean current(Marker marker);}
    /** Requires actual, exclusive server-controlled transfer evidence; no inventory side-effect during planning. */
    @FunctionalInterface public interface TransferProof {boolean exclusive(Request request,Marker marker,Coins amount);}
    private final JournalEngine journal;private final TreasuryRecord treasury;private final TowerRegistry towers;private final ReceptionBook reception;private final EffectOutbox outbox;
    private final Map<TowerId,Marker> markers=new HashMap<>();private final Map<CellKey,TowerId> locations=new HashMap<>();private final Map<UUID,Transfer> transfers=new HashMap<>();
    public TreasuryAccess(JournalEngine j,TreasuryRecord treasury,TowerRegistry towers,ReceptionBook reception,EffectOutbox outbox){
        journal=j;this.treasury=treasury;this.towers=towers;this.reception=reception;this.outbox=outbox;
        j.registerModule(new CheckpointModule("treasury-access-v1",Map.of("treasury.marker.v1",this::installMarker,"treasury.quarantine.v1",this::quarantine,"treasury.access.receipt.v1",this::installTransfer),Map.of("snapshot.treasury.marker.v1",this::installMarker,"snapshot.treasury.access.v1",this::installTransfer),this::snapshot));
        j.registerTransactionValidator(TreasuryAccess::validateFrame);
        // Legacy/headless unregistered accounts remain available to previous tests; real runtime must register first.
        treasury.installAccessGuard(t->!markers.containsKey(t)||markers.get(t).state()==MarkerState.ACTIVE);
    }
    public Optional<Marker> marker(TowerId tower){journal.requireHealthy();return Optional.ofNullable(markers.get(tower));}
    public Optional<Transfer> transfer(UUID id){journal.requireHealthy();return Optional.ofNullable(transfers.get(id));}
    /** Inventory is the canonical record; quarantined contents are reconciliation data, not available funds. */
    public long available(TowerId tower){journal.requireHealthy();var m=markers.get(tower);return m==null||m.state()!=MarkerState.ACTIVE?0:treasury.account(tower).orElseThrow().contents().value();}
    public Transition<Marker> planRegister(TowerId tower,CellKey cell,ReceptionBook.Qualification qualification,MarkerProof proof){
        journal.requirePlanning();var old=markers.get(tower);if(old!=null){if(!old.cell().equals(cell)||old.state()!=MarkerState.ACTIVE)throw new IllegalArgumentException("marker replacement requires reconciliation");return Transition.done(old);}
        var layout=reception.layout(tower).orElseThrow();var m=new Marker(tower,cell,1,MarkerState.ACTIVE);
        if(treasury.account(tower).isEmpty()||locations.containsKey(cell)||towers.ownerAt(cell).filter(tower::equals).isEmpty()||!reception.includesCell(layout,cell)||!reception.qualified(layout,qualification)||!proof.current(m))throw new IllegalArgumentException("treasury marker not qualified");
        return Transition.of(m,markerEvent("treasury.marker.v1",m));
    }
    /** Ambiguous destruction/transfer fences spending. Never treats destruction as an automatic theft or recreates contents. */
    public Transition<Marker> planQuarantine(TowerId tower,long generation){
        journal.requirePlanning();var old=markers.get(tower);if(old==null||old.generation()!=generation)throw new IllegalArgumentException("stale marker");if(old.state()==MarkerState.QUARANTINED)return Transition.done(old);
        var next=new Marker(tower,old.cell(),Math.addExact(generation,1),MarkerState.QUARANTINED);return Transition.of(next,markerEvent("treasury.quarantine.v1",next));
    }
    public Transition<Transfer> planWithdraw(Request request,MarkerProof markerProof,TransferProof transferProof){
        journal.requirePlanning();var prior=transfers.get(request.id());if(prior!=null){if(!prior.request().equals(request))throw new IllegalArgumentException("withdrawal ID reuse");return Transition.done(prior);}
        var m=markers.get(request.tower());if(m==null||m.generation()!=request.markerGeneration()||m.state()!=MarkerState.ACTIVE||!m.cell().dimension().equals(request.lastPosition().dimension())||!markerProof.current(m))throw new IllegalArgumentException("marker unavailable");
        var w=treasury.planWithdrawal(request.id(),request.tower(),request.accountRevision(),request.selection(),reference(request));
        if(!transferProof.exclusive(request,m,w.value().amount()))throw new IllegalArgumentException("withdrawal did not occur");
        boolean theft=towers.membership(request.player()).filter(x->x.tower().equals(request.tower())).isEmpty();
        var t=new Transfer(request,m.cell(),w.value().amount(),theft);var events=new ArrayList<>(w.events());events.add(transferEvent("treasury.access.receipt.v1",t));
        if(theft)events.add(outbox.prepare(alarm(t)).orElseThrow(()->new IllegalStateException("orphan theft alarm")));
        return Transition.of(t,events);
    }
    private static String reference(Request r){return "controlled-withdrawal:"+r.id();}
    public static EffectOutbox.Effect alarm(Transfer t){var r=t.request();var key=new EffectOutbox.Key(new OperationId(r.id()),"security","treasury-withdrawal");
        String payload=String.join("|",r.tower().value().toString(),r.player().toString(),Long.toString(r.markerGeneration()),Long.toString(t.amount().value()),position(t.marker()),position(r.lastPosition()));
        return new EffectOutbox.Effect(key,"TREASURY_THEFT",payload);
    }
    private static String position(CellKey c){return Base64.getUrlEncoder().withoutPadding().encodeToString(c.dimension().getBytes(StandardCharsets.UTF_8))+":"+c.x()+":"+c.y()+":"+c.z();}
    private static Event alarmEvent(Transfer t){var e=alarm(t);return Event.of("outbox.queue.v1",e.key().operation().value(),e.key().receiver(),e.key().step(),e.kind(),e.payload());}
    private static void validateFrame(List<Event> frame){
        if(frame.stream().noneMatch(TreasuryAccess::isWithdrawalRelated))return;
        var withdrawals=new HashMap<UUID,Withdrawal>();var receipts=new HashMap<UUID,Transfer>();var alarms=new HashSet<Event>();
        for(Event e:frame){TreasuryRecord.withdrawalFrom(e).ifPresent(w->{if(withdrawals.putIfAbsent(w.id(),w)!=null)throw new IllegalArgumentException("duplicate withdrawal");});
            if(e.kind().equals("treasury.access.receipt.v1")){var t=decodeTransfer(e);if(receipts.putIfAbsent(t.request().id(),t)!=null)throw new IllegalArgumentException("duplicate access receipt");}
            if(isAlarm(e)&&!alarms.add(e))throw new IllegalArgumentException("duplicate theft alarm");
        }
        if(!withdrawals.keySet().equals(receipts.keySet()))throw new IllegalArgumentException("withdrawal requires access receipt in same frame");
        var expected=new HashSet<Event>();for(var t:receipts.values()){validateWithdrawal(t,withdrawals.get(t.request().id()));if(t.theft())expected.add(alarmEvent(t));}
        if(!alarms.equals(expected))throw new IllegalArgumentException("withdrawal alarm mismatch");
    }
    private static boolean isWithdrawalRelated(Event e){return e.kind().equals("treasury.withdraw.v1")||e.kind().equals("treasury.access.receipt.v1")||isAlarm(e);}
    private static boolean isAlarm(Event e){return e.kind().equals("outbox.queue.v1")&&e.fields().get(1).equals("security")&&e.fields().get(2).equals("treasury-withdrawal");}
    private static void validateWithdrawal(Transfer t,Withdrawal w){var r=t.request();if(!w.tower().equals(r.tower())||w.expectedRevision()!=r.accountRevision()||!w.selection().equals(r.selection())||!w.amount().equals(t.amount())||!w.reference().equals(reference(r)))throw new IllegalArgumentException("withdrawal receipt mismatch");}
    private void installMarker(Event e){var m=decodeMarker(e);if(markers.putIfAbsent(m.tower(),m)!=null||locations.putIfAbsent(m.cell(),m.tower())!=null)throw new IllegalStateException("duplicate marker");}
    private void quarantine(Event e){var m=decodeMarker(e);var old=markers.get(m.tower());if(old==null||old.state()!=MarkerState.ACTIVE||m.state()!=MarkerState.QUARANTINED||!m.cell().equals(old.cell())||m.generation()!=old.generation()+1)throw new IllegalStateException("marker quarantine mismatch");markers.put(m.tower(),m);}
    private void installTransfer(Event e){var t=decodeTransfer(e);if(transfers.putIfAbsent(t.request().id(),t)!=null)throw new IllegalStateException("duplicate transfer receipt");}
    public void validateRestored(){journal.requireHealthy();for(var m:markers.values())if(reception.layout(m.tower()).isEmpty()||treasury.account(m.tower()).isEmpty())throw new IllegalStateException("orphan marker");for(var t:transfers.values())validateRestoredTransfer(t);for(var r:treasury.withdrawalReceipts())if(!transfers.containsKey(r.id()))throw new IllegalStateException("withdrawal missing access receipt");}
    private void validateRestoredTransfer(Transfer t){var r=t.request();var m=markers.get(r.tower());var receipt=treasury.receipt(r.id()).orElseThrow();if(m==null||!m.cell().equals(t.marker())||m.generation()<r.markerGeneration()||receipt.kind()!=Kind.WITHDRAWAL||!receipt.tower().equals(r.tower())||!receipt.amount().equals(t.amount())||!receipt.reference().equals(reference(r)))throw new IllegalStateException("orphan withdrawal");if(t.theft()!=outbox.known(alarm(t)))throw new IllegalStateException("historical theft alarm mismatch");}
    private static Event markerEvent(String kind,Marker m){var c=m.cell();return Event.of(kind,m.tower().value(),c.dimension(),c.x(),c.y(),c.z(),m.generation(),m.state());}
    private static Marker decodeMarker(Event e){var f=e.fields();return new Marker(new TowerId(UUID.fromString(f.get(0))),cell(f,1),Long.parseLong(f.get(5)),MarkerState.valueOf(f.get(6)));}
    private static Event transferEvent(String kind,Transfer t){var r=t.request();var m=t.marker();var p=r.lastPosition();return Event.of(kind,r.id(),r.tower().value(),r.markerGeneration(),r.player(),r.accountRevision(),TreasuryRecord.encodeSelection(r.selection()),p.dimension(),p.x(),p.y(),p.z(),m.dimension(),m.x(),m.y(),m.z(),t.amount().coins(),t.amount().notes(),t.theft());}
    private static Transfer decodeTransfer(Event e){var f=e.fields();var r=new Request(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),Long.parseLong(f.get(2)),UUID.fromString(f.get(3)),Long.parseLong(f.get(4)),TreasuryRecord.decodeSelection(f.get(5)),cell(f,6));return new Transfer(r,cell(f,10),new Coins(Long.parseLong(f.get(14)),Long.parseLong(f.get(15))),Boolean.parseBoolean(f.get(16)));}
    private static CellKey cell(List<String> f,int i){return new CellKey(f.get(i),Integer.parseInt(f.get(i+1)),Integer.parseInt(f.get(i+2)),Integer.parseInt(f.get(i+3)));}
    private Stream<Event> snapshot(){return Stream.concat(markers.values().stream().map(m->markerEvent("snapshot.treasury.marker.v1",m)),transfers.values().stream().map(t->transferEvent("snapshot.treasury.access.v1",t)));}
}
