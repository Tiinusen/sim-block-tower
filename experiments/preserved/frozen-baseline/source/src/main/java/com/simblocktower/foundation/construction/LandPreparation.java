package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;
import java.util.stream.Stream;

/** One durable cursor per original purchase or newly added adjacent band.
 * Old completed cells never become terrain work again. Pending strips do not block already prepared bands. */
public final class LandPreparation {
    public record Extension(UUID id,UUID parcel,TowerId tower,PreparationBandDelta delta,long floorRevision,long cursor){
        public Extension {Objects.requireNonNull(id);Objects.requireNonNull(parcel);Objects.requireNonNull(tower);Objects.requireNonNull(delta);if(floorRevision<1||cursor<0||cursor>delta.cellCount())throw new IllegalArgumentException("extension state");}
        public boolean complete(){return cursor==delta.cellCount();}
    }
    private final JournalEngine journal;
    private final LandPurchases land;
    private final TowerRegistry towers;
    private final FloorRegistry floors;
    private final CellWorkDriver driver;
    private final Map<UUID,Long> cursors=new HashMap<>();
    private final Map<UUID,Extension> extensions=new LinkedHashMap<>();
    private final Map<UUID,UUID> activeByParcel=new HashMap<>();
    private final Map<UUID,VerticalBand> expandedCoverage=new HashMap<>();
    public LandPreparation(JournalEngine journal,LandPurchases land,TowerRegistry towers,FloorRegistry floors,CellWorkDriver driver){
        this.journal=journal;this.land=land;this.towers=towers;this.floors=floors;this.driver=driver;
        journal.registerModule(new CheckpointModule("land-preparation-v1",Map.of("prep.advance.v1",this::advance,"prep.extend.v1",this::installExtension,"prep.extension.advance.v1",this::advanceExtension),
                Map.of("snapshot.prep.v1",this::restore,"snapshot.prep.extension.v1",this::installExtension),this::snapshot));
    }
    public long cursor(UUID parcel){journal.requireHealthy();requireParcel(parcel);return cursors.getOrDefault(parcel,0L);}
    public boolean complete(UUID parcel){var p=requireParcel(parcel);return cursor(parcel)==p.cellCount();}
    public Optional<Extension> extension(UUID id){journal.requireHealthy();return Optional.ofNullable(extensions.get(id));}
    public Optional<VerticalBand> coveredBand(UUID parcel){
        journal.requireHealthy();var p=requireParcel(parcel);return complete(parcel)?Optional.of(expandedCoverage.getOrDefault(parcel,p.band())):Optional.empty();
    }
    /** Core bootstrap preparation is a separate, still-required workflow. */
    public boolean readyAt(CellKey cell){
        var p=land.parcelAt(cell).orElse(null);return p==null||coveredBand(p.quote().operation()).filter(b->cell.y()>=b.minY()&&cell.y()<b.maxYExclusive()).isPresent();
    }
    public Transition<CellWorkDriver.Step> planStep(UUID parcel,WorldCellsPort world,CellWorkDriver.AccessPort access){
        journal.requirePlanning();var p=requireParcel(parcel);long n=cursor(parcel);
        if(n==p.cellCount())return CellWorkDriver.done(CellWorkDriver.Status.VERIFIED,"PARCEL_ALREADY_PREPARED_NO_REWRITE");
        var work=new CellWorkDriver.Work(CellWorkDriver.Source.LAND_PREPARATION,parcel,p.quote().tower(),p.cellAt(n),p.targetAt(n));
        return confirm(driver.planStep(work,world,access),event("prep.advance.v1",parcel,n+1));
    }
    /** Internal server command after accepted floor registration; the desired band is derived, not caller supplied. */
    public Transition<Optional<Extension>> planRegisterExpansion(UUID id,UUID parcel,long expectedFloorRevision){
        journal.requirePlanning();Objects.requireNonNull(id);var p=requireParcel(parcel);
        var old=extensions.get(id);if(old!=null){if(!old.parcel().equals(parcel)||old.floorRevision()!=expectedFloorRevision)throw new IllegalArgumentException("extension ID reuse");return Transition.done(Optional.of(old));}
        if(activeByParcel.containsKey(parcel))throw new IllegalArgumentException("parcel already has pending expansion");
        var before=coveredBand(parcel).orElseThrow(()->new IllegalArgumentException("base preparation incomplete"));
        var range=floors.range(p.quote().tower());if(range.revision()!=expectedFloorRevision)throw new IllegalArgumentException("stale floor range expansion");var desired=desiredBand(p,range);
        if(desired.equals(before))return Transition.done(Optional.empty());
        var delta=new PreparationBandDelta(p.footprint(),before,desired,p.f0());
        var extension=new Extension(id,parcel,p.quote().tower(),delta,range.revision(),0);
        return Transition.of(Optional.of(extension),extensionEvent("prep.extend.v1",extension));
    }
    public Transition<CellWorkDriver.Step> planExpansionStep(UUID id,WorldCellsPort world,CellWorkDriver.AccessPort access){
        journal.requirePlanning();var extension=requireExtension(id);
        if(extension.complete())return CellWorkDriver.done(CellWorkDriver.Status.VERIFIED,"EXTENSION_ALREADY_PREPARED_NO_REWRITE");
        var delta=extension.delta();long n=extension.cursor();
        var work=new CellWorkDriver.Work(CellWorkDriver.Source.LAND_EXPANSION,id,extension.tower(),delta.cellAt(n),delta.targetAt(n));
        return confirm(driver.planStep(work,world,access),event("prep.extension.advance.v1",id,n+1));
    }
    /** Bounded no-write batching for already correct terrain. Stops at the first non-provable cell. */
    public Transition<Integer> planUnchangedBatch(UUID parcel,int budget,WorldCellsPort port,CellWorkDriver.AccessPort access){
        journal.requirePlanning();var p=requireParcel(parcel);
        return unchanged(parcel,"prep.advance.v1",cursor(parcel),p.cellCount(),budget,n->new CellWorkDriver.Work(CellWorkDriver.Source.LAND_PREPARATION,parcel,p.quote().tower(),p.cellAt(n),p.targetAt(n)),port,access);
    }
    public Transition<Integer> planExpansionUnchangedBatch(UUID id,int budget,WorldCellsPort port,CellWorkDriver.AccessPort access){
        journal.requirePlanning();var e=requireExtension(id);var d=e.delta();
        return unchanged(id,"prep.extension.advance.v1",e.cursor(),d.cellCount(),budget,n->new CellWorkDriver.Work(CellWorkDriver.Source.LAND_EXPANSION,id,e.tower(),d.cellAt(n),d.targetAt(n)),port,access);
    }
    private Transition<Integer> unchanged(UUID id,String cursorKind,long start,long end,int budget,java.util.function.LongFunction<CellWorkDriver.Work> work,WorldCellsPort port,CellWorkDriver.AccessPort access){
        if(budget<1||budget>32)throw new IllegalArgumentException("no-write batch budget");
        var events=new ArrayList<Event>();int count=0;
        for(long n=start;n<end&&count<budget;n++){
            var step=driver.planUnchanged(work.apply(n),port,access);
            if(step.value().status()!=CellWorkDriver.Status.VERIFIED)break;
            events.addAll(step.events());events.add(event(cursorKind,id,n+1));count++;
        }
        return Transition.of(count,events);
    }
    private static Transition<CellWorkDriver.Step> confirm(Transition<CellWorkDriver.Step> step,Event cursor){
        if(step.value().status()!=CellWorkDriver.Status.VERIFIED)return step;
        if(!step.events().isEmpty())throw new IllegalStateException("readback must not carry world write");
        return Transition.of(new CellWorkDriver.Step(CellWorkDriver.Status.PROGRESS,"PREPARATION_CELL_CONFIRMED"),cursor);
    }
    private VerticalBand desiredBand(LandPurchases.Parcel parcel,FloorRegistry.Range range){
        var p=towers.core(parcel.quote().tower().value()).orElseThrow().placement();return TowerGeometry.preparationBand(p,range.lowest(),range.highest());
    }
    private LandPurchases.Parcel requireParcel(UUID id){return land.parcel(id).orElseThrow(()->new IllegalArgumentException("unknown parcel"));}
    private Extension requireExtension(UUID id){var e=extensions.get(id);if(e==null)throw new IllegalArgumentException("unknown extension");return e;}
    private void advance(Event e){var f=e.fields();UUID id=UUID.fromString(f.get(0));long next=Long.parseLong(f.get(1));if(next!=Math.addExact(cursors.getOrDefault(id,0L),1))throw new IllegalStateException("preparation cursor gap");cursors.put(id,next);}
    private void restore(Event e){var f=e.fields();long n=Long.parseLong(f.get(1));if(n<1||cursors.putIfAbsent(UUID.fromString(f.get(0)),n)!=null)throw new IllegalStateException("invalid prep snapshot");}
    private void installExtension(Event event){
        var e=decodeExtension(event);if(extensions.putIfAbsent(e.id(),e)!=null||activeByParcel.containsKey(e.parcel()))throw new IllegalStateException("duplicate or overlapping extension");
        var previous=expandedCoverage.get(e.parcel());if(previous!=null&&!previous.equals(e.delta().before()))throw new IllegalStateException("extension coverage chain");
        if(e.complete())expandedCoverage.put(e.parcel(),e.delta().after());else activeByParcel.put(e.parcel(),e.id());
    }
    private void advanceExtension(Event event){
        var f=event.fields();var old=requireExtension(UUID.fromString(f.get(0)));long n=Long.parseLong(f.get(1));
        if(old.complete()||n!=Math.addExact(old.cursor(),1)||!old.id().equals(activeByParcel.get(old.parcel())))throw new IllegalStateException("extension cursor gap");
        var next=new Extension(old.id(),old.parcel(),old.tower(),old.delta(),old.floorRevision(),n);extensions.put(next.id(),next);
        if(next.complete()){expandedCoverage.put(next.parcel(),next.delta().after());activeByParcel.remove(next.parcel(),next.id());}
    }
    public void validateRestored(){
        for(var e:cursors.entrySet())if(e.getValue()>requireParcel(e.getKey()).cellCount())throw new IllegalStateException("prep cursor outside parcel");
        var prior=new HashMap<UUID,VerticalBand>();var pending=new HashSet<UUID>();
        for(Extension e:extensions.values()){
            var p=requireParcel(e.parcel());validateGeometry(e,p,prior.getOrDefault(e.parcel(),p.band()));
            if(pending.contains(e.parcel()))throw new IllegalStateException("extension after pending strip");
            if(e.complete())prior.put(e.parcel(),e.delta().after());else pending.add(e.parcel());
        }
    }
    private void validateGeometry(Extension e,LandPurchases.Parcel p,VerticalBand previous){
        var range=floors.range(p.quote().tower());var desired=desiredBand(p,range);var d=e.delta();
        if(!complete(e.parcel())||!p.quote().tower().equals(e.tower())||!p.footprint().equals(d.footprint())||p.f0()!=d.f0()||!d.before().equals(previous)||e.floorRevision()>range.revision()||d.after().minY()<desired.minY()||d.after().maxYExclusive()>desired.maxYExclusive())throw new IllegalStateException("invalid restored extension");
    }
    private static Event event(String kind,UUID id,long cursor){return Event.of(kind,id,cursor);}
    private static Event extensionEvent(String kind,Extension e){var d=e.delta();var f=d.footprint();return Event.of(kind,e.id(),e.parcel(),e.tower().value(),f.dimension(),f.minX(),f.maxX(),f.minZ(),f.maxZ(),d.before().minY(),d.before().maxYExclusive(),d.after().minY(),d.after().maxYExclusive(),d.f0(),e.floorRevision(),e.cursor());}
    private static Extension decodeExtension(Event event){var f=event.fields();var d=new PreparationBandDelta(new Footprint(f.get(3),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6)),Integer.parseInt(f.get(7))),new VerticalBand(Integer.parseInt(f.get(8)),Integer.parseInt(f.get(9))),new VerticalBand(Integer.parseInt(f.get(10)),Integer.parseInt(f.get(11))),Integer.parseInt(f.get(12)));return new Extension(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),new TowerId(UUID.fromString(f.get(2))),d,Long.parseLong(f.get(13)),Long.parseLong(f.get(14)));}
    private Stream<Event> snapshot(){return Stream.concat(cursors.entrySet().stream().map(e->event("snapshot.prep.v1",e.getKey(),e.getValue())),extensions.values().stream().map(e->extensionEvent("snapshot.prep.extension.v1",e)));}
}
