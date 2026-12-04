package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.business.RoomVolumeReadback.Status;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;

/** Current readback and domain integration, not physical Minecraft or G-U0 parity acceptance. */
public final class RoomVolumeSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(917,n);}
    private static final TowerId T=new TowerId(id(1));
    private static final Actor HOST=new Actor(id(2),true),MEMBER=new Actor(id(3),false);
    static final OfficeProbeLayout L=OfficeProbeLayout.create(T,id(4),id(5),new CellKey("world",47,64,1),"fixture_door_lower_closed","fixture_door_upper_closed");
    static final Section S=L.profile().section();
    private static final CellKey EXTERNAL=L.corridor();
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_ROOM_VOLUME "+why);}
    static RoomVolumeReadback proof(BusinessEconomySuite.H h,WorldCellsPort world){return new RoomVolumeReadback(L.profile(),h.r.builds,h.r.routes,h.r.world,world);}
    static void setup(BusinessEconomySuite.H h)throws Exception{
        h.run(()->h.r.towers.planIssue(HOST,T.value(),MEMBER.player()));
        h.run(()->h.r.towers.planPlace(MEMBER,T.value(),0,"Office probe",new Placement(new CellKey("world",46,64,0),Facing.NORTH,new Template(20,10,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(HOST,0));
        for(var n:L.profile().nodes())h.run(()->h.r.routes.planNode(n));for(var e:L.profile().edges())h.run(()->h.r.routes.planEdge(e));
        h.run(()->h.r.builds.planRegister(S));h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(L.office())));
        h.world.blocks.putAll(proof(h,h.world).expected());
    }
    static void finish(BusinessEconomySuite.H h,Section section)throws Exception{finishExcept(h,section,Set.of());}
    private static void finishExcept(BusinessEconomySuite.H h,Section section,Set<CellKey> pending)throws Exception{
        for(var spec:section.specs()){
            if(pending.contains(spec.cell()))continue;
            var token=h.r.buildAssignments.assign(id(8),section.tower(),section.id(),spec.cell(),1000).orElseThrow();
            for(int i=0;i<8;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED)break;if(i==7)throw new AssertionError("fixture build confirmation "+r);}
        }
    }
    private static WorldCellsPort wrapped(WorldCellsPort world,boolean stale){return new WorldCellsPort(){int count;
        public Observation observe(CellKey c){var o=world.observe(c);if(!c.equals(EXTERNAL))return o;if(stale&&++count>=2)return new Observation(o.availability(),o.fingerprint(),o.generation()+1);return stale?o:new Observation(Availability.BLOCK_DATA,o.fingerprint(),o.generation());}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("read-only proof must not write");}
    };}
    private static void checkVolume(Path dir)throws Exception{
        var f=dir.resolve("volume");var cp=dir.resolve("volume-cp");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            setup(h);var p=proof(h,h.world);
            ok(S.specs().stream().map(s->s.cell().x()>>4).distinct().count()==2&&S.specs().size()==80&&p.expected().size()==252,"explicit two-chunk profile and ingress observation volume");
            var missing=new HashMap<>(L.profile().external());missing.remove(new CellKey(EXTERNAL.dimension(),EXTERNAL.x(),EXTERNAL.y()-1,EXTERNAL.z()));
            boolean refused=false;try{new RoomVolumeReadback.Profile("missing-support",S,missing,L.profile().nodes(),L.profile().edges(),L.profile().walks());}catch(IllegalArgumentException ex){refused=true;}ok(refused,"omitted route support fails profile construction");
            ok(p.check(S).status()==Status.BUILD_PENDING,"prebuilt blocks alone not a build receipt");
            ok(p.beginProjectedInspection(h.r.logicalBuilds).isEmpty()&&h.r.world.inputWatchMetrics().scopes()==0,"no logical review for unperformed work, no leaked witness");finish(h,S);
            try(var review=p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
                var result=review.inspect(p.profileIdentity(),p.expected());ok(result.status()==Status.MATCH&&result.logicalReceipts().isEmpty(),"already materialized room shares projected inspection without extra receipts");
            }
            ok(p.current(S)&&h.world.writes==0,"ordinary gateway/build confirmations for actual fixture targets without writes");
            h.world.blocks.put(EXTERNAL,"sand");ok(h.r.builds.physicallyCurrent(S.id(),h.world),"external path damage not covered by the old section-only readback");
            ok(p.check(S).status()==Status.FINGERPRINT_CHANGED&&!h.run(()->h.r.commissioning.planStep(S.id(),h.world,p)).progressed(),"declared external ingress prevents commission");
            ok(p.completeCheck(S).status()==Status.FINGERPRINT_CHANGED,"complete verified mismatch distinguishes known damage from unknown");
            // A mismatch encountered before a later unavailable cell must NOT be treated as a complete baseline.
            var last=new ArrayList<>(p.expected().keySet()).getLast();h.world.unloaded.add(last);
            ok(p.completeCheck(S).status()==Status.UNAVAILABLE,"mismatch with missing dependency cannot establish complete observation");h.world.unloaded.clear();
            ok(proof(h,wrapped(h.world,true)).completeCheck(S).status()==Status.OBSERVATION_CHANGED,"mismatch with observation-generation change not complete evidence");
            ok(h.world.blocks.get(EXTERNAL).equals("sand")&&h.world.writes==0,"readback never repairs foreign blocks");h.world.blocks.put(EXTERNAL,"air");
            var fence=new OperationId(id(50));h.run(()->h.r.resources.planMarkPhysicalFence(EXTERNAL,fence));
            ok(p.check(S).status()==Status.MANAGED_DEPENDENCY_UNSAFE,"external physical safety fence blocks qualification");
            h.run(()->h.r.resources.planReleaseVerifiedFence(EXTERNAL,fence));ok(p.current(S),"fresh readback after explicit fixture fence release");
            h.world.unloaded.add(EXTERNAL);ok(p.check(S).status()==Status.UNAVAILABLE&&!p.current(S),"unavailable external cell no qualification");h.world.unloaded.clear();
            ok(proof(h,wrapped(h.world,false)).check(S).status()==Status.BLOCK_DATA_ONLY,"data present not entity ticking");
            ok(proof(h,wrapped(h.world,true)).check(S).status()==Status.OBSERVATION_CHANGED,"generation change between full reads rejected");
            h.world.blocks.put(L.doorLower(),"fixture_door_lower_open");ok(!p.current(S),"exact closed-state profile does not certify dynamic open door");h.world.blocks.put(L.doorLower(),"fixture_door_lower_closed");
            var edge=L.profile().edges().getFirst();try(var review=p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
                h.run(()->h.r.routes.planChange(edge.id(),1,3,false));ok(p.check(S).status()==Status.ROUTE_CHANGED,"declared route revision changed");
                h.run(()->h.r.routes.planChange(edge.id(),2,3,true));ok(!p.current(S),"re-enabled route does not revive stale profile");
                ok(review.inspect(p.profileIdentity(),p.expected()).status()==Status.OBSERVATION_CHANGED&&p.beginProjectedInspection(h.r.logicalBuilds).isEmpty(),"route ABA invalidates prior projected review even without cell change");
            }
            var nextProfile=new RoomVolumeReadback.Profile("fixture-reviewed-route-v2",S,L.profile().external(),L.profile().nodes(),List.of(h.r.routes.edge(edge.id()).orElseThrow(),L.profile().edges().getLast()),L.profile().walks());
            var next=new RoomVolumeReadback(nextProfile,h.r.builds,h.r.routes,h.r.world,h.world);ok(next.current(S),"explicitly reviewed revision restores current readback");
            ok(h.run(()->h.r.commissioning.planStep(S.id(),h.world,next)).progressed()&&h.r.offices.office(L.office().room()).isPresent(),"same RoomCommissioning and OfficeBook reducer creates real domain room");
            ok(!h.run(()->h.r.commissioning.planStep(S.id(),h.world,next)).progressed(),"no duplicate registration");
            blocks=Map.copyOf(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(blocks);ok(h.r.offices.office(L.office().room()).orElseThrow().phase()==OfficeBook.Phase.AVAILABLE,"real checkpoint retains ordinary room owner");
            ok(!proof(h,h.world).current(S),"no persisted or implicit stale physical proof after restart");
        }
        pass("explicit two-chunk room and external path, read-only qualification, missing/partial/stale observation, real route revision, ordinary office commissioning and checkpoint");
    }
    static void receptionAndLease(BusinessEconomySuite.H h,RoomVolumeReadback p)throws Exception{receptionAndLease(h,p,false);}
    private static void receptionAndLease(BusinessEconomySuite.H h,RoomVolumeReadback p,boolean projected)throws Exception{
        var nodes=new ArrayList<UUID>();nodes.add(L.profile().nodes().getFirst().id());
        for(int i=0;i<5;i++){var n=new Node(id(20+i),T,new CellKey("world",55+i,65,6),NodeKind.INTERIOR);h.run(()->h.r.routes.planNode(n));nodes.add(n.id());}
        var rec=new Section(id(30),T,Kind.RECEPTION,Policy.STRICT,List.of(new Spec(new CellKey("world",55,64,6),"stone",List.of())));
        h.run(()->h.r.builds.planRegister(rec));h.world.blocks.put(rec.specs().getFirst().cell(),"stone");finish(h,rec);
        // Explicit fixture-only reception/key/body proofs. No physical lease or G-U5 claim.
        var layout=new ReceptionBook.Layout(T,rec.id(),nodes.subList(0,4),nodes.get(4),nodes.get(5));
        ReceptionBook.Qualification physical=s->s.equals(rec)?h.r.builds.physicallyCurrent(rec.id(),h.world):p.current(s);
        ReceptionBook.Qualification q=projected?h.r.roomInputs.logicalQualification(physical):physical;
        h.run(()->h.r.reception.planRegister(layout,q));
        var rental=layout.station(ReceptionBook.Role.RENTAL);var staff=h.run(()->h.r.people.planCreate(id(31),"Rental fixture",Depth.PERSISTENT,rental));
        h.run(()->h.r.people.planEmployment(staff.id(),staff.revision(),new Job(Employment.TOWER,T,ReceptionBook.Role.RENTAL.name())));h.run(()->h.r.reception.planAssign(T,ReceptionBook.Role.RENTAL,staff.id(),0));
        // Rental station may not be the corridor; add explicit link for the test lease.
        if(!rental.equals(L.profile().nodes().getFirst().id()))h.run(()->h.r.routes.planEdge(new Edge(id(32),rental,L.profile().nodes().getFirst().id(),Mode.WALK,1,1,true)));
        var manager=h.run(()->h.r.people.planCreate(id(33),"Manager fixture",Depth.VISITOR,rental));
        var o=h.r.offices.office(L.office().room()).orElseThrow();var loan=h.run(()->h.r.offices.planCheckout(o.layout().room(),o.revision(),MEMBER,q,(x,n)->true,(a,b,c,d)->true));
        var moving=h.run(()->h.r.offices.planAccept(o.layout().room(),loan.revision(),loan.keyGeneration(),MEMBER,manager.id(),new OfficeBook.Terms(1000,100,100,"fixture-only"),q,(a,b,c)->true,(a,b,c,d)->true));
        var trip=h.run(()->h.r.offices.planMoveIn(o.layout().room(),moving.revision(),WALK,128));
        while(h.r.trips.trip(manager.id()).isPresent()){
            var t=h.r.trips.trip(manager.id()).orElseThrow();h.advance(t.due());h.run(()->h.r.trips.planOffscreen(t.person(),t.serial(),t.index(),(a,b)->true));
        }
        h.run(()->h.r.offices.planActivate(o.layout().room(),moving.revision(),q,(x,n)->true));
        ok(h.r.calendar.series(OfficeBook.rentSeries(o.layout().room())).orElseThrow().due().orElseThrow()==100&&trip.person().equals(manager.id()),"real lease and agenda, fixture custody and travel");
    }
    private static void revenueBoundary(Path dir)throws Exception{
        Path f=dir.resolve("rent"),cp=dir.resolve("rent-cp"),a=dir.resolve("loaded"),b=dir.resolve("absent");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){setup(h);finish(h,S);var p=proof(h,h.world);ok(h.run(()->h.r.commissioning.planStep(S.id(),h.world,p)).progressed(),"commission before lease");receptionAndLease(h,p);blocks=Map.copyOf(h.world.blocks);}
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}Files.copy(cp,a);Files.copy(cp,b);
        var key=new SourceKey(L.office().room(),1);var pending=new PendingKey(key,0);
        try(var x=new BusinessEconomySuite.H(new FileJournal(a));var y=new BusinessEconomySuite.H(new FileJournal(b))){
            x.world.blocks.putAll(blocks);y.world.blocks.putAll(blocks);y.world.unloaded.add(EXTERNAL);
            due(x,100);due(y,100);
            ok(x.r.cash.source(key).orElseThrow().earned()==1000&&x.r.cash.pending(pending).isEmpty(),"loaded actual rent reducer credits exactly once under fixture current proof");
            ok(y.r.cash.source(key).orElseThrow().earned()==0&&y.r.cash.pending(pending).orElseThrow().due()==100,"absent proof produces original due obligation, not credit");
            ok(x.r.calendar.series(OfficeBook.rentSeries(L.office().room())).equals(y.r.calendar.series(OfficeBook.rentSeries(L.office().room()))),"same agenda progression not same economic result");
            y.world.unloaded.clear();ok(proof(y,y.world).current(S)&&y.r.cash.pending(pending).isPresent(),"today's readback does not establish historical proof");
            y.reject(()->y.r.cash.planResolvePending(pending,p->RevenueProof.UNKNOWN));
            ok(y.r.cash.source(key).orElseThrow().earned()==0,"no retroactive fictional revenue");
            System.out.println("GU0_DIAGNOSTIC rent_due=100 loaded_earned=1000 unavailable_earned=0 pending_due=100; NOT_PHYSICAL; NOT_PARITY");
        }
        try(var r=new SimulationRoot(new FileJournal(b))){ok(r.cash.pending(pending).isPresent()&&r.cash.source(key).orElseThrow().earned()==0,"unresolved due survives replay");}
        pass("negative oracle: real rent occurrence safe pending versus current proof, no automatic retroactive credit; NOT G-U0 PASS");
    }
    private static void functionalDoor()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h);finish(h,S);var lower="fixture_door_lower_open";var upper="fixture_door_upper_open";
            var profile=L.functionalDoor(lower,upper);var p=new RoomVolumeReadback(profile,h.r.builds,h.r.routes,h.r.world,h.world);
            ok(p.current(S),"canonical closed pair accepted");
            var detached=new HashMap<>(p.expected());ok(p.inspectFingerprints(detached).status()==Status.MATCH,"detached canonical sample shape only");
            detached.put(L.doorLower(),lower);ok(p.inspectFingerprints(detached).status()==Status.FINGERPRINT_CHANGED,"detached incoherent door denied");
            detached.put(L.doorUpper(),upper);ok(p.inspectFingerprints(detached).status()==Status.MATCH,"detached coherent open door shares live rules");
            detached.remove(EXTERNAL);ok(p.inspectFingerprints(detached).status()==Status.UNAVAILABLE,"detached incomplete scope denied");
            detached.put(EXTERNAL,"sand");ok(p.inspectFingerprints(detached).status()==Status.FINGERPRINT_CHANGED,"detached actual blocker retained");
            detached.put(new CellKey("world",0,0,0),"air");ok(p.inspectFingerprints(detached).status()==Status.WRONG_PROFILE,"detached extra scope denied");

            h.world.blocks.put(L.doorLower(),lower);ok(!p.current(S),"mismatched halves not accepted as a normal door");
            h.world.blocks.put(L.doorUpper(),upper);
            ok(p.current(S)&&!h.r.builds.physicallyCurrent(S.id(),h.world),"coherent open door functional only, exact build remains exact");
            ok(p.completeCheck(S).matches(),"complete readback shares functional door rules");
            h.world.blocks.put(L.doorUpper(),"fixture_door_wrong_facing");ok(!p.current(S),"unreviewed state fails");h.world.blocks.put(L.doorUpper(),upper);
            h.world.blocks.put(EXTERNAL,"sand");ok(!p.current(S),"open door does not excuse ingress");h.world.blocks.put(EXTERNAL,"air");
            h.world.unloaded.add(EXTERNAL);ok(!p.current(S),"functional variants never authorize absence");h.world.unloaded.clear();
            ok(!h.run(()->h.r.commissioning.planStep(S.id(),h.world,s->true)).progressed(),"ordinary trusted lambda cannot bypass exact physical commissioning");
            var wrongWorld=new RoomVolumeReadback(profile,h.r.builds,h.r.routes,h.r.world,wrapped(h.world,false));
            ok(!h.run(()->h.r.commissioning.planStep(S.id(),h.world,wrongWorld)).progressed(),"bound proof cannot be substituted for another world port");
            ok(h.run(()->h.r.commissioning.planStep(S.id(),h.world,p)).progressed(),"ordinary commission with explicitly reviewed coherent door variant");
            receptionAndLease(h,p);h.run(()->h.r.calendar.planAdvance(100,10000,false));var series=h.r.calendar.next().orElseThrow();
            h.run(()->h.r.cash.planDue(L.office().room(),series.generation(),p,(o,k,d)->RevenueProof.QUALIFIED));
            ok(h.r.cash.source(new SourceKey(L.office().room(),1)).orElseThrow().earned()==1000,"normal rent owner uses functional current evidence");
            ok(h.world.writes==0&&h.world.blocks.get(L.doorLower()).equals(lower)&&!h.r.builds.physicallyCurrent(S.id(),h.world),"no rewrite or counterfeit exact receipt");
            try(var inbox=h.r.roomInputs.orderedInbox(4)){
                try(var source=inbox.register(p)){
                    h.world.unloaded.add(L.doorUpper());
                    ok(source.captureChanged(110)==RoomInputInbox.Offer.INCOMPLETE,"one compatible door half cannot establish function");
                    h.world.unloaded.clear();h.world.unloaded.add(EXTERNAL);h.world.blocks.put(L.doorUpper(),L.profile().section().specs().stream().filter(c->c.cell().equals(L.doorUpper())).findFirst().orElseThrow().target());
                    ok(source.captureChanged(120)==RoomInputInbox.Offer.QUEUED,"observed pair contradicts every coherent variant despite absent external cell");
                    inbox.seal(120);h.run(()->h.r.calendar.planAdvance(120,10000,false));h.run(()->inbox.planBatch(32));
                    ok(h.r.roomInputs.lastFact(S.id()).orElseThrow().condition()==RoomInputBook.Condition.BLOCKED,"partial group mismatch fact");
                    h.world.blocks.put(L.doorUpper(),upper);ok(source.captureChanged(130)==RoomInputInbox.Offer.INCOMPLETE,"compatible pair with absent exterior cannot restore fact");
                    h.world.unloaded.clear();ok(source.captureChanged(140)==RoomInputInbox.Offer.QUEUED,"complete coherent pair can restore");
                    inbox.seal(140);h.run(()->h.r.calendar.planAdvance(140,10000,false));h.run(()->inbox.planBatch(32));
                    ok(h.r.roomInputs.lastFact(S.id()).orElseThrow().condition()==RoomInputBook.Condition.FUNCTIONAL,"full actual restoration");
                }
                var unstable=new RoomVolumeReadback(profile,h.r.builds,h.r.routes,h.r.world,wrapped(h.world,true));
                try(var source=inbox.register(unstable)){
                    h.world.blocks.put(EXTERNAL,"sand");ok(source.captureChanged(150)==RoomInputInbox.Offer.INCOMPLETE,"changed generation rejects even negative sample");
                }
            }
            var v=profile.functionalStates().getFirst();boolean rejected=false;
            try{new RoomVolumeReadback.Profile("overlap",S,profile.external(),profile.nodes(),profile.edges(),profile.walks(),List.of(v,v));}catch(IllegalArgumentException ex){rejected=true;}ok(rejected,"overlapping state groups rejected");
        }
        pass("coherent functional door states, real commission and rent, strict build state unchanged, no absence proof");
    }
    private static void due(BusinessEconomySuite.H h,long tick)throws Exception{
        var p=proof(h,h.world);h.run(()->h.r.calendar.planAdvance(tick,10000,false));
        var s=h.r.calendar.next().orElseThrow();h.run(()->h.r.cash.planDue(L.office().room(),s.generation(),p,(o,k,d)->d==tick&&p.current(S)?RevenueProof.QUALIFIED:RevenueProof.UNKNOWN));
    }
    private static final CellKey ROOF_A=new CellKey("world",47,67,1),ROOF_B=new CellKey("world",51,67,1);
    private static final Set<CellKey> ROOF=Set.of(ROOF_A,ROOF_B);
    private static final class ProjectionProof implements LogicalBuildBook.Proof,WorksiteBook.SitePort {
        final BusinessEconomySuite.H h;final RoomVolumeReadback p;boolean restore;
        ProjectionProof(BusinessEconomySuite.H h){this.h=h;p=proof(h,h.world);}
        public Optional<UUID> candidate(Person person,Task task){return Optional.of(L.office().anchor());}
        public boolean clear(Person person,WorksiteBook.Mandate mandate){return person.body().state()==BodyState.NONE;}
        public boolean work(Person person,WorksiteBook.Mandate mandate,Task task,WorldMutationGateway.Cell baseline){return ROOF.contains(task.spec().cell())&&baseline.expected().equals("air")&&person.body().state()==BodyState.NONE;}
        public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return p.projectionCurrent(h.r.logicalBuilds,r,t,h.world,o);}
        public boolean restored(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return restore&&o.fingerprint().equals("air")&&rejoin(r,t,o);}
    }
    private static void buildPendingRoom(BusinessEconomySuite.H h)throws Exception{
        setup(h);var proof=new ProjectionProof(h);for(var cell:ROOF)h.world.blocks.put(cell,"air");finishExcept(h,S,ROOF);
        var builder=id(201);h.run(()->h.r.people.planCreate(builder,"Projection fixture builder",Depth.PERSISTENT,L.office().anchor()));
        h.run(()->h.r.people.planEmployment(builder,h.r.people.require(builder).revision(),new Job(Employment.TOWER,T,"BUILDER")));
        for(var cell:List.of(ROOF_A,ROOF_B)){
            h.run(()->h.r.world.planClaim(cell,T,"air",h.world));
            var m=h.run(()->h.r.worksites.planAssign(builder,T,S.id(),cell,L.office().anchor(),WALK,128,proof));
            h.world.unloaded.addAll(proof.p.expected().keySet());
            ok(h.run(()->h.r.logicalBuilds.planWork(m,h.world,proof)).status()==CellWorkDriver.Status.PROGRESS,"actual logical completion, fixture worker");
            ok(h.run(()->h.r.worksites.planRelease(m,proof)),"release original logical mandate");h.world.unloaded.clear();
        }
        h.world.unloaded.addAll(proof.p.expected().keySet());
        ok(h.r.builds.summary(S.id()).verified()==78&&h.r.logicalBuilds.activeCount()==2&&h.r.logicalBuilds.workFinished(S.id()),"all logical work done, only real physical receipts count");
        ok(!h.run(()->h.r.commissioning.planStep(S.id(),h.world,proof.p)).progressed()&&h.r.offices.office(L.office().room()).isEmpty()&&h.world.writes==0,"no unproved offscreen commission");
    }
    private static void drive(SimulationDriver d,long target){long limit=System.nanoTime()+10_000_000_000L;for(;;){var result=d.pump(target,10000);if(result.state()==SimulationDriver.State.CAUGHT_UP)return;if(result.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("projection driver "+result);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int count){for(int i=0;i<count;i++)drive(d,h.now()+1);}
    private static Map<CellKey,String> savedBaseline(RoomVolumeReadback p){
        var baseline=new HashMap<>(p.expected());for(var c:ROOF)baseline.put(c,"air");return baseline;
    }
    private static void inspectPending(BusinessEconomySuite.H h,RoomVolumeReadback p,long serialA,long serialB)throws Exception{
        var baseline=savedBaseline(p);long sequence=h.r.sequence();
        try(var review=p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
            var match=review.inspect(p.profileIdentity(),baseline);
            ok(match.status()==Status.MATCH&&match.logicalReceipts().equals(Map.of(ROOF_A,serialA,ROOF_B,serialB)),"projection identifies original two logical receipts on complete baseline");
            ok(p.inspectFingerprints(baseline).status()==Status.FINGERPRINT_CHANGED&&!p.current(S),"projected function not physical match or qualification");
            ok(review.inspect("wrong-profile",baseline).status()==Status.WRONG_PROFILE,"wrong sample profile refused");
            baseline.put(ROOF_A,"stone");ok(review.inspect(p.profileIdentity(),baseline).status()==Status.FINGERPRINT_CHANGED,"desired target not accepted as physical baseline");
            baseline.put(ROOF_A,"obsidian");ok(review.inspect(p.profileIdentity(),baseline).logicalReceipts().isEmpty(),"no partial receipt grant for foreign edit");
            baseline.put(ROOF_A,"air");baseline.remove(ROOF_B);ok(review.inspect(p.profileIdentity(),baseline).status()==Status.UNAVAILABLE,"incomplete pending baseline refused");baseline.put(ROOF_B,"air");
            baseline.put(EXTERNAL,"sand");ok(review.inspect(p.profileIdentity(),baseline).status()==Status.FINGERPRINT_CHANGED,"external actual blocker retained");baseline.put(EXTERNAL,p.expected().get(EXTERNAL));
            baseline.put(new CellKey("world",0,0,0),"air");ok(review.inspect(p.profileIdentity(),baseline).status()==Status.WRONG_PROFILE,"extra cell cannot enlarge reviewed scope");baseline.remove(new CellKey("world",0,0,0));
            ok(h.r.sequence()==sequence&&h.world.writes==0&&h.r.builds.summary(S.id()).verified()==78&&h.r.offices.office(L.office().room()).isEmpty(),"inspection does not commit, register, physically verify or write");
            var unrelated=new CellKey("world",900,64,900);var foreignFence=new OperationId(id(203));h.run(()->h.r.resources.planMarkPhysicalFence(unrelated,foreignFence));h.run(()->h.r.resources.planReleaseVerifiedFence(unrelated,foreignFence));
            ok(review.inspect(p.profileIdentity(),baseline).status()==Status.MATCH,"unrelated cell activity does not revoke scope");
            var fence=new OperationId(id(204));h.run(()->h.r.resources.planMarkPhysicalFence(EXTERNAL,fence));
            ok(p.beginProjectedInspection(h.r.logicalBuilds).isEmpty()&&h.r.world.inputWatchMetrics().scopes()==1,"unsafe capture denied without leaking witness");
            h.run(()->h.r.resources.planReleaseVerifiedFence(EXTERNAL,fence));
            ok(review.inspect(p.profileIdentity(),baseline).status()==Status.OBSERVATION_CHANGED,"cell/fence ABA invalidates asynchronous review");
        }
        ok(h.r.world.inputWatchMetrics().scopes()==0,"release review resources");
        var fresh=p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow();ok(fresh.inspect(p.profileIdentity(),baseline).status()==Status.MATCH,"fresh scope can inspect after explicit fence release");fresh.close();
        ok(fresh.inspect(p.profileIdentity(),baseline).status()==Status.OBSERVATION_CHANGED&&h.r.world.inputWatchMetrics().scopes()==0,"closed review cannot be reused");
        var dynamic=new RoomVolumeReadback(L.functionalDoor("fixture_door_lower_open","fixture_door_upper_open"),h.r.builds,h.r.routes,h.r.world,h.world);
        try(var review=dynamic.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
            baseline.put(L.doorLower(),"fixture_door_lower_open");
            ok(review.inspect(dynamic.profileIdentity(),baseline).status()==Status.FINGERPRINT_CHANGED,"incoherent door group cannot pass projected review");
            baseline.put(L.doorUpper(),"fixture_door_upper_open");
            ok(review.inspect(dynamic.profileIdentity(),baseline).status()==Status.MATCH,"coherent already verified door shares projected structural rules");
        }
        var group=new RoomVolumeReadback.StateGroup(List.of(Map.of(ROOF_A,"stone",ROOF_B,"stone"),Map.of(ROOF_A,"iron",ROOF_B,"iron")));
        var grouped=new RoomVolumeReadback(new RoomVolumeReadback.Profile("grouped-pending-test",S,L.profile().external(),L.profile().nodes(),L.profile().edges(),L.profile().walks(),List.of(group)),h.r.builds,h.r.routes,h.r.world,h.world);
        ok(grouped.beginProjectedInspection(h.r.logicalBuilds).isEmpty()&&h.r.world.inputWatchMetrics().scopes()==0,"even real pending receipts cannot substitute dynamic grouped cells");
    }
    private static void fullProjection(Path dir)throws Exception{
        Path f=dir.resolve("projection-room"),cp=dir.resolve("projection-room-cp");Map<CellKey,String> blocks;long serialA,serialB;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){buildPendingRoom(h);blocks=Map.copyOf(h.world.blocks);serialA=h.r.logicalBuilds.receipt(S.id(),ROOF_A).orElseThrow().serial();serialB=h.r.logicalBuilds.receipt(S.id(),ROOF_B).orElseThrow().serial();}
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(blocks);var p=new ProjectionProof(h);var a=h.r.logicalBuilds.receipt(S.id(),ROOF_A).orElseThrow();var task=h.r.builds.task(S.id(),ROOF_A).orElseThrow();
            ok(a.serial()==serialA&&h.r.logicalBuilds.receipt(S.id(),ROOF_B).orElseThrow().serial()==serialB,"both original pending receipts survive checkpoint");
            inspectPending(h,p.p,serialA,serialB);
            ok(p.rejoin(a,task,h.world.observe(ROOF_A))&&!p.p.current(S),"projection evidence is not room qualification; other pending baseline read as air");
            var stale=new WorldCellsPort.Observation(WorldCellsPort.Availability.ENTITY_TICKING,"air",99);
            ok(!p.rejoin(a,task,stale),"stale selected sample denied");
            ok(!p.p.projectionCurrent(h.r.logicalBuilds,a,task,wrapped(h.world,false),h.world.observe(ROOF_A)),"projection proof bound to actual world port");
            h.world.blocks.put(ROOF_B,"stone");ok(!p.rejoin(a,task,h.world.observe(ROOF_A)),"unperformed other target not accepted as prior receipt");h.world.blocks.put(ROOF_B,"air");
            h.r.roomInputs.installReviewedOfficeCommissioning(s->s.equals(S.id())?Optional.of(p.p):Optional.empty());
            var d=h.r.driver(new SimulationDriver.Ports(s->false,(o,k,due)->RevenueProof.UNKNOWN,(x,y)->false,(x,y)->false,h.world,1),WALK,128,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.DENY,(x,y)->false,(x,y)->false,1,1,100,p,null,0,p,2));
            h.world.unloaded.add(ROOF_B);rounds(h,d,8);ok(h.world.writes==0&&h.r.logicalBuilds.activeCount()==2,"partial return cannot write either room cell");h.world.unloaded.clear();
            h.world.blocks.put(EXTERNAL,"sand");rounds(h,d,8);ok(h.world.writes==0&&h.r.offices.office(L.office().room()).isEmpty(),"external ingress mismatch prevents projection and commission");h.world.blocks.put(EXTERNAL,"air");
            var fence=new OperationId(id(202));h.run(()->h.r.resources.planMarkPhysicalFence(EXTERNAL,fence));rounds(h,d,8);ok(h.world.writes==0,"external safety fence blocks full reviewed projection");h.run(()->h.r.resources.planReleaseVerifiedFence(EXTERNAL,fence));
            try(var priorProjection=p.p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
                ok(priorProjection.inspect(p.p.profileIdentity(),savedBaseline(p.p)).status()==Status.MATCH,"fresh pre-conflict review");
                h.world.blocks.put(ROOF_A,"obsidian");rounds(h,d,8);ok(h.world.writes==0&&h.r.logicalBuilds.receipt(S.id(),ROOF_A).orElseThrow().conflict()&&h.world.blocks.get(ROOF_A).equals("obsidian"),"foreign selected target reaches real owner conflict without writes");
                ok(p.p.beginProjectedInspection(h.r.logicalBuilds).isEmpty()&&priorProjection.inspect(p.p.profileIdentity(),savedBaseline(p.p)).status()==Status.OBSERVATION_CHANGED,"conflict invalidates unmaterialized review");
            }
            // A second conflict may already exist from the earlier per-cell proof path.
            h.world.blocks.put(ROOF_B,"obsidian");
            h.run(()->h.r.logicalBuilds.planProject(serialB,h.world,new LogicalBuildBook.Proof(){
                public boolean work(Person builder,WorksiteBook.Mandate mandate,Task t,WorldMutationGateway.Cell baseline){return false;}
                public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return true;}
            }));
            ok(h.r.logicalBuilds.receipt(S.id(),ROOF_B).orElseThrow().conflict()&&h.world.writes==0,"two durable conflicts without writes");
            h.world.blocks.put(ROOF_A,"air");p.restore=true;rounds(h,d,8);
            ok(h.r.logicalBuilds.receipt(S.id(),ROOF_A).orElseThrow().conflict()&&h.world.writes==0,"other foreign conflict still blocks recovery");
            h.world.blocks.put(ROOF_B,"air");p.restore=false;rounds(h,d,8);ok(h.world.writes==0,"restored fingerprints alone not restoration proof");p.restore=true;rounds(h,d,40);
            ok(h.world.writes==2&&h.r.builds.summary(S.id()).allSpecifiedCellsVerified()&&h.r.logicalBuilds.activeCount()==0,"normal projection sweep completes both exact writes and receipts");
            ok(h.r.commissioning.view(S.id()).orElseThrow().phase()==RoomCommissioning.Phase.COMMISSIONED&&h.r.offices.office(L.office().room()).isPresent()&&h.r.roomInputs.profileState(S.id()).orElseThrow().active(),"ordinary commission and durable reviewed profile after full materialization");
            try(var review=p.p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
                var match=review.inspect(p.p.profileIdentity(),p.p.expected());ok(match.status()==Status.MATCH&&match.logicalReceipts().isEmpty(),"materialized room does not repeat closed logical receipts");
                ok(review.inspect(p.p.profileIdentity(),savedBaseline(p.p)).status()==Status.FINGERPRINT_CHANGED,"prior baseline cannot be reused after materialization");
            }
            ok(h.r.world.inputWatchMetrics().scopes()==0,"all projected reviews released");
            h.world.blocks.put(ROOF_A,"foreign-later");rounds(h,d,10);ok(h.world.writes==2&&h.world.blocks.get(ROOF_A).equals("foreign-later")&&!p.p.current(S),"later edit never overwritten by terminal projection");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.logicalBuilds.activeCount()==0&&r.commissioning.view(S.id()).orElseThrow().phase()==RoomCommissioning.Phase.COMMISSIONED&&r.roomInputs.profileState(S.id()).orElseThrow().active(),"checkpoint plus suffix preserves actual room registration and no live receipts");}
        pass("reviewed two-chunk room projection: two real logical receipts, partial/external/foreign guards, automatic materialization and profile-bound commission");
    }
    /** Trusted fixture closure is deliberately synthetic. This test proves the domain contract,
     * not the Minecraft ingress/exposure contract that will be required for activation. */
    private static void operationalProjection(Path dir)throws Exception{
        Path f=dir.resolve("operational-room"),cp=dir.resolve("operational-room-cp"),loaded=dir.resolve("operational-loaded"),absent=dir.resolve("operational-absent");Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){buildPendingRoom(h);blocks=Map.copyOf(h.world.blocks);}
        try(var root=new SimulationRoot(new FileJournal(f))){root.exportCheckpoint(cp);}
        Files.copy(cp,loaded);Files.copy(cp,absent);var key=new SourceKey(L.office().room(),1);
        try(var h=new BusinessEconomySuite.H(new FileJournal(loaded))){
            h.world.blocks.putAll(blocks);var p=new ProjectionProof(h);h.r.roomInputs.installReviewedOfficeCommissioning(s->s.equals(S.id())?Optional.of(p.p):Optional.empty());
            var d=h.r.driver(new SimulationDriver.Ports(s->false,(o,k,due)->RevenueProof.QUALIFIED,(x,y)->false,(x,y)->false,h.world,1),WALK,128,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.DENY,(x,y)->false,(x,y)->false,1,1,100,p,null,0,p,2));
            drive(d,0);rounds(h,d,8);ok(h.world.writes==2&&h.r.offices.office(key.room()).isPresent(),"loaded reference materializes and registers");
            receptionAndLease(h,p.p);h.run(()->h.r.calendar.planAdvance(100,10000,false));var series=h.r.calendar.next().orElseThrow();h.run(()->h.r.cash.planDue(key.room(),series.generation(),p.p,(o,k,due)->RevenueProof.QUALIFIED));
            ok(h.r.cash.source(key).orElseThrow().earned()==1000&&h.r.cash.nextPeriod(key)==1,"loaded reference same first due identity and amount");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(absent))){
            h.world.blocks.putAll(blocks);var p=new ProjectionProof(h);h.world.unloaded.addAll(p.p.expected().keySet());
            var approval=new java.util.concurrent.atomic.AtomicBoolean(false);var cert=new java.util.concurrent.atomic.AtomicReference<RoomVolumeReadback.ProjectedCertificate>();
            h.r.roomInputs.installDiagnosticProjectedOfficeCommissioning(s->s.equals(S.id())?Optional.of(p.p):Optional.empty(),s->s.equals(S.id())?Optional.ofNullable(cert.get()):Optional.empty());
            try(var review=p.p.beginProjectedInspection(h.r.logicalBuilds).orElseThrow()){
                ok(review.certifyDiagnostic(p.p.profileIdentity(),savedBaseline(p.p),approval::get).isEmpty(),"no certificate without explicit dependency closure");
                ok(!h.run(()->h.r.commissioning.planStep(S.id(),h.world,p.p)).progressed(),"no commission from structural sample alone");approval.set(true);
                var c=review.certifyDiagnostic(p.p.profileIdentity(),savedBaseline(p.p),approval::get).orElseThrow();cert.set(c);
                h.reject(()->{var planned=h.r.commissioning.planStep(S.id(),h.world,p.p);var events=planned.events().stream().map(e->e.kind().equals("commission.operational.v1")?Event.of(e.kind(),S.id(),p.p.profileIdentity(),"1,999"):e).toList();return Transition.of(planned.value(),events);});
                ok(h.run(()->h.r.commissioning.planStep(S.id(),h.world,p.p)).reason().equals("ROOM_LOGICALLY_COMMISSIONED"),"ordinary domain commission with fresh candidate certificate");
                ok(h.r.commissioning.operationalReceipt(S.id()).orElseThrow().originals().equals(Set.copyOf(c.receipts().values()))&&h.r.roomInputs.profileState(S.id()).orElseThrow().active(),"atomic operational receipt and reviewed profile");
                ok(h.world.writes==0&&h.r.builds.summary(S.id()).verified()==78&&h.r.logicalBuilds.activeCount()==2&&!p.p.current(S)&&h.r.roomInputs.lastFact(S.id()).isEmpty(),"no counterfeit physical receipt or actual room fact");
                ok(!h.r.offices.qualified(L.office(),s->true),"plain physical qualification cannot bypass pending cells");
                receptionAndLease(h,p.p,true);
                var d=h.r.driver(new SimulationDriver.Ports(h.r.roomInputs.logicalQualification(p.p),(o,k,due)->RevenueProof.QUALIFIED,(x,y)->false,(x,y)->false),WALK,128);
                drive(d,100);ok(h.r.cash.source(key).orElseThrow().earned()==1000&&h.world.writes==0,"ordinary original due while still unmaterialized");
                approval.set(false);drive(d,200);ok(h.r.cash.pending(new PendingKey(key,1)).isPresent()&&!c.current(),"closure loss fences only future occurrence");approval.set(true);ok(!c.current(),"revoked certificate cannot revive");
                drive(d,300);ok(h.r.cash.pending(new PendingKey(key,2)).isPresent()&&h.r.cash.source(key).orElseThrow().earned()==1000,"no retroactive or stale authority");
            }
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(absent))){
            h.world.blocks.putAll(blocks);var p=new ProjectionProof(h);h.world.unloaded.addAll(p.p.expected().keySet());
            ok(h.r.commissioning.operationalReceipt(S.id()).isPresent()&&!h.r.roomInputs.logicalQualification(s->true).current(S),"historical operational receipt does not restore authority at boot");
            var d=h.r.driver(new SimulationDriver.Ports(p.p,(o,k,due)->RevenueProof.QUALIFIED,(x,y)->false,(x,y)->false,h.world,1),WALK,128,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.DENY,(x,y)->false,(x,y)->false,1,1,100,p,null,0,p,2));
            d.installOfficeInputProfiles(room->h.r.roomInputs.resolveBoundProfile(S.id(),h.world));
            drive(d,400);ok(h.r.cash.pending(new PendingKey(key,3)).isPresent(),"no boot authority from receipt alone");h.world.unloaded.clear();rounds(h,d,16);
            ok(h.world.writes==2&&h.r.logicalBuilds.activeCount()==0&&h.r.builds.summary(S.id()).allSpecifiedCellsVerified()&&h.r.commissioning.operationalReceipt(S.id()).isPresent(),"ordinary physical projection after logical commission; no duplicate domain registration");
            drive(d,500);ok(h.r.cash.source(key).orElseThrow().earned()==2000&&h.r.cash.nextPeriod(key)==5&&h.r.roomInputs.lastFact(S.id()).isPresent(),"normal current observation and future rent after materialization");
            for(int i=1;i<=3;i++)ok(h.r.cash.pending(new PendingKey(key,i)).isPresent(),"original unresolved occurrence preserved "+i);
        }
        Path cp2=dir.resolve("operational-final-cp");try(var r=new SimulationRoot(new FileJournal(absent))){r.exportCheckpoint(cp2);}try(var r=new SimulationRoot(new FileJournal(cp2))){ok(r.commissioning.operationalReceipt(S.id()).isPresent()&&r.cash.source(key).orElseThrow().earned()==2000&&r.logicalBuilds.activeCount()==0,"operational receipt checkpoint survives without duplicate work/rent");}
        pass("candidate projected domain commission with explicit synthetic closure: original rent, sticky invalidation, no boot authority, actual projection and checkpoint; NOT physical acceptance");
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createTempDirectory("sbt-room-volume");try{checkVolume(dir);revenueBoundary(dir);functionalDoor();fullProjection(dir);operationalProjection(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
        System.out.printf("ROOM_VOLUME_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());
    }
}
