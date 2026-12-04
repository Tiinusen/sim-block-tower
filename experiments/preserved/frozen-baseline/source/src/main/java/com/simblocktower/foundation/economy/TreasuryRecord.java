package com.simblocktower.foundation.economy;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** The one currency inventory record; balance is derived, not independently stored.
 * The trusted transfer boundary must prove that deposited items are no longer spendable elsewhere.
 * No external inventory integration or automatic change/minting is provided by this slice. */
public final class TreasuryRecord {
    public record Coins(long coins, long notes) {
        public Coins {
            if (coins < 0 || notes < 0) throw new IllegalArgumentException("negative denomination");
            valueOf(coins, notes);
        }
        private static long valueOf(long coins,long notes) {
            return Math.addExact(Math.multiplyExact(coins,1000),Math.multiplyExact(notes,100000));
        }
        public long value(){return valueOf(coins,notes);}
    }
    public enum Denomination { EMPTY, COIN, NOTE }
    public record Slot(Denomination type,int count) {
        public Slot {
            Objects.requireNonNull(type);
            if(count<0||(count==0)!=(type==Denomination.EMPTY))throw new IllegalArgumentException("invalid slot");
        }
        static Slot empty(){return new Slot(Denomination.EMPTY,0);}
    }
    /** Slots are the authority, and contents() is only a read-only derived sum. No automatic repacking. */
    public record Account(TowerId tower,int stackLimit,long revision,List<Slot> inventory) {
        public Account {
            Objects.requireNonNull(tower);
            inventory=List.copyOf(inventory);
            if(inventory.isEmpty()||inventory.size()>256||stackLimit<1||revision<0||inventory.stream().anyMatch(s->s.count()>stackLimit))
                throw new IllegalArgumentException("invalid inventory capacity/revision");
        }
        public int slots(){return inventory.size();}
        public Coins contents(){
            long coins=0,notes=0;
            for(Slot s:inventory){if(s.type()==Denomination.COIN)coins+=s.count();if(s.type()==Denomination.NOTE)notes+=s.count();}
            return new Coins(coins,notes);
        }
    }
    public enum Kind { INBOUND, LAND_COST, WITHDRAWAL }
    public record Receipt(UUID id,TowerId tower,Kind kind,Coins amount,String reference) {
        public Receipt {Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(kind);Objects.requireNonNull(amount);com.simblocktower.foundation.core.Ids.text(reference);if(amount.value()==0)throw new IllegalArgumentException("zero transfer");}
    }
    private final JournalEngine journal;
    private final Map<TowerId,Account> accounts=new HashMap<>();
    private final Map<UUID,Receipt> receipts=new HashMap<>();
    private java.util.function.Predicate<TowerId> accessGuard=t->true;
    private boolean guardInstalled;
    public void installAccessGuard(java.util.function.Predicate<TowerId> guard){journal.checkThread();if(guardInstalled)throw new IllegalStateException("duplicate access guard");accessGuard=Objects.requireNonNull(guard);guardInstalled=true;}
    private void requireAccess(TowerId tower){if(!accessGuard.test(tower))throw new IllegalArgumentException("treasury quarantined");}
    public TreasuryRecord(JournalEngine journal){
        this.journal=journal;
        journal.registerModule(new CheckpointModule("treasury-record-v1",Map.of("treasury.open.v1",this::restoreAccount,"treasury.transfer.v1",this::applyTransfer,"treasury.cash.deposit.v1",this::applyLotCredit,"treasury.withdraw.v1",this::applyWithdrawal,"treasury.condo.settle.v1",this::applyHousingSettlement),
                Map.of("snapshot.treasury.account.v1",this::restoreAccount,"snapshot.treasury.receipt.v1",this::restoreReceipt),this::snapshot));
    }
    public Optional<Account> account(TowerId tower){journal.requireHealthy();return Optional.ofNullable(accounts.get(tower));}
    public Optional<Receipt> receipt(UUID id){journal.requireHealthy();return Optional.ofNullable(receipts.get(id));}
    public List<Receipt> withdrawalReceipts(){journal.requireHealthy();return receipts.values().stream().filter(r->r.kind()==Kind.WITHDRAWAL).toList();}
    public List<Receipt> landReceipts(){journal.requireHealthy();return receipts.values().stream().filter(r->r.kind()==Kind.LAND_COST).toList();}
    /** Provisioning is an authenticated server/bootstrap operation; never a player menu command. Starts empty. */
    public Transition<Boolean> planOpen(TowerId tower,int slots,int stackLimit){
        journal.requirePlanning();var old=accounts.get(tower);
        if(old!=null){if(old.slots()!=slots||old.stackLimit()!=stackLimit)throw new IllegalArgumentException("capacity change requires separate protocol");return Transition.done(false);}
        return Transition.of(true,accountEvent("treasury.open.v1",emptyAccount(tower,slots,stackLimit)));
    }
    /** Only a completed, exclusive inbound transfer receipt may call this trusted boundary. */
    public Transition<Receipt> planInbound(Receipt receipt,long expectedRevision){
        journal.requirePlanning();if(receipt.kind()!=Kind.INBOUND)throw new IllegalArgumentException("not inbound");
        var duplicate=duplicate(receipt);if(duplicate!=null)return Transition.done(duplicate);
        requireAccess(receipt.tower());Account a=requireAccount(receipt.tower());if(a.revision()!=expectedRevision)throw new IllegalArgumentException("stale treasury revision");
        checkedNext(a,receipt);return Transition.of(receipt,transferEvent("treasury.transfer.v1",receipt));
    }
    /** Used only as part of the trusted land purchase transaction. No independent public debit execution API. */
    public Transition<Receipt> planLandCost(UUID id,TowerId tower,long value,String reference){
        journal.requirePlanning();var old=receipts.get(id);
        if(old!=null){if(old.kind()!=Kind.LAND_COST||!old.tower().equals(tower)||old.amount().value()!=value||!old.reference().equals(reference))throw new IllegalArgumentException("receipt ID reuse");return Transition.done(old);}
        requireAccess(tower);Account a=requireAccount(tower);var receipt=new Receipt(id,tower,Kind.LAND_COST,exactTender(a.contents(),value),reference);
        checkedNext(a,receipt);return Transition.of(receipt,transferEvent("treasury.transfer.v1",receipt));
    }
    private static Coins exactTender(Coins available,long value){
        if(value<=0||value%1000!=0)throw new IllegalArgumentException("non-representable price; explicit change/rest contract required");
        long notes=Math.min(available.notes(),value/100000), coins=(value-notes*100000)/1000;
        if(coins>available.coins())throw new IllegalArgumentException("insufficient exact tender; no automatic change");
        return new Coins(coins,notes);
    }
    private Receipt duplicate(Receipt r){var old=receipts.get(r.id());if(old!=null&&!old.equals(r))throw new IllegalArgumentException("receipt ID reuse");return old;}
    private Account requireAccount(TowerId tower){var a=accounts.get(tower);if(a==null)throw new IllegalArgumentException("treasury not provisioned");return a;}
    private static Account emptyAccount(TowerId tower,int slots,int stackLimit){
        if(slots<1||slots>256)throw new IllegalArgumentException("slot serialization bound");
        return new Account(tower,stackLimit,0,Collections.nCopies(slots,Slot.empty()));
    }
    private static Account checkedNext(Account a,Receipt r){return checkedNext(a,r.amount(),r.kind()==Kind.INBOUND);}
    private static Account checkedNext(Account a,Coins amount,boolean inbound){
        var slots=new ArrayList<>(a.inventory());
        changeSlots(slots,Denomination.COIN,amount.coins(),a.stackLimit(),inbound);
        changeSlots(slots,Denomination.NOTE,amount.notes(),a.stackLimit(),inbound);
        return new Account(a.tower(),a.stackLimit(),Math.addExact(a.revision(),1),slots);
    }
    private static void changeSlots(List<Slot> slots,Denomination type,long count,int limit,boolean inbound){
        long left=changeMatching(slots,type,count,limit,inbound);
        if(inbound)left=fillEmpty(slots,type,left,limit);
        if(left!=0)throw new IllegalArgumentException(inbound?"treasury capacity exceeded":"insufficient exact stacks");
    }
    private static long changeMatching(List<Slot> slots,Denomination type,long left,int limit,boolean inbound){
        for(int i=0;i<slots.size()&&left>0;i++){
            Slot old=slots.get(i);
            if(old.type()!=type)continue;
            int change=(int)Math.min(left,inbound?limit-old.count():old.count());
            int next=inbound?old.count()+change:old.count()-change;
            slots.set(i,next==0?Slot.empty():new Slot(type,next));
            left-=change;
        }
        return left;
    }
    private static long fillEmpty(List<Slot> slots,Denomination type,long left,int limit){
        for(int i=0;i<slots.size()&&left>0;i++){
            if(slots.get(i).type()!=Denomination.EMPTY)continue;
            int count=(int)Math.min(left,limit);slots.set(i,new Slot(type,count));left-=count;
        }
        return left;
    }
    /** The cash module owns lot identity/retirement. This event is legal ONLY paired with its terminal settlement. */
    public record LotCredit(long serial,TowerId tower,Coins amount,long expectedRevision){
        public LotCredit{Objects.requireNonNull(tower);Objects.requireNonNull(amount);if(serial<1||amount.value()==0||expectedRevision<0)throw new IllegalArgumentException("lot credit");}
    }
    public Transition<LotCredit> planLotCredit(long serial,TowerId tower,Coins amount){
        journal.requirePlanning();requireAccess(tower);var account=requireAccount(tower);checkedNext(account,amount,true);
        var credit=new LotCredit(serial,tower,amount,account.revision());return Transition.of(credit,Event.of("treasury.cash.deposit.v1",serial,tower.value(),amount.coins(),amount.notes(),account.revision()));
    }
    public static Optional<LotCredit> lotCreditFrom(Event event){
        if(!event.kind().equals("treasury.cash.deposit.v1"))return Optional.empty();var f=event.fields();
        return Optional.of(new LotCredit(Long.parseLong(f.get(0)),tower(f.get(1)),new Coins(Long.parseLong(f.get(2)),Long.parseLong(f.get(3))),Long.parseLong(f.get(4))));
    }
    private void applyLotCredit(Event event){var credit=lotCreditFrom(event).orElseThrow();var a=requireAccount(credit.tower());if(a.revision()!=credit.expectedRevision())throw new IllegalStateException("lot credit treasury revision");accounts.put(a.tower(),checkedNext(a,credit.amount(),true));}
    /** Housing ledger owns operation identity. Only legal with a matching household transition. */
    public record HousingSettlement(UUID household,long generation,TowerId tower,long expectedRevision,Coins amount,boolean inbound){
        public HousingSettlement{Objects.requireNonNull(household);Objects.requireNonNull(tower);Objects.requireNonNull(amount);if(generation<1||expectedRevision<0||amount.value()==0)throw new IllegalArgumentException("housing settlement");}
    }
    public Transition<HousingSettlement> planHousingSettlement(UUID household,long generation,TowerId tower,Coins amount,boolean inbound){
        journal.requirePlanning();requireAccess(tower);var a=requireAccount(tower);checkedNext(a,amount,inbound);
        var s=new HousingSettlement(household,generation,tower,a.revision(),amount,inbound);
        return Transition.of(s,Event.of("treasury.condo.settle.v1",household,generation,tower.value(),a.revision(),amount.coins(),amount.notes(),inbound));
    }
    public static Optional<HousingSettlement> housingFrom(Event e){
        if(!e.kind().equals("treasury.condo.settle.v1"))return Optional.empty();var f=e.fields();
        return Optional.of(new HousingSettlement(UUID.fromString(f.get(0)),Long.parseLong(f.get(1)),tower(f.get(2)),Long.parseLong(f.get(3)),new Coins(Long.parseLong(f.get(4)),Long.parseLong(f.get(5))),Boolean.parseBoolean(f.get(6))));
    }
    private void applyHousingSettlement(Event e){
        var s=housingFrom(e).orElseThrow();var a=requireAccount(s.tower());if(a.revision()!=s.expectedRevision())throw new IllegalStateException("housing treasury revision");accounts.put(a.tower(),checkedNext(a,s.amount(),s.inbound()));
    }
    public record Slice(int slot,int count){public Slice{if(slot<0||count<1)throw new IllegalArgumentException("slot selection");}}
    public record Withdrawal(UUID id,TowerId tower,long expectedRevision,List<Slice> selection,Coins amount,String reference){
        public Withdrawal{Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(amount);selection=List.copyOf(selection);com.simblocktower.foundation.core.Ids.text(reference);if(expectedRevision<0||selection.isEmpty()||selection.size()>256||amount.value()==0)throw new IllegalArgumentException("withdrawal shape");}
        Receipt receipt(){return new Receipt(id,tower,Kind.WITHDRAWAL,amount,reference);}
    }
    private record Selection(Account next,Coins amount){}
    /** Server-selected exact slots only. TreasuryAccess enforces matching actor/marker/alarm in same frame. */
    public Transition<Withdrawal> planWithdrawal(UUID id,TowerId tower,long revision,List<Slice> selection,String reference){
        journal.requirePlanning();requireAccess(tower);if(receipts.containsKey(id))throw new IllegalArgumentException("existing transfer identity");
        var a=requireAccount(tower);if(a.revision()!=revision)throw new IllegalArgumentException("stale inventory revision");
        var result=select(a,selection);var w=new Withdrawal(id,tower,revision,selection,result.amount(),reference);
        return Transition.of(w,Event.of("treasury.withdraw.v1",id,tower.value(),revision,encodeSelection(selection),w.amount().coins(),w.amount().notes(),reference));
    }
    private static Selection select(Account a,List<Slice> requested){
        if(requested.isEmpty()||requested.size()>256)throw new IllegalArgumentException("selection size");
        var slots=new ArrayList<>(a.inventory());var seen=new HashSet<Integer>();long coins=0,notes=0;
        for(var slice:requested){
            if(slice.slot()>=slots.size()||!seen.add(slice.slot()))throw new IllegalArgumentException("duplicate or invalid slot");
            var old=slots.get(slice.slot());if(old.type()==Denomination.EMPTY||slice.count()>old.count())throw new IllegalArgumentException("insufficient slot stack");
            if(old.type()==Denomination.COIN)coins=Math.addExact(coins,slice.count());else notes=Math.addExact(notes,slice.count());
            int remaining=old.count()-slice.count();slots.set(slice.slot(),remaining==0?Slot.empty():new Slot(old.type(),remaining));
        }
        return new Selection(new Account(a.tower(),a.stackLimit(),Math.addExact(a.revision(),1),slots),new Coins(coins,notes));
    }
    public static String encodeSelection(List<Slice> slices){return slices.stream().map(s->s.slot()+":"+s.count()).collect(java.util.stream.Collectors.joining(","));}
    public static List<Slice> decodeSelection(String s){return Arrays.stream(s.split(",",-1)).map(v->{var f=v.split(":",-1);if(f.length!=2)throw new IllegalArgumentException("slot selection encoding");return new Slice(Integer.parseInt(f[0]),Integer.parseInt(f[1]));}).toList();}
    public static Optional<Withdrawal> withdrawalFrom(Event e){if(!e.kind().equals("treasury.withdraw.v1"))return Optional.empty();var f=e.fields();return Optional.of(new Withdrawal(UUID.fromString(f.get(0)),tower(f.get(1)),Long.parseLong(f.get(2)),decodeSelection(f.get(3)),new Coins(Long.parseLong(f.get(4)),Long.parseLong(f.get(5))),f.get(6)));}
    private void applyWithdrawal(Event e){
        var w=withdrawalFrom(e).orElseThrow();var a=requireAccount(w.tower());if(a.revision()!=w.expectedRevision()||receipts.containsKey(w.id()))throw new IllegalStateException("stale withdrawal");
        var selected=select(a,w.selection());if(!selected.amount().equals(w.amount()))throw new IllegalStateException("withdrawal amount mismatch");
        accounts.put(a.tower(),selected.next());receipts.put(w.id(),w.receipt());
    }
    private void applyTransfer(Event e){Receipt r=decodeReceipt(e);if(r.kind()==Kind.WITHDRAWAL)throw new IllegalStateException("withdrawal requires exact slot event");if(receipts.containsKey(r.id()))throw new IllegalStateException("duplicate transfer");Account next=checkedNext(requireAccount(r.tower()),r);accounts.put(r.tower(),next);receipts.put(r.id(),r);}
    private void restoreAccount(Event e){var f=e.fields();var a=new Account(tower(f.get(0)),Integer.parseInt(f.get(1)),Long.parseLong(f.get(2)),decodeSlots(f.get(3)));if(accounts.putIfAbsent(a.tower(),a)!=null)throw new IllegalStateException("duplicate treasury");}
    private void restoreReceipt(Event e){var r=decodeReceipt(e);if(!accounts.containsKey(r.tower())||receipts.putIfAbsent(r.id(),r)!=null)throw new IllegalStateException("invalid treasury receipt");}
    private static TowerId tower(String s){return new TowerId(UUID.fromString(s));}
    /** Read-only frame decoder for cross-module purchase invariants. */
    public static Optional<Receipt> landCostFrom(Event e){
        if(!"treasury.transfer.v1".equals(e.kind()))return Optional.empty();
        var r=decodeReceipt(e);return r.kind()==Kind.LAND_COST?Optional.of(r):Optional.empty();
    }
    private static Receipt decodeReceipt(Event e){var f=e.fields();return new Receipt(UUID.fromString(f.get(0)),tower(f.get(1)),Kind.valueOf(f.get(2)),new Coins(Long.parseLong(f.get(3)),Long.parseLong(f.get(4))),f.get(5));}
    private static Event accountEvent(String kind,Account a){return Event.of(kind,a.tower().value(),a.stackLimit(),a.revision(),encodeSlots(a.inventory()));}
    private static String encodeSlots(List<Slot> slots){
        return slots.stream().map(s->s.type().name()+":"+s.count()).collect(java.util.stream.Collectors.joining(","));
    }
    private static List<Slot> decodeSlots(String data){
        return Arrays.stream(data.split(",",-1)).map(s->{var f=s.split(":",-1);if(f.length!=2)throw new IllegalArgumentException("slot encoding");return new Slot(Denomination.valueOf(f[0]),Integer.parseInt(f[1]));}).toList();
    }
    private static Event transferEvent(String kind,Receipt r){return Event.of(kind,r.id(),r.tower().value(),r.kind(),r.amount().coins(),r.amount().notes(),r.reference());}
    private Stream<Event> snapshot(){return Stream.concat(accounts.values().stream().map(a->accountEvent("snapshot.treasury.account.v1",a)),receipts.values().stream().map(r->transferEvent("snapshot.treasury.receipt.v1",r)));}
}
