package com.simblocktower.foundation;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.Code;
import com.simblocktower.foundation.application.*;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import com.simblocktower.foundation.scheduler.OccurrenceRegistry;
import com.simblocktower.foundation.resources.ResourceCoordinator;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Pure JVM, including actual file I/O. No Minecraft or NeoForge assertions. */
public final class FoundationSuite {
    private static int checks, scenarios;
    private static void check(boolean condition,String label){checks++;if(!condition)throw new AssertionError(label);}
    private static void pass(String label){scenarios++;System.out.println("PASS_JVM "+label);}
    static OperationId op(long n){return new OperationId(new UUID(0,n));}
    static TowerId tower(long n){return new TowerId(new UUID(1,n));}
    static CellKey cell(int n){return new CellKey("minecraft:overworld",n,64,0);}
    static MutationIntent intent(long id,long owner,CellKey cell,long revision,String before,String after){return new MutationIntent(op(id),tower(owner),cell,revision,before,after);}
    static final class Disk implements JournalStore {
        final List<Transaction> frames=new ArrayList<>();int calls;int failOn=-1;boolean ambiguous;
        public List<Transaction> readAll(){return List.copyOf(frames);}
        public void append(Transaction t)throws IOException{if(++calls==failOn){if(ambiguous)frames.add(t);throw new IOException("injected journal failure");}frames.add(t);}
        public void close(){}
    }
    static final class World implements WorldCellsPort {
        final Map<CellKey,String> blocks=new HashMap<>();final Set<CellKey> unloaded=new HashSet<>();int writes;long generation=1;boolean refuse,throwAfterWrite,changeGeneration;
        public Observation observe(CellKey c){return unloaded.contains(c)?new Observation(Availability.UNAVAILABLE,null,generation):new Observation(Availability.ENTITY_TICKING,blocks.getOrDefault(c,"air"),generation);}
        public WriteResult compareWrite(MutationIntent i,Observation expected){if(refuse||unloaded.contains(i.cell())||!expected.equals(observe(i.cell())))return WriteResult.REFUSED_NO_WRITE;blocks.put(i.cell(),i.after());writes++;if(changeGeneration)generation++;if(throwAfterWrite)throw new IllegalStateException("unknown after write");return WriteResult.APPLIED;}
    }
    static void rejected(Runnable r,String label){boolean rejected=false;try{r.run();}catch(IllegalStateException|IllegalArgumentException e){rejected=true;}check(rejected,label);}
    static void gateway()throws Exception{
        var d=new Disk();var w=new World();var c=cell(1);var c2=cell(2);var a=intent(1,1,c,0,"air","stone");
        try(var root=new SimulationRoot(d)){
            check(root.world.claim(c,tower(1),"air",w).code()==Code.ACCEPTED,"claim actual");
            check(root.world.claim(c,tower(2),"air",w).code()==Code.REJECTED,"same physical cell different tower");
            check(root.world.claim(c2,tower(2),"air",w).code()==Code.ACCEPTED,"other cell");
            check(root.world.stage(a).code()==Code.ACCEPTED,"stage");
            check(root.world.stage(a).code()==Code.PENDING,"idempotency");
            check(root.world.stage(intent(1,1,c,0,"air","glass")).code()==Code.REJECTED,"payload identity");
            check(root.world.stage(intent(3,1,c,0,"air","glass")).code()==Code.PENDING,"one cell at a time");
            w.unloaded.add(c);check(root.world.advance(a.id(),w).code()==Code.PENDING&&w.writes==0,"no write unloaded");
            var b=intent(2,2,c2,0,"air","stone");root.world.stage(b);check(root.world.advance(b.id(),w).code()==Code.COMPLETED&&w.writes==1,"independent tower advances");
            w.unloaded.remove(c);w.refuse=true;check(root.world.advance(a.id(),w).code()==Code.PENDING&&w.writes==1,"protection refusal");
            w.refuse=false;check(root.world.advance(a.id(),w).code()==Code.COMPLETED&&w.writes==2,"readback after write");
            check(root.world.advance(a.id(),w).code()==Code.COMPLETED&&w.writes==2,"terminal replay");
            check(root.world.stage(intent(4,1,c,0,"air","glass")).code()==Code.REJECTED,"stale revision");
            var b2=intent(5,1,c,1,"stone","glass");root.world.stage(b2);w.blocks.put(c,"foreign");check(root.world.advance(b2.id(),w).code()==Code.QUARANTINED,"foreign conflict");
            check(root.world.stage(intent(6,1,c,1,"stone","dirt")).code()==Code.QUARANTINED,"RED-GW-01");check(w.blocks.get(c).equals("foreign"),"foreign preserved");
        }
        try(var r=new SimulationRoot(d)){check(r.world.stage(intent(7,1,c,1,"stone","dirt")).code()==Code.QUARANTINED,"quarantine persisted");check(r.world.status(a.id()).code()==Code.COMPLETED,"historical receipt persisted");check(r.outbox.pending(10).size()==2,"verified receipts persisted together");}
        pass("RED-GW-01 + unload + global cell identity + local isolation");
    }
    static void advisoryWait()throws Exception{
        var d=new Disk();var w=new World();var a=intent(901,1,cell(901),0,"air","stone");var b=intent(902,2,cell(902),0,"air","stone");
        var blocked=new java.util.concurrent.atomic.AtomicBoolean(true);var actualAllowed=new java.util.concurrent.atomic.AtomicBoolean(true);
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var nativePort=new WorldCellsPort(){
            public Observation observe(CellKey c){return w.observe(c);}
            public WriteReadiness preflight(MutationIntent i,Observation o){calls.incrementAndGet();return i.equals(a)&&blocked.get()?WriteReadiness.WAIT_BODY:WriteReadiness.READY;}
            public WriteResult compareWrite(MutationIntent i,Observation o){return i.equals(a)&&blocked.get()?WriteResult.REFUSED_NO_WRITE:w.compareWrite(i,o);}
        };
        var port=WorldCellsPort.guarded(nativePort,(i,o)->!i.equals(a)||actualAllowed.get());
        try(var r=new SimulationRoot(d)){
            r.world.claim(a.cell(),a.tower(),"air",port);r.world.claim(b.cell(),b.tower(),"air",port);r.world.stage(a);r.world.stage(b);
            int before=d.frames.size();
            for(int n=0;n<1000;n++){var step=r.world.advance(a.id(),port);check(step.code()==Code.PENDING&&step.reason().equals("WAIT_BODY"),"stable wait without attempt");}
            check(calls.get()==1000&&d.frames.size()==before&&w.writes==0&&r.world.operation(a.id()).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED,"no durable attempt, lease or write during wait");
            check(r.world.advance(b.id(),port).code()==Code.COMPLETED&&w.writes==1,"independent tower progresses during stable wait");
        }
        try(var r=new SimulationRoot(d)){
            int before=d.frames.size();check(r.world.advance(a.id(),port).reason().equals("WAIT_BODY")&&d.frames.size()==before,"restart retains original prepared intent, not cached readiness");
            blocked.set(false);actualAllowed.set(false);
            check(r.world.advance(a.id(),port).reason().equals("REFUSED_NO_WRITE")&&d.frames.size()==before+2&&w.writes==1,"ready cannot bypass final domain guard after durable attempt");
            actualAllowed.set(true);check(r.world.advance(a.id(),port).code()==Code.COMPLETED&&w.writes==2,"same original resumes after clearance");
            check(r.world.advance(a.id(),port).code()==Code.COMPLETED&&w.writes==2&&r.outbox.pending(10).size()==2,"no duplicate effect or outbox");
        }
        // Actual obstacle can appear between advisory readiness and the final setter.
        var disk=new Disk();var c=intent(903,1,cell(903),0,"air","stone");try(var r=new SimulationRoot(disk)){
            var race=new WorldCellsPort(){public Observation observe(CellKey k){return w.observe(k);}
                public WriteReadiness preflight(MutationIntent i,Observation o){w.refuse=true;return WriteReadiness.READY;}
                public WriteResult compareWrite(MutationIntent i,Observation o){return w.compareWrite(i,o);}};
            r.world.claim(c.cell(),c.tower(),"air",race);r.world.stage(c);check(r.world.advance(c.id(),race).reason().equals("REFUSED_NO_WRITE")&&w.writes==2,"late body refusal after readiness uses durable no-write recovery");
            check(r.world.operation(c.id()).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED,"race returns to same prepared original");
        }finally{w.refuse=false;}
        pass("write-free readiness: 1000 waits, independent progress, restart, late refusal and same original resume");
    }
    static void faultWindows()throws Exception{
        for(boolean ambiguous:List.of(false,true))for(int cut=0;cut<4;cut++){
            var d=new Disk();var w=new World();var i=intent(20,1,cell(3),0,"air","stone");var r=new SimulationRoot(d);r.world.claim(i.cell(),i.tower(),"air",w);
            if(cut==0){d.ambiguous=ambiguous;d.failOn=d.calls+1;rejected(()->r.world.stage(i),"RED-GW-04 persist failed");}
            else {r.world.stage(i);d.ambiguous=ambiguous;d.failOn=d.calls+(cut==1?1:2);if(cut==3)w.refuse=true;rejected(()->r.world.advance(i.id(),w),"persist fail");}
            check(!r.healthy()&&r.world.status(i.id()).code()==Code.UNKNOWN,"no RAM-only success");
            rejected(()->r.world.advance(i.id(),w),"fenced process cannot continue");
            check(w.writes==(cut==2?1:0),"correct fault window");r.close();w.refuse=false;
            try(var reopened=new SimulationRoot(d)){
                var status=reopened.world.status(i.id()).code();
                if(cut==0&&!ambiguous){check(status==Code.REJECTED,"unpersisted intent not published");reopened.world.stage(i);}
                if(cut==2&&ambiguous){check(status==Code.COMPLETED,"durable receipt discovered only by replay");check(reopened.outbox.pending(10).size()==1,"receipt+outbox atomic");}
                else if((cut==1&&ambiguous)||(cut==2&&!ambiguous)||(cut==3&&!ambiguous)){check(reopened.world.advance(i.id(),w).code()==Code.QUARANTINED,"unresolved attempt quarantined even if before matches");}
                else check(reopened.world.advance(i.id(),w).code()==Code.COMPLETED,"known prepared retry");
                check(w.writes<=1,"at most one mutation");
            }
        }
        pass("RED-GW-03/04 and 8 commit-failure windows, including ambiguous store ACK");
    }
    static void worldUncertainty()throws Exception{
        var d=new Disk();var w=new World();try(var r=new SimulationRoot(d)){
            for(int n=0;n<2;n++){var i=intent(30+n,1,cell(10+n),0,"air","stone");r.world.claim(i.cell(),i.tower(),"air",w);r.world.stage(i);w.throwAfterWrite=n==0;w.changeGeneration=n==1;check(r.world.advance(i.id(),w).code()==Code.QUARANTINED,"unknown write / lifecycle during readback");}
            check(r.outbox.pending(5).isEmpty(),"no false receipt");
        }
        pass("adapter exception and changed chunk generation fence");
    }
    static void scheduler()throws Exception{
        var d=new Disk();DurableScheduler.Claim old;
        try(var r=new SimulationRoot(d)){
            for(int n=1;n<=30;n++)r.scheduler.schedule(new DurableScheduler.Job(op(100+n),tower(n%3+1),5,"work"));
            check(r.scheduler.claimDue(4,5,9,3).isEmpty(),"not early");var a=r.scheduler.claimDue(5,3,3,3);check(a.size()==3&&a.stream().map(c->c.job().tower()).distinct().count()==3,"fair bounded round");old=a.get(0);
            check(r.scheduler.entry(old.job().id()).orElseThrow().state()==DurableScheduler.State.CLAIMED,"RED-SCH-02 durable claim not removed");
            check(r.scheduler.retry(a.get(1),5,20),"local blocker delayed");check(r.scheduler.acknowledge(a.get(2),5),"ack one");
        }
        try(var r=new SimulationRoot(d)){
            check(r.scheduler.entry(old.job().id()).orElseThrow().state()==DurableScheduler.State.READY,"RED-SCH-02 recovered claim");check(!r.scheduler.acknowledge(old,5),"old boot ack refused");
            int count=0;for(int turn=0;turn<40;turn++){var a=r.scheduler.claimDue(5,2,3,2);for(var c:a){check(r.scheduler.acknowledge(c,5),"ack ready");count++;}}
            check(count==28,"remaining ready jobs, blocked not due");var delayed=r.scheduler.claimDue(20,2,3,2);check(delayed.size()==1,"blocked wakes later");var c=delayed.getFirst();check(!r.scheduler.acknowledge(c,22),"expired ack refused");check(r.scheduler.reclaimExpired(22,1)==1,"bounded reclaim");var newer=r.scheduler.claimDue(22,1,3,3).getFirst();check(newer.generation()>c.generation()&&!r.scheduler.acknowledge(c,22),"stale generation");check(r.scheduler.acknowledge(newer,22),"valid token");check(!r.scheduler.schedule(newer.job()),"tombstone protects replay");
        }
        pass("RED-SCH-02 + boot/expiry fencing + fairness + retry isolation");
    }
    static void outbox()throws Exception{
        var d=new Disk();var a=new EffectOutbox.Effect(new EffectOutbox.Key(op(300),"receiver","step"),"TYPE","payload");var b=new EffectOutbox.Effect(new EffectOutbox.Key(op(301),"receiver2","step"),"TYPE","payload");
        try(var r=new SimulationRoot(d)){check(r.outbox.queue(a)&&r.outbox.queue(b),"queue");check(!r.outbox.acknowledge(r.inbox,a.key()),"no ACK before inbox");check(r.outbox.pending(1).getFirst().equals(a)&&r.outbox.pending(1).getFirst().equals(b),"stalled receiver does not starve next");check(r.inbox.accept(a,List.of()),"durable accept");}
        try(var r=new SimulationRoot(d)){check(r.outbox.pending(5).size()==2,"at least once after restart");check(!r.inbox.accept(a,List.of()),"duplicate dedupe");check(r.outbox.acknowledge(r.inbox,a.key()),"ack durable accept");check(r.outbox.pending(5).equals(List.of(b)),"only other pending");check(!r.outbox.queue(a),"effect tombstone");}
        pass("outbox/inbox durable redelivery, ack and fairness");
    }
    static void chunkAndResources()throws Exception{
        try(var r=new SimulationRoot(new Disk())){
            var key=new ChunkObservationGate.Key("minecraft:overworld",10,11);r.chunks.invalidate(key);var old=r.chunks.take(1).getFirst();r.chunks.invalidate(key);check(!r.chunks.publish(old,ChunkObservationGate.State.ENTITY_TICKING),"stale callback");var now=r.chunks.take(1).getFirst();check(r.chunks.publish(now,ChunkObservationGate.State.BLOCK_DATA),"safe later observation");check(r.chunks.permits(now,false)&&!r.chunks.permits(now,true),"data not entity ticking");r.chunks.invalidate(key);check(!r.chunks.permits(now,false),"invalidate immediately");var newer=r.chunks.take(1).getFirst();check(r.chunks.publish(newer,ChunkObservationGate.State.ABSENT)&&!r.chunks.permits(newer,false),"absent blocks writes");
            var a=cell(1);var b=cell(2);var c=cell(3);var first=r.resources.tryAcquire(op(400),Set.of(a,b),0,5).orElseThrow();check(r.resources.tryAcquire(op(401),Set.of(b,c),0,5).isEmpty(),"all or none");var independent=r.resources.tryAcquire(op(402),Set.of(c),0,5).orElseThrow();check(r.resources.valid(independent,0),"independent resource available");r.resources.markPhysicalFence(a,op(400));check(!r.resources.valid(first,1),"actual fence invalidates permit");check(r.resources.tryAcquire(op(403),Set.of(a),10,5).isEmpty(),"no TTL release of physical fence");check(r.resources.tryAcquire(op(404),Set.of(b),10,5).isPresent(),"expired short permit freed");check(r.resources.releaseVerifiedFence(a,op(400)),"verified physical release");check(r.resources.tryAcquire(op(403),Set.of(a),10,5).isPresent(),"safe after release");
        }pass("chunk generation gating and short-vs-physical resource policy");
    }
    static void recoveryAndPeriod() throws Exception {
        var d=new Disk();var w=new World();var i=intent(601,1,cell(60),0,"air","stone");var key=new ChunkObservationGate.Key("minecraft:overworld",3,4);
        ResourceCoordinator.Lease oldLease;ChunkObservationGate.Ticket oldTicket;
        var period=new OccurrenceRegistry.Applied(new OccurrenceRegistry.Key("rent","tower-1/contract-7","1994-01"),"recorded-period");
        try(var r=new SimulationRoot(d)){
            r.world.claim(i.cell(),i.tower(),"air",w);r.world.stage(i);r.resources.markPhysicalFence(i.cell(),op(602));
            check(r.world.advance(i.id(),w).code()==Code.PENDING&&w.writes==0,"physical fence blocks gateway");
            oldLease=r.resources.tryAcquire(op(603),Set.of(cell(61)),0,2).orElseThrow();
            r.chunks.invalidate(key);oldTicket=r.chunks.take(1).getFirst();check(r.occurrences.applyOnce(period,List.of()),"period committed");
            check(!r.occurrences.applyOnce(period,List.of()),"period replay in same session");
        }
        try(var r=new SimulationRoot(d)){
            check(r.resources.fenced(i.cell())&&r.world.advance(i.id(),w).code()==Code.PENDING,"fence survives boot");
            var newLease=r.resources.tryAcquire(op(603),Set.of(cell(61)),0,2).orElseThrow();check(!r.resources.valid(oldLease,0)&&r.resources.valid(newLease,0),"old short lease rejected across boot");
            r.chunks.invalidate(key);var newTicket=r.chunks.take(1).getFirst();check(!r.chunks.publish(oldTicket,ChunkObservationGate.State.ENTITY_TICKING),"old callback boot token rejected");check(r.chunks.publish(newTicket,ChunkObservationGate.State.ENTITY_TICKING),"new token accepted");
            check(r.resources.releaseVerifiedFence(i.cell(),op(602)),"explicit physical release");
            check(r.world.supersedePrepared(i.id(),i.tower()).code()==Code.ACCEPTED,"old prepared plan superseded");check(r.world.advance(i.id(),w).code()==Code.REJECTED&&w.writes==0,"superseded no write");
            var i2=intent(604,1,i.cell(),0,"air","glass");r.world.stage(i2);w.blocks.put(i.cell(),"foreign");check(r.world.advance(i2.id(),w).code()==Code.QUARANTINED,"conflict");
            var resolution=new WorldMutationGateway.Reconciliation(op(605),i.cell(),i.tower(),0,"foreign");
            check(r.world.adoptObserved(resolution,w).code()==Code.ACCEPTED,"explicit readback adoption");check(r.world.status(i2.id()).code()==Code.QUARANTINED&&r.outbox.pending(10).isEmpty(),"old failed operation never credited");check(r.world.adoptObserved(resolution,w).code()==Code.ACCEPTED,"resolution replay");
            check(r.world.stage(intent(606,1,i.cell(),1,"foreign","glass")).code()==Code.ACCEPTED,"new revision ready after explicit recovery");
            check(!r.occurrences.applyOnce(period,List.of()),"period survives boot and clock adjustment");
        }
        pass("persistent safety fence + boot generations + explicit replan/reconciliation + period dedupe");
    }
    static void disk()throws Exception{
        Path dir=Files.createTempDirectory("sbt-i02-");Path file=dir.resolve("journal.bin");var w=new World();var i=intent(500,1,cell(51),0,"air","stone");
        try{
            try(var r=new SimulationRoot(new FileJournal(file))){r.world.claim(i.cell(),i.tower(),"air",w);r.world.stage(i);check(r.world.advance(i.id(),w).code()==Code.COMPLETED,"real file durable receipt");boolean locked=false;try(var second=new FileJournal(file)){}catch(IOException|java.nio.channels.OverlappingFileLockException ex){locked=true;}check(locked,"exclusive journal writer");}
            try(var r=new SimulationRoot(new FileJournal(file))){check(r.world.status(i.id()).code()==Code.COMPLETED,"real file replay");check(r.outbox.pending(1).size()==1,"real outbox replay");w.blocks.put(i.cell(),"air");check(r.world.audit(i.cell(),w).code()==Code.QUARANTINED,"journal/chunk drift fenced");}
            Files.write(file,new byte[]{1,2,3},StandardOpenOption.APPEND);boolean closed=false;try(var r=new SimulationRoot(new FileJournal(file))){}catch(IOException|RuntimeException e){closed=true;}check(closed,"torn frame fails closed");
        }finally{Files.deleteIfExists(file);Files.deleteIfExists(dir);}pass("real file force/reopen/exclusive writer/drift/torn frame");
    }
    static void chunkWatchRetirement(){
        var gate=new ChunkObservationGate();var key=new ChunkObservationGate.Key("minecraft:overworld",12,13);
        gate.invalidate(key);var original=gate.take(1).getFirst();check(gate.publish(original,ChunkObservationGate.State.ENTITY_TICKING),"initial watch");
        var other=new ChunkObservationGate.Key("minecraft:overworld",13,13);gate.invalidate(other);var shared=gate.take(1).getFirst();check(gate.publish(shared,ChunkObservationGate.State.BLOCK_DATA),"independent watch");
        gate.release(key);check(!gate.permits(original,false)&&gate.permits(shared,false),"retirement revokes only final key");
        gate.invalidate(key);var next=gate.take(1).getFirst();check(!gate.publish(original,ChunkObservationGate.State.ENTITY_TICKING),"same key rewatch rejects stale publish");check(gate.publish(next,ChunkObservationGate.State.ENTITY_TICKING)&&!gate.permits(original,false),"no generation ABA");
        gate.release(key);gate.release(other);
        for(int i=0;i<1024;i++){var fresh=new ChunkObservationGate.Key("minecraft:overworld",i,100);gate.invalidate(fresh);gate.release(fresh);}
        check(gate.metrics().tracked()==0&&gate.metrics().pending()==0&&gate.take(64).isEmpty(),"no historical view or pending accumulation");
        gate.invalidate(key);var later=gate.take(1).getFirst();check(later.generation()>next.generation()&&!gate.publish(next,ChunkObservationGate.State.BLOCK_DATA),"generation remains globally monotone after churn");
        gate.release(key);pass("retire and reacquire chunk observations without ABA or retained history");
    }
    public static void main(String[] args)throws Exception{gateway();advisoryWait();faultWindows();worldUncertainty();scheduler();outbox();chunkAndResources();chunkWatchRetirement();recoveryAndPeriod();disk();System.out.println("I0.2a PASS_JVM "+scenarios+" groups / "+checks+" checks; Minecraft NOT_RUN");}
}
