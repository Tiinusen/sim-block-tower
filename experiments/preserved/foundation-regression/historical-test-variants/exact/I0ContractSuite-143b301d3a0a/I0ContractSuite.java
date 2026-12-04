package com.simblocktower.i0;
import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import com.simblocktower.i0.application.*;
import com.simblocktower.i0.scheduler.*;
import java.util.*;

/** Deterministic pure Java tests. NO Minecraft runtime and NO fake R-level claims. */
public final class I0ContractSuite {
    static int checks=0;
    static void yes(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static TowerId tower(int n){return TowerId.parse("00000000-0000-0000-0000-"+String.format("%012d",n));}
    static OperationId op(int n){return OperationId.parse("00000000-0000-0000-0000-"+String.format("%012d",n));}
    static class Store implements WorldMutationGateway.SnapshotStore {
        WorldMutationGateway.Snapshot saved;
        boolean rejectNext;
        public void persist(WorldMutationGateway.Snapshot snap){
            if(rejectNext){rejectNext=false;throw new IllegalStateException("CRASH_DURING_PERSIST");}
            saved=snap;
        }
    }
    static class World implements WorldCellsPort {
        final Map<CellKey,String> blocks=new HashMap<>();
        boolean unloaded,refuse,crashAfterWrite;
        int writes;
        public String readBlock(CellKey c){return unloaded?null:blocks.get(c);}
        public boolean compareWrite(CellKey c,String expected,String newBlock){
            if(refuse||unloaded||!Objects.equals(blocks.get(c),expected))return false;
            blocks.put(c,newBlock);writes++;
            if(crashAfterWrite)throw new IllegalStateException("SIMULATED_PROCESS_CRASH_AFTER_WORLD_WRITE");
            return true;
        }
    }
    static void worldGateway(){
        var s=new Store();var w=new World();var c=new CellKey("minecraft:overworld",10,65,20);
        w.blocks.put(c,"minecraft:air");
        var g=new WorldMutationGateway(s,null);
        yes(g.register(c,tower(1),"minecraft:air").code()==WorldMutationGateway.Code.ACCEPTED,"claim");
        yes(g.register(c,tower(2),"minecraft:air").code()==WorldMutationGateway.Code.REJECTED,"other owner cannot claim");
        var i=new MutationIntent(op(1),tower(1),c,0,"minecraft:air","minecraft:stone");
        yes(g.stage(i).code()==WorldMutationGateway.Code.ACCEPTED,"stage");
        yes(g.stage(i).code()==WorldMutationGateway.Code.PENDING,"duplicate stage no second write");
        yes(g.stage(new MutationIntent(op(1),tower(1),c,0,"minecraft:air","minecraft:glass"))
            .code()==WorldMutationGateway.Code.REJECTED,"operation id cannot change payload");
        yes(g.stage(new MutationIntent(op(2),tower(1),c,0,"minecraft:air","minecraft:dirt"))
            .code()==WorldMutationGateway.Code.PENDING,"exclusive cell lease");
        w.unloaded=true;
        yes(g.advance(op(1),w).code()==WorldMutationGateway.Code.PENDING,"unloaded is pending not air");
        yes(w.writes==0,"no chunk force loads/writes");
        w.unloaded=false;w.refuse=true;
        yes(g.advance(op(1),w).code()==WorldMutationGateway.Code.PENDING,"respect world permission denial");
        yes(w.writes==0,"no refused write");
        w.refuse=false;
        yes(g.advance(op(1),w).code()==WorldMutationGateway.Code.COMPLETED,"readback required");
        yes(w.writes==1,"exactly one physical write");
        yes(g.advance(op(1),w).code()==WorldMutationGateway.Code.COMPLETED,"terminal replay");
        yes(w.writes==1,"no duplicate physical write on replay");
        yes(g.stage(new MutationIntent(op(3),tower(1),c,0,"minecraft:air","minecraft:dirt"))
            .code()==WorldMutationGateway.Code.REJECTED,"stale revision");
        yes(g.stage(new MutationIntent(op(3),tower(1),c,1,"minecraft:stone","minecraft:dirt"))
            .code()==WorldMutationGateway.Code.ACCEPTED,"latest revision");
        w.blocks.put(c,"minecraft:obsidian");
        yes(g.advance(op(3),w).code()==WorldMutationGateway.Code.QUARANTINED,"foreign block must not be overwritten");
        yes(Objects.equals(w.blocks.get(c),"minecraft:obsidian"),"preserve foreign world edits");
        yes(new WorldMutationGateway(s,s.saved).advance(op(1),w).code()==WorldMutationGateway.Code.COMPLETED,
            "persist verified receipt across restart");
    }
    static void crashAfterWrite(){
        var s=new Store();var w=new World();var c=new CellKey("minecraft:the_nether",1,25,5);
        w.blocks.put(c,"minecraft:air");var g=new WorldMutationGateway(s,null);
        g.register(c,tower(1),"minecraft:air");
        var i=new MutationIntent(op(8),tower(1),c,0,"minecraft:air","minecraft:gold_block");
        g.stage(i);w.crashAfterWrite=true;
        try{g.advance(i.id(),w);throw new AssertionError("expected crash");}
        catch(IllegalStateException e){yes(e.getMessage().contains("SIMULATED_PROCESS_CRASH"),"injected crash");}
        var restarted=new WorldMutationGateway(s,s.saved);
        yes(restarted.advance(i.id(),w).code()==WorldMutationGateway.Code.QUARANTINED,
            "matching target after crash is NOT automatically proof of authorship");
        yes(w.writes==1,"crash must not duplicate physical write");
        yes(restarted.advance(i.id(),w).code()==WorldMutationGateway.Code.QUARANTINED,"stable quarantine");
    }
    static void safeRetryAfterIntent(){
        var s=new Store();var w=new World();var c=new CellKey("minecraft:overworld",12,60,8);
        w.blocks.put(c,"minecraft:air");var g=new WorldMutationGateway(s,null);
        g.register(c,tower(1),"minecraft:air");
        var i=new MutationIntent(op(9),tower(1),c,0,"minecraft:air","minecraft:glass");
        g.stage(i);w.refuse=true;g.advance(i.id(),w);
        var recovered=new WorldMutationGateway(s,s.saved);w.refuse=false;
        yes(recovered.advance(i.id(),w).code()==WorldMutationGateway.Code.COMPLETED,
            "retry if original block still present");
    }
    static void outbox(){
        var b=new EffectOutbox(List.of());
        yes(b.queue(op(31),"economy","LOT_CREATED","lot-1"),"new intent");
        yes(!b.queue(op(31),"economy","LOT_CREATED","lot-1"),"replay no duplicate");
        yes(b.pending(2).size()==1,"one pending");
        var recovered=new EffectOutbox(b.snapshot());
        yes(recovered.pending(1).size()==1,"at least once delivery after restart");
        yes(recovered.acknowledge(op(31)),"ack received");
        yes(recovered.pending(3).isEmpty(),"terminal ack stops redelivery");
        boolean invalid=false;
        try{recovered.queue(op(31),"economy","LOT_CREATED","lot-2");}catch(IllegalArgumentException ex){invalid=true;}
        yes(invalid,"cannot reuse id with different value");
    }
    static void scheduler(){
        var q=new BoundedScheduler(List.of());
        for(int i=0;i<12;i++)q.schedule(new BoundedScheduler.Job(op(100+i),tower(i%3+1),10));
        yes(q.due(9,100).isEmpty(),"no early dispatch");
        List<BoundedScheduler.Job> batch=q.due(10,3);
        yes(batch.size()==3,"bounded work budget");
        yes(batch.stream().map(j->j.tower()).distinct().count()==3,"fair first round");
        yes(q.snapshot().size()==9,"remaining jobs retained");
        var reopened=new BoundedScheduler(q.snapshot());
        yes(reopened.due(10,3).size()==3,"restored jobs scheduled");
        yes(reopened.snapshot().size()==6,"bounded continuation");
    }
    public static void main(String[] args){
        worldGateway();crashAfterWrite();safeRetryAfterIntent();outbox();scheduler();
        System.out.println("I0 PURE CONTRACTS PASS: "+checks+" assertions in 5 scenarios; Minecraft/NeoForge NOT_RUN");
    }
}
