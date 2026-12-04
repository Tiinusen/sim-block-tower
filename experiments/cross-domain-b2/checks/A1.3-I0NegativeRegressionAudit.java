import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import com.simblocktower.i0.scheduler.*;
import java.util.*;

/** Intentionally reproduces known unsafe edges in ORIGINAL I0-v0.1 code.
 * A "REPRODUCED" line is a RED safety finding, NOT a product PASS.
 * Pure Java only; no NeoForge runtime.
 */
public final class I0NegativeRegressionAudit {
    static int findings=0;
    static TowerId tower(int n){return TowerId.parse("00000000-0000-0000-0000-"+String.format("%012d",n));}
    static OperationId op(int n){return OperationId.parse("00000000-0000-0000-0000-"+String.format("%012d",n));}
    static void reproduced(boolean yes, String label){
        if(!yes)throw new AssertionError("EXPECTED_BASELINE_GAP_NO_LONGER_PRESENT: "+label);
        findings++;System.out.println("REPRODUCED_BASELINE_GAP " + findings + ": " + label);
    }
    static final class Store implements WorldMutationGateway.SnapshotStore {
        WorldMutationGateway.Snapshot saved;int calls;int failOn=-1;
        public void persist(WorldMutationGateway.Snapshot snapshot){
            calls++;if(calls==failOn)throw new IllegalStateException("INJECTED_PERSIST_FAILURE");
            saved=snapshot;
        }
    }
    static final class World implements WorldCellsPort {
        final Map<CellKey,String> blocks=new HashMap<>();int writes;
        public String readBlock(CellKey c){return blocks.get(c);}
        public boolean compareWrite(CellKey c,String before,String after){
            if(!Objects.equals(blocks.get(c),before))return false;
            blocks.put(c,after);writes++;return true;
        }
    }
    static void quarantineDoesNotFenceCell(){
        Store s=new Store();World w=new World();CellKey c=new CellKey("minecraft:overworld",12,64,9);
        w.blocks.put(c,"minecraft:air");
        WorldMutationGateway g=new WorldMutationGateway(s,null);
        g.register(c,tower(1),"minecraft:air");
        g.stage(new MutationIntent(op(100),tower(1),c,0,"minecraft:air","minecraft:stone"));
        w.blocks.put(c,"minecraft:obsidian");
        WorldMutationGateway.Result q=g.advance(op(100),w);
        WorldMutationGateway.Result admitted=g.stage(new MutationIntent(op(101),tower(1),c,0,"minecraft:air","minecraft:glass"));
        reproduced(q.code()==WorldMutationGateway.Code.QUARANTINED && admitted.code()==WorldMutationGateway.Code.ACCEPTED,
            "A quarantined cell can still admit a new staged operation before reconciliation");
    }
    static void lostSchedulerJob(){
        BoundedScheduler q=new BoundedScheduler(List.of());
        q.schedule(new BoundedScheduler.Job(op(200),tower(1),10));
        List<BoundedScheduler.Job> claimed=q.due(10,1);
        // crash here: recovering from post-claim persisted snapshot has no leased entry
        BoundedScheduler resumed=new BoundedScheduler(q.snapshot());
        reproduced(claimed.size()==1 && resumed.snapshot().isEmpty(),
            "due() removes in-flight work before driver has a durable CLAIM/ACK");
    }
    static void phantomVerifiedOnPersistFailure(){
        Store s=new Store();World w=new World();CellKey c=new CellKey("minecraft:overworld",30,64,9);
        w.blocks.put(c,"minecraft:air");
        WorldMutationGateway g=new WorldMutationGateway(s,null);
        g.register(c,tower(1),"minecraft:air");
        g.stage(new MutationIntent(op(300),tower(1),c,0,"minecraft:air","minecraft:stone"));
        s.failOn=s.calls+2; // ATTEMPTED persists, but VERIFIED+revision persist throws
        boolean threw=false;
        try{g.advance(op(300),w);}catch(IllegalStateException expected){threw=true;}
        WorldMutationGateway.Result local=g.advance(op(300),w);
        WorldMutationGateway.Snapshot durable=s.saved;
        WorldMutationGateway.Record diskRecord=durable.operations().get(op(300));
        reproduced(threw && local.code()==WorldMutationGateway.Code.COMPLETED &&
             diskRecord.phase()==WorldMutationGateway.Phase.ATTEMPTED && w.writes==1,
            "same-process gateway reports COMPLETED after VERIFIED persist failed; disk still ATTEMPTED");
    }
    static void unpersistedStagedOperationLivesInMemory(){
        Store s=new Store();World w=new World();CellKey c=new CellKey("minecraft:overworld",44,64,9);
        w.blocks.put(c,"minecraft:air");
        WorldMutationGateway g=new WorldMutationGateway(s,null);
        g.register(c,tower(1),"minecraft:air");
        s.failOn=s.calls+1;
        MutationIntent intent=new MutationIntent(op(400),tower(1),c,0,"minecraft:air","minecraft:stone");
        boolean threw=false;
        try{g.stage(intent);}catch(IllegalStateException expected){threw=true;}
        WorldMutationGateway.Result sameProcess=g.stage(intent);
        WorldMutationGateway restarted=new WorldMutationGateway(s,s.saved);
        WorldMutationGateway.Result afterRestart=restarted.stage(intent);
        reproduced(threw && sameProcess.code()==WorldMutationGateway.Code.PENDING &&
            afterRestart.code()==WorldMutationGateway.Code.ACCEPTED,
            "failed PREPARED persist mutates RAM; same-process and restarted states disagree");
    }
    public static void main(String[] args){
        quarantineDoesNotFenceCell();lostSchedulerJob();phantomVerifiedOnPersistFailure();
        unpersistedStagedOperationLivesInMemory();
        System.out.println("REPRODUCED "+findings+" distinct I0-v0.1 safety gaps. " +
            "No fixes applied, no Minecraft claims. These are NOT product PASSes.");
    }
}
