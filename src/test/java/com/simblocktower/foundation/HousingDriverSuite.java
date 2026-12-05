package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CondoBook.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.ScheduleBook;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Production owners and driver, actual journal, explicit synthetic observations. */
public final class HousingDriverSuite {
    private static int checks,groups;
    static UUID id(long n){return new UUID(905,n);}
    static UUID fixture(long n){return new UUID(941,n);}
    static TowerId tower(int t){return new TowerId(id(t));}
    static UUID node(int t,int n){return id(10000+t*100+n);}
    static UUID hh(int t){return fixture(t*100);}
    static UUID person(int t,int n){return fixture(t*100+n+1);}
    static UUID unit(int t,int n){return fixture(t*100+10+n);}
    static Actor member(int t){return new Actor(id(100+t),false);}
    static final ReceptionBook.Qualification Q=s->true;
    static final ReceptionBook.Presence P=(p,n)->true;
    static final KeyProof KEY=(a,h,o,n)->true;
    static final MoneyProof MONEY=(h,m,s)->true;
    static final Set<Mode> WALK=Set.of(Mode.WALK);
    static Coins coins(long value){return new Coins(value/1000,0);}
    static Household house(BusinessEconomySuite.H h,int t){return h.r.condos.household(hh(t)).orElseThrow();}
    static void setup(BusinessEconomySuite.H h,int t)throws Exception{
        h.setup(t,4,256);
        registerHousing(h,t);
        for(int i=0;i<3;i++){final int k=i;h.run(()->h.r.people.planCreate(person(t,k),"Family "+k,Depth.PERSISTENT,node(t,k)));}
        var worker=h.r.people.require(person(t,1));h.run(()->h.r.people.planEmployment(worker.id(),worker.revision(),new Job(Employment.OUT_OF_TOWN,null,"")));
        h.run(()->h.r.condos.planForm(hh(t),tower(t),List.of(person(t,0),person(t,1),person(t,2)),person(t,0)));
    }
    static void registerHousing(BusinessEconomySuite.H h,int t)throws Exception{
        var rec=h.r.reception.layout(tower(t)).orElseThrow();var cell=h.r.builds.section(rec.section()).orElseThrow().specs().getFirst().cell();
        h.run(()->h.r.treasuryAccess.planRegister(tower(t),cell,Q,m->true));
        for(int i=0;i<3;i++){final int k=i;var sec=h.section(t,6+i,Kind.ROOM);h.run(()->h.r.builds.planRegister(sec));h.finish(sec);
            h.run(()->h.r.condos.planRegister(new Layout(unit(t,k),tower(t),sec.id(),node(t,6+k),node(t,5)),Q));}
    }
    static Household buy(BusinessEconomySuite.H h,int t,int u,long price,long paid)throws Exception{
        var old=house(h,t);var room=h.r.condos.unit(unit(t,u)).orElseThrow();
        return h.run(()->h.r.condos.planAcquire(old.id(),old.revision(),member(t),new Offer(room.layout().room(),room.generation(),price,"fixture"),coins(paid),Q,P,KEY,MONEY));
    }
    static void travel(BusinessEconomySuite.H h,UUID p,UUID target)throws Exception{
        var old=h.r.people.require(p);if(!old.anchor().equals(target))h.arrive(h.run(()->h.r.trips.planStart(p,old.revision(),target,WALK,128)));
    }
    static void activateDirect(BusinessEconomySuite.H h,int t)throws Exception{
        var a=house(h,t);for(var p:a.members()){var target=h.r.condos.unit(a.home()).orElseThrow().layout().anchor();if(!h.r.people.require(p).anchor().equals(target))h.arrive(h.run(()->h.r.condos.planJourney(a.id(),a.revision(),p,target,WALK,128)));}
        h.run(()->h.r.condos.planActivate(a.id(),a.revision(),Q,P));
    }
    static void disable(BusinessEconomySuite.H h,int t)throws Exception{var a=house(h,t);h.run(()->h.r.condos.planDisable(a.id(),a.revision(),member(t)));}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_HOUSING_DRIVER "+why);}
    private static final class Policy {
        final Set<UUID> absent=new HashSet<>(),denyKey=new HashSet<>(),denyMoney=new HashSet<>();
        Ports ports(){return new Ports((p,n)->!absent.contains(p.id()),(a,h,o,n)->!denyKey.contains(h.id()),(h,m,s)->!denyMoney.contains(h.id()));}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){return driver(h,p,null);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p,HotelBook.Ports hotel){
        return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(a,b)->true,null,0,hotel,hotel==null?0:1,null,new SimulationDriver.HousingPorts(p.ports(),1)),WALK,128);
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("housing driver "+r);Thread.yield();}}
    private static void sweep(SimulationDriver d,long target,int count){for(int i=0;i<count;i++)pump(d,target);}
    private static void route(BusinessEconomySuite.H h,int t,int from,boolean enabled,long revision)throws Exception{
        for(int to=0;to<9;to++)if(to!=from){final int k=to;h.run(()->h.r.routes.planChange(id(100000+t*10000+from*100+k),revision,1,enabled));}
    }
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,RouteNetwork.Node a){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,RouteNetwork.Node a){return true;}};
    private static void moveFairness(Path dir)throws Exception{
        var p=new Policy();var file=dir.resolve("move");var cp=dir.resolve("move-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1);setup(h,2);buy(h,1,0,80000,80000);buy(h,2,0,80000,80000);route(h,1,1,false,1);
            var schedule=h.run(()->h.r.schedules.planReplace(person(1,0),0,1000,100,List.of(new ScheduleBook.Window(0,1000,ScheduleBook.Kind.OPTIONAL,node(1,8)))));
            var holder=h.r.people.require(person(1,0));h.reject(()->h.r.trips.planStart(holder.id(),holder.revision(),node(1,8),WALK,128));
            var d=driver(h,p);sweep(d,10,2);
            ok(h.r.schedules.schedule(holder.id()).orElseThrow().outcome()==ScheduleBook.Outcome.BUSY_RETRY,"normal schedule deferred by moving house");
            ok(house(h,1).phase()==Phase.MOVING_IN&&house(h,2).phase()==Phase.ACTIVE,"blocked member does not block other tower");
            ok(h.r.people.require(person(1,0)).anchor().equals(node(1,6))&&h.r.people.require(person(1,2)).anchor().equals(node(1,6)),"other family members arrive despite one blocked route");
            ok(h.r.condos.activeCount()==1&&h.r.condos.nextActive(null).orElseThrow().equals(hh(1)),"only pending moves indexed");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.condos.activeCount()==1,"move index restored from checkpoint");route(h,1,1,true,2);
            var worker=h.r.people.require(person(1,1));h.run(()->h.r.people.planReserveBody(worker.id(),worker.revision(),fixture(999),BODY));
            var d=driver(h,p);sweep(d,20,2);ok(h.r.trips.trip(worker.id()).isEmpty()&&house(h,1).phase()==Phase.MOVING_IN,"reserved unconfirmed body cannot start move");
            h.run(()->h.r.people.planUnbind(worker.id(),1,BODY));p.absent.add(worker.id());sweep(d,30,2);
            ok(h.r.people.require(worker.id()).anchor().equals(node(1,6))&&house(h,1).phase()==Phase.MOVING_IN,"anchor alone not activation proof");
            p.absent.clear();pump(d,30);ok(house(h,1).phase()==Phase.ACTIVE&&h.r.condos.activeCount()==0,"fresh arrival activates once");
            ok(h.r.people.require(worker.id()).job().type()==Employment.OUT_OF_TOWN&&house(h,1).members().size()==3,"job and household unchanged");
        }
        pass("budget-one two towers, blocked route and member, schedule exclusion, current body and checkpoint recovery");
    }
    private static void refund(Path dir)throws Exception{
        var p=new Policy();var file=dir.resolve("refund");var cp=dir.resolve("refund-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1);setup(h,2);buy(h,1,0,80000,80000);buy(h,2,0,80000,80000);var d=driver(h,p);sweep(d,10,2);
            travel(h,person(1,0),node(1,0));buy(h,1,1,100000,20000);p.denyKey.add(hh(1));sweep(d,20,2);
            ok(h.balance(1)==100000&&h.r.condos.state(unit(1,0))==RoomState.RETURN_PENDING&&h.r.condos.state(unit(1,1))==RoomState.RESERVED,"net purchase and unreturned old key");
            ok(h.r.people.require(person(1,1)).anchor().equals(node(1,5)),"family departed old address but cannot activate new home");
            p.denyKey.clear();sweep(d,30,2);ok(house(h,1).phase()==Phase.ACTIVE&&h.r.condos.state(unit(1,0))==RoomState.AVAILABLE,"verified key return then new arrival");
            travel(h,person(1,0),node(1,0));buy(h,1,2,60000,0);disable(h,2);p.denyMoney.add(hh(1));sweep(d,40,2);
            ok(house(h,1).phase()==Phase.ACTIVE&&h.r.housingLedger.outstanding(hh(1))==40000&&h.balance(1)==100000,"cheaper move, proof denied keeps debt and coins");
            ok(house(h,2).phase()==Phase.HOMELESS&&h.r.housingLedger.outstanding(hh(2))==0&&h.balance(2)==0,"other tower full refund despite first denied");
            var marker=h.r.treasuryAccess.marker(tower(1)).orElseThrow();var acct=h.r.treasury.account(tower(1)).orElseThrow();var slices=new ArrayList<Slice>();long remaining=80;
            for(int i=0;i<acct.inventory().size()&&remaining>0;i++){var slot=acct.inventory().get(i);long take=Math.min(remaining,slot.count());if(take>0){slices.add(new Slice(i,Math.toIntExact(take)));remaining-=take;}}
            ok(remaining==0,"fixture coin withdrawal");var req=new TreasuryAccess.Request(fixture(1000),tower(1),marker.generation(),member(1).player(),acct.revision(),slices,marker.cell());h.run(()->h.r.treasuryAccess.planWithdraw(req,m->true,(r,m,c)->true));
            p.denyMoney.clear();pump(d,h.now());ok(h.balance(1)==0&&h.r.housingLedger.outstanding(hh(1))==20000,"partial payout only available actual coins");
            disable(h,1);p.denyKey.add(hh(1));sweep(d,50,2);ok(house(h,1).phase()==Phase.LEAVING&&h.r.housingLedger.outstanding(hh(1))==80000,"disable adds full current price, not old purchase");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.housingLedger.outstandingAccounts()==1&&h.r.housingLedger.nextOutstanding(null).orElseThrow().equals(hh(1)),"debt index restored");
            p.denyKey.clear();var d=driver(h,p);pump(d,50);ok(house(h,1).phase()==Phase.HOMELESS&&h.r.condos.state(unit(1,2))==RoomState.DISABLED,"empty treasury never prevents departure");
            long rev=h.r.treasury.account(tower(1)).orElseThrow().revision();h.run(()->h.r.treasury.planInbound(new Receipt(fixture(1001),tower(1),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,coins(80000),"fixture"),rev));
            pump(d,50);ok(h.r.housingLedger.outstandingAccounts()==0&&h.balance(1)==0,"later funding pays exact remaining debt");
            long attempts=d.housingMetrics().debtAttempts();sweep(d,100,2);ok(attempts==d.housingMetrics().debtAttempts()&&h.r.condos.activeCount()==0,"terminal moves and paid debts not rescanned");
            ok(h.r.people.require(person(1,1)).job().type()==Employment.OUT_OF_TOWN&&house(h,1).members().size()==3,"leaving not death");
        }
        pass("net higher/lower move, key gate, two tower debt fairness, partial refund, empty treasury departure and new funding");
    }
    private static void fault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1);buy(h,1,0,80000,80000);activateDirect(h,1);disable(h,1);disk.failOn=disk.calls+1;disk.ambiguous=durable;
            var ticket=h.lane.submit(()->h.r.condos.planDebtStep(hh(1),MONEY)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"unknown payout ACK");
        }
        disk.failOn=-1;
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.balance(1)==(durable?0:80000)&&h.r.housingLedger.outstanding(hh(1))==(durable?0:80000),"payout and debt same committed frame");
            var d=driver(h,new Policy());sweep(d,h.now()+10,2);ok(h.balance(1)==0&&h.r.housingLedger.outstandingAccounts()==0&&house(h,1).phase()==Phase.HOMELESS,"once-only recovery and departure");
        }
        pass("payout lost ACK durable="+durable);
    }
    private static void hotelOverlap()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            HotelSuite.setup(h);registerHousing(h,1);
            for(int i=0;i<3;i++){final int k=i;h.run(()->h.r.people.planCreate(person(1,k),"Family "+k,Depth.PERSISTENT,node(1,k)));}
            var guest=person(1,1);var holder=person(1,0);var hotel=new UUID(920,4);var hotel2=new UUID(920,5);
            h.run(()->h.r.condos.planForm(hh(1),tower(1),List.of(holder,guest,person(1,2)),holder));
            h.run(()->h.r.hotels.planReserve(hotel,h.r.hotels.room(hotel).orElseThrow().revision(),guest,Q));
            buy(h,1,0,80000,80000);
            h.reject(()->h.r.hotels.planReserve(hotel2,h.r.hotels.room(hotel2).orElseThrow().revision(),holder,Q));
            var hp=new HotelBook.Ports(P,(r,n)->true,(r,n)->true,(r,p)->true,(r,t)->true,r->Optional.empty(),r->false,r->false);
            var d=driver(h,new Policy(),hp);sweep(d,1,2);
            ok(h.r.hotels.room(hotel).orElseThrow().phase()==HotelBook.Phase.OCCUPIED&&house(h,1).phase()==Phase.MOVING_IN,"existing hotel obligation continues while housing waits");
            sweep(d,40,2);ok(!h.r.hotels.obligated(guest)&&house(h,1).phase()==Phase.ACTIVE&&h.r.people.require(guest).anchor().equals(node(1,6)),"hotel departure releases family member to housing");
            ok(h.r.cash.source(new CashTypes.SourceKey(new UUID(920,1),1)).orElseThrow().earned()==2000&&h.balance(1)==80000,"one hotel fee, separate condo sale");
        }
        pass("existing hotel obligation drains during household move; new booking denied, no cross-domain deadlock");
    }
    private static void migration(Path dir)throws Exception{
        var copy=dir.resolve("previous");Files.copy(Path.of("VERIFIERING/compatibility/i14a-active-housing-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.condos.activeCount()==2&&h.r.housingLedger.outstandingAccounts()==1&&house(h,1).phase()==Phase.LEAVING&&house(h,2).phase()==Phase.MOVING_IN,"actual predecessor derived indexes");
            var d=driver(h,new Policy());sweep(d,h.now()+20,2);ok(house(h,1).phase()==Phase.HOMELESS&&house(h,2).phase()==Phase.ACTIVE&&h.r.housingLedger.outstandingAccounts()==0&&h.balance(1)==0&&h.balance(2)==80000,"predecessor progresses with exact cash");
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.condos.activeCount()==0&&r.housingLedger.outstandingAccounts()==0,"new suffix persists");}
        pass("actual I0.14a moving households and debt checkpoint to terminal states");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-housing-driver-");try{moveFairness(dir);refund(dir);fault(false);fault(true);hotelOverlap();migration(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.println("HOUSING_DRIVER_JVM_PASS "+(checks+BusinessEconomySuite.fixtureChecks())+" checks / "+groups+" groups");}
}
