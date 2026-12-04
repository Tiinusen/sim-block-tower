package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CondoBook.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

public final class CondoSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static UUID cid(long n){return new UUID(930,n);}
    private static final TowerId T=new TowerId(id(1));
    private static final UUID H=cid(1), H2=cid(2), A=cid(3), B=cid(4), C=cid(5), P1=cid(6), P2=cid(7), P3=cid(8), P4=cid(9);
    private static final Actor MEMBER=new Actor(id(101),false);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence PRESENT=(p,n)->true;
    private static final KeyProof KEY=(action,h,old,next)->true;
    private static final MoneyProof MONEY=(h,marker,settlement)->true;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static UUID node(int n){return id(10100+n);}
    private static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_CONDO "+s);}
    private static Household house(BusinessEconomySuite.H h,UUID id){return h.r.condos.household(id).orElseThrow();}
    private static Offer offer(BusinessEconomySuite.H h,UUID room,long price){return new Offer(room,h.r.condos.unit(room).orElseThrow().generation(),price,"fixture");}
    private static Coins coins(long value){return new Coins(value/1000,0);}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        h.setup(1,4,64);
        var rec=h.r.reception.layout(T).orElseThrow();var cell=h.r.builds.section(rec.section()).orElseThrow().specs().getFirst().cell();
        h.run(()->h.r.treasuryAccess.planRegister(T,cell,Q,m->true));
        for(int i=0;i<3;i++){var s=h.section(1,3+i,BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(s));h.finish(s);var l=new Layout(List.of(A,B,C).get(i),T,s.id(),node(6+i),node(5));h.run(()->h.r.condos.planRegister(l,Q));h.reject(()->h.r.offices.planRegister(new OfficeBook.Layout(cid(20+iSafe(l.room())),T,s.id(),l.anchor()),Q));}
        for(UUID p:List.of(P1,P2,P3,P4))h.run(()->h.r.people.planCreate(p,"Household "+p.getLeastSignificantBits(),Depth.PERSISTENT,node(0)));
        var p=h.r.people.require(P2);h.run(()->h.r.people.planEmployment(P2,p.revision(),new Job(Employment.OUT_OF_TOWN,null,"")));
        h.run(()->h.r.condos.planForm(H,T,List.of(P1,P2,P3),P1));h.run(()->h.r.condos.planForm(H2,T,List.of(P4),P4));
        h.reject(()->h.r.condos.planForm(cid(99),T,List.of(P1),P1));
    }
    private static long iSafe(UUID id){return id.getLeastSignificantBits();}
    private static Household buy(BusinessEconomySuite.H h,UUID hh,UUID room,long price,long payment)throws Exception{var old=house(h,hh);return h.run(()->h.r.condos.planAcquire(hh,old.revision(),MEMBER,offer(h,room,price),coins(payment),Q,PRESENT,KEY,MONEY));}
    private static void travel(BusinessEconomySuite.H h,UUID person,UUID target)throws Exception{var p=h.r.people.require(person);if(p.anchor().equals(target))return;h.arrive(h.run(()->h.r.trips.planStart(person,p.revision(),target,WALK,64)));}
    private static Household activate(BusinessEconomySuite.H h,Household old)throws Exception{var node=h.r.condos.unit(old.home()).orElseThrow().layout().anchor();for(UUID p:old.members())if(!h.r.people.require(p).anchor().equals(node))h.arrive(h.run(()->h.r.condos.planJourney(old.id(),old.revision(),p,node,WALK,64)));return h.run(()->h.r.condos.planActivate(old.id(),old.revision(),Q,PRESENT));}
    private static Household returnKey(BusinessEconomySuite.H h,Household old)throws Exception{var ret=h.r.reception.layout(T).orElseThrow().returns();var exit=h.r.condos.unit(old.returning()).orElseThrow().layout().exit();for(UUID p:old.members()){var target=p.equals(old.holder())?ret:exit;if(!h.r.people.require(p).anchor().equals(target))h.arrive(h.run(()->h.r.condos.planJourney(old.id(),old.revision(),p,target,WALK,64)));}return h.run(()->h.r.condos.planReturn(old.id(),old.revision(),PRESENT,KEY));}
    private static void lifecycle(Path dir)throws Exception{
        Path file=dir.resolve("condo"),cp=dir.resolve("condo-cp");long pendingRev;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);var old=house(h,H);var off=offer(h,A,80000);
            h.reject(()->h.r.condos.planAcquire(H,old.revision(),MEMBER,off,coins(80000),Q,PRESENT,(a,b,c,d)->false,MONEY));
            h.reject(()->h.r.condos.planAcquire(H,old.revision(),MEMBER,off,coins(80000),Q,PRESENT,KEY,(a,b,c)->false));
            h.reject(()->h.r.condos.planAcquire(H,old.revision(),MEMBER,off,coins(79000),Q,PRESENT,KEY,MONEY));
            var first=h.lane.submit(()->h.r.condos.planAcquire(H,0,MEMBER,off,coins(80000),Q,PRESENT,KEY,MONEY)).orElseThrow();var second=h.lane.submit(()->h.r.condos.planAcquire(H2,0,MEMBER,off,coins(80000),Q,PRESENT,KEY,MONEY)).orElseThrow();h.waitFor(first);h.waitFor(second);
            ok(first.state()==AsyncCommandLane.State.SUCCEEDED&&second.state()==AsyncCommandLane.State.REJECTED,"one buyer");var moving=first.value();ok(h.balance(1)==80000&&h.r.condos.state(A)==RoomState.RESERVED,"paid sale not occupied");
            h.reject(()->h.r.condos.planActivate(H,moving.revision(),Q,PRESENT));h.reject(()->h.r.condos.planAcquire(H,0,MEMBER,off,coins(80000),Q,PRESENT,KEY,MONEY));
            var active=activate(h,moving);ok(active.phase()==Phase.ACTIVE&&h.r.condos.state(A)==RoomState.OCCUPIED,"all arrived");
            travel(h,P1,node(0));var higher=buy(h,H,B,100000,20000);ok(h.balance(1)==100000&&h.r.housingLedger.outstanding(H)==0&&h.r.condos.state(A)==RoomState.RETURN_PENDING&&h.r.condos.state(B)==RoomState.RESERVED,"net expensive move");
            h.reject(()->h.r.condos.planReturn(H,higher.revision(),PRESENT,KEY));h.reject(()->h.r.condos.planActivate(H,higher.revision(),Q,PRESENT));
            var moved=activate(h,returnKey(h,higher));ok(moved.members().equals(List.of(P1,P2,P3))&&h.r.people.require(P2).job().type()==Employment.OUT_OF_TOWN,"identity and job intact");ok(h.r.condos.state(A)==RoomState.AVAILABLE,"old key returned");
            travel(h,P1,node(0));var cheaper=buy(h,H,C,60000,0);ok(h.r.housingLedger.outstanding(H)==40000&&h.balance(1)==100000,"only cheaper difference owed");
            var finalHome=activate(h,returnKey(h,cheaper));var disabled=h.run(()->h.r.condos.planDisable(H,finalHome.revision(),MEMBER));ok(h.r.housingLedger.outstanding(H)==100000&&disabled.phase()==Phase.LEAVING&&h.r.condos.state(C)==RoomState.RETURN_PENDING,"full current sale refund once");
            h.reject(()->h.r.condos.planDisable(H,finalHome.revision(),MEMBER));h.reject(()->h.r.condos.planPayDebt(H,disabled.revision(),coins(101000),MONEY));h.reject(()->h.r.condos.planPayDebt(H,disabled.revision(),coins(1000),(a,b,c)->false));
            var partial=h.run(()->h.r.condos.planPayDebt(H,disabled.revision(),coins(30000),MONEY));ok(h.r.housingLedger.outstanding(H)==70000&&h.balance(1)==70000,"partial payout");
            h.reject(()->h.r.treasury.planHousingSettlement(H,partial.revision()+1,T,coins(1000),false));
            h.reject(()->h.r.housingLedger.planAdjust(H,T,P1,partial.revision()+1,1000));pendingRev=partial.revision();
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.housingLedger.outstanding(H)==70000&&r.condos.state(C)==RoomState.RETURN_PENDING,"ordinary reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){var old=house(h,H);ok(old.revision()==pendingRev&&h.r.housingLedger.outstanding(H)==70000,"checkpoint debt");var left=returnKey(h,old);ok(left.phase()==Phase.HOMELESS&&h.r.condos.state(C)==RoomState.DISABLED&&h.r.people.require(P2).job().type()==Employment.OUT_OF_TOWN,"real departure without identity loss");var paid=h.run(()->h.r.condos.planPayDebt(H,left.revision(),coins(70000),MONEY));ok(h.r.housingLedger.outstanding(H)==0&&h.balance(1)==0,"settlement from same slots");h.reject(()->h.r.condos.planPayDebt(H,left.revision(),coins(70000),MONEY));h.run(()->h.r.condos.planEnable(C,h.r.condos.unit(C).orElseThrow().generation(),MEMBER,Q));ok(h.r.condos.state(C)==RoomState.AVAILABLE,"explicit re-enable");}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.housingLedger.outstanding(H)==0&&r.condos.state(C)==RoomState.AVAILABLE,"suffix persists");}
        pass("sale, competing buyers, higher/lower move, exact refund, key return, partial debt and checkpoint");
    }
    private static void emptyAndFault(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();long rev;
        try(var h=new BusinessEconomySuite.H(disk)){setup(h);var a=activate(h,buy(h,H,A,80000,80000));rev=a.revision();disk.failOn=disk.calls+1;disk.ambiguous=ambiguous;var t=h.lane.submit(()->h.r.condos.planDisable(H,rev,MEMBER)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"lost disable ACK");}
        disk.failOn=-1;
        try(var h=new BusinessEconomySuite.H(disk)){var current=house(h,H);ok(h.r.housingLedger.outstanding(H)==(ambiguous?80000:0),"only committed debt survives");if(!ambiguous)current=h.run(()->h.r.condos.planDisable(H,rev,MEMBER));var gone=returnKey(h,current);ok(h.r.housingLedger.outstanding(H)==80000,"debt independent of occupancy");h.run(()->h.r.condos.planPayDebt(H,gone.revision(),coins(80000),MONEY));ok(h.balance(1)==0,"debt once");h.reject(()->h.r.condos.planPayDebt(H,gone.revision(),coins(80000),MONEY));}
        pass("disable fault window ambiguous="+ambiguous);
    }
    private static void emptyTreasury(Path dir)throws Exception{
        Path file=dir.resolve("empty-treasury");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);var a=activate(h,buy(h,H,A,80000,80000));
            var marker=h.r.treasuryAccess.marker(T).orElseThrow();var account=h.r.treasury.account(T).orElseThrow();var selections=new ArrayList<Slice>();
            for(int i=0;i<account.inventory().size();i++){var slot=account.inventory().get(i);if(slot.count()>0)selections.add(new Slice(i,slot.count()));}
            var request=new TreasuryAccess.Request(cid(1000),T,marker.generation(),MEMBER.player(),account.revision(),selections,marker.cell());
            h.run(()->h.r.treasuryAccess.planWithdraw(request,m->true,(r,m,c)->true));ok(h.balance(1)==0,"real treasury empty before exit");
            h.reject(()->h.r.condos.planLeave(H,a.revision(),x->false));var leaving=h.run(()->h.r.condos.planLeave(H,a.revision(),x->true));
            ok(h.r.housingLedger.outstanding(H)==80000&&h.r.condos.payable(H).value()==0&&h.r.housingLedger.debts(T,null,1).getFirst().household().equals(leaving.id()),"empty treasury debt indexed");
            var gone=returnKey(h,leaving);ok(gone.phase()==Phase.HOMELESS&&h.r.condos.state(A)==RoomState.AVAILABLE,"voluntary exit despite zero funds");
            h.reject(()->h.r.condos.planPayDebt(H,gone.revision(),coins(1000),MONEY));
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            var old=house(h,H);ok(h.r.housingLedger.outstanding(H)==80000&&h.r.housingLedger.debts(T,null,64).size()==1,"debt survives empty restart");
            long rev=h.r.treasury.account(T).orElseThrow().revision();h.run(()->h.r.treasury.planInbound(new Receipt(cid(1001),T,Kind.INBOUND,coins(10000),"exclusive fixture"),rev));
            var p=h.r.condos.payable(H);ok(p.value()==10000,"later deposit available to settle");var paid=h.run(()->h.r.condos.planPayDebt(H,old.revision(),p,MONEY));ok(h.r.housingLedger.outstanding(H)==70000&&h.balance(1)==0,"no invented money");
            ok(h.r.housingLedger.debts(T,H,64).isEmpty(),"bounded cursor");
            var marker=h.r.treasuryAccess.marker(T).orElseThrow();h.run(()->h.r.treasuryAccess.planQuarantine(T,marker.generation()));ok(h.r.condos.payable(H).value()==0,"fenced treasury unavailable");
        }
        pass("empty treasury, voluntary departure, persisted debt and later real deposit");
    }
    private static void settlementFault(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h);var offer=offer(h,A,80000);disk.failOn=disk.calls+1;disk.ambiguous=ambiguous;
            var t=h.lane.submit(()->h.r.condos.planAcquire(H,0,MEMBER,offer,coins(80000),Q,PRESENT,KEY,MONEY)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"sale no false ACK");
        }
        disk.failOn=-1;
        try(var h=new BusinessEconomySuite.H(disk)){
            var old=house(h,H);ok(h.balance(1)==(ambiguous?80000:0)&&old.phase()==(ambiguous?Phase.MOVING_IN:Phase.HOMELESS),"money and home both or neither");
            if(!ambiguous)old=buy(h,H,A,80000,80000);var active=activate(h,old);var d=h.run(()->h.r.condos.planDisable(H,active.revision(),MEMBER));
            disk.failOn=disk.calls+1;disk.ambiguous=ambiguous;var t=h.lane.submit(()->h.r.condos.planPayDebt(H,d.revision(),coins(80000),MONEY)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"payout no false ACK");
        }
        disk.failOn=-1;
        try(var h=new BusinessEconomySuite.H(disk)){var d=house(h,H);ok(h.r.housingLedger.outstanding(H)==(ambiguous?0:80000)&&h.balance(1)==(ambiguous?0:80000),"payout and debt both or neither");if(!ambiguous)h.run(()->h.r.condos.planPayDebt(H,d.revision(),coins(80000),MONEY));else h.reject(()->h.r.condos.planPayDebt(H,d.revision(),coins(80000),MONEY));ok(h.balance(1)==0,"no duplicated payout");}
        pass("sale and payout fault windows ambiguous="+ambiguous);
    }
    private static void homeSchedule(Path dir)throws Exception{
        Path path=dir.resolve("home-schedule"),cp=dir.resolve("home-schedule-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            setup(h);var a=activate(h,buy(h,H,A,80000,80000));var p=h.r.people.require(P2);
            var w=new com.simblocktower.foundation.person.ScheduleBook.Window(0,10000,com.simblocktower.foundation.person.ScheduleBook.Kind.HOME,null);
            var s=h.run(()->h.r.schedules.planReplace(P2,0,10000,10,List.of(w)));
            var first=h.run(()->h.r.schedules.planWake(P2,s.revision(),s.agendaGeneration(),WALK,64));ok(first.outcome()==com.simblocktower.foundation.person.ScheduleBook.Outcome.AT_LOGICAL_ANCHOR,"home schedule first address");
            travel(h,P1,node(0));var move=buy(h,H,B,80000,0);ok(h.r.condos.homeAnchor(P2).isEmpty(),"old address invalidated immediately");
            var active=activate(h,returnKey(h,move));ok(active.phase()==Phase.ACTIVE&&h.r.condos.homeAnchor(P2).orElseThrow().equals(node(7)),"new home resolver");
            travel(h,P2,node(5));var due=h.r.calendar.next().orElseThrow();h.run(()->h.r.calendar.planAdvance(due.due().orElseThrow(),100000,false));
            var wake=h.run(()->h.r.schedules.planWake(P2,first.revision(),first.agendaGeneration(),WALK,64));ok(wake.outcome()==com.simblocktower.foundation.person.ScheduleBook.Outcome.TRIP_REQUESTED,"same schedule routes to new home");
            var trip=h.r.trips.trip(P2).orElseThrow();h.arrive(trip);ok(h.r.people.require(P2).anchor().equals(node(7))&&h.r.people.require(P2).job().type()==Employment.OUT_OF_TOWN,"new address without changing job");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.schedules.schedule(P2).orElseThrow().windows().getFirst().kind()==com.simblocktower.foundation.person.ScheduleBook.Kind.HOME,"HOME codec journal");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.schedules.schedule(P2).orElseThrow().windows().getFirst().destination()==null&&r.condos.homeAnchor(P2).orElseThrow().equals(node(7)),"HOME codec checkpoint");}
        pass("dynamic HOME schedule after move, same person and job, journal and checkpoint");
    }
    private static void legacy(Path dir)throws Exception{
        Path copy=dir.resolve("i06a-old");Files.copy(Path.of("VERIFIERING/compatibility/i06a-checkpoint.bin"),copy);var oldTower=new TowerId(new UUID(93,1));
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.treasury.account(oldTower).orElseThrow().contents().value()==101000&&h.r.housingLedger.outstandingAccounts()==0,"original I06a checkpoint preserved");
            setup(h);var a=activate(h,buy(h,H,A,80000,80000));h.run(()->h.r.condos.planDisable(H,a.revision(),MEMBER));
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.treasury.account(oldTower).orElseThrow().contents().value()==101000&&r.housingLedger.outstanding(H)==80000,"old money and new debt suffix");}
        pass("actual original I0.6a checkpoint plus new household and liability suffix");
    }
    private static void repeatedRefunds(Path dir)throws Exception{
        Path file=dir.resolve("refund-repeated");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);long oldRevision=-1;
            for(int round=0;round<16;round++){
                travel(h,P1,node(0));var a=activate(h,buy(h,H,A,1000,1000));var l=h.run(()->h.r.condos.planLeave(H,a.revision(),x->true));var gone=returnKey(h,l);
                ok(h.r.housingLedger.outstandingAccounts()==1&&h.r.housingLedger.outstanding(H)==1000,"one current liability");
                if(oldRevision>=0){long stale=oldRevision;h.reject(()->h.r.condos.planPayDebt(H,stale,coins(1000),MONEY));}
                oldRevision=gone.revision();h.run(()->h.r.condos.planPayDebt(H,gone.revision(),coins(1000),MONEY));
                ok(h.r.housingLedger.outstandingAccounts()==0&&h.balance(1)==0&&h.r.condos.state(A)==RoomState.AVAILABLE,"paid debt retired, no duplicated value");
            }
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.housingLedger.outstandingAccounts()==0&&r.condos.unit(A).orElseThrow().generation()==16,"generation and zero debt persisted");}
        pass("16 sale/refund cycles, one live debt, zero terminal debt records");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-condo-");try{lifecycle(dir);emptyAndFault(false);emptyAndFault(true);emptyTreasury(dir);settlementFault(false);settlementFault(true);homeSchedule(dir);legacy(dir);repeatedRefunds(dir);}finally{try(var f=Files.walk(dir)){for(var p:f.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.println("CONDO_JVM_PASS "+(checks+BusinessEconomySuite.fixtureChecks())+" checks / "+groups+" groups");}
}
