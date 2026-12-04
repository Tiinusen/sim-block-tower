package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.business.RoomInputBook.*;
import com.simblocktower.foundation.business.RoomVolumeReadback.Status;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.nio.file.*;
import java.util.*;

/** Actual input facts and ordinary rent frame, with physical world and key/body fixtures.
 * No absent qualification, historical inference or G-U0 acceptance. */
public final class RoomInputSuite {
    private static final UUID SECTION=RoomVolumeSuite.S.id(),ROOM=RoomVolumeSuite.L.office().room();
    private static final SourceKey KEY=new SourceKey(ROOM,1);
    private static final PeriodProof QUAL=(o,k,d)->RevenueProof.QUALIFIED;
    private static int checks,groups;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_ROOM_INPUT "+why);}
    private static RoomVolumeReadback setup(BusinessEconomySuite.H h)throws Exception{
        RoomVolumeSuite.setup(h);RoomVolumeSuite.finish(h,RoomVolumeSuite.S);var p=RoomVolumeSuite.proof(h,h.world);
        h.reject(()->h.r.roomInputs.planObserve(p,0));
        h.run(()->h.r.commissioning.planStep(SECTION,h.world,p));RoomVolumeSuite.receptionAndLease(h,p);return p;
    }
    private static void advance(BusinessEconomySuite.H h,long tick)throws Exception{h.run(()->h.r.calendar.planAdvance(tick,10000,false));ok(h.now()==tick,"exact original cursor");}
    private static void due(BusinessEconomySuite.H h,RoomVolumeReadback p,long observation)throws Exception{var s=h.r.calendar.next().orElseThrow();h.run(()->h.r.roomInputs.planOfficeDue(ROOM,s.generation(),p,observation,QUAL));}
    private static Fact fact(BusinessEconomySuite.H h){return h.r.roomInputs.lastFact(SECTION).orElseThrow();}
    private static void actualInputs(Path dir)throws Exception{
        var f=dir.resolve("input.journal");var cp=dir.resolve("input-checkpoint.journal");var cell=RoomVolumeSuite.L.corridor();
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            var p=setup(h);long now=h.now();var first=h.run(()->h.r.roomInputs.planObserve(p,now));ok(first.status()==Status.MATCH&&fact(h).condition()==Condition.FUNCTIONAL&&fact(h).revision()==1,"complete actual fact");
            long seq=h.r.sequence();h.run(()->h.r.roomInputs.planObserve(p,now+1));ok(h.r.sequence()==seq,"same condition no log growth");
            var base=p.profile();var ext=new TreeMap<com.simblocktower.foundation.core.Ids.CellKey,String>(Comparator.comparing(Object::toString));ext.putAll(base.external());
            var equal=new RoomVolumeReadback(new RoomVolumeReadback.Profile(base.version(),base.section(),ext,base.nodes(),base.edges(),base.walks(),base.functionalStates()),h.r.builds,h.r.routes,h.r.world,h.world);
            ok(equal.profileIdentity().equals(p.profileIdentity()),"map order canonical profile identity");
            var different=new RoomVolumeReadback(new RoomVolumeReadback.Profile("different-profile",base.section(),base.external(),base.nodes(),base.edges(),base.walks(),base.functionalStates()),h.r.builds,h.r.routes,h.r.world,h.world);
            h.reject(()->h.r.roomInputs.planObserve(different,now));
            advance(h,100);h.world.blocks.put(cell,"obsidian");due(h,p,100);ok(fact(h).revision()==2&&fact(h).condition()==Condition.BLOCKED&&fact(h).acceptedAt()==100&&fact(h).observedVanillaTick()==100,"known actual damage at due");
            ok(h.r.cash.source(KEY).orElseThrow().earned()==0&&h.r.cash.pending(new PendingKey(KEY,0)).isEmpty(),"known blocked not operating");
            h.world.unloaded.add(cell);seq=h.r.sequence();var unknown=h.run(()->h.r.roomInputs.planObserve(p,110));ok(unknown.status()==Status.UNAVAILABLE&&fact(h).condition()==Condition.BLOCKED&&h.r.sequence()==seq,"unknown cannot erase known damage");
            advance(h,200);due(h,p,200);ok(h.r.cash.pending(new PendingKey(KEY,1)).isPresent()&&fact(h).revision()==2,"historic blocked fact not an absence certificate");
            h.world.unloaded.clear();h.world.blocks.put(cell,"air");h.run(()->h.r.roomInputs.planObserve(p,250));ok(fact(h).condition()==Condition.FUNCTIONAL&&fact(h).revision()==3&&fact(h).acceptedAt()==200&&fact(h).observedVanillaTick()==250,"physical observation time separate from commit cursor");
            advance(h,300);due(h,p,301);ok(h.r.cash.pending(new PendingKey(KEY,2)).isPresent()&&h.r.cash.source(KEY).orElseThrow().earned()==0,"today's readback cannot answer past due");
            advance(h,400);var series=h.r.calendar.next().orElseThrow();h.reject(()->h.r.roomInputs.planOfficeDue(ROOM,series.generation(),p,400,(o,k,d)->{h.world.blocks.put(cell,"obsidian");return RevenueProof.QUALIFIED;}));
            ok(h.r.cash.nextPeriod(KEY)==3&&fact(h).revision()==3,"changed observation denies whole occurrence frame");h.world.blocks.put(cell,"air");due(h,p,400);
            ok(h.r.cash.source(KEY).orElseThrow().earned()==1000&&h.r.cash.nextPeriod(KEY)==4&&h.r.roomInputs.retainedFacts()==1&&h.world.writes==0,"ordinary current due and bounded fact state");
        }
        try(var store=new FileJournal(f)){var frames=store.readAll();var changed=frames.stream().filter(tx->tx.events().stream().anyMatch(e->e.kind().equals("room.input.v1")&&e.fields().get(6).equals("100"))).toList();ok(changed.size()==1&&changed.getFirst().events().stream().anyMatch(e->e.kind().equals("cash.earn.v1")&&e.fields().get(11).equals("NOT_OPERATING"))&&changed.getFirst().events().stream().anyMatch(e->e.kind().equals("calendar.series.v1")),"damage fact, rent, agenda one durable frame");}
        try(var r=new SimulationRoot(new FileJournal(f))){ok(r.roomInputs.lastFact(SECTION).orElseThrow().revision()==3,"replay last fact");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(fact(h).revision()==3&&fact(h).condition()==Condition.FUNCTIONAL&&h.r.cash.pending(new PendingKey(KEY,1)).isPresent()&&h.r.cash.pending(new PendingKey(KEY,2)).isPresent(),"checkpoint exact fact and original pending");
            var d=h.r.driver(new SimulationDriver.Ports(s->true,QUAL,(x,n)->false,(x,t)->false),Set.of(Mode.WALK),128);
            // No installed resolver on restart: even permissive legacy proof cannot re-authorize a tracked room.
            pump(h,d,500);ok(h.r.cash.pending(new PendingKey(KEY,4)).isPresent()&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"restart without profile producer stays unqualified");
        }
        pass("actual condition, exact due, historical time boundary, partial absence, reprofile rejection, replay/checkpoint and restart denial");
    }
    private static void pump(BusinessEconomySuite.H h,SimulationDriver d,long target){long end=System.nanoTime()+15_000_000_000L;for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError(r);Thread.yield();}}
    private static void driver()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);h.setup(4,4,64);h.lease(4,1,1000,100,100);
            var d=h.r.driver(new SimulationDriver.Ports(s->true,QUAL,(x,n)->false,(x,t)->false),Set.of(Mode.WALK),128);d.installOfficeInputProfiles(r->r.equals(ROOM)?Optional.of(p):Optional.empty());
            pump(h,d,100);ok(fact(h).condition()==Condition.FUNCTIONAL&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"ordinary driver exact due uses current factual input");
            h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");pump(h,d,200);
            ok(fact(h).condition()==Condition.BLOCKED&&h.r.cash.source(KEY).orElseThrow().earned()==1000&&h.source(4,1).earned()==2000,"independent tower unaffected by room damage");
            h.world.unloaded.addAll(p.expected().keySet());pump(h,d,300);ok(h.r.cash.pending(new PendingKey(KEY,2)).isPresent()&&h.source(4,1).earned()==3000,"unknown stays local, no offscreen authorization");
        }
        pass("existing driver, explicit reviewed profile resolver, independent tower");
    }
    private static void logicalWatch()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);h.run(()->h.r.roomInputs.planObserve(p,h.now()));var cell=RoomVolumeSuite.L.corridor();
            var outside=new com.simblocktower.foundation.core.Ids.CellKey(cell.dimension(),cell.x()+1000,cell.y(),cell.z());
            var f=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());
            try(var w=h.r.roomInputs.openDependencyWitness(p).orElseThrow();var overlap=h.r.roomInputs.openDependencyWitness(p).orElseThrow()){
                ok(w.unchanged()&&overlap.unchanged()&&h.r.world.inputWatchMetrics().references()==2*p.expected().size(),"bounded overlapping watches");
                h.run(()->h.r.resources.planMarkPhysicalFence(outside,f));h.run(()->h.r.resources.planReleaseVerifiedFence(outside,f));
                ok(w.unchanged()&&overlap.unchanged(),"unrelated commits do not invalidate");
                h.run(()->h.r.resources.planMarkPhysicalFence(cell,f));ok(!w.unchanged()&&!overlap.unchanged(),"relevant committed fence invalidates both");
                h.run(()->h.r.resources.planReleaseVerifiedFence(cell,f));ok(!w.unchanged()&&!overlap.unchanged(),"fence ABA cannot revive witness");
            }
            ok(h.r.world.inputWatchMetrics().scopes()==0&&h.r.world.inputWatchMetrics().references()==0&&h.r.world.inputWatchMetrics().cellKeys()==0,"release all reverse-index entries");
            try(var w=h.r.roomInputs.openDependencyWitness(p).orElseThrow()){
                var spec=p.profile().section().specs().getFirst();var state=h.r.world.cellState(spec.cell()).orElseThrow();var id=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());
                var intent=new com.simblocktower.foundation.world.MutationIntent(id,state.owner(),spec.cell(),state.revision(),state.expected(),"obsidian");
                var stage=h.run(()->h.r.world.planStage(intent));ok(stage.code()==com.simblocktower.foundation.world.WorldMutationGateway.Code.ACCEPTED,"actual managed cell stage");
                h.run(()->h.r.world.planSupersedePrepared(id,state.owner()));ok(!w.unchanged(),"stage and supersession ABA detected");
                ok(p.current(RoomVolumeSuite.S),"current physical profile unchanged after superseded plan");
            }
            try(var w=h.r.roomInputs.openDependencyWitness(p).orElseThrow()){
                var edge=p.profile().edges().getFirst();h.run(()->h.r.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));
                h.run(()->h.r.routes.planChange(edge.id(),edge.revision()+1,edge.duration(),true));ok(!w.unchanged(),"route revision changes invalidate old profile");
                ok(h.r.roomInputs.openDependencyWitness(p).isEmpty(),"no witness for stale route profile");
            }
            ok(h.r.world.inputWatchMetrics().scopes()==0,"scoped cleanup");
        }
        pass("per-cell dependency watch: unrelated commits, overlapping scope, fence and stage ABA, route revision, bounded cleanup");
    }
    private static void predecessor()throws Exception{
        var f=Files.createTempFile("sbt-i17g-real-", ".checkpoint");try{Files.copy(Path.of("VERIFIERING/compatibility/i17g-k3r3-real-checkpoint.bin"),f,StandardCopyOption.REPLACE_EXISTING);
            try(var r=new SimulationRoot(new FileJournal(f))){ok(r.roomInputs.retainedFacts()==0&&r.world.inputWatchMetrics().scopes()==0,"real predecessor checkpoint adds no synthetic facts or witnesses");
                ok(r.towers.activeCount()==2&&r.logicalBuilds.activeCount()==0,"real K3 receipts remain closed");
                for(long n:new long[]{105,205}){var key=new SourceKey(new UUID(0x5342544b33L,n),1);ok(r.cash.source(key).orElseThrow().earned()==(n==105?2000:3000),"real predecessor cash preserved");}}
        }finally{Files.deleteIfExists(f);}pass("actual I0.17g K3r3 physical journal checkpoint migration");
    }
    private static void ack(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){var p=setup(h);advance(h,100);var next=h.r.calendar.next().orElseThrow();disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var t=h.lane.submit(()->h.r.roomInputs.planOfficeDue(ROOM,next.generation(),p,100,QUAL)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"ambiguous commit");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.roomInputs.lastFact(SECTION).isPresent()==durable&&h.r.cash.source(KEY).isPresent()==durable,"input and cash all-or-none after lost ACK");if(durable)ok(h.r.cash.source(KEY).orElseThrow().earned()==1000,"no duplicate credit");}
        pass("lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-room-input");try{actualInputs(dir);driver();logicalWatch();predecessor();ack(false);ack(true);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("ROOM_INPUT_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
