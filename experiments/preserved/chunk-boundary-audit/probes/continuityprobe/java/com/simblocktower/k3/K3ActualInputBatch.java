package com.simblocktower.k3;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Section;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.server.level.ServerLevel;
import java.util.Objects;
import java.util.function.BiConsumer;

/** Disposable actual-input comparison. Uses the real cash/agenda reducers, but explicitly
 * HYPOTHETICAL authority limited to one already commissioned office and a current scoped witness.
 * No production PeriodProof/Qualification install, no offscreen commission, no materialization.
 * Loaded and absent rooms have distinct IDs; compare normalized due/status/amount, not UUIDs. */
final class K3ActualInputBatch {
    @FunctionalInterface interface Move {void to(int x,int y,int z);}
    private final ServerFoundationRuntime rt;private final ServerLevel level;private final ObservedRentInputs inputs;
    private final K3OfficeFixture a,b;private final BiConsumer<String,String> log;private final Move move;
    private volatile RegionPaletteObserver observer;private OccurrenceObservation occurrence;
    private RegionContinuity.Status lastStatus;private long post=-1;private int absentPosts,settled;private long previousA,previousB;
    K3ActualInputBatch(ServerFoundationRuntime rt,ServerLevel level,ObservedRentInputs inputs,K3OfficeFixture a,K3OfficeFixture b,BiConsumer<String,String> log,Move move){
        this.rt=Objects.requireNonNull(rt);this.level=Objects.requireNonNull(level);this.inputs=Objects.requireNonNull(inputs);this.a=a;this.b=b;this.log=log;this.move=move;
    }
    void signal(ServerLevel l,int x,int z,boolean load){var o=observer;if(o!=null)o.signal(l,x,z,load);}
    /** World-only observation at current Post, BEFORE the command lane can plan an occurrence. */
    void observe(long currentPost){
        post=currentPost;var o=observer;if(o==null)return;var status=o.sample(post);absentPosts=a.absent()?Math.addExact(absentPosts,1):0;
        if(status!=lastStatus){lastStatus=status;log.accept("ACTUAL_CONTINUITY",post+"; "+status+"; absentPosts="+absentPosts+"; queues="+o.lastQueueSample());}
    }
    private void go(K3OfficeFixture f){move.to(f.origin.x()-5,f.origin.y(),f.origin.z()-3);}
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    private static RoomVolumeReadback.Status status(K3OfficeFixture f){return f.readback.completeCheck(f.layout.profile().section()).status();}
    private static RoomVolumeReadback.Status expected(boolean blocked){return blocked?RoomVolumeReadback.Status.FINGERPRINT_CHANGED:RoomVolumeReadback.Status.MATCH;}
    private void capture(boolean blocked){
        close();var o=new RegionPaletteObserver(level,rt.port,a.readback);
        require(status(a)==expected(blocked),"actual baseline state not verified");require(o.captureActual(post),"complete observation could not be captured");
        occurrence=o.bind(rt.root,a.office(),inputs,post);observer=o;lastStatus=null;absentPosts=0;
        log.accept("ACTUAL_BASELINE","blocked="+blocked+"; post="+post+"; queues="+o.lastQueueSample()+"; candidate only");
    }
    private boolean readyPair(boolean blockedB){return absentPosts>=80&&a.absent()&&status(b)==expected(blockedB);}
    private RevenueProof currentProof(K3OfficeFixture f){return switch(status(f)){case MATCH->RevenueProof.QUALIFIED;case FINGERPRINT_CHANGED->RevenueProof.NOT_OPERATING;default->RevenueProof.UNKNOWN;};}
    private RevenueProof candidateProof(long period,long due){
        if(occurrence==null||!a.absent()||absentPosts<80)return RevenueProof.UNKNOWN;
        return switch(occurrence.inspect(a.key(),period,due,post)){case CLEAN_ABSENT_DIAGNOSTIC->RevenueProof.QUALIFIED;case KNOWN_BLOCKED_ABSENT_DIAGNOSTIC->RevenueProof.NOT_OPERATING;default->RevenueProof.UNKNOWN;};
    }
    private Transition<CalendarTimeline.Series> settle(int period,boolean blockedA,boolean blockedB){
        var root=rt.root;long due=K3OfficeFixture.FIRST_DUE+1000L*period;var next=root.calendar.next().orElseThrow();
        require(next.due().orElseThrow()==due&&root.calendar.state().orElseThrow().cursor()==due&&readyPair(blockedB),"paired due/preconditions lost");
        var f=next.id().equals(OfficeBook.rentSeries(a.room()))?a:b;
        require(next.id().equals(OfficeBook.rentSeries(f.room()))&&root.cash.nextPeriod(f.key())==period,"unexpected original occurrence");
        if(f==a){
            // Deliberately hypothetical certificate port only in THIS disposable test, never in the runtime driver.
            var proof=candidateProof(period,due);require(proof==(blockedA?RevenueProof.NOT_OPERATING:RevenueProof.QUALIFIED),"candidate did not establish exact current-Post state: "+proof);
            Section exact=a.layout.profile().section();return root.cash.planDue(a.room(),next.generation(),s->exact.equals(s)&&candidateProof(period,due)==RevenueProof.QUALIFIED,(o,k,d)->candidateProof(k,d));
        }
        return root.cash.planDue(b.room(),next.generation(),b.readback,(o,k,d)->currentProof(b));
    }
    private void compare(int period,boolean blockedA,boolean blockedB){
        var root=rt.root;var sa=root.cash.source(a.key()).orElseThrow();var sb=root.cash.source(b.key()).orElseThrow();
        long gainA=blockedA?0:1000,gainB=blockedB?0:1000;
        require(sa.nextPeriod()==period+1&&sb.nextPeriod()==period+1&&sa.earned()==previousA+gainA&&sb.earned()==previousB+gainB,"actual cash or occurrence mismatch");
        require(root.cash.pending(new PendingKey(a.key(),period)).isEmpty()&&root.cash.pending(new PendingKey(b.key(),period)).isEmpty(),"unexpected unresolved occurrence");
        require(rt.port.writes()==0&&a.office().phase()==OfficeBook.Phase.ACTIVE&&b.office().phase()==OfficeBook.Phase.ACTIVE,"fixture ownership or unexpected product mutation");
        previousA=sa.earned();previousB=sb.earned();settled++;
        log.accept("ACTUAL_PERIOD","period="+period+"; due="+(1000L*(period+1))+"; A="+gainA+"; B="+gainB+"; A-total="+previousA+"; B-total="+previousB+"; A-absent-posts="+absentPosts+"; HYPOTHETICAL_AUTHORITY");
    }
    private void period(K3RoomProbe run,int period,boolean blockedA,boolean blockedB){
        long due=1000L*(period+1);run.step("period "+period+": actual absent A and verified B",()->readyPair(blockedB));
        run.command("advance to exact original due "+due,()->rt.root.calendar.planAdvance(due,10000,false),v->require(v==due,"due cursor"));
        for(int i=0;i<2;i++)run.command("settle ordinary rent occurrence "+due,()->settle(period,blockedA,blockedB),v->require(v.due().orElseThrow()==due+1000,"next original due"));
        run.action("verify same-input or independent-tower outcome "+due,()->compare(period,blockedA,blockedB));
    }
    void enqueue(K3RoomProbe run){
        run.action("return to A for actual functional baseline",()->go(a));run.step("A full current functional room",()->status(a)==expected(false));
        run.action("capture actual functional A",()->capture(false));run.action("leave A and return to B",()->go(b));period(run,0,false,false);
        run.action("return to A; old absence witness must be invalidated",()->go(a));run.step("A actual rejoin",()->a.ready()&&observer.status()==RegionContinuity.Status.REJOIN_REQUIRES_READBACK);
        run.action("apply explicit actual A damage",a::foreignEdit);run.step("A full verified damage before departure",()->a.foreignPreserved()&&status(a)==expected(true));
        run.action("capture blocked actual A",()->capture(true));run.action("leave blocked A, go to B",()->go(b));run.step("B ready for actual same damage",b::ready);
        run.action("apply same explicit actual B damage",b::foreignEdit);period(run,1,true,true);
        run.action("restore B only, A remains actually absent",b::restoreFixtureCorridor);period(run,2,true,false);
        run.action("return to A, preserve its actual foreign block",()->go(a));run.step("A foreign damage survives rejoin",()->a.ready()&&a.foreignPreserved()&&status(a)==expected(true));
        run.action("verify old witness invalid and explicit fixture-only restoration",()->{require(observer.status()==RegionContinuity.Status.REJOIN_REQUIRES_READBACK,"stale witness survived rejoin");log.accept("ACTUAL_FOREIGN_PRESERVED","A original identity and actual obsidian preserved; no automatic restoration");a.restoreFixtureCorridor();});
        run.step("A restored functional volume",()->status(a)==expected(false));run.action("capture new restored A baseline",()->capture(false));run.action("leave repaired A",()->go(b));period(run,3,false,false);
        run.action("validate scoped paired sequence",()->{require(settled==4&&previousA==2000&&previousB==3000,"final occurrence totals");log.accept("ACTUAL_SEQUENCE","4 original periods; A=2000; B=3000; no product writes; TEST_ONLY_HYPOTHETICAL_AUTHORITY");});
    }
    void close(){observer=null;occurrence=null;lastStatus=null;absentPosts=0;}
}
