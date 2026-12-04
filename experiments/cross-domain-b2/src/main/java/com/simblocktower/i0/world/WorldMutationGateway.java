package com.simblocktower.i0.world;
import com.simblocktower.i0.core.*;
import java.util.*;

/** I0 proof of one authoritative logical writer and an explicit crash-safe intention.
 * No Minecraft access here. A NeoForge adapter plus durable SavedData store remain UNIMPLEMENTED.
 * IMPORTANT: a world write seen after a crash, without a durable receipt, is QUARANTINED.
 * We refuse to manufacture a physical success from a matching block alone.
 */
public final class WorldMutationGateway {
    public enum Phase { PREPARED, ATTEMPTED, VERIFIED, QUARANTINED }
    public enum Code { ACCEPTED, PENDING, COMPLETED, REJECTED, QUARANTINED }
    public record Result(Code code,String reason) {}
    public record OwnedCell(TowerId owner,long revision,String expectedBlock) {
        public OwnedCell { if(owner==null||revision<0||expectedBlock==null)throw new IllegalArgumentException(); }
    }
    public record Record(MutationIntent intent,Phase phase,String detail) {}
    public record Snapshot(Map<CellKey,OwnedCell> cells,Map<OperationId,Record> operations) {
        public Snapshot { cells=Map.copyOf(cells); operations=Map.copyOf(operations); }
    }
    public interface SnapshotStore { void persist(Snapshot snapshot); }
    private final SnapshotStore store;
    private final Map<CellKey,OwnedCell> cells=new HashMap<>();
    private final Map<OperationId,Record> operations=new HashMap<>();
    public WorldMutationGateway(SnapshotStore store,Snapshot snapshot){
        this.store=Objects.requireNonNull(store);
        if(snapshot!=null){cells.putAll(snapshot.cells());operations.putAll(snapshot.operations());}
    }
    public Snapshot snapshot(){return new Snapshot(cells,operations);}
    private void persist(){store.persist(snapshot());}
    public Result register(CellKey cell,TowerId owner,String initiallyObservedBlock){
        Objects.requireNonNull(cell);Objects.requireNonNull(owner);
        if(initiallyObservedBlock==null||initiallyObservedBlock.isBlank())throw new IllegalArgumentException();
        OwnedCell old=cells.get(cell);
        if(old!=null)return old.owner().equals(owner)&&old.expectedBlock().equals(initiallyObservedBlock)
            ?new Result(Code.COMPLETED,"ALREADY_CLAIMED"):new Result(Code.REJECTED,"CELL_OWNED_OR_CHANGED");
        cells.put(cell,new OwnedCell(owner,0,initiallyObservedBlock));persist();
        return new Result(Code.ACCEPTED,"CELL_CLAIM_RECORDED_NOT_PHYSICAL_PROOF");
    }
    public Result stage(MutationIntent intent){
        Record existing=operations.get(intent.id());
        if(existing!=null)return existing.intent().equals(intent)?status(existing):
            new Result(Code.REJECTED,"OPERATION_ID_REUSED_FOR_DIFFERENT_INTENT");
        OwnedCell owner=cells.get(intent.cell());
        if(owner==null||!owner.owner().equals(intent.tower()))return new Result(Code.REJECTED,"UNCLAIMED_OR_OTHER_OWNER");
        if(owner.revision()!=intent.expectedRevision()||!owner.expectedBlock().equals(intent.before()))
            return new Result(Code.REJECTED,"STALE_REVISION_OR_WRONG_EXPECTED_BLOCK");
        if(operations.values().stream().anyMatch(r->r.intent().cell().equals(intent.cell()) &&
           r.phase()!=Phase.VERIFIED&&r.phase()!=Phase.QUARANTINED))
            return new Result(Code.PENDING,"ANOTHER_OPERATION_LEASES_CELL");
        operations.put(intent.id(),new Record(intent,Phase.PREPARED,"INTENT_PERSISTED"));persist();
        return new Result(Code.ACCEPTED,"INTENT_PERSISTED_NO_WORLD_WRITE_YET");
    }
    private Result status(Record r){return switch(r.phase()){
        case PREPARED,ATTEMPTED -> new Result(Code.PENDING,r.detail());
        case VERIFIED -> new Result(Code.COMPLETED,r.detail());
        case QUARANTINED -> new Result(Code.QUARANTINED,r.detail());
    };}
    private Result quarantine(MutationIntent i,String reason){
        operations.put(i.id(),new Record(i,Phase.QUARANTINED,reason));persist();
        return new Result(Code.QUARANTINED,reason);
    }
    /** Attempt only after durable PREPARED; persist ATTEMPTED before physical mutation. */
    public Result advance(OperationId id,WorldCellsPort world){
        Objects.requireNonNull(world);
        Record r=operations.get(id);
        if(r==null)return new Result(Code.REJECTED,"UNKNOWN_OPERATION");
        if(r.phase()==Phase.VERIFIED||r.phase()==Phase.QUARANTINED)return status(r);
        MutationIntent i=r.intent(); OwnedCell c=cells.get(i.cell());
        if(c==null||c.revision()!=i.expectedRevision()||!c.owner().equals(i.tower()))
            return quarantine(i,"CELL_AUTHORITY_CHANGED");
        String actual=world.readBlock(i.cell());
        if(actual==null)return new Result(Code.PENDING,"CHUNK_UNLOADED_NO_FORCED_LOAD");
        if(!actual.equals(i.before()))return quarantine(i,
            r.phase()==Phase.ATTEMPTED&&actual.equals(i.after())
                ?"CRASH_WINDOW_NEW_BLOCK_UNPROVEN_QUARANTINE":"FOREIGN_WORLD_EDIT");
        operations.put(id,new Record(i,Phase.ATTEMPTED,"WRITE_INTENT_DURABLE"));persist();
        if(!world.compareWrite(i.cell(),i.before(),i.after()))
            return new Result(Code.PENDING,"WORLD_WRITE_REFUSED_OR_CONCURRENT_CHANGE");
        String observed=world.readBlock(i.cell());
        if(!i.after().equals(observed))return observed==null
            ?new Result(Code.PENDING,"WORLD_UNAVAILABLE_AFTER_WRITE"):
            quarantine(i,"WRITE_READBACK_MISMATCH");
        // VERIFIED and revision increment are committed in ONE snapshot.
        cells.put(i.cell(),new OwnedCell(i.tower(),c.revision()+1,i.after()));
        operations.put(id,new Record(i,Phase.VERIFIED,"PHYSICAL_READBACK_CONFIRMED"));persist();
        return new Result(Code.COMPLETED,"PHYSICAL_READBACK_CONFIRMED");
    }
}
