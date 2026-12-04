package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.RoomInputBook.Condition;
import com.simblocktower.foundation.business.RoomInputInbox.CoveragePresence;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import java.util.Set;
import java.util.function.BiConsumer;

/** Actual room producer -> inbox -> ordinary driver -> cash and calendar. No direct fixture rent
 * settlement or injected Qualification result. Only the scoped K3 composition enables coverage;
 * non-room manager/key/NPC evidence and controlled calendar inputs are fixtures, not product proof.
 * Prior materialization test remains separate and unchanged. */
final class K3RuntimeInputBatch {
    static final long INTERVAL=20000;
    private final ServerFoundationRuntime rt;private final ServerLevel level;
    private final K3OfficeFixture a,b;private final K3ActualInputBatch.Move move;private final BiConsumer<String,String> log;
    private RoomInputProducer producer;private volatile RuntimeRoomContinuity ca,cb;
    private long raw,ceiling=INTERVAL-1;private boolean hold;private int absentPosts,settled;private long totalA,totalB;
    K3RuntimeInputBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,K3ActualInputBatch.Move move,BiConsumer<String,String> log){this.rt=rt;this.level=level;this.a=a;this.b=b;this.move=move;this.log=log;}
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private void begin(){
        raw=rt.root.calendar.state().orElseThrow().cursor();
        var driver=rt.root.driver(new SimulationDriver.Ports(s->false,(o,k,d)->RevenueProof.QUALIFIED,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
        producer=rt.installRoomInputProducer(driver,64);ca=new RuntimeRoomContinuity(level,rt.port,a.readback);cb=new RuntimeRoomContinuity(level,rt.port,b.readback);
        producer.register(a.room(),a.readback,ca);producer.register(b.room(),b.readback,cb);rt.enableDriverPosts(()->raw,10000);
        log.accept("RUNTIME_BOUND","ordinary driver and input producer; candidate coverage enabled only here; controlled fixture clock; synthetic non-room proofs");
    }
    void beforePost(){if(producer==null)return;if(!hold){require(raw<ceiling,"fixture clock reached next due before prerequisites");raw++;}absentPosts=a.absent()?Math.addExact(absentPosts,1):0;}
    void signal(ServerLevel l,int x,int z,boolean load){var first=ca;var second=cb;if(first!=null)first.signal(l,x,z,load);if(second!=null)second.signal(l,x,z,load);}
    private boolean idleDriver(){return rt.lastDriverResult().filter(r->r.state()==SimulationDriver.State.CAUGHT_UP).isPresent();}
    private boolean condition(K3OfficeFixture f,Condition condition){return rt.root.roomInputs.lastFact(f.readback.profile().section().id()).filter(x->x.condition()==condition).isPresent()&&!producer.metrics(f.room()).gap();}
    private boolean live(K3OfficeFixture f,RuntimeRoomContinuity c,Condition state){return f.ready()&&condition(f,state)&&c.at(raw).filter(w->w.presence()==CoveragePresence.LIVE&&w.condition()==state).isPresent();}
    private boolean absent(Condition state){return absentPosts>=80&&a.absent()&&condition(a,state)&&ca.at(raw).filter(w->w.presence()==CoveragePresence.ABSENT&&w.condition()==state).isPresent();}
    private void go(K3OfficeFixture f){move.to(f.origin.x()-5,f.origin.y(),f.origin.z()-3);}
    private void edit(K3OfficeFixture f,boolean blocked){if(blocked)f.foreignEdit();else f.restoreFixtureCorridor();}
    private boolean settled(int period){return idleDriver()&&rt.root.cash.nextPeriod(a.key())==period+1&&rt.root.cash.nextPeriod(b.key())==period+1;}
    private void compare(int period,RevenueProof expectedA,RevenueProof expectedB){
        long gainA=expectedA==RevenueProof.QUALIFIED?1000:0,gainB=expectedB==RevenueProof.QUALIFIED?1000:0;totalA+=gainA;totalB+=gainB;
        require(rt.root.cash.source(a.key()).orElseThrow().earned()==totalA&&rt.root.cash.source(b.key()).orElseThrow().earned()==totalB,"runtime rent totals");
        require(rt.root.cash.pending(new PendingKey(a.key(),period)).isPresent()==(expectedA==RevenueProof.UNKNOWN)&&rt.root.cash.pending(new PendingKey(b.key(),period)).isPresent()==(expectedB==RevenueProof.UNKNOWN),"runtime pending outcome");
        require(a.absent()&&absentPosts>=80&&rt.port.writes()==0,"absence or world writes at due");settled++;
        log.accept("RUNTIME_PERIOD","period="+period+"; due="+(INTERVAL*(period+1))+"; A="+expectedA+"; B="+expectedB+"; A-total="+totalA+"; B-total="+totalB+"; absentPosts="+absentPosts+"; raw="+raw);
        ceiling=INTERVAL*(period+2)-1;hold=false;
    }
    private void period(K3RoomProbe run,int period,Condition aState,Condition bState,boolean gap,boolean catchup){
        run.step("period "+period+": observed A absent, B live",()->(gap?absentPosts>=80&&a.absent()&&ca.at(raw).isEmpty():absent(aState))&&live(b,cb,bState));
        run.action("drive original due through ordinary runtime",()->{raw=INTERVAL*(period+1)+(catchup?17:0);hold=true;});
        run.step("wait ordinary cash/agenda ACKs",()->settled(period));
        run.action("verify period "+period,()->compare(period,gap?RevenueProof.UNKNOWN:aState==Condition.FUNCTIONAL?RevenueProof.QUALIFIED:RevenueProof.NOT_OPERATING,bState==Condition.FUNCTIONAL?RevenueProof.QUALIFIED:RevenueProof.NOT_OPERATING));
    }
    void enqueue(K3RoomProbe run){
        run.action("bind reviewed runtime producer and continuous observation",this::begin);
        run.step("B first committed actual input",()->live(b,cb,Condition.FUNCTIONAL));
        run.action("return to A",()->go(a));run.step("A first committed actual input",()->live(a,ca,Condition.FUNCTIONAL));
        run.action("leave functional A",()->go(b));period(run,0,Condition.FUNCTIONAL,Condition.FUNCTIONAL,false,true);
        run.action("return A for legitimate damage",()->go(a));run.step("A fresh rejoin baseline",()->live(a,ca,Condition.FUNCTIONAL));
        run.action("block A corridor",()->edit(a,true));run.step("A committed negative input",()->live(a,ca,Condition.BLOCKED));
        run.action("leave blocked A, go B",()->go(b));run.step("B fresh current read",()->live(b,cb,Condition.FUNCTIONAL));
        run.action("same B damage",()->edit(b,true));period(run,1,Condition.BLOCKED,Condition.BLOCKED,false,false);
        run.action("repair B only",()->edit(b,false));period(run,2,Condition.BLOCKED,Condition.FUNCTIONAL,false,false);
        run.action("return A, preserve foreign block",()->go(a));run.step("A rejoin actual blocked",()->live(a,ca,Condition.BLOCKED)&&a.foreignPreserved());
        run.action("verify foreign block and explicitly restore",()->{log.accept("RUNTIME_FOREIGN_PRESERVED","actual obsidian preserved; no automatic write");edit(a,false);});
        run.step("A committed functional restoration",()->live(a,ca,Condition.FUNCTIONAL));run.action("leave repaired A",()->go(b));period(run,3,Condition.FUNCTIONAL,Condition.FUNCTIONAL,false,false);
        run.action("intentionally discard A session observation while actually absent",()->{require(a.absent(),"gap fixture requires absence");ca.reset();log.accept("RUNTIME_GAP","discarded A observation, no physical change; future due must fail closed");});
        period(run,4,Condition.FUNCTIONAL,Condition.FUNCTIONAL,true,false);
        run.action("return A, acquire NEW full observation",()->go(a));run.step("A fresh coverage after gap",()->live(a,ca,Condition.FUNCTIONAL));run.action("leave A again",()->go(b));
        period(run,5,Condition.FUNCTIONAL,Condition.FUNCTIONAL,false,false);
        run.action("verify scoped runtime sequence",()->{require(settled==6&&totalA==3000&&totalB==5000,"six period totals");log.accept("RUNTIME_SEQUENCE","6 original periods; A=3000; B=5000; A pending period=4; product writes=0; scoped candidate");});
    }
    void close(){if(ca!=null)ca.reset();if(cb!=null)cb.reset();}
}
