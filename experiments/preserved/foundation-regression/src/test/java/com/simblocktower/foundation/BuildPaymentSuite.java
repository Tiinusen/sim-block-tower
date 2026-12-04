package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.simblocktower.foundation.construction.BuildPayments.*;

/** Real journal/crew/build reducers; external player inventory is an explicit, independent fixture. */
public final class BuildPaymentSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor actor(int t){return new Actor(id(100+t),false);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_BUILD_PAYMENT "+why);}
    private static CellKey cell(int t,int n){return new CellKey("world",t*32+n,65,1);}
    private static Section section(int t,int n,int pos,Policy p){return new Section(id(110000+n),tower(t),p==Policy.SKIP_CLAIMED?Kind.SHELL:Kind.ROOM,p,List.of(new Spec(cell(t,pos),"stone",List.of())));}
    private static Quote quote(BusinessEconomySuite.H h,Section s,int t,int p,Coins tender){var o=new CrewOrders.Order(s.id(),s.tower(),actor(t).player(),h.r.towers.membership(actor(t).player()).orElseThrow().generation(),id(120000+p),tender.value(),1,node(t,4));return new Quote(o,s,cell(t,7),tender,"fixture-price-v1");}
    private static UUID payment(Quote q){return q.order().payment();}
    private static Phase phase(BusinessEconomySuite.H h,Quote q){return h.r.buildPayments.view(payment(q)).orElseThrow().phase();}
    private static void quoteAndArm(BusinessEconomySuite.H h,Quote q,int t)throws Exception{h.run(()->h.r.buildPayments.planQuote(actor(t),q,x->true));h.run(()->h.r.buildPayments.planArm(actor(t),payment(q),x->true));}
    /** Not production Minecraft. Models exact item removal and operation-keyed exclusive receipt, separately from journal. */
    private static final class Inventory implements DebitProof {
        final Map<UUID,Coins> contents=new HashMap<>();final Map<UUID,Quote> debits=new HashMap<>();final Set<UUID> ambiguous=new HashSet<>(),terminal=new HashSet<>();int takes;
        void take(BusinessEconomySuite.H h,Quote q){
            if(phase(h,q)!=Phase.ARMED)throw new IllegalArgumentException("no durable intent");
            if(terminal.contains(payment(q)))throw new IllegalArgumentException("terminal operation");
            var old=debits.get(payment(q));if(old!=null){if(!old.equals(q))throw new IllegalArgumentException("receipt mismatch");return;}
            var available=contents.get(q.order().buyer());var amount=q.tender();contents.put(q.order().buyer(),new Coins(available.coins()-amount.coins(),available.notes()-amount.notes()));debits.put(payment(q),q);takes++;
        }
        public Outcome observe(Quote q){if(ambiguous.contains(payment(q)))return Outcome.UNKNOWN;if(q.equals(debits.get(payment(q))))return Outcome.EXCLUSIVE_DEBIT;return terminal.contains(payment(q))?Outcome.TERMINAL_NOT_TAKEN:Outcome.UNKNOWN;}
    }
    private static void sweep(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++){long target=h.now()+1,end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver "+r);Thread.yield();}}}
    private static SimulationDriver driver(BusinessEconomySuite.H h,Inventory inventory){return h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true,null,0,inventory,1),Set.of(Mode.WALK),256);}
    private static void lifecycle(Path dir)throws Exception{
        Path file=dir.resolve("payments"),cp=dir.resolve("payments-cp");var inventory=new Inventory();inventory.contents.put(actor(1).player(),new Coins(12,2));inventory.contents.put(actor(2).player(),new Coins(8,1));Quote a,b,c;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){h.setup(1,4,64);h.setup(2,4,64);
            a=quote(h,new Section(id(110001),tower(1),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(1,1),"stone",List.of()),new Spec(cell(1,4),"glass",List.of(cell(1,1))))),1,1,new Coins(3,1));b=quote(h,section(2,2,1,Policy.STRICT),2,2,new Coins(2,0));c=quote(h,section(1,3,2,Policy.STRICT),1,3,new Coins(1,0));
            h.reject(()->h.r.buildPayments.planQuote(actor(2),a,q->true));h.reject(()->h.r.buildPayments.planQuote(actor(1),a,q->false));
            var foreign=new Quote(a.order(),a.section(),cell(2,7),a.tender(),a.pricingVersion());h.reject(()->h.r.buildPayments.planQuote(actor(1),foreign,q->true));
            h.run(()->h.r.buildPayments.planQuote(actor(1),a,q->true));h.run(()->h.r.buildPayments.planQuote(actor(1),a,q->{throw new AssertionError("duplicate repriced");}));
            h.reject(()->h.r.buildPayments.planConsume(payment(a)));h.reject(()->h.r.builds.planRegister(a.section()));h.reject(()->h.r.crewOrders.planPurchase(actor(1),a.order(),a.section(),(x,y)->true));
            var reused=quote(h,section(1,4,3,Policy.STRICT),1,1,new Coins(3,1));h.reject(()->h.r.buildPayments.planQuote(actor(1),reused,q->true));h.reject(()->h.r.crewOrders.planPurchase(actor(1),reused.order(),reused.section(),(x,y)->true));
            h.reject(()->h.r.buildPayments.planArm(actor(1),payment(a),q->false));ok(phase(h,a)==Phase.QUOTED&&h.r.builds.section(a.section().id()).isEmpty()&&inventory.takes==0,"quote is neither debit nor construction");
            h.run(()->h.r.buildPayments.planArm(actor(1),payment(a),q->true));h.reject(()->h.r.buildPayments.planCancel(actor(1),payment(a)));inventory.take(h,a);inventory.take(h,a);inventory.ambiguous.add(payment(a));h.run(()->h.r.buildPayments.planObserve(payment(a),inventory));ok(phase(h,a)==Phase.ARMED,"unknown not success");
            quoteAndArm(h,b,2);inventory.take(h,b);quoteAndArm(h,c,1);inventory.terminal.add(payment(c));
            ok(inventory.takes==2&&h.balance(1)==0&&h.balance(2)==0,"two exact player debits, no treasury mutation");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.buildPayments.unresolvedCount()==3&&r.buildPayments.view(payment(a)).orElseThrow().quote().equals(a),"full immutable quote and armed state survive journal replay");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){var d=driver(h,inventory);sweep(h,d,10);
            ok(phase(h,a)==Phase.ARMED&&h.r.builds.section(a.section().id()).isEmpty(),"uncertain debit fenced across restart");
            ok(phase(h,b)==Phase.CONSUMED&&h.r.crewOrders.view(b.section().id()).isPresent(),"other tower consumes autonomously despite unknown");
            ok(phase(h,c)==Phase.CANCELLED&&h.r.builds.section(c.section().id()).isEmpty(),"terminal non-debit permits cancellation only");
            inventory.ambiguous.clear();sweep(h,d,10);ok(phase(h,a)==Phase.CONSUMED&&h.r.crewOrders.view(a.section().id()).isPresent(),"same debit reconciled and consumed autonomously");
            h.run(()->h.r.buildPayments.planConsume(payment(a)));h.run(()->h.r.buildPayments.planObserve(payment(a),q->{throw new AssertionError("consumed must not observe again");}));
            ok(inventory.takes==2&&inventory.contents.get(actor(1).player()).equals(new Coins(9,1))&&inventory.contents.get(actor(2).player()).equals(new Coins(6,1)),"exact currency conserved; duplicate no charge");
            ok(h.r.buildPayments.unresolvedCount()==0&&d.paymentMetrics().progressed()==5,"five driver transitions; no remaining unresolved");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.buildPayments.view(payment(a)).orElseThrow().phase()==Phase.CONSUMED&&r.crewOrders.activeCount()==2,"consumed receipts and exact orders persist");}
        pass("exact tender, trusted quote, foreign/stale/duplicate rejection, unknown and terminal outcomes, bounded two-tower driver and checkpoint");
    }
    private static void changedPlan(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("changed")))){h.setup(1,4,64);var inventory=new Inventory();inventory.contents.put(actor(1).player(),new Coins(6,0));
            var q=quote(h,section(1,11,1,Policy.SKIP_CLAIMED),1,11,new Coins(2,0));h.run(()->h.r.buildPayments.planQuote(actor(1),q,x->true));
            var competing=section(1,12,1,Policy.STRICT);h.run(()->h.r.builds.planRegister(competing));h.reject(()->h.r.buildPayments.planArm(actor(1),payment(q),x->true));
            h.run(()->h.r.buildPayments.planCancel(actor(1),payment(q)));ok(phase(h,q)==Phase.CANCELLED&&inventory.takes==0,"overlap changed quote before arm; no debit");
            var a=quote(h,section(1,13,2,Policy.SKIP_CLAIMED),1,13,new Coins(3,0));quoteAndArm(h,a,1);inventory.take(h,a);var other=section(1,14,2,Policy.STRICT);h.run(()->h.r.builds.planRegister(other));
            var d=driver(h,inventory);sweep(h,d,6);ok(phase(h,a)==Phase.DEBITED&&h.r.crewOrders.view(a.section().id()).isEmpty()&&d.lastPayment().orElseThrow().step().reason().startsWith("PAYMENT_RECONCILIATION_REQUIRED"),"changed plan after debit is local unresolved obligation, no false purchase");
            h.reject(()->h.r.buildPayments.planCancel(actor(1),payment(a)));h.run(()->h.r.builds.planCancelPending(other.id(),tower(1),List.of(cell(1,2))));sweep(h,d,6);
            ok(phase(h,a)==Phase.CONSUMED&&inventory.takes==1&&h.r.builds.summary(a.section().id()).pending()==1,"restored original delta permits same receipt to complete");
        }pass("delta changes before and after debit; safe local wait and same receipt recovery");
    }
    private static void atomic(boolean durable,boolean consume)throws Exception{
        var disk=new FoundationSuite.Disk();var inventory=new Inventory();inventory.contents.put(actor(1).player(),new Coins(10,0));Quote q;
        try(var h=new BusinessEconomySuite.H(disk)){h.setup(1,4,64);q=quote(h,section(1,21,1,Policy.STRICT),1,21,new Coins(2,0));quoteAndArm(h,q,1);inventory.take(h,q);if(consume)h.run(()->h.r.buildPayments.planObserve(payment(q),inventory));
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->consume?h.r.buildPayments.planConsume(payment(q)):h.r.buildPayments.planObserve(payment(q),inventory)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"lost ACK never premature success");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(phase(h,q)==(consume?(durable?Phase.CONSUMED:Phase.DEBITED):(durable?Phase.DEBITED:Phase.ARMED)),"replay exact durable state");
            ok(h.r.builds.section(q.section().id()).isPresent()==(consume&&durable)&&h.r.crewOrders.view(q.section().id()).isPresent()==(consume&&durable),"receipt, section and order atomic");
            h.run(()->h.r.buildPayments.planObserve(payment(q),inventory));h.run(()->h.r.buildPayments.planConsume(payment(q)));ok(phase(h,q)==Phase.CONSUMED&&inventory.takes==1&&h.r.crewOrders.activeCount()==1,"lost ACK recovery no additional debit");
        }pass("lost ACK durable="+durable+" consume="+consume);
    }
    private static void admissionAck(boolean durable,boolean arm)throws Exception{
        var disk=new FoundationSuite.Disk();var inventory=new Inventory();inventory.contents.put(actor(1).player(),new Coins(10,0));Quote q;
        try(var h=new BusinessEconomySuite.H(disk)){h.setup(1,4,64);q=quote(h,section(1,25,1,Policy.STRICT),1,25,new Coins(1,0));if(arm)h.run(()->h.r.buildPayments.planQuote(actor(1),q,x->true));
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->arm?h.r.buildPayments.planArm(actor(1),payment(q),x->true):h.r.buildPayments.planQuote(actor(1),q,x->true)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&inventory.takes==0,"no debit on unknown admission/arm ACK");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            var state=h.r.buildPayments.view(payment(q));ok(arm?state.orElseThrow().phase()==(durable?Phase.ARMED:Phase.QUOTED):state.isPresent()==durable,"replay quote/intent durable state");
            quoteAndArm(h,q,1);inventory.take(h,q);h.run(()->h.r.buildPayments.planObserve(payment(q),inventory));h.run(()->h.r.buildPayments.planConsume(payment(q)));ok(inventory.takes==1&&h.r.crewOrders.activeCount()==1,"single debit after actual durable admission");
        }pass("admission lost ACK durable="+durable+" arm="+arm);
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i10b");Files.copy(Path.of("VERIFIERING/compatibility/i10b-paid-order-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){var s=h.section(1,1,Kind.ROOM);ok(h.r.crewOrders.view(s.id()).isPresent()&&h.r.buildPayments.unresolvedCount()==0,"actual legacy paid order preserved; no fabricated quote");
            var q=quote(h,section(1,30,2,Policy.STRICT),1,30,new Coins(1,0));quoteAndArm(h,q,1);ok(phase(h,q)==Phase.ARMED,"new suffix usable after real migration");}
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.buildPayments.unresolvedCount()==1&&r.crewOrders.activeCount()==1,"new module replay after legacy manifest");}pass("actual I0.10b paid-order checkpoint compatibility");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-build-payment-");try{lifecycle(dir);changedPlan(dir);for(boolean durable:List.of(false,true))for(boolean mode:List.of(false,true)){atomic(durable,mode);admissionAck(durable,mode);}migration(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("BUILD_PAYMENT_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
