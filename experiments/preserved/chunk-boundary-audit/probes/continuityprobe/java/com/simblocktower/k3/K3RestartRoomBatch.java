package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.util.function.BiConsumer;

/** Second actual server session, after normal stop/save. No fixture construction, no profile
 * registration or injection of old coverage. UNKNOWN at the first due is an explicit parity
 * gap, not accepted gameplay. Rejoin proves future-only recovery. */
final class K3RestartRoomBatch {
    private final ServerFoundationRuntime rt;private final ServerLevel level;private final K3OfficeFixture a,b;
    private final K3RoomProbe.Move move;private final BiConsumer<String,String> log;
    private RoomInputProducer producer;private long raw;private long ceiling=4*K3FinalRoomBatch.INTERVAL-1;private boolean hold;private int absentPosts;
    K3RestartRoomBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,K3RoomProbe.Move move,BiConsumer<String,String> log){this.rt=rt;this.level=level;this.a=a;this.b=b;this.move=move;this.log=log;}
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private void go(K3OfficeFixture f){move.to(f.origin.x()-5,f.origin.y(),f.origin.z()-3);}
    private boolean caughtUp(){return rt.lane.idle()&&rt.lastDriverResult().filter(r->r.state()==SimulationDriver.State.CAUGHT_UP).isPresent();}
    private boolean functional(K3OfficeFixture f){return producer.profile(f.room()).isPresent()&&!producer.metrics(f.room()).gap()&&rt.root.roomInputs.lastFact(f.layout.profile().section().id()).filter(x->x.condition()==RoomInputBook.Condition.FUNCTIONAL).isPresent();}
    private long earned(K3OfficeFixture f){return rt.root.cash.source(f.key()).orElseThrow().earned();}
    private boolean pending(K3OfficeFixture f,long period){return rt.root.cash.pending(new PendingKey(f.key(),period)).isPresent();}
    private void begin(){
        require(a.absent()&&b.exact()&&earned(a)==1000&&earned(b)==3000&&rt.root.logicalBuilds.activeCount()==0&&rt.port.writes()==0,"normal restart reference mismatch");
        raw=rt.root.calendar.state().orElseThrow().cursor();require(raw>=60000&&raw<80000,"restart cursor");
        var driver=rt.root.driver(new SimulationDriver.Ports(s->false,(o,k,due)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
        producer=rt.installRoomInputProducer(driver,64,RuntimeRoomContinuity.factory(level,rt.port));
        require(rt.initialRoomRestore().size()==2&&rt.initialRoomRestore().stream().allMatch(r->r.status()==RoomInputProducer.RestoreStatus.BOUND)&&producer.budget().scopes()==2,"automatic fresh startup bindings");
        rt.enableLiveRoomProfileAttachment();rt.enableDriverPosts(()->raw,10000);
        log.accept("RESTART_BOUND","two durable profiles restored; A absent; no old coverage or manual binding; writes=0");
    }
    void beforePost(){if(producer==null)return;if(!hold){require(raw<ceiling,"restart fixture clock reached next due");raw++;}absentPosts=a.absent()?Math.addExact(absentPosts,1):0;}
    private void due(K3RoomProbe run,int number,long expectedA,long expectedB,boolean unknown){
        run.step("restart period "+number+" A absent, B functional",()->absentPosts>=80&&a.absent()&&functional(b));
        run.action("restart advance original due "+number,()->{raw=number*K3FinalRoomBatch.INTERVAL;hold=true;});
        run.step("restart due committed "+number,()->caughtUp()&&rt.root.cash.nextPeriod(a.key())==number&&rt.root.cash.nextPeriod(b.key())==number);
        run.action("restart verify original due "+number,()->{require(a.absent()&&absentPosts>=80&&earned(a)==expectedA&&earned(b)==expectedB&&pending(a,number-1)==unknown&&!pending(b,number-1)&&rt.port.writes()==0,"restart period outcome");log.accept("RESTART_PERIOD","period="+number+"; A="+expectedA+"; B="+expectedB+"; A-unknown="+unknown+"; absentPosts="+absentPosts+"; writes=0");ceiling=(number+1)*K3FinalRoomBatch.INTERVAL-1;hold=false;});
    }
    void enqueue(K3RoomProbe run){
        run.action("move to B after actual normal server restart",()->go(b));
        run.step("B ready, A actually absent before observer installation",()->b.ready()&&a.absent());
        run.action("restore canonical profiles in new runtime",this::begin);
        due(run,4,1000,4000,true);
        run.action("return A for fresh full observation",()->go(a));
        run.step("A actual physical room persisted and fresh observation",()->a.ready()&&a.exact()&&functional(a));
        run.action("leave A again for next original due",()->go(b));
        due(run,5,2000,5000,false);
        run.action("final restart scope",()->{require(pending(a,3)&&earned(a)==2000&&earned(b)==5000&&rt.port.writes()==0&&rt.root.logicalBuilds.activeCount()==0&&producer.budget().scopes()==2,"restart final scope");log.accept("RESTART_SEQUENCE","A=2000; B=5000; original A period=3 UNKNOWN remains; no retroactive money; no writes; G-U0=NOT_PASSED");});
    }
}
