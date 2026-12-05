package com.simblocktower.foundation.tower;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Atomic, paid land registration. Does not grant physical write permission.
 * Whole-width new column intervals; the purchased band is immutable historical geometry. */
public final class LandPurchases {
    public record Quote(UUID operation,TowerId tower,UUID buyer,long coreRevision,long membershipGeneration,int firstX,int lastX,long price,String profile,long floorRevision) {
        public Quote(UUID operation,TowerId tower,UUID buyer,long coreRevision,long membershipGeneration,int firstX,int lastX,long price,String profile){this(operation,tower,buyer,coreRevision,membershipGeneration,firstX,lastX,price,profile,0);}
        public Quote {Objects.requireNonNull(operation);Objects.requireNonNull(tower);Objects.requireNonNull(buyer);com.simblocktower.foundation.core.Ids.text(profile);if(coreRevision<0||floorRevision<0||membershipGeneration<1||firstX>lastX||price<=0)throw new IllegalArgumentException("invalid quote");}
    }
    public record Parcel(Quote quote,TowerGeometry.Footprint footprint,TowerGeometry.VerticalBand band,int f0,int lowestFloor,int highestFloor) {
        public long cellCount(){return Math.multiplyExact(Math.multiplyExact((long)footprint.maxX()-footprint.minX()+1,(long)footprint.maxZ()-footprint.minZ()+1),(long)band.maxYExclusive()-band.minY());}
        /** Stable bounded iteration, never allocates the full volume or says a cell is physically complete. */
        public CellKey cellAt(long n){
            if(n<0||n>=cellCount())throw new IndexOutOfBoundsException("preparation index");
            long width=(long)footprint.maxX()-footprint.minX()+1,depth=(long)footprint.maxZ()-footprint.minZ()+1;
            return new CellKey(footprint.dimension(),Math.toIntExact(footprint.minX()+n%width),Math.toIntExact(band.minY()+n/Math.multiplyExact(width,depth)),Math.toIntExact(footprint.minZ()+(n/width)%depth));
        }
        public String targetAt(long n){return cellAt(n).y()<f0?"minecraft:dirt":"minecraft:air";}
    }
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final TreasuryRecord treasury;
    private final FloorRegistry floors;
    private final Map<UUID,Parcel> parcels=new LinkedHashMap<>();
    public LandPurchases(JournalEngine journal,TowerRegistry towers,TreasuryRecord treasury,FloorRegistry floors){
        this.journal=journal;this.towers=towers;this.treasury=treasury;this.floors=floors;
        journal.registerModule(new CheckpointModule("land-purchases-v1",Map.of("land.buy.v1",this::install,"land.buy.v2",this::install),Map.of("snapshot.land.v1",this::install,"snapshot.land.v2",this::install),this::snapshot));
        journal.registerTransactionValidator(LandPurchases::validateFrame);
    }
    public Optional<Parcel> parcel(UUID id){journal.requireHealthy();return Optional.ofNullable(parcels.get(id));}
    public Optional<Parcel> parcelAt(CellKey cell){journal.requireHealthy();return towers.estate().keyAt(cell).filter(k->!k.initial()).map(k->parcels.get(k.id()));}
    /** Authenticated actor and authoritative, server-priced quote only; no client quote or vanilla write authorization. */
    public Transition<Parcel> planPurchase(TowerRegistry.Actor actor,Quote quote){
        journal.requirePlanning();if(!actor.player().equals(quote.buyer()))throw new IllegalArgumentException("wrong quote holder");
        var old=parcels.get(quote.operation());if(old!=null){if(!old.quote().equals(quote))throw new IllegalArgumentException("purchase ID reuse");return Transition.done(old);}
        if(!towers.membership(actor.player()).map(m->m.tower().equals(quote.tower())&&m.generation()==quote.membershipGeneration()).orElse(false))throw new IllegalArgumentException("tower member required");
        var core=towers.core(quote.tower().value()).orElseThrow();
        if(towers.status(core.id())!=TowerRegistry.CoreStatus.ACTIVE||core.revision()!=quote.coreRevision())throw new IllegalArgumentException("stale/inactive tower");
        var range=floors.range(quote.tower());if(range.revision()!=quote.floorRevision())throw new IllegalArgumentException("stale floor range quote");
        Parcel p=geometry(quote,core.placement(),range.lowest(),range.highest());towers.estate().requireFree(null,p.footprint());
        var payment=treasury.planLandCost(quote.operation(),quote.tower(),quote.price(),"land:"+quote.profile());
        if(payment.events().isEmpty())throw new IllegalStateException("payment without corresponding parcel; reconciliation required");
        var events=new ArrayList<>(payment.events());events.add(event("land.buy.v2",p));return Transition.of(p,events);
    }
    private static Parcel geometry(Quote q,TowerGeometry.Placement p,int lowest,int highest){
        CellKey a=p.local(q.firstX(),0,0),b=p.local(q.lastX(),0,p.template().depth()-1);
        var footprint=new TowerGeometry.Footprint(a.dimension(),Math.min(a.x(),b.x()),Math.max(a.x(),b.x()),Math.min(a.z(),b.z()),Math.max(a.z(),b.z()));
        Parcel result=new Parcel(q,footprint,TowerGeometry.preparationBand(p,lowest,highest),p.origin().y(),lowest,highest);result.cellCount();return result;
    }
    private void install(Event e){
        Parcel p=decode(e);var q=p.quote();var key=new EstateIndex.Key(false,q.operation());
        if(parcels.containsKey(q.operation()))throw new IllegalStateException("duplicate parcel");
        towers.estate().add(key,q.tower(),p.footprint());parcels.put(q.operation(),p);
    }
    /** Cross-module check after replay; snapshot must retain the exact associated payment and geometry. */
    public void validateRestored(){
        journal.requireHealthy();for(Parcel p:parcels.values())validateParcel(p);
        for(var receipt:treasury.landReceipts())if(!parcels.containsKey(receipt.id()))throw new IllegalStateException("land payment without parcel");
    }
    private void validateParcel(Parcel p){
        var q=p.quote();var c=towers.core(q.tower().value()).orElseThrow();var payment=treasury.receipt(q.operation()).orElseThrow();
        if(towers.status(c.id())!=TowerRegistry.CoreStatus.ACTIVE||c.revision()!=q.coreRevision()||!geometry(q,c.placement(),p.lowestFloor(),p.highestFloor()).equals(p))throw new IllegalStateException("invalid restored parcel geometry");
        var current=floors.range(q.tower());
        if(q.floorRevision()>current.revision()||p.lowestFloor()<current.lowest()||p.highestFloor()>current.highest())throw new IllegalStateException("purchase references unregistered floor span");
        requireMatchingPayment(q,payment);
    }
    private static void requireMatchingPayment(Quote q,TreasuryRecord.Receipt payment){
        if(payment.kind()!=TreasuryRecord.Kind.LAND_COST||!payment.id().equals(q.operation())||!payment.tower().equals(q.tower())||payment.amount().value()!=q.price()||!payment.reference().equals("land:"+q.profile()))throw new IllegalArgumentException("parcel without matching payment");
    }
    private static boolean isPurchase(Event e){return e.kind().equals("land.buy.v1")||e.kind().equals("land.buy.v2");}
    private static void validateFrame(List<Event> frame){
        if(frame.stream().noneMatch(e->isPurchase(e)||e.kind().equals("treasury.transfer.v1")))return;
        var payments=new HashMap<UUID,TreasuryRecord.Receipt>();var purchases=new HashMap<UUID,Quote>();
        for(Event e:frame){
            TreasuryRecord.landCostFrom(e).ifPresent(r->{if(payments.putIfAbsent(r.id(),r)!=null)throw new IllegalArgumentException("duplicate debit in frame");});
            if(isPurchase(e)){var q=decode(e).quote();if(purchases.putIfAbsent(q.operation(),q)!=null)throw new IllegalArgumentException("duplicate land in frame");}
        }
        if(!payments.keySet().equals(purchases.keySet()))throw new IllegalArgumentException("payment and purchase must share frame");
        for(var e:purchases.entrySet())requireMatchingPayment(e.getValue(),payments.get(e.getKey()));
    }
    private static Event event(String kind,Parcel p){var q=p.quote();var f=p.footprint();return Event.of(kind,q.operation(),q.tower().value(),q.buyer(),q.coreRevision(),q.membershipGeneration(),q.firstX(),q.lastX(),q.price(),q.profile(),f.dimension(),f.minX(),f.maxX(),f.minZ(),f.maxZ(),p.band().minY(),p.band().maxYExclusive(),p.f0(),q.floorRevision(),p.lowestFloor(),p.highestFloor());}
    private static Parcel decode(Event e){var f=e.fields();if(f.size()!=17&&f.size()!=20)throw new IllegalArgumentException("land schema");var q=new Quote(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),Long.parseLong(f.get(4)),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6)),Long.parseLong(f.get(7)),f.get(8),f.size()==17?0:Long.parseLong(f.get(17)));return new Parcel(q,new TowerGeometry.Footprint(f.get(9),Integer.parseInt(f.get(10)),Integer.parseInt(f.get(11)),Integer.parseInt(f.get(12)),Integer.parseInt(f.get(13))),new TowerGeometry.VerticalBand(Integer.parseInt(f.get(14)),Integer.parseInt(f.get(15))),Integer.parseInt(f.get(16)),f.size()==17?0:Integer.parseInt(f.get(18)),f.size()==17?0:Integer.parseInt(f.get(19)));}
    private Stream<Event> snapshot(){return parcels.values().stream().map(p->event("snapshot.land.v2",p));}
}
