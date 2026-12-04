package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.ChunkObservationGate.Key;
import com.simblocktower.k3.*;
import static com.simblocktower.k3.RegionContinuity.*;
import static com.simblocktower.k3.OccurrenceObservation.Result.*;
import java.nio.file.*;
import java.util.*;

/** Hypothesis test in disposable independent journals ONLY. True candidate evidence is deliberately
 * supplied as a hypothetical port in one branch, never in the actual Minecraft runtime.
 * Actual ManagerCash/OfficeBook/Calendar reducers and replay, not an independent economy model.
 * This proves the reducers' conditional equivalence, NOT legitimacy of a physical V certificate. */
public final class OccurrenceEconomyCheck {
    private static final UUID ROOM=RoomVolumeSuite.L.office().room();
    private static final SourceKey KEY=new SourceKey(ROOM,1);
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static final class Scope {
        final UUID session=UUID.randomUUID();final Set<Key> chunks=new HashSet<>();final Map<Section,MutationEpoch> clocks=new HashMap<>();final RegionContinuity continuity;
        Scope(RoomVolumeReadback p){for(var c:p.expected().keySet()){var k=new Key(c.dimension(),c.x()>>4,c.z()>>4);chunks.add(k);clocks.computeIfAbsent(new Section(k,c.y()>>4),s->new MutationEpoch(Thread.currentThread()));}continuity=new RegionContinuity(session,clocks.keySet());}
        Observation observation(long post,Presence presence,long load,long unload){var ps=new HashMap<Key,Presence>();var ls=new HashMap<Key,Lifecycle>();var cs=new HashMap<Section,Palette>();for(var k:chunks){ps.put(k,presence);ls.put(k,new Lifecycle(load,unload));}clocks.forEach((s,e)->cs.put(s,Palette.capture(e)));return new Observation(session,post,ps,ls,cs);}
        OccurrenceObservation capture(BusinessEconomySuite.H h,RoomVolumeReadback p,ObservedRentInputs inputs){var o=observation(0,Presence.ENTITY_TICKING,0,0);ok(continuity.capture(o,p.current(RoomVolumeSuite.S),o),"captured fixture baseline");return new OccurrenceObservation(h.r,p,h.r.offices.office(ROOM).orElseThrow(),continuity,inputs,0);}
        OccurrenceObservation captureBlocked(BusinessEconomySuite.H h,RoomVolumeReadback p,ObservedRentInputs inputs){
            var o=observation(0,Presence.ENTITY_TICKING,0,0);
            ok(p.completeCheck(RoomVolumeSuite.S).status()==RoomVolumeReadback.Status.FINGERPRINT_CHANGED,"full physical mismatch, not unavailable");
            ok(continuity.capture(o,BaselineCondition.BLOCKED,o),"capture known blocked baseline");
            return new OccurrenceObservation(h.r,p,h.r.offices.office(ROOM).orElseThrow(),continuity,inputs,0);
        }
        void absent(long post){ok(continuity.sample(observation(post,Presence.ABSENT,0,1))==Status.CLEAN_ABSENT_CANDIDATE,"synthetic clean absent Post "+post);}
        void rejoin(long post){ok(continuity.sample(observation(post,Presence.ENTITY_TICKING,1,1))==Status.REJOIN_REQUIRES_READBACK,"rejoin never authorizes prior baseline");}
    }
    private static void advance(BusinessEconomySuite.H h,long tick)throws Exception{h.run(()->h.r.calendar.planAdvance(tick,10000,false));ok(h.now()==tick,"exact logical cursor");}
    private static void settle(BusinessEconomySuite.H h,RoomVolumeReadback p,OccurrenceObservation witness,long post,boolean hypothetical)throws Exception{
        // At the planning point, the agenda still owns the original occurrence. No later compensation.
        var next=h.r.calendar.next().orElseThrow();ok(next.id().equals(OfficeBook.rentSeries(ROOM)),"next is exact room series");
        h.run(()->h.r.cash.planDue(ROOM,next.generation(),s->p.current(s)||(hypothetical&&witness.inspect(KEY,h.r.cash.nextPeriod(KEY),h.now(),post)==CLEAN_ABSENT_DIAGNOSTIC&&p.profile().section().equals(s)),(o,period,due)->p.current(RoomVolumeSuite.S)||(hypothetical&&witness.inspect(KEY,period,due,post)==CLEAN_ABSENT_DIAGNOSTIC)?RevenueProof.QUALIFIED:RevenueProof.UNKNOWN));
    }
    private static void compare(Path dir)throws Exception{
        var seed=dir.resolve("seed");var cp=dir.resolve("checkpoint");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(seed))){RoomVolumeSuite.setup(h);RoomVolumeSuite.finish(h,RoomVolumeSuite.S);var p=RoomVolumeSuite.proof(h,h.world);h.run(()->h.r.commissioning.planStep(RoomVolumeSuite.S.id(),h.world,p));RoomVolumeSuite.receptionAndLease(h,p);h.setup(4,4,64);h.lease(4,1,2000,110,100);blocks=Map.copyOf(h.world.blocks);}
        try(var r=new SimulationRoot(new FileJournal(seed))){r.exportCheckpoint(cp);}
        var loaded=dir.resolve("loaded");var shadow=dir.resolve("hypothetical-v");var denied=dir.resolve("actual-strict");for(var f:List.of(loaded,shadow,denied))Files.copy(cp,f);
        var vinputs=new ObservedRentInputs(new FileJournal(shadow));var dinputs=new ObservedRentInputs(new FileJournal(denied));
        try(var l=new BusinessEconomySuite.H(new FileJournal(loaded));var v=new BusinessEconomySuite.H(vinputs);var d=new BusinessEconomySuite.H(dinputs)){
            for(var h:List.of(l,v,d))h.world.blocks.putAll(blocks);
            var lp=RoomVolumeSuite.proof(l,l.world);var vp=RoomVolumeSuite.proof(v,v.world);var dp=RoomVolumeSuite.proof(d,d.world);var scope=new Scope(vp);var witness=scope.capture(v,vp,vinputs);var dscope=new Scope(dp);var dw=dscope.capture(d,dp,dinputs);
            v.world.unloaded.addAll(vp.expected().keySet());d.world.unloaded.addAll(dp.expected().keySet());scope.absent(1);dscope.absent(1);
            for(var h:List.of(l,v,d))advance(h,100);
            ok(!vp.current(RoomVolumeSuite.S)&&vp.logicalDependenciesCurrent(v.r.builds,v.r.routes,v.r.world,RoomVolumeSuite.S),"logical readiness is not current physical proof");
            ok(witness.inspect(KEY,0,100,1)==CLEAN_ABSENT_DIAGNOSTIC,"exact candidate at original due");
            ok(!vp.logicalDependenciesCurrent(l.r.builds,l.r.routes,l.r.world,RoomVolumeSuite.S),"another root cannot lend dependency state");
            ok(witness.inspect(KEY,0,100,2)==CONTINUITY_UNKNOWN,"future Post cannot borrow witness");ok(witness.inspect(KEY,1,100,1)==WRONG_OCCURRENCE,"wrong period");ok(witness.inspect(new SourceKey(ROOM,2),0,100,1)==WRONG_OCCURRENCE,"wrong lease generation");
            settle(l,lp,null,1,false);settle(v,vp,witness,1,true);settle(d,dp,dw,1,false);
            ok(l.r.cash.source(KEY).equals(v.r.cash.source(KEY))&&v.r.cash.source(KEY).orElseThrow().earned()==1000,"hypothetically authorized identical occurrence, exact source record");
            ok(d.r.cash.source(KEY).orElseThrow().earned()==0&&d.r.cash.pending(new PendingKey(KEY,0)).orElseThrow().due()==100,"actual strict branch remains pending, no implicit activation");
            ok(l.r.calendar.series(OfficeBook.rentSeries(ROOM)).equals(v.r.calendar.series(OfficeBook.rentSeries(ROOM))),"identical agenda");ok(witness.inspect(KEY,0,100,1)==WRONG_OCCURRENCE,"consumed occurrence not reusable");
            for(var h:List.of(l,v,d))h.advance(110);ok(l.source(4,1).equals(v.source(4,1))&&v.source(4,1).equals(d.source(4,1))&&d.source(4,1).earned()==2000,"second tower progresses independently in all branches");
            scope.absent(2);advance(v,200);var fence=new OperationId(UUID.randomUUID());v.run(()->v.r.resources.planMarkPhysicalFence(RoomVolumeSuite.L.corridor(),fence));
            ok(witness.inspect(KEY,1,200,2)==LOGICAL_CHANGED,"current dependency fence invalidates candidate despite unchanged palettes");v.run(()->v.r.resources.planReleaseVerifiedFence(RoomVolumeSuite.L.corridor(),fence));
            ok(vp.logicalDependenciesCurrent(v.r.builds,v.r.routes,v.r.world,RoomVolumeSuite.S)&&witness.inspect(KEY,1,200,2)==LOGICAL_CHANGED&&vinputs.invalidReason().orElseThrow().equals("safety.fence.v1"),"fence ABA remains invalid even when current state looks restored");
            // A rejoin conflict may be discovered AFTER the earlier hypothetical credit: this is an
            // explicit red counterexample for unconditional retrospective authority, not a compensation rule.
            scope.rejoin(3);v.world.unloaded.clear();v.world.blocks.put(RoomVolumeSuite.L.corridor(),"sand");ok(!vp.current(RoomVolumeSuite.S)&&witness.inspect(KEY,1,200,3)==LOGICAL_CHANGED,"late conflict denies future credit, prior hypothetical credit remains");
            settle(v,vp,witness,3,true);ok(v.r.cash.source(KEY).orElseThrow().earned()==1000&&v.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"no fake income or reversal on conflict");ok(v.world.blocks.get(RoomVolumeSuite.L.corridor()).equals("sand")&&v.world.writes==0,"no foreign writes");
            v.world.blocks.put(RoomVolumeSuite.L.corridor(),"air");ok(vp.current(RoomVolumeSuite.S),"fresh physical readback after explicit fixture restoration");v.reject(()->v.r.cash.planResolvePending(new PendingKey(KEY,1),p->RevenueProof.UNKNOWN));ok(v.r.cash.source(KEY).orElseThrow().earned()==1000,"fresh readback not historical proof");
            System.out.println("K3_CONDITIONAL_ECONOMY due=100 loaded=1000 hypothetical=1000 actual_strict=0 pending=100; independent_tower=2000; NOT_CERTIFICATE_ACCEPTANCE");
            System.out.println("K3_REJOIN_AUTHORITY_COUNTEREXAMPLE prior_hypothetical_credit=1000 conflict_at_rejoin=true later_pending=200; no automatic compensation; NOT_PARITY_ACCEPTANCE");
        }
        actualInputSequence(dir,cp,blocks);
        ok(rentFrame(loaded).equals(rentFrame(shadow)),"exact due100 cash event and calendar frame equal, not merely aggregate balance");
        try(var r=new SimulationRoot(new FileJournal(shadow))){ok(r.cash.source(KEY).orElseThrow().earned()==1000&&r.cash.pending(new PendingKey(KEY,1)).isPresent(),"hypothetical test journal exact replay");}
        try(var r=new SimulationRoot(new FileJournal(denied))){ok(r.cash.source(KEY).orElseThrow().earned()==0&&r.cash.pending(new PendingKey(KEY,0)).isPresent(),"strict branch exact replay");}
    }
    /** Same explicit physical inputs, 4 distinct economic occurrences. Hypothetical authority only. */
    private static void actualInputSequence(Path dir,Path cp,Map<CellKey,String> blocks)throws Exception{
        var loaded=dir.resolve("actual-input-loaded");var absent=dir.resolve("actual-input-absent");Files.copy(cp,loaded);Files.copy(cp,absent);
        var inputs=new ObservedRentInputs(new FileJournal(absent));var cell=RoomVolumeSuite.L.corridor();
        try(var l=new BusinessEconomySuite.H(new FileJournal(loaded));var a=new BusinessEconomySuite.H(inputs)){
            l.world.blocks.putAll(blocks);a.world.blocks.putAll(blocks);
            var lp=RoomVolumeSuite.proof(l,l.world);var ap=RoomVolumeSuite.proof(a,a.world);
            for(int period=0;period<4;period++){
                long due=100+100L*period;boolean blocked=period==1||period==2;
                l.world.blocks.put(cell,blocked?"sand":"air");a.world.blocks.put(cell,blocked?"sand":"air");
                var scope=new Scope(ap);var witness=blocked?scope.captureBlocked(a,ap,inputs):scope.capture(a,ap,inputs);
                a.world.unloaded.addAll(ap.expected().keySet());scope.absent(1);
                advance(l,due);advance(a,due);
                var expected=blocked?KNOWN_BLOCKED_ABSENT_DIAGNOSTIC:CLEAN_ABSENT_DIAGNOSTIC;
                ok(witness.inspect(KEY,period,due,1)==expected,"observed actual state survives absence period "+period);
                int p=period;var series=l.r.calendar.next().orElseThrow();
                l.run(()->l.r.cash.planDue(ROOM,series.generation(),lp,(o,k,d)->liveStatus(lp)));
                var as=a.r.calendar.next().orElseThrow();
                a.run(()->a.r.cash.planDue(ROOM,as.generation(),s->ap.profile().section().equals(s)&&witness.inspect(KEY,p,due,1)==CLEAN_ABSENT_DIAGNOSTIC,(o,k,d)->candidateStatus(witness.inspect(KEY,k,d,1))));
                ok(l.r.cash.source(KEY).equals(a.r.cash.source(KEY)),"exact economic source parity period "+period);
                long total=period==3?2000:1000;ok(a.r.cash.source(KEY).orElseThrow().earned()==total&&a.r.cash.pending(new PendingKey(KEY,period)).isEmpty(),"no invented blocked-period rent or unresolved obligation "+period);
                ok(witness.inspect(KEY,period,due,1)==WRONG_OCCURRENCE,"consumed exact occurrence cannot replay");
                // Both branches use the same second independent tower and existing reducer.
                l.advance(due+10);a.advance(due+10);
                ok(l.source(4,1).equals(a.source(4,1))&&a.source(4,1).earned()==2000L*(period+1),"other tower progresses during known damage");
                scope.rejoin(2);a.world.unloaded.clear();ok(witness.inspect(KEY,period,due,2)!=expected,"prior witness not usable after rejoin");
                ok(a.world.blocks.get(cell).equals(blocked?"sand":"air")&&a.world.writes==0,"foreign block preserved; restoration explicit only");
                if(blocked){var bad=new Scope(ap);boolean refused=false;try{bad.capture(a,ap,inputs);}catch(IllegalArgumentException|AssertionError ex){refused=true;}ok(refused,"blocked state cannot be declared functional");}
            }
        }
        for(int p=0;p<4;p++)ok(rentFrame(loaded,100+100L*p).equals(rentFrame(absent,100+100L*p)),"exact rent + agenda events equal for each actual-input period");
        try(var r=new SimulationRoot(new FileJournal(absent))){ok(r.cash.source(KEY).orElseThrow().earned()==2000&&r.cash.source(KEY).orElseThrow().nextPeriod()==4,"four original occurrences survive replay");for(int p=0;p<4;p++)ok(r.cash.pending(new PendingKey(KEY,p)).isEmpty(),"no invented pending on verified hypothetical input");}
        System.out.println("K3_ACTUAL_INPUT_MODEL four due periods 100/200/300/400: functional=1000,blocked=0,blocked=0,restored=1000; exact frame parity; other tower=8000; HYPOTHETICAL authority only");
    }
    private static RevenueProof liveStatus(RoomVolumeReadback p){return switch(p.completeCheck(RoomVolumeSuite.S).status()){case MATCH->RevenueProof.QUALIFIED;case FINGERPRINT_CHANGED->RevenueProof.NOT_OPERATING;default->RevenueProof.UNKNOWN;};}
    private static RevenueProof candidateStatus(OccurrenceObservation.Result r){return switch(r){case CLEAN_ABSENT_DIAGNOSTIC->RevenueProof.QUALIFIED;case KNOWN_BLOCKED_ABSENT_DIAGNOSTIC->RevenueProof.NOT_OPERATING;default->RevenueProof.UNKNOWN;};}
    private static List<Event> rentFrame(Path path)throws Exception{return rentFrame(path,100);}
    private static List<Event> rentFrame(Path path,long due)throws Exception{
        var frames=new ArrayList<List<Event>>();try(var store=new FileJournal(path)){store.replayState(b->{},e->{},tx->{if(tx.events().stream().anyMatch(e->e.kind().equals("cash.earn.v1")&&e.fields().getFirst().equals(ROOM.toString())&&e.fields().get(12).equals(Long.toString(due))))frames.add(tx.events());});}
        ok(frames.size()==1,"exactly one original due event frame "+due);return frames.getFirst();
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-occurrence-");try{compare(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.println("K3_OCCURRENCE_MODEL_PASS checks="+checks+" shared="+BusinessEconomySuite.fixtureChecks()+"; isolated hypothetical journals ONLY");}
}
