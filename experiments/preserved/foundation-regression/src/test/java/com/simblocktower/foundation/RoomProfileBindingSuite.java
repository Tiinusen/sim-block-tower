package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.file.*;
import java.util.*;

/** Actual reviewed recipe registration and replay, not a physical continuity proof. */
public final class RoomProfileBindingSuite {
    private static final UUID SECTION=RoomVolumeSuite.S.id(),ROOM=RoomVolumeSuite.L.office().room();
    private static final SourceKey KEY=new SourceKey(ROOM,1);
    private static int checks,groups;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_ROOM_PROFILE_BINDING "+why);}
    static RoomVolumeReadback proof(BusinessEconomySuite.H h){var p=RoomVolumeSuite.L.functionalDoor("fixture_door_lower_open","fixture_door_upper_open");return new RoomVolumeReadback(p,h.r.builds,h.r.routes,h.r.world,h.world);}
    static RoomVolumeReadback setup(BusinessEconomySuite.H h)throws Exception{
        RoomVolumeSuite.setup(h);RoomVolumeSuite.finish(h,RoomVolumeSuite.S);var p=proof(h);
        h.run(()->h.r.commissioning.planStep(SECTION,h.world,p));RoomVolumeSuite.receptionAndLease(h,p);return p;
    }
    static RoomVolumeReadback different(BusinessEconomySuite.H h,RoomVolumeReadback p){var v=p.profile();return new RoomVolumeReadback(new RoomVolumeReadback.Profile("different-review",v.section(),v.external(),v.nodes(),v.edges(),v.walks(),v.functionalStates()),h.r.builds,h.r.routes,h.r.world,h.world);}
    static SimulationDriver driver(BusinessEconomySuite.H h){return h.r.driver(new SimulationDriver.Ports(s->true,(o,k,d)->RevenueProof.QUALIFIED,(a,b)->false,(a,b)->false),Set.of(Mode.WALK),128);}
    static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+15_000_000_000L;for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError(r);Thread.yield();}}
    static long earned(BusinessEconomySuite.H h){return h.r.cash.source(KEY).orElseThrow().earned();}
    private static void restart(Path dir)throws Exception{
        var f=dir.resolve("binding.journal");var cp=dir.resolve("binding.checkpoint");String identity;Map<CellKey,String> world;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            var p=setup(h);identity=p.profileIdentity();world=Map.copyOf(h.world.blocks);h.setup(4,4,64);h.lease(4,1,1000,100,100);
            h.world.unloaded.addAll(p.expected().keySet());ok(h.run(()->h.r.roomInputs.planBindProfile(p)),"reviewed binding requires no physical read");
            long seq=h.r.sequence();ok(!h.run(()->h.r.roomInputs.planBindProfile(p))&&seq==h.r.sequence(),"idempotent binding without new frame");
            h.reject(()->h.r.roomInputs.planBindProfile(different(h,p)));h.reject(()->h.r.roomInputs.planObserve(different(h,p),h.now()));
            ok(h.r.roomInputs.tracksSection(SECTION)&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"durable pre-fact guard without invented fact");
            try(var inbox=h.r.roomInputs.orderedInbox(4);var source=inbox.register(p)){source.close();ok(inbox.retiredBeforeFactCount()==0,"durable binding replaces transient pre-fact marker");}
        }
        try(var r=new SimulationRoot(new FileJournal(f))){ok(r.roomInputs.boundProfiles().size()==1&&r.roomInputs.retainedFacts()==0&&r.world.inputWatchMetrics().scopes()==0,"binding survives actual replay, no session witness");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);var p=h.r.roomInputs.resolveBoundProfile(SECTION,h.world).orElseThrow();ok(p.profileIdentity().equals(identity)&&p.profile().equals(proof(h).profile()),"canonical recipe with functional variants round trips checkpoint");
            var noRead=new WorldCellsPort(){public Observation observe(CellKey c){throw new AssertionError("profile restore reads world");}public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("profile restore writes world");}};
            ok(h.r.roomInputs.resolveBoundProfile(SECTION,noRead).orElseThrow().profileIdentity().equals(identity),"resolution reads no physical world");
            var d=driver(h);d.installOfficeInputProfiles(room->room.equals(ROOM)?Optional.of(different(h,p)):Optional.empty());pump(d,100);
            ok(h.r.cash.pending(new PendingKey(KEY,0)).isPresent()&&earned(h)==0&&h.source(4,1).earned()==1000,"wrong resolver fails closed locally after pre-fact restart");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);var p=h.r.roomInputs.resolveBoundProfile(SECTION,h.world).orElseThrow();var d=driver(h);d.installOfficeInputProfiles(r->r.equals(ROOM)?Optional.of(p):Optional.empty());
            try(var inbox=d.enableOrderedRoomInputs(8);var source=inbox.register(p)){
                h.world.blocks.put(RoomVolumeSuite.L.doorLower(),"fixture_door_lower_open");h.world.blocks.put(RoomVolumeSuite.L.doorUpper(),"fixture_door_upper_open");
                ok(source.captureChanged(150)==RoomInputInbox.Offer.QUEUED,"fresh actual observation required after restart");pump(d,150);pump(d,200);
                ok(earned(h)==1000&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent()&&h.source(4,1).earned()==2000,"normal future income, earlier unknown stays unknown");
            }
            var edge=p.profile().edges().getFirst();h.run(()->h.r.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));
            h.run(()->h.r.routes.planChange(edge.id(),edge.revision()+1,edge.duration(),true));
            ok(h.r.roomInputs.resolveBoundProfile(SECTION,h.world).isEmpty()&&h.r.roomInputs.tracksSection(SECTION),"stale route cannot reinterpret original review");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(h.r.roomInputs.resolveBoundProfile(SECTION,h.world).isEmpty()&&h.r.roomInputs.lastFact(SECTION).isPresent(),"stale recipe and last fact survive suffix replay");pump(driver(h),300);ok(earned(h)==1000&&h.source(4,1).earned()==3000&&h.r.cash.pending(new PendingKey(KEY,2)).isPresent(),"no global halt or fallback for stale bound profile");}
        pass("actual journal/checkpoint/suffix; pre-fact guard, immutable variants, no world read during resolution, future due and stale route isolation");
    }
    private static void liveMismatch()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){var p=setup(h);try(var inbox=h.r.roomInputs.orderedInbox(4);var source=inbox.register(p)){
            h.reject(()->h.r.roomInputs.planBindProfile(different(h,p)));ok(h.r.roomInputs.boundProfiles().isEmpty(),"no binding can replace different live capture source");
            ok(h.run(()->h.r.roomInputs.planBindProfile(p)),"same profile binding accepted");
        }}pass("live source and durable profile cannot disagree");
    }
    private static void ack(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();try(var h=new BusinessEconomySuite.H(disk)){var p=setup(h);disk.ambiguous=durable;disk.failOn=disk.calls+1;var t=h.lane.submit(()->h.r.roomInputs.planBindProfile(p)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"ambiguous binding ACK");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.roomInputs.tracksSection(SECTION)==durable&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"durable recipe only, no phantom fact");var p=proof(h);ok(h.run(()->h.r.roomInputs.planBindProfile(p))!=durable,"retry same identity exactly once");}
        pass("binding lost ACK durable="+durable);
    }
    private static void firstBaseline()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);h.run(()->h.r.roomInputs.planBindProfile(p));h.run(()->h.r.roomInputs.planObserve(p,h.now()));
            var d=driver(h);d.installOfficeInputProfiles(r->r.equals(ROOM)?Optional.of(p):Optional.empty());
            var coverage=new java.util.concurrent.atomic.AtomicReference<RoomInputInbox.Coverage>();
            try(var inbox=d.enableOrderedRoomInputs(8);var source=inbox.register(p,raw->Optional.ofNullable(coverage.get()))){
                // No world observation from this new binding at the already sealed boot tick.
                pump(d,20);ok(source.captureChanged(20)==RoomInputInbox.Offer.AWAIT_FRESH_TICK&&!source.inputGap()&&source.pendingSamples()==0,"first baseline at sealed time defers without historical input or permanent gap");
                h.world.unloaded.addAll(p.expected().keySet());coverage.set(new RoomInputInbox.Coverage(21,100,RoomInputBook.Condition.FUNCTIONAL));pump(d,100);
                ok(earned(h)==0&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent(),"old durable fact plus interval claim without same-session accepted baseline cannot earn");
                h.world.unloaded.clear();ok(source.captureChanged(150)==RoomInputInbox.Offer.QUEUED,"first new raw observation can proceed");pump(d,150);
                h.world.unloaded.addAll(p.expected().keySet());coverage.set(new RoomInputInbox.Coverage(150,200,RoomInputBook.Condition.FUNCTIONAL));pump(d,200);
                ok(earned(h)==1000&&!source.inputGap(),"fresh accepted baseline permits only later covered due");
                h.world.unloaded.clear();h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");
                ok(source.captureChanged(200)==RoomInputInbox.Offer.LATE_OR_REWOUND&&source.inputGap(),"established same-time change still fences, never defers as first baseline");
            }
        }pass("initial sealed tick deferral, mandatory same-session accepted baseline, established late change denial");
    }
    private static void predecessor(Path dir)throws Exception{
        var cp=dir.resolve("predecessor");Files.copy(Path.of("VERIFIERING/compatibility/i17l-room-input-checkpoint.bin"),cp);
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.roomInputs.boundProfiles().isEmpty()&&r.roomInputs.retainedFacts()==2&&r.world.inputWatchMetrics().scopes()==0,"actual predecessor checkpoint retains facts without invented binding");}
        pass("actual I0.17l checkpoint compatibility");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-profile-binding-");try{restart(dir);liveMismatch();ack(false);ack(true);firstBaseline();predecessor(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("ROOM_PROFILE_BINDING_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
