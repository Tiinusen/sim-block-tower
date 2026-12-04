package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Task;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import java.util.function.BiConsumer;

/** K3r5: the current reviewed projection/commission/attachment chain, not a certificate for
 * unmaterialized rooms. Worker, key and travel inputs are test fixtures; only two roof writes
 * may pass the real world gateway. No new product owner or gameplay loop. */
final class K3FinalRoomBatch {
    static final long INTERVAL=20000;
    private final ServerFoundationRuntime rt;private final ServerLevel level;
    private final K3OfficeFixture a,b;private final K3RoomProbe.Move move;private final BiConsumer<String,String> log;
    private final List<CellKey> roofs;private final UUID section;
    private final List<WorksiteBook.Mandate> mandates=new ArrayList<>();
    private final Map<CellKey,Long> receipts=new HashMap<>();
    private RoomInputProducer producer;private SimulationDriver driver;private long blockedAttempts;private long raw;private long ceiling=INTERVAL-1;private boolean hold,restoration,projectionEnabled;
    private int absentPosts;private long settledA,settledB;
    K3FinalRoomBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,K3RoomProbe.Move move,BiConsumer<String,String> log){
        this.rt=rt;this.level=level;this.a=a;this.b=b;this.move=move;this.log=log;section=a.layout.profile().section().id();
        var o=a.origin;roofs=List.of(new CellKey(o.dimension(),o.x(),o.y()+3,o.z()+1),new CellKey(o.dimension(),o.x()+1,o.y()+3,o.z()+1));
        require(roofs.getFirst().x()>>4!=roofs.getLast().x()>>4,"fixture requires two distinct roof chunks");
    }
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    boolean permits(MutationIntent i){return projectionEnabled&&i.tower().equals(a.tower)&&roofs.contains(i.cell())&&i.before().equals("air")&&i.after().equals("stone");}
    void beforePost(){if(producer==null)return;if(!hold){require(raw<ceiling,"fixture clock reached next due before prerequisites");raw++;}absentPosts=a.absent()?Math.addExact(absentPosts,1):0;}
    private void go(K3OfficeFixture f){move.to(f.origin.x()-5,f.origin.y(),f.origin.z()-3);}
    private boolean caughtUp(){return rt.lane.idle()&&rt.lastDriverResult().filter(r->r.state()==SimulationDriver.State.CAUGHT_UP).isPresent();}
    private boolean active(K3OfficeFixture f){return producer.profile(f.room()).isPresent()&&!producer.metrics(f.room()).gap()&&rt.root.roomInputs.lastFact(f.layout.profile().section().id()).filter(x->x.condition()==RoomInputBook.Condition.FUNCTIONAL).isPresent();}
    private boolean state(CellKey c,String fp){var o=rt.port.observe(c);return o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&fp.equals(o.fingerprint());}
    private void edit(CellKey c,boolean foreign){require(state(c,foreign?"air":"obsidian"),"unexpected fixture roof baseline");require(level.setBlock(new BlockPos(c.x(),c.y(),c.z()),foreign?Blocks.OBSIDIAN.defaultBlockState():Blocks.AIR.defaultBlockState(),3),"fixture roof edit refused");}
    private final WorksiteBook.SitePort site=new WorksiteBook.SitePort(){
        public Optional<UUID> candidate(Person p,Task task){return task.section().equals(section)&&roofs.contains(task.spec().cell())?Optional.of(a.layout.office().anchor()):Optional.empty();}
        public boolean clear(Person p,WorksiteBook.Mandate m){return p.body().state()==BodyState.NONE&&m.section().equals(section)&&roofs.contains(m.cell());}
    };
    private final LogicalBuildBook.Proof proof=new LogicalBuildBook.Proof(){
        public boolean work(Person p,WorksiteBook.Mandate m,Task task,WorldMutationGateway.Cell baseline){return mandates.contains(m)&&task.section().equals(section)&&roofs.contains(task.spec().cell())&&baseline.expected().equals("air")&&a.absent()&&p.body().state()==BodyState.NONE;}
        public boolean rejoin(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return projectionEnabled&&Objects.equals(receipts.get(t.spec().cell()),r.serial())&&a.readback.projectionCurrent(rt.root.logicalBuilds,r,t,rt.port,o);}
        public boolean restored(LogicalBuildBook.Receipt r,Task t,WorldCellsPort.Observation o){return restoration&&o.fingerprint().equals("air")&&rejoin(r,t,o);}
    };
    private void enqueueMandates(K3RoomProbe run){
        for(int i=0;i<roofs.size();i++){var cell=roofs.get(i);var builder=UUID.nameUUIDFromBytes((section+"/K3r5/"+i).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            run.command("A claim roof baseline "+i,()->rt.root.world.planClaim(cell,a.tower,"air",rt.port),v->require(v.code()==WorldMutationGateway.Code.ACCEPTED,"roof claim"));
            run.command("A fixture builder "+i,()->rt.root.people.planCreate(builder,"K3r5 fixture builder",Depth.PERSISTENT,a.layout.office().anchor()),v->require(v.id().equals(builder),"builder"));
            run.command("A fixture employment "+i,()->rt.root.people.planEmployment(builder,rt.root.people.require(builder).revision(),new Job(Employment.TOWER,a.tower,"BUILDER")),v->require(v.job().tower().equals(a.tower),"job"));
            run.command("A ordinary roof mandate "+i,()->rt.root.worksites.planAssign(builder,a.tower,section,cell,a.layout.office().anchor(),Set.of(Mode.WALK),128,site),mandates::add);
        }
    }
    private void enqueueLogical(K3RoomProbe run){
        run.step("A both room chunks actually absent",a::absent);
        for(int i=0;i<roofs.size();i++){final int index=i;
            run.command("A logical roof work "+i,()->rt.root.logicalBuilds.planWork(mandates.get(index),rt.port,proof),v->{require(v.status()==CellWorkDriver.Status.PROGRESS,"logical work "+v);var r=rt.root.logicalBuilds.receipt(section,roofs.get(index)).orElseThrow();receipts.put(r.key().cell(),r.serial());});
            run.command("A release fixture worksite "+i,()->rt.root.worksites.planRelease(mandates.get(index),site),v->require(v,"release"));
        }
        run.action("verify two original logical receipts",()->{require(a.absent()&&rt.root.builds.summary(section).verified()==78&&rt.root.logicalBuilds.activeCount()==2&&rt.root.offices.office(a.room()).isEmpty()&&rt.port.writes()==0,"logical completion must not imply physical or operational completion");log.accept("FINAL_LOGICAL","two original receipts; 78/80 verified; absent=true; no commission; writes=0");});
    }
    SimulationDriver.CrewPorts crewPorts(){return new SimulationDriver.CrewPorts(rt.port,(w,o)->CellWorkDriver.Access.DENY,(p,t)->false,(p,t)->false,1,1,100,site,null,0,proof,2);}
    void enableProjection(){projectionEnabled=true;}
    private void begin(){
        raw=rt.root.calendar.state().orElseThrow().cursor();
        var ports=new SimulationDriver.Ports(s->false,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->a.fixtureManager(p.id())||b.fixtureManager(p.id()),rt.port,2);
        var crew=crewPorts();
        driver=rt.root.driver(ports,Set.of(Mode.WALK),128,null,0,crew);
        producer=rt.installRoomInputProducer(driver,64,RuntimeRoomContinuity.factory(level,rt.port));rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(()->raw,10000);
        log.accept("FINAL_RUNTIME","ordinary projection/commission/driver and automatic reviewed-profile factory; fixture clock and synthetic non-room proofs");
    }
    private long earned(K3OfficeFixture f){return rt.root.cash.source(f.key()).map(Source::earned).orElse(0L);}
    private void due(K3RoomProbe run,int number,long expectedA,long expectedB,boolean aCommissioned){
        run.step("period "+number+" A absent, B functional",()->absentPosts>=80&&a.absent()&&active(b)&&(!aCommissioned||active(a)));
        run.action("advance original due "+number,()->{raw=number*INTERVAL;hold=true;});
        run.step("period "+number+" committed",()->caughtUp()&&rt.root.cash.nextPeriod(b.key())==number&&(!aCommissioned||rt.root.cash.nextPeriod(a.key())==number));
        run.action("verify original due "+number,()->{require(a.absent()&&absentPosts>=80&&earned(a)==expectedA&&earned(b)==expectedB,"economic outcome");if(aCommissioned)require(rt.root.cash.pending(new PendingKey(a.key(),number-1)).isEmpty(),"unexpected unresolved original due");require(rt.root.cash.pending(new PendingKey(b.key(),number-1)).isEmpty(),"B unresolved due");settledA=expectedA;settledB=expectedB;log.accept("FINAL_PERIOD","period="+number+"; A="+expectedA+"; B="+expectedB+"; absentPosts="+absentPosts+"; writes="+rt.port.writes());ceiling=(number+1)*INTERVAL-1;hold=false;});
    }
    /** Shared diagnostic setup only: the original logical receipts, without a lease,
     * projection write or room commission. The caller chooses the safe move away. */
    void enqueueUnmaterialized(K3RoomProbe run,boolean first,Runnable beforeLeave,Runnable leave){enqueueUnmaterialized(run,first,beforeLeave,leave,r->{});}
    void enqueueUnmaterialized(K3RoomProbe run,boolean first,Runnable beforeLeave,Runnable leave,java.util.function.Consumer<K3RoomProbe> loadedSetup){
        run.action("go to unfinished construction site",()->go(a));a.enqueueBuild(run,first,Set.copyOf(roofs));enqueueMandates(run);
        loadedSetup.accept(run);run.action("capture unfinished physical baseline",beforeLeave);run.action("leave unfinished site",leave);enqueueLogical(run);
    }
    void enqueue(K3RoomProbe run){
        // Both normal office commissions must bind their reviewed profile in the same frame.
        rt.root.roomInputs.installReviewedOfficeCommissioning(s->s.equals(section)?Optional.of(a.readback):s.equals(b.layout.profile().section().id())?Optional.of(b.readback):Optional.empty());
        run.action("go to A construction site",()->go(a));a.enqueueBuild(run,true,Set.copyOf(roofs));enqueueMandates(run);
        run.action("leave unfinished A, go to B",()->go(b));enqueueLogical(run);b.enqueue(run,false);
        run.action("start current ordinary driver and profile factory",this::begin);
        due(run,1,0,1000,false);
        run.action("verify A not opened while unmaterialized",()->require(rt.port.writes()==0&&rt.root.logicalBuilds.activeCount()==2&&rt.root.offices.office(a.room()).isEmpty()&&producer.budget().scopes()==1,"unmaterialized room falsely open"));
        run.action("return to A with projection disabled",()->go(a));run.step("A physical full readback available",a::ready);
        run.action("explicitly block exterior ingress and enable projection",()->{a.foreignEdit();blockedAttempts=driver.projectionMetrics().attempts();projectionEnabled=true;});
        run.step("ordinary projection has attempted blocked room",()->rt.root.logicalBuilds.activeCount()==2&&rt.root.offices.office(a.room()).isEmpty()&&rt.port.writes()==0&&driver.projectionMetrics().attempts()>=blockedAttempts+2);
        run.action("restore ingress, place foreign roof block",()->{a.restoreFixtureCorridor();edit(roofs.getFirst(),true);});
        run.step("ordinary projection records original receipt conflict",()->rt.root.logicalBuilds.receipt(section,roofs.getFirst()).filter(LogicalBuildBook.Receipt::conflict).isPresent());
        run.action("check foreign conflict, zero writes",()->{require(state(roofs.getFirst(),"obsidian")&&rt.port.writes()==0&&rt.root.offices.office(a.room()).isEmpty(),"foreign overwrite or premature commission");log.accept("FINAL_CONFLICT","foreign roof preserved; writes=0; original receipt conflict");edit(roofs.getFirst(),false);restoration=true;});
        run.step("ordinary driver projects both roofs and commissions A",()->rt.root.logicalBuilds.activeCount()==0&&rt.root.offices.office(a.room()).isPresent()&&rt.root.roomInputs.profileState(section).filter(RoomInputBook.ProfileState::active).isPresent()&&active(a));
        run.action("verify actual full room and automatic attachment",()->{require(rt.port.writes()==2&&a.exact()&&rt.root.builds.summary(section).allSpecifiedCellsVerified()&&producer.budget().scopes()==2,"full room projection/commission/attachment");log.accept("FINAL_COMMISSION","80/80 verified; writes=2; original receipts closed; durable profile and automatic attach");});
        a.enqueueLease(run,true,true);
        run.step("A active lease and fresh observation",()->active(a));run.action("leave A again, return to B",()->go(b));
        due(run,2,1000,2000,true);
        run.action("return A for legitimate post-commission edit",()->go(a));run.step("A ready after rejoin",()->a.ready()&&active(a));
        run.action("actual post-commission ingress edit",a::foreignEdit);
        run.step("A negative input committed",()->rt.root.roomInputs.lastFact(section).filter(f->f.condition()==RoomInputBook.Condition.BLOCKED).isPresent()&&!producer.metrics(a.room()).gap());
        run.action("leave blocked A, go B",()->go(b));
        run.step("A actually absent and B functional",()->absentPosts>=80&&a.absent()&&active(b));
        run.action("third due with actual known blocker",()->{raw=3*INTERVAL;hold=true;});
        run.step("third due settled",()->caughtUp()&&rt.root.cash.nextPeriod(a.key())==3&&rt.root.cash.nextPeriod(b.key())==3);
        run.action("verify final economics and exact writes",()->{require(a.absent()&&absentPosts>=80&&earned(a)==1000&&earned(b)==3000&&rt.port.writes()==2&&rt.root.cash.pending(new PendingKey(a.key(),2)).isEmpty()&&rt.root.cash.pending(new PendingKey(b.key(),2)).isEmpty(),"known blocker outcome");log.accept("FINAL_PERIOD","period=3; A=1000; B=3000; absentPosts="+absentPosts+"; writes=2");ceiling=4*INTERVAL-1;hold=false;});
        run.action("return A, preserve later edit",()->go(a));run.step("A actual foreign corridor preserved",()->a.ready()&&a.foreignPreserved());
        run.action("complete final scope",()->{require(rt.port.writes()==2&&rt.root.logicalBuilds.activeCount()==0&&settledA==1000&&settledB==2000,"final counts");log.accept("FINAL_SEQUENCE","A=1000; B=3000; two product writes; atomic commission and automatic attach; later foreign block preserved; G-U0=NOT_PASSED");});
        run.action("restore fixture corridor for restart reference",a::restoreFixtureCorridor);
        run.step("new functional input before server stop",()->a.exact()&&active(a));
        run.action("leave functional A at server stop, return B",()->go(b));
        run.step("A actually absent before normal server stop",()->absentPosts>=80&&a.absent()&&active(b)&&active(a));
        run.action("mark restart reference",()->log.accept("FINAL_RESTART_REFERENCE","A=1000; B=3000; A functional and actually absent; both profiles durable; no more writes"));
    }
}
