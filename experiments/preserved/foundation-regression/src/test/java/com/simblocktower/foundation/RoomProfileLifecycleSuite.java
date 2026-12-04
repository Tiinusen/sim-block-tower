package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.foundation.RoomProfileBindingSuite.*;

/** Profile lifecycle only. No destruction, lease cancellation, or new physical authority. */
public final class RoomProfileLifecycleSuite {
    private static final UUID SECTION=RoomVolumeSuite.S.id(),ROOM=RoomVolumeSuite.L.office().room();
    private static final SourceKey KEY=new SourceKey(ROOM,1);
    private static int checks,groups;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_ROOM_PROFILE_LIFECYCLE "+why);}
    private static RoomInputBook.ProfileState state(BusinessEconomySuite.H h){return h.r.roomInputs.profileState(SECTION).orElseThrow();}
    private static RoomVolumeReadback revised(BusinessEconomySuite.H h,RoomVolumeReadback old){
        var p=old.profile();return new RoomVolumeReadback(new RoomVolumeReadback.Profile("reviewed-replacement",p.section(),p.external(),p.nodes(),p.edges().stream().map(e->h.r.routes.edge(e.id()).orElseThrow()).toList(),p.walks(),p.functionalStates()),h.r.builds,h.r.routes,h.r.world,h.world);
    }
    private static void suspendAndReview(Path dir)throws Exception{
        var f=dir.resolve("life.journal");var cp=dir.resolve("life-suspended.cp");var active=dir.resolve("life-active.cp");Map<CellKey,String> world;String oldDigest,newDigest;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            var p=setup(h);oldDigest=p.profileIdentity();h.setup(4,4,64);h.lease(4,1,1000,100,100);
            h.run(()->h.r.roomInputs.planBindProfile(p));ok(state(h).generation()==1&&state(h).active(),"initial review generation");
            h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");h.run(()->h.r.roomInputs.planObserve(p,h.now()));
            try(var inbox=h.r.roomInputs.orderedInbox(4);var source=inbox.register(p)){
                h.reject(()->h.r.roomInputs.planSuspendProfile(SECTION,1));h.reject(()->h.r.roomInputs.planReviewProfile(different(h,p),1));
                try{h.r.roomInputs.orderedInbox(4);throw new AssertionError("second inbox bypasses live scope");}catch(IllegalStateException expected){checks++;}
                ok(source.captureChanged(50)==RoomInputInbox.Offer.QUEUED,"captured pending sample");
                try{source.close();throw new AssertionError("discarded pending sample");}catch(IllegalStateException expected){checks++;}
                h.reject(()->h.r.roomInputs.planSuspendProfile(SECTION,1));
                // Consume existing sample through normal calendar and input command lane.
                inbox.seal(50);h.advance(50);h.run(()->inbox.planBatch(4));ok(source.pendingSamples()==0,"pending sample drained before detach");
            }
            ok(h.run(()->h.r.roomInputs.planSuspendProfile(SECTION,1)),"explicit suspension");
            ok(!state(h).active()&&state(h).generation()==2&&h.r.roomInputs.boundProfiles().isEmpty()&&h.r.roomInputs.tracksSection(SECTION),"recipe released but durable guard retained");
            ok(h.r.roomInputs.lastFact(SECTION).orElseThrow().condition()==RoomInputBook.Condition.BLOCKED,"known damage stays recorded while suspended");
            h.reject(()->h.r.roomInputs.planObserve(p,h.now()));h.reject(()->h.r.roomInputs.planBindProfile(p));h.reject(()->h.r.roomInputs.planReviewProfile(p,1));
            long seq=h.r.sequence();ok(!h.run(()->h.r.roomInputs.planSuspendProfile(SECTION,2))&&h.r.sequence()==seq,"same current suspension no write");
            world=Map.copyOf(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(f))){ok(!r.roomInputs.profileState(SECTION).orElseThrow().active(),"suspended ordinary replay");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);var p=proof(h);ok(!state(h).active()&&state(h).identity().equals(oldDigest)&&h.r.roomInputs.resolveBoundProfile(SECTION,h.world).isEmpty(),"suspended checkpoint no automatic rebind");
            var d=driver(h);var resolver=new java.util.concurrent.atomic.AtomicReference<>(p);d.installOfficeInputProfiles(r->r.equals(ROOM)?Optional.ofNullable(resolver.get()):Optional.empty());
            pump(d,100);ok(earned(h)==0&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent()&&h.source(4,1).earned()==1000,"suspended scope rejects even stale resolver, other tower earns");
            var edge=p.profile().edges().getFirst();h.run(()->h.r.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));h.run(()->h.r.routes.planChange(edge.id(),edge.revision()+1,edge.duration(),true));
            h.reject(()->h.r.roomInputs.planReviewProfile(p,2));var next=revised(h,p);newDigest=next.profileIdentity();h.world.unloaded.addAll(next.expected().keySet());
            ok(h.run(()->h.r.roomInputs.planReviewProfile(next,2)),"explicit new canonical review accepted without physical read");
            ok(state(h).active()&&state(h).generation()==3&&state(h).identity().equals(newDigest)&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"new recipe does not reclassify old fact or restore authority");
            h.reject(()->h.r.roomInputs.planObserve(p,h.now()));h.reject(()->h.r.roomInputs.planSuspendProfile(SECTION,2));
            resolver.set(next);pump(d,200);ok(earned(h)==0&&h.r.cash.pending(new PendingKey(KEY,1)).isPresent()&&h.source(4,1).earned()==2000,"new review without current world cannot earn");
            h.world.unloaded.clear();h.world.blocks.put(RoomVolumeSuite.L.corridor(),next.expected().get(RoomVolumeSuite.L.corridor()));pump(d,300);
            ok(earned(h)==1000&&h.source(4,1).earned()==3000&&h.r.cash.pending(new PendingKey(KEY,0)).isPresent()&&h.r.cash.pending(new PendingKey(KEY,1)).isPresent(),"only future current valid due, no historical correction");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.roomInputs.profileState(SECTION).orElseThrow().generation()==3&&r.roomInputs.lastFact(SECTION).orElseThrow().profile().equals(newDigest),"review suffix replay");r.exportCheckpoint(active);}
        try(var r=new SimulationRoot(new FileJournal(active))){ok(r.roomInputs.profileState(SECTION).orElseThrow().generation()==3&&r.roomInputs.boundProfiles().size()==1&&r.roomInputs.lastFact(SECTION).orElseThrow().profile().equals(newDigest),"revised active snapshot retains generation and fact");}
        pass("pending drain, durable suspend, stale route, explicit reviewed replacement, two towers, checkpoint and suffix");
    }
    private static void aba()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var p=setup(h);h.run(()->h.r.roomInputs.planBindProfile(p));h.run(()->h.r.roomInputs.planObserve(p,h.now()));var old=h.r.roomInputs.lastFact(SECTION).orElseThrow();
            try(var witness=h.r.roomInputs.openDependencyWitness(p).orElseThrow()){
                ok(witness.unchanged(),"initial witness");h.run(()->h.r.roomInputs.planSuspendProfile(SECTION,1));ok(!witness.unchanged(),"suspension invalidates old witness");
                h.run(()->h.r.roomInputs.planReviewProfile(p,2));h.run(()->h.r.roomInputs.planObserve(p,h.now()));
                ok(old.equals(h.r.roomInputs.lastFact(SECTION).orElseThrow())&&!witness.unchanged(),"identical fact after same tick and digest cannot revive older generation witness");
                try(var fresh=h.r.roomInputs.openDependencyWitness(p).orElseThrow()){ok(fresh.unchanged(),"fresh witness valid");}
            }
            long seq=h.r.sequence();ok(!h.run(()->h.r.roomInputs.planReviewProfile(p,3))&&h.r.sequence()==seq,"same current review is idempotent");
            var next=different(h,p);ok(h.run(()->h.r.roomInputs.planReviewProfile(next,3))&&state(h).generation()==4&&!h.r.roomInputs.matchesReviewedProfile(p),"active review replacement rejects old resolver");
        }pass("ABA across same profile and identical fact, generation-fenced witness, active replacement");
    }
    private static void ack(boolean review,boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            var p=setup(h);h.run(()->h.r.roomInputs.planBindProfile(p));h.run(()->h.r.roomInputs.planObserve(p,h.now()));if(review)h.run(()->h.r.roomInputs.planSuspendProfile(SECTION,1));
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var t=h.lane.submit(()->review?h.r.roomInputs.planReviewProfile(p,2):h.r.roomInputs.planSuspendProfile(SECTION,1)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"lost lifecycle ACK");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            long before=review?2:1,after=before+1;ok(state(h).generation()==(durable?after:before)&&state(h).active()==(review==durable)&&h.r.roomInputs.tracksSection(SECTION),"guard all or none on reopen");
            ok(h.r.roomInputs.lastFact(SECTION).isPresent()!= (review&&durable),"fact not removed on non-durable review or suspension");
            var p=proof(h);if(durable){h.reject(()->review?h.r.roomInputs.planReviewProfile(p,before):h.r.roomInputs.planSuspendProfile(SECTION,before));}
            else{ok(h.run(()->review?h.r.roomInputs.planReviewProfile(p,before):h.r.roomInputs.planSuspendProfile(SECTION,before)),"retry uncommitted lifecycle");}
            ok(state(h).generation()==after&&state(h).active()==review,"exactly one lifecycle generation advanced");
        }pass("lost ACK review="+review+" durable="+durable);
    }
    private static void atomicCommission(Path dir)throws Exception{
        var f=dir.resolve("commission.journal");var cp=dir.resolve("commission.cp");String identity;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            RoomVolumeSuite.setup(h);RoomVolumeSuite.finish(h,RoomVolumeSuite.S);var p=proof(h);identity=p.profileIdentity();
            var reviewed=new java.util.concurrent.atomic.AtomicReference<RoomVolumeReadback>();h.r.roomInputs.installReviewedOfficeCommissioning(s->s.equals(SECTION)?Optional.ofNullable(reviewed.get()):Optional.empty());
            var d=h.r.driver(new SimulationDriver.Ports(s->true,(o,k,t)->RevenueProof.QUALIFIED,(a,b)->false,(a,b)->false,h.world,2),Set.of(com.simblocktower.foundation.navigation.RouteNetwork.Mode.WALK),128);
            pump(d,20);ok(h.r.commissioning.view(SECTION).orElseThrow().phase()==RoomCommissioning.Phase.WAITING&&h.r.offices.office(ROOM).isEmpty(),"ordinary sweep cannot bypass missing reviewed profile");
            reviewed.set(p);h.world.blocks.put(RoomVolumeSuite.L.corridor(),"obsidian");pump(d,21);ok(h.r.roomInputs.profileState(SECTION).isEmpty()&&h.r.offices.office(ROOM).isEmpty(),"blocked actual room leaves neither registration nor recipe");
            h.world.blocks.put(RoomVolumeSuite.L.corridor(),p.expected().get(RoomVolumeSuite.L.corridor()));h.world.unloaded.add(RoomVolumeSuite.L.corridor());pump(d,22);
            ok(h.r.roomInputs.profileState(SECTION).isEmpty()&&h.r.offices.office(ROOM).isEmpty(),"unavailable actual room leaves neither registration nor recipe");
            h.world.unloaded.clear();pump(d,23);ok(h.r.commissioning.view(SECTION).orElseThrow().phase()==RoomCommissioning.Phase.COMMISSIONED&&h.r.offices.office(ROOM).isPresent()&&state(h).active()&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"normal sweep registers actual office and durable profile together, no observation fact");
            long seq=h.r.sequence();pump(d,23);ok(seq==h.r.sequence(),"no duplicate registration/binding when caught up");
        }
        try(var store=new FileJournal(f)){
            var frames=store.readAll().stream().filter(tx->tx.events().stream().anyMatch(e->e.kind().equals("room.input.bind-commission.v1"))).toList();
            ok(frames.size()==1&&frames.getFirst().events().stream().map(Event::kind).toList().equals(List.of("office.create.v1","commission.phase.v1","room.input.bind-commission.v1")),"exact atomic three-event journal frame");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.offices.office(ROOM).isPresent()&&r.roomInputs.profileState(SECTION).orElseThrow().identity().equals(identity)&&r.roomInputs.retainedFacts()==0,"checkpoint before first physical sample cannot lose binding");}
        pass("ordinary commission sweep, missing/blocked/unavailable qualification, exact three-event frame and checkpoint");
    }
    private static void commissionAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            RoomVolumeSuite.setup(h);RoomVolumeSuite.finish(h,RoomVolumeSuite.S);var p=proof(h);h.r.roomInputs.installReviewedOfficeCommissioning(s->Optional.of(p));
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var t=h.lane.submit(()->h.r.commissioning.planStep(SECTION,h.world,s->true)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"lost commission ACK");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.offices.office(ROOM).isPresent()==durable&&h.r.roomInputs.profileState(SECTION).isPresent()==durable&&h.r.roomInputs.lastFact(SECTION).isEmpty(),"office registration and binding all or none on restart");
            var p=proof(h);h.world.blocks.putAll(p.expected());h.r.roomInputs.installReviewedOfficeCommissioning(s->Optional.of(p));
            ok(h.run(()->h.r.commissioning.planStep(SECTION,h.world,s->true)).progressed()!=durable,"no duplicate commission on retry");
            ok(h.r.offices.office(ROOM).isPresent()&&state(h).generation()==1&&h.r.roomInputs.retainedFacts()==0,"one actual durable initial binding");
        }pass("commission lost ACK durable="+durable);
    }
    private static void predecessor(Path dir)throws Exception{
        var cp=dir.resolve("predecessor.cp");Files.copy(Path.of("VERIFIERING/compatibility/i17m-profile-checkpoint.bin"),cp);
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.roomInputs.boundProfiles().size()==2&&r.roomInputs.retainedFacts()==2&&r.roomInputs.boundProfiles().stream().allMatch(b->r.roomInputs.profileState(b.section()).orElseThrow().generation()==1),"actual I0.17m checkpoint imports original bindings as generation1");}
        pass("actual I0.17m checkpoint compatibility");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-profile-lifecycle-");try{suspendAndReview(dir);aba();atomicCommission(dir);commissionAck(false);commissionAck(true);for(boolean review:new boolean[]{false,true})for(boolean durable:new boolean[]{false,true})ack(review,durable);predecessor(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("ROOM_PROFILE_LIFECYCLE_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
