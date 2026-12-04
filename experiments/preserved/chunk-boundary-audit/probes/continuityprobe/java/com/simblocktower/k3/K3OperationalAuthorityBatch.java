package com.simblocktower.k3;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.world.MutationIntent;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.util.function.*;
/** Integrated diagnostic; explicit fixture closure, NOT general G-U0 authority. */
final class K3OperationalAuthorityBatch implements AutoCloseable {
    private final ServerFoundationRuntime rt;private final ServerLevel level;private final K3OfficeFixture a,b;
    private final K3RoomProbe.Move move;private final BiConsumer<String,String> log;private final K3FinalRoomBatch construction;
    private final StoredRoomReader reader;private final RoomMaterializationBarrier barrier;private RoomMaterializationBarrier.Scope scope;private RoomVolumeReadback.ProjectionReview review;private RoomVolumeReadback.ProjectedCertificate cert;
    private RoomInputProducer producer;private long raw,ceiling;private boolean hold;private int absentA,absentB;
    K3OperationalAuthorityBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,K3RoomProbe.Move move,BiConsumer<String,String> log){
        this.rt=rt;this.level=level;this.a=a;this.b=b;this.move=move;this.log=log;construction=new K3FinalRoomBatch(rt,level,b,a,move,log);reader=new StoredRoomReader(level,rt.port);barrier=new RoomMaterializationBarrier(rt);
    }
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private void go(K3OfficeFixture f){move.to(f.origin.x()-5,f.origin.y(),f.origin.z()-3);}
    String refusalDiagnostic(){return "preflight waits="+rt.port.preflightWaits()+"; readiness="+rt.port.lastReadiness()+"; refusals="+rt.port.refusals()+"; last="+rt.port.lastRefusal()+"; rejoin="+(scope==null?"NO_SCOPE":scope.lastRejoin())+"; blockers="+(scope==null?List.of():scope.lastBlockingBodies());}
    boolean permits(MutationIntent i){return construction.permits(i);}
    void beforePost(){if(scope!=null&&scope.violation().isPresent())throw new IllegalStateException("materialization method failure: "+scope.violation().orElseThrow());if(!hold&&producer!=null){require(raw<ceiling,"fixture clock reached next due");raw++;}absentA=a.absent()?Math.addExact(absentA,1):0;absentB=b.absent()?Math.addExact(absentB,1):0;}
    private UUID section(K3OfficeFixture f){return f.layout.profile().section().id();}
    private boolean fact(K3OfficeFixture f,RoomInputBook.Condition c){return producer.profile(f.room()).isPresent()&&!producer.metrics(f.room()).gap()&&rt.root.roomInputs.lastFact(section(f)).filter(x->x.condition()==c).isPresent();}
    private void begin(boolean restart){
        raw=rt.root.calendar.state().orElseThrow().cursor();ceiling=(restart?3:1)*K3FinalRoomBatch.INTERVAL-1;
        var ports=new SimulationDriver.Ports(s->false,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->a.fixtureManager(p.id())||b.fixtureManager(p.id()),rt.port,2);
        var driver=rt.root.driver(ports,Set.of(Mode.WALK),128,null,0,construction.crewPorts());
        producer=rt.installRoomInputProducer(driver,64,RuntimeRoomContinuity.factory(level,rt.port));
        require(rt.initialRoomRestore().size()==2&&rt.initialRoomRestore().stream().filter(r->r.status()==RoomInputProducer.RestoreStatus.BOUND).count()==(restart?2:1),"reviewed attachment "+rt.initialRoomRestore());
        if(!restart)require(rt.initialRoomRestore().stream().anyMatch(r->r.room().equals(b.room())&&r.status()==RoomInputProducer.RestoreStatus.MATERIALIZATION_PENDING),"pending attachment not retained");
        rt.enableStoredRoomStartup(Set.of(a.readback.profileIdentity(),b.readback.profileIdentity()));rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(()->raw,10000);
    }
    private void certify(){
        var sample=reader.takeSample().orElseThrow();
        // Fixture assumes omitted service/body/BE/ingress closure; actual lifecycle and logical guards still apply.
        require(scope.acceptDetached(sample),"detached sample does not match last loaded boundary");
        cert=review.certifyDiagnostic(sample.profileIdentity(),sample.fingerprints(),scope::detachedCurrent).orElseThrow();
        require(cert.current()&&cert.receipts().size()==2&&rt.root.builds.summary(section(b)).verified()==78,"projected certificate");
        log.accept("AUTH_CERT","two original receipts; 78/80 physical; actual stored sample; guarded candidate; residual synthetic closure");
    }
    private void due(K3RoomProbe run,int number,long ea,long eb,int writes,BooleanSupplier ready){
        run.step("original due prerequisites "+number,ready);
        run.action("advance original due "+number,()->{raw=number*K3FinalRoomBatch.INTERVAL;hold=true;});
        run.step("original due committed "+number,()->rt.lane.idle()&&rt.lastDriverResult().filter(r->r.state()==SimulationDriver.State.CAUGHT_UP).isPresent()&&rt.root.cash.nextPeriod(a.key())==number&&rt.root.cash.nextPeriod(b.key())==number);
        run.action("verify original due "+number,()->{
            require(rt.root.cash.source(a.key()).orElseThrow().earned()==ea&&rt.root.cash.source(b.key()).orElseThrow().earned()==eb&&rt.port.writes()==writes,"due economics "+number);
            require(rt.root.cash.pending(new PendingKey(a.key(),number-1)).isEmpty()&&rt.root.cash.pending(new PendingKey(b.key(),number-1)).isEmpty(),"unexpected pending original");
            log.accept("AUTH_DUE","period="+number+"; A="+ea+"; B="+eb+"; writes="+writes+"; absentA="+absentA+"; absentB="+absentB);
            ceiling=(number+1)*K3FinalRoomBatch.INTERVAL-1;hold=false;
        });
    }
    void enqueueReference(K3RoomProbe run){enqueueReference(run,null);}
    void enqueueReference(K3RoomProbe run,K3MaterializationChallenges challenges){enqueueReference(run,challenges,null);}
    void enqueueReference(K3RoomProbe run,K3MaterializationChallenges challenges,K3EntityRegionProbe entityProbe){
        rt.root.roomInputs.installDiagnosticProjectedOfficeCommissioning(s->s.equals(section(a))?Optional.of(a.readback):s.equals(section(b))?Optional.of(b.readback):Optional.empty(),s->s.equals(section(b))?Optional.ofNullable(cert):Optional.empty());
        run.action("visit physical reference A",()->go(a));a.enqueue(run,true);
        construction.enqueueUnmaterialized(run,false,()->{scope=barrier.arm(b.readback);if(entityProbe!=null)log.accept("AUTH_PRE_UNLOAD","loaded boundary armed before departure");},()->go(a),r->{b.enqueueReception(r,false);if(entityProbe!=null)entityProbe.enqueueLoaded(r,barrier);});
        run.step("80 actual absent Posts before certificate",()->absentB>=80&&a.ready());
        if(entityProbe!=null)run.step("native entity-region storage while block and entity chunks absent",entityProbe::poll);
        run.action("begin original logical witness and native read",()->{review=b.readback.beginProjectedInspection(rt.root.logicalBuilds).orElseThrow();require(reader.begin(b.readback),"native request refused");});
        run.step("native projection sample",()->{var s=reader.poll();if(s==StoredRoomReader.Status.READING)return false;require(s==StoredRoomReader.Status.COMPLETE,"native sample "+s+" "+reader.detail());certify();return true;});
        run.command("ordinary logical office commission B",()->rt.root.commissioning.planStep(section(b),rt.port,b.readback),v->{require(v.progressed()&&rt.root.commissioning.operationalReceipt(section(b)).isPresent()&&rt.root.builds.summary(section(b)).verified()==78&&rt.port.writes()==0,"logical commission");log.accept("AUTH_COMMISSION","operational receipt; physical 78/80; writes=0");});
        b.enqueueOfficeLease(run,false,false,rt.root.roomInputs.logicalQualification(s->s.equals(b.receptionSection)));
        run.action("install ordinary driver and deferred attachment",()->begin(false));
        due(run,1,1000,1000,0,()->absentB>=80&&fact(a,RoomInputBook.Condition.FUNCTIONAL)&&cert.current());
        run.action("assert first rent with unmaterialized room",()->require(rt.root.builds.summary(section(b)).verified()==78&&rt.root.logicalBuilds.activeCount()==2&&rt.root.roomInputs.lastFact(section(b)).isEmpty()&&b.absent(),"false physical completion"));
        run.action("visit B before enabling writes",()->{if(challenges!=null)challenges.resetSendWitness();move.to(b.origin.x()-24,b.origin.y(),b.origin.z()-3);});run.step("actual B loaded",b::ready);if(entityProbe!=null)run.step("same persistent entity reappears after rejoin",entityProbe::rejoined);
        if(challenges!=null)challenges.beforeProjection(run,()->scope);
        run.action("invalidate old certificate before projection",()->{require(!cert.current(),"old detached certificate retained");review.close();review=null;if(challenges!=null)challenges.createControlledBody();construction.enableProjection();});
        if(challenges!=null)run.step("prove stable body preflight then relocate only fixture items",()->challenges.proveBodyWait(scope));
        run.step("two real writes and original physical receipts",()->rt.root.builds.summary(section(b)).verified()==80&&rt.root.logicalBuilds.activeCount()==0);
        run.action("completed receipts alone cannot expose B",()->{require(!b.readback.current(b.readback.profile().section())&&rt.root.roomInputs.lastFact(section(b)).isEmpty(),"premature physical room authority");if(entityProbe!=null)log.accept("AUTH_EXPOSURE_FENCE","complete physical receipts; no current room qualification or actual input");});
        run.step("guarded physical release",()->{
            if(scope.observedWrites()!=2||!scope.release())return false;
            log.accept("AUTH_BARRIER_RELEASE","two admitted native writes; full committed readback; scope released");return true;
        });
        // Vanilla is allowed to resume immediately. The first NEW committed input may already
        // be BLOCKED; waiting specifically for FUNCTIONAL would deadlock with a real blocker.
        run.step("fresh ordinary input after release",()->{
            require(scope.state()==RoomMaterializationBarrier.State.RELEASED,"input before release");
            for(var condition:RoomInputBook.Condition.values())if(fact(b,condition)){
                log.accept("AUTH_FIRST_ACTUAL_INPUT","condition="+condition+"; after committed physical release");return true;
            }return false;
        });
        run.action("verify materialization",()->{require(rt.port.writes()==2&&rt.root.commissioning.operationalReceipt(section(b)).isPresent()&&barrier.activeCells()==0,"materialization count and released guard");log.accept("AUTH_MATERIALIZED","80/80; writes=2; original commission retained; actual fact");});
        if(challenges!=null){
            challenges.afterRelease(run,()->scope);
            due(run,2,2000,1000,2,()->absentA>=80&&fact(a,RoomInputBook.Condition.FUNCTIONAL)&&fact(b,RoomInputBook.Condition.BLOCKED));
            return;
        }
        due(run,2,2000,2000,2,()->absentA>=80&&fact(a,RoomInputBook.Condition.FUNCTIONAL)&&fact(b,RoomInputBook.Condition.FUNCTIONAL));
        run.action("seal with A absent and B present",()->require(absentA>=80&&b.ready(),"restart baseline"));
    }
    void enqueueRestart(K3RoomProbe run){
        run.action("stay at B without visiting A",()->go(b));run.step("A actually absent before startup",()->absentA>=80&&b.ready());
        run.action("match actual native save boundary",()->{require(rt.root.saveIdentity.matchedStartupBoundary().isPresent(),"native save boundary absent or stale");begin(true);});
        run.step("new stored input without visiting A",()->producer.storedStartupMetrics().filter(m->m.matchedBoundary()&&m.handedOff()==1&&m.refused()==1&&m.queued()==0&&!m.reading()).isPresent()&&fact(a,RoomInputBook.Condition.FUNCTIONAL)&&fact(b,RoomInputBook.Condition.FUNCTIONAL));
        run.action("record actual restart acquisition",()->{require(a.absent(),"A visited before restart authority");log.accept("AUTH_RESTART","matched native marker; one new absent input; no visit");});
        due(run,3,3000,3000,0,()->absentA>=80);
        run.action("visit A and insert real blocker",()->go(a));run.step("A present",a::ready);run.action("place obsidian in A corridor",a::foreignEdit);
        run.step("actual negative input",()->fact(a,RoomInputBook.Condition.BLOCKED));run.action("leave blocked A",()->go(b));
        due(run,4,3000,4000,0,()->absentA>=80&&fact(a,RoomInputBook.Condition.BLOCKED)&&fact(b,RoomInputBook.Condition.FUNCTIONAL));
        run.action("visit A to restore fixture",()->go(a));run.step("real blocker preserved",()->a.ready()&&a.foreignPreserved());run.action("restore fixture corridor",a::restoreFixtureCorridor);
        run.step("new functional input",()->fact(a,RoomInputBook.Condition.FUNCTIONAL));run.action("leave restored A",()->go(b));
        due(run,5,4000,5000,0,()->absentA>=80&&fact(a,RoomInputBook.Condition.FUNCTIONAL)&&fact(b,RoomInputBook.Condition.FUNCTIONAL));
    }
    @Override public void close(){try{if(review!=null)review.close();}finally{try{reader.close();}finally{barrier.close();}}}
}
