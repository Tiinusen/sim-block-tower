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
    private static final class HeldDisk implements JournalStore {
        final FoundationSuite.Disk disk=new FoundationSuite.Disk();
        volatile java.util.concurrent.CountDownLatch entered,release;
        void hold(){entered=new java.util.concurrent.CountDownLatch(1);release=new java.util.concurrent.CountDownLatch(1);}
        public List<Transaction> readAll(){return disk.readAll();}
        public void append(Transaction tx)throws java.io.IOException{
            var gate=entered;if(gate!=null){gate.countDown();try{if(!release.await(10,java.util.concurrent.TimeUnit.SECONDS))throw new java.io.IOException("held input fixture deadline");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.io.IOException(e);}entered=null;}disk.append(tx);
        }
        public void close(){}
    }
    private static SimulationDriver inputDriver(BusinessEconomySuite.H h,RoomVolumeReadback p){
        var d=h.r.driver(new SimulationDriver.Ports(s->true,QUAL,(x,n)->false,(x,t)->false),Set.of(Mode.WALK),128);
        d.installOfficeInputProfiles(r->r.equals(ROOM)?Optional.of(p):Optional.empty());return d;
    }
    private static void orderedCatchup()throws Exception{
        var store=new HeldDisk();try(var h=new BusinessEconomySuite.H(store)){
            var p=setup(h);h.setup(4,4,64);h.lease(4,1,1000,100,100);var d=inputDriver(h,p);var cell=RoomVolumeSuite.L.corridor();
            try(var inbox=d.enableOrderedRoomInputs(3);var source=inbox.register(p)){
                var outside=new com.simblocktower.foundation.core.Ids.CellKey(cell.dimension(),cell.x()+1000,cell.y(),cell.z());var op=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());
                store.hold();var t=h.lane.submit(()->h.r.resources.planMarkPhysicalFence(outside,op)).orElseThrow();h.lane.pump();
                try{
                    ok(store.entered.await(3,java.util.concurrent.TimeUnit.SECONDS)&&t.state()==AsyncCommandLane.State.PERSISTING,"real disk append in flight");
                    h.world.blocks.put(cell,"obsidian");ok(source.capture(100)==RoomInputInbox.Offer.QUEUED,"actual physical sample while committed projection unavailable");
                    ok(d.pump(100,10000).state()==SimulationDriver.State.WORKING,"seal Post during pending ACK");
                    ok(source.capture(100)==RoomInputInbox.Offer.LATE_OR_REWOUND,"sealed time refuses late sample");
                    h.world.blocks.put(cell,"air");ok(source.capture(150)==RoomInputInbox.Offer.QUEUED,"intermediate actual restoration before any due");
                    
                    ok(source.capture(200)==RoomInputInbox.Offer.QUEUED,"functional due captured");
                    ok(source.capture(200)==RoomInputInbox.Offer.DUPLICATE,"duplicate invalidates that sample, not other times");
                    h.world.blocks.put(cell,"obsidian");ok(source.capture(250)==RoomInputInbox.Offer.FULL,"bounded explicit backpressure");
                    ok(inbox.metrics().queued()==3,"bounded queue while disk stalled");h.world.blocks.put(cell,"air");
                }finally{store.release.countDown();}
                pump(h,d,300);
                ok(inbox.metrics().queued()==0&&inbox.metrics().applied()==2&&inbox.metrics().discarded()==1,"consume only after ACK/no-write install");
                ok(fact(h).condition()==Condition.FUNCTIONAL&&fact(h).acceptedAt()==150&&fact(h).observedVanillaTick()==150,"real intermediate input barrier not skipped by calendar jump");
                ok(h.r.cash.pending(new PendingKey(KEY,0)).isEmpty(),"exact captured blocked due classified not operating");
                ok(h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"historical functional read is NOT positive authority");
                ok(h.r.cash.source(KEY).orElseThrow().earned()==1000&&h.source(4,1).earned()==3000,"current due and other tower progress, no backdated positive rent");
                ok(source.capture(299)==RoomInputInbox.Offer.LATE_OR_REWOUND,"rewound clock cannot insert a historical sample");
            }
            ok(h.r.world.inputWatchMetrics().references()==0&&h.r.world.inputWatchMetrics().scopes()==0,"bounded inbox release");
        }
        var frames=store.disk.readAll();var inputs=frames.stream().flatMap(t->t.events().stream()).filter(e->e.kind().equals("room.input.v1")).toList();
        ok(inputs.size()==2&&inputs.get(0).fields().get(5).equals("100")&&inputs.get(1).fields().get(5).equals("150"),"journal records original input order at original cursors");
        try(var r=new SimulationRoot(store.disk)){ok(r.roomInputs.lastFact(SECTION).orElseThrow().acceptedAt()==150&&r.cash.pending(new PendingKey(KEY,1)).isPresent(),"replay actual ordered inputs and original due");}
        pass("held ACK: actual Post samples, non-due calendar barrier, exact negative due, positive historical denial, backpressure, independent tower and replay");
    }
    private static void orderedInvalidation()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);var d=inputDriver(h,p);var cell=RoomVolumeSuite.L.corridor();var op=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());
            try(var inbox=d.enableOrderedRoomInputs(4)){
                try(var source=inbox.register(p)){
                    h.world.blocks.put(cell,"obsidian");h.world.unloaded.add(p.expected().keySet().stream().filter(c->!c.equals(cell)).findFirst().orElseThrow());
                    ok(source.capture(50)==RoomInputInbox.Offer.INCOMPLETE,"partial physical read cannot queue fact");h.world.unloaded.clear();
                    ok(source.capture(50)==RoomInputInbox.Offer.QUEUED,"complete physical damage");
                    h.run(()->h.r.resources.planMarkPhysicalFence(cell,op));h.run(()->h.r.resources.planReleaseVerifiedFence(cell,op));
                    pump(h,d,99);ok(inbox.metrics().discarded()==1&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"logical ABA invalidates queued capture, other work advances");
                }
                try(var source=inbox.register(p)){
                    ok(source.capture(100)==RoomInputInbox.Offer.QUEUED,"explicit fresh dependency registration");
                    h.world.unloaded.addAll(p.expected().keySet());pump(h,d,200);
                    ok(fact(h).condition()==Condition.BLOCKED&&fact(h).acceptedAt()==100,"known damage survives real sample loss before processing");
                    ok(h.r.cash.pending(new PendingKey(KEY,0)).isEmpty()&&h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"exact blocked sample only, not an absence certificate for later due");
                    h.world.unloaded.clear();h.world.blocks.put(cell,"air");ok(source.capture(250)==RoomInputInbox.Offer.QUEUED,"new actual read after rejoin");
                    pump(h,d,300);ok(fact(h).revision()==2&&fact(h).acceptedAt()==250&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"rejoin restoration and current rent without duplicate");
                }
            }
        }
        pass("partial read, logical ABA, invalid scope cleanup/rebind, unchunking after capture, no inferred future negative or positive authority");
    }
    private static void changedPartialInput()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);var d=inputDriver(h,p);var cell=RoomVolumeSuite.L.corridor();
            var absent=p.expected().keySet().stream().filter(c->(c.x()>>4)!=(cell.x()>>4)).toList();ok(!absent.isEmpty(),"distinct chunk in profile");
            try(var inbox=d.enableOrderedRoomInputs(4);var source=inbox.register(p)){
                h.world.unloaded.addAll(absent);ok(source.captureChanged(50)==RoomInputInbox.Offer.INCOMPLETE,"partial healthy subset never establishes functionality");
                h.world.blocks.put(cell,"obsidian");ok(source.captureChanged(100)==RoomInputInbox.Offer.QUEUED,"stable loaded blocker while other chunk absent");
                ok(source.captureChanged(100)==RoomInputInbox.Offer.UNCHANGED,"same-state repeat does not duplicate sample");
                ok(p.completeCheck(p.profile().section()).status()==Status.UNAVAILABLE,"old strict complete read unchanged");
                ok(!source.refresh(),"queued input cannot cross binding");pump(h,d,100);
                ok(fact(h).condition()==Condition.BLOCKED&&fact(h).acceptedAt()==100&&h.r.cash.pending(new PendingKey(KEY,0)).isEmpty(),"exact current partial negative settles ordinary occurrence");
                ok(h.r.cash.source(KEY).orElseThrow().earned()==0,"partial blocker no revenue");
                h.world.blocks.put(cell,"air");ok(source.captureChanged(150)==RoomInputInbox.Offer.INCOMPLETE,"partial restoration not function");
                h.world.unloaded.addAll(p.expected().keySet());pump(h,d,200);
                ok(fact(h).condition()==Condition.BLOCKED&&h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"known damage retained, no inferred future negative authority");
                h.world.unloaded.clear();ok(source.captureChanged(250)==RoomInputInbox.Offer.QUEUED,"full rejoin captures real restoration");pump(h,d,300);
                ok(fact(h).condition()==Condition.FUNCTIONAL&&fact(h).acceptedAt()==250&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"rejoin then exact ordinary current due");
                ok(source.captureChanged(300)==RoomInputInbox.Offer.UNCHANGED,"unchanged frozen observation no duplicate");
                h.world.blocks.put(cell,"obsidian");ok(source.captureChanged(300)==RoomInputInbox.Offer.LATE_OR_REWOUND&&source.inputGap(),"new same-time observation explicitly refused and scope gap retained");
                var op=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());h.run(()->h.r.resources.planMarkPhysicalFence(cell,op));
                ok(!source.refresh()&&inbox.tracks(SECTION),"unsafe refresh preserves old registration, no legacy fallback");
                h.run(()->h.r.resources.planReleaseVerifiedFence(cell,op));ok(source.refresh()&&inbox.tracks(SECTION)&&!source.inputGap(),"explicit renewed logical witness after ABA");
                ok(h.r.world.inputWatchMetrics().scopes()==1,"refresh replaces rather than leaks witness");
                ok(source.captureChanged(400)==RoomInputInbox.Offer.QUEUED,"new binding fresh capture");pump(h,d,400);
                ok(fact(h).condition()==Condition.BLOCKED&&fact(h).acceptedAt()==400&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"new actual blockage no duplicate revenue");
            }
            ok(h.r.world.inputWatchMetrics().scopes()==0,"producer scope cleanup");
        }
        pass("change-only ingress, stable partial blocker, incomplete restoration, exact due, rejoin and renewed binding");
    }
    private static RoomVolumeReadback secondRoom(BusinessEconomySuite.H h)throws Exception{
        var tower=new com.simblocktower.foundation.core.Ids.TowerId(new UUID(918,1));var host=new com.simblocktower.foundation.tower.TowerRegistry.Actor(new UUID(918,2),true);var member=new com.simblocktower.foundation.tower.TowerRegistry.Actor(new UUID(918,3),false);
        var origin=new com.simblocktower.foundation.core.Ids.CellKey("world",319,64,1);var layout=OfficeProbeLayout.create(tower,new UUID(918,4),new UUID(918,5),origin,"fixture_lower","fixture_upper");
        var section=layout.profile().section();h.run(()->h.r.towers.planIssue(host,tower.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,tower.value(),0,"Independent observed room",new com.simblocktower.foundation.tower.TowerGeometry.Placement(new com.simblocktower.foundation.core.Ids.CellKey("world",318,64,0),com.simblocktower.foundation.tower.TowerGeometry.Facing.NORTH,new com.simblocktower.foundation.tower.TowerGeometry.Template(20,10,5,10),new com.simblocktower.foundation.tower.TowerGeometry.HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));for(var n:layout.profile().nodes())h.run(()->h.r.routes.planNode(n));for(var e:layout.profile().edges())h.run(()->h.r.routes.planEdge(e));
        h.run(()->h.r.builds.planRegister(section));h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(layout.office())));
        var p=new RoomVolumeReadback(layout.profile(),h.r.builds,h.r.routes,h.r.world,h.world);h.world.blocks.putAll(p.expected());RoomVolumeSuite.finish(h,section);
        h.run(()->h.r.commissioning.planStep(section.id(),h.world,p));return p;
    }
    private static void sharedCalendarBoundary()throws Exception{
        var disk=new FoundationSuite.Disk();try(var h=new BusinessEconomySuite.H(disk)){
            var p=setup(h);var b=secondRoom(h);var cell=RoomVolumeSuite.L.corridor();
            try(var inbox=h.r.roomInputs.orderedInbox(4);var aSource=inbox.register(p);var bSource=inbox.register(b)){
                h.world.blocks.put(cell,"obsidian");ok(aSource.capture(75)==RoomInputInbox.Offer.QUEUED&&bSource.capture(75)==RoomInputInbox.Offer.QUEUED,"independent actual inputs at same time");
                ok(h.run(()->h.r.calendar.planAcceleratedAdvance(1000,1000,false))==75,"shared calendar clamps sleep advance even before input seal");
                ok(inbox.awaitingSeal(75)&&!inbox.ready(75),"unsealed input cannot be planned");h.reject(()->h.r.roomInputs.planObserve(p,75));inbox.seal(75);
                var batch=h.run(()->inbox.planBatch(32));ok(batch.applied()==2&&batch.discarded()==0&&batch.receipts().size()==2,"batch two independent sections");
                ok(disk.frames.getLast().events().size()==2&&disk.frames.getLast().events().stream().allMatch(e->e.kind().equals("room.input.v1")),"one frame for same-tick independent inputs");
                ok(fact(h).condition()==Condition.BLOCKED&&h.r.roomInputs.lastFact(b.profile().section().id()).orElseThrow().condition()==Condition.FUNCTIONAL,"different conditions preserved independently");h.reject(()->h.r.roomInputs.planObserve(p,150));
                ok(aSource.capture(100)==RoomInputInbox.Offer.QUEUED,"known blocked input at due");advance(h,100);var next=h.r.calendar.next().orElseThrow();
                h.reject(()->h.r.cash.planDue(ROOM,next.generation(),s->true,QUAL));ok(h.r.cash.nextPeriod(KEY)==0,"direct agenda caller cannot bypass unsettled input");
                inbox.seal(250);h.run(()->inbox.planBatch(32));h.world.blocks.put(cell,"air");
                h.run(()->inbox.planOfficeDue(ROOM,next.generation(),p,100,QUAL));ok(h.r.cash.pending(new PendingKey(KEY,0)).isEmpty()&&h.r.cash.source(KEY).orElseThrow().earned()==0,"rewound read cannot overwrite captured negative occurrence");
                advance(h,200);var due=h.r.calendar.next().orElseThrow();h.run(()->inbox.planOfficeDue(ROOM,due.generation(),p,200,QUAL));ok(h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"rewound clock cannot certify positive current read for old time");
                ok(aSource.capture(250)==RoomInputInbox.Offer.LATE_OR_REWOUND,"frozen/sealed time explicit refusal, no retroactive input");
            }
        }
        pass("same-tick two-room atomic batch, shared calendar advance and direct due boundary, rewind/frozen denial");
    }
    private static void missingResolver()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);var d=h.r.driver(new SimulationDriver.Ports(s->true,QUAL,(x,n)->false,(x,t)->false),Set.of(Mode.WALK),128);
            try(var inbox=d.enableOrderedRoomInputs(2);var source=inbox.register(p)){
                pump(h,d,100);ok(h.r.roomInputs.lastFact(SECTION).isEmpty()&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent()&&h.r.cash.source(KEY).orElseThrow().earned()==0,"registered but not yet observed source cannot fall back to permissive legacy proof");
            }
        }
        pass("registered scope missing profile resolver fails closed before first durable fact");
    }
    private static void orderedAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            var p=setup(h);advance(h,99);var inbox=h.r.roomInputs.orderedInbox(2);var source=inbox.register(p);
            h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");ok(source.capture(100)==RoomInputInbox.Offer.QUEUED,"queued actual input");inbox.seal(100);advance(h,100);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->inbox.planBatch(1)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&inbox.metrics().queued()==1&&inbox.metrics().applied()==0,"unknown ACK not consumed or published");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.roomInputs.lastFact(SECTION).isPresent()==durable,"replay discovers only actual durable input");
            ok(h.r.world.inputWatchMetrics().scopes()==0,"no session witness survives restart");
            if(durable)ok(fact(h).acceptedAt()==100&&fact(h).condition()==Condition.BLOCKED,"original durable input retained");
        }
        pass("ordered input lost ACK durable="+durable);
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
    private static void coverageAuthority()throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            var p=setup(h);var coverage=new java.util.concurrent.atomic.AtomicReference<RoomInputInbox.Coverage>();var d=inputDriver(h,p);
            try(var inbox=d.enableOrderedRoomInputs(8);var source=inbox.register(p,raw->Optional.ofNullable(coverage.get()))){
                ok(source.captureChanged(50)==RoomInputInbox.Offer.QUEUED,"actual functional baseline captured");pump(h,d,50);
                h.world.unloaded.addAll(p.expected().keySet());coverage.set(new RoomInputInbox.Coverage(50,150,Condition.FUNCTIONAL));
                pump(h,d,150);ok(h.r.cash.source(KEY).orElseThrow().earned()==1000&&h.r.cash.pending(new PendingKey(KEY,0)).isEmpty(),"covered historical due with same actual input and ordinary economics");
                coverage.set(new RoomInputInbox.Coverage(201,250,Condition.FUNCTIONAL));pump(h,d,250);
                ok(h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"later capture cannot authorize earlier due");
                coverage.set(new RoomInputInbox.Coverage(50,299,Condition.FUNCTIONAL));pump(h,d,300);
                ok(h.r.cash.pending(new PendingKey(KEY,2)).isPresent(),"stale through tick cannot authorize current due");
                coverage.set(new RoomInputInbox.Coverage(50,400,Condition.BLOCKED));pump(h,d,400);
                ok(h.r.cash.pending(new PendingKey(KEY,3)).isPresent(),"opposite to committed fact cannot authorize");
                h.world.unloaded.clear();h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");ok(source.captureChanged(450)==RoomInputInbox.Offer.QUEUED,"actual negative transition");pump(h,d,450);
                h.world.unloaded.addAll(p.expected().keySet());coverage.set(new RoomInputInbox.Coverage(450,500,Condition.BLOCKED));pump(h,d,500);
                ok(h.r.cash.pending(new PendingKey(KEY,4)).isEmpty()&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"covered actual negative, no invented pending or income");
                var op=new com.simblocktower.foundation.core.Ids.OperationId(UUID.randomUUID());var cell=RoomVolumeSuite.L.corridor();
                h.run(()->h.r.resources.planMarkPhysicalFence(cell,op));h.run(()->h.r.resources.planReleaseVerifiedFence(cell,op));
                coverage.set(new RoomInputInbox.Coverage(450,600,Condition.BLOCKED));pump(h,d,600);
                ok(h.r.cash.pending(new PendingKey(KEY,5)).isPresent(),"logical ABA permanently invalidates old coverage");
                ok(source.refresh(),"local logical rebind");coverage.set(null);pump(h,d,700);ok(h.r.cash.pending(new PendingKey(KEY,6)).isPresent(),"rebind with no actual coverage does not grant old fact");
            }
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            var p=RoomVolumeSuite.proof(h,h.world);var d=inputDriver(h,p);h.world.unloaded.addAll(p.expected().keySet());
            try(var inbox=d.enableOrderedRoomInputs(4);var source=inbox.register(p)){
                pump(h,d,800);ok(h.r.cash.pending(new PendingKey(KEY,7)).isPresent()&&h.r.cash.source(KEY).orElseThrow().earned()==1000,"restart no session coverage");
            }
        }
        pass("explicit continuous actual input authority, exact due bounds, condition, ABA and restart denial; fixture coverage only");
    }
    private static void releaseAndRebind()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);var d=h.r.driver(new SimulationDriver.Ports(s->true,QUAL,(x,n)->false,(x,t)->false),Set.of(Mode.WALK),128);
            try(var inbox=d.enableOrderedRoomInputs(4)){
                var before=inbox.register(p);before.close();before.close();
                ok(inbox.metrics().scopes()==0&&inbox.retiredBeforeFactCount()==1&&inbox.tracks(SECTION),"before-first-fact release retains fail-closed marker, not profile");
                ok(h.r.world.inputWatchMetrics().scopes()==0,"logical watch freed before first fact");
                pump(h,d,100);ok(h.r.roomInputs.lastFact(SECTION).isEmpty()&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent(),"no permissive legacy fallback after pre-fact retirement");
                var again=inbox.register(p);ok(inbox.retiredBeforeFactCount()==0&&inbox.metrics().scopes()==1,"explicit registration replaces marker");
                ok(again.captureChanged(150)==RoomInputInbox.Offer.QUEUED&&again.pendingSamples()==1,"per-scope queued count");
                boolean refused=false;try{again.close();}catch(IllegalStateException expected){refused=true;}
                ok(refused&&inbox.tracks(SECTION)&&again.pendingSamples()==1&&inbox.metrics().queued()==1,"runtime close cannot discard captured input");
                ok(!again.refresh(),"local pending count blocks refresh");pump(h,d,150);
                ok(again.pendingSamples()==0&&h.r.roomInputs.lastFact(SECTION).isPresent(),"count consumed only after install");again.close();
                ok(!inbox.tracks(SECTION)&&inbox.retiredBeforeFactCount()==0&&h.r.world.inputWatchMetrics().references()==0,"durable fact covers release without session marker");
                pump(h,d,200);ok(h.r.cash.pending(new PendingKey(KEY,1)).isPresent()&&h.r.cash.source(KEY).orElseThrow().earned()==0,"durable fact is not legacy or offscreen authority");
                for(int n=0;n<100;n++){var local=inbox.register(p);local.close();}
                ok(inbox.metrics().scopes()==0&&inbox.retiredBeforeFactCount()==0&&h.r.world.inputWatchMetrics().scopes()==0,"repeated binding leaves no live references");
                var shutdown=inbox.register(p);ok(shutdown.captureChanged(250)==RoomInputInbox.Offer.QUEUED,"pending sample at explicit shutdown");
            }
            ok(h.r.world.inputWatchMetrics().scopes()==0&&h.r.roomInputs.lastFact(SECTION).orElseThrow().observedVanillaTick()==150,"shutdown discards only uncommitted samples, keeps durable fact");
        }
        pass("per-scope retirement, pending input refusal, fail-closed pre-fact marker, re-registration and shutdown cleanup");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-room-input");try{actualInputs(dir);driver();logicalWatch();orderedCatchup();orderedInvalidation();changedPartialInput();coverageAuthority();sharedCalendarBoundary();missingResolver();releaseAndRebind();orderedAck(false);orderedAck(true);predecessor();ack(false);ack(true);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("ROOM_INPUT_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
