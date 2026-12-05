package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.maintenance.RepairBook;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.security.HazardBook;
import com.simblocktower.foundation.security.SearchPassBook;
import com.simblocktower.foundation.security.SecurityIncidents;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.security.HazardBook.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Real driver and durable journal, synthetic observations only. */
public final class IncidentDriverSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(908,n);}
    private static TowerId tower(BusinessEconomySuite.H h,int n){return h.r.towers.activeTowers().stream().filter(c->c.name().equals("Tower "+n)).findFirst().orElseThrow().tower();}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_INCIDENT_DRIVER "+why);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,HazardBook.Ports hazards,int hb,RepairBook.Ports repairs,int rb){
        var incident=new SimulationDriver.IncidentPorts(hazards,hb,repairs,rb);
        return driver(h,incident);
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,SimulationDriver.IncidentPorts incident){
        var ports=new SimulationDriver.Ports(s->true,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(p,n)->true,null,0,null,0,incident);
        return h.r.driver(ports,Set.of(Mode.WALK),64);
    }
    private static SimulationDriver.Result stable(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()!=SimulationDriver.State.WORKING)return r;if(System.nanoTime()>limit)throw new AssertionError("driver deadline");Thread.yield();}}
    private static void sweep(SimulationDriver d,long target,int n){for(int i=0;i<n;i++)ok(stable(d,target).state()==SimulationDriver.State.CAUGHT_UP,"caught up, local blocks permitted");}
    private static void hazards(Path dir)throws Exception{
        Path file=dir.resolve("hazards"),cp=dir.resolve("hazards-cp");Key fire,other,bomb,early;var removed=new HashSet<Key>();var discovered=new HashSet<Key>();var consequence=new HashSet<Key>();var lateCalls=new AtomicInteger();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);var a=tower(h,1);var b=tower(h,2);
            fire=new Key(a,1);bomb=new Key(a,2);early=new Key(b,1);other=new Key(b,2);
            h.run(()->h.r.hazards.planOpen(fire,HazardBook.Kind.FIRE,new CellKey("world",32,65,2),-1,x->true));
            h.run(()->h.r.hazards.planOpen(bomb,HazardBook.Kind.BOMB,new CellKey("world",33,65,2),10,x->true));
            h.run(()->h.r.hazards.planOpen(early,HazardBook.Kind.BOMB,new CellKey("world",64,65,2),15,x->true));
            h.run(()->h.r.hazards.planOpen(other,HazardBook.Kind.FIRE,new CellKey("world",65,65,2),-1,x->true));
            removed.add(early);removed.add(other);discovered.add(fire);
            var ports=new HazardBook.Ports(x->discovered.contains(x.key()),x->{if(x.key().equals(bomb))lateCalls.incrementAndGet();return removed.contains(x.key());},x->consequence.contains(x.key()));
            var d=driver(h,ports,1,null,0);sweep(d,1,6);
            ok(h.r.hazards.hazard(fire).orElseThrow().discovered(),"discovered through driver");
            ok(h.r.hazards.hazard(early).orElseThrow().phase()==Phase.CLEARED_AWAITING_DUE&&h.r.hazards.hazard(other).isEmpty(),"second tower cleared despite first tower pending");
            ok(!h.r.hazards.critical(b)&&h.r.hazards.activeCount()==2,"cleared awaiting due excluded from active work");
            removed.add(bomb);int before=lateCalls.get();sweep(d,100,4);
            ok(lateCalls.get()==before,"current late observation never asked for retroactive defusal");
            ok(h.r.hazards.hazard(bomb).orElseThrow().phase()==Phase.CONSEQUENCE_PENDING&&h.r.hazards.hazard(early).isEmpty(),"original deadlines processed, no false outcome");
            ok(h.now()==100&&h.r.hazards.critical(a),"ordinary time advances with pending actual outcome");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.hazards.activeCount()==2&&h.r.hazards.nextActive(null).isPresent(),"derived index restored");
            removed.add(fire);consequence.add(bomb);var d=driver(h,new HazardBook.Ports(x->false,x->removed.contains(x.key()),x->consequence.contains(x.key())),1,null,0);sweep(d,100,4);
            ok(h.r.hazards.activeCount()==0&&!h.r.hazards.critical()&&d.incidentMetrics().hazardProgress()==2,"fresh proof closes both once");
            sweep(d,200,2);ok(d.incidentMetrics().hazardProgress()==2,"no terminal rescans");
            ok(!h.run(()->h.r.hazards.planOpen(bomb,HazardBook.Kind.BOMB,new CellKey("world",33,65,2),250,x->true)),"retired serial not reused");
        }
        pass("budget-one incident fairness, late observation fence, original due, checkpoint index and actual outcome closure");
    }
    private static final RepairBook.DamageProof DAMAGE=(d,o)->true;
    private static void report(BusinessEconomySuite.H h,CellKey c,OperationId op,String observed,long cost)throws Exception{
        h.world.blocks.put(c,observed);h.run(()->h.r.repairs.planReport(op,c,cost,h.world,DAMAGE));
    }
    private static void repairs(Path dir)throws Exception{
        Path file=dir.resolve("repairs"),cp=dir.resolve("repairs-cp");var clearance=new CellKey("world",34,65,1);var ordinary=new CellKey("world",33,65,1);var credit=new CellKey("world",64,65,1);var denied=new HashSet<CellKey>();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);var a=tower(h,1);var b=tower(h,2);
            var room=h.section(1,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(room));h.finish(room);
            var transit=new Section(id(1),a,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.TRANSIT,Policy.STRICT,List.of(new Spec(clearance,"air",List.of())));h.run(()->h.r.builds.planRegister(transit));h.finish(transit);
            report(h,ordinary,new OperationId(id(2)),"air",1000);report(h,clearance,new OperationId(id(3)),"gravel",1000);report(h,credit,new OperationId(id(4)),"air",2000);
            h.run(()->h.r.repairs.planFund(a,1,1,(t,n,v)->true));
            var worker=h.r.reception.post(b,ReceptionBook.Role.MAINTENANCE).orElseThrow().person();var p=h.r.people.require(worker);
            var body=new PersonRegistry.BodyPort(){public boolean safeToSpawn(PersonRegistry.Person p,com.simblocktower.foundation.navigation.RouteNetwork.Node n){return true;}public boolean uniqueBodyAt(PersonRegistry.Person p,UUID e,long g,com.simblocktower.foundation.navigation.RouteNetwork.Node n){return true;}public boolean uniqueCurrentBody(PersonRegistry.Person p,UUID e,long g){return true;}public boolean safeToUnbind(PersonRegistry.Person p){return true;}};
            h.run(()->h.r.people.planReserveBody(worker,p.revision(),id(5),body));
            var d=driver(h,null,0,new RepairBook.Ports(h.world,DAMAGE,(w,x)->!denied.contains(x.cell())),1);
            ok(h.r.repairs.nextActive(null).orElseThrow().cell().equals(clearance),"registered AIR ahead of ordinary repair");
            sweep(d,0,1);ok(h.r.repairs.damage(clearance).orElseThrow().phase()==RepairBook.Phase.RESERVED&&h.r.maintenanceBudget.account(a).reserved()==1000,"clearance reserves limited funds first");
            h.world.unloaded.add(clearance);int writes=h.world.writes;sweep(d,0,8);
            ok(h.r.repairs.damage(ordinary).orElseThrow().phase()==RepairBook.Phase.REPORTED,"ordinary repair does not bypass budget");
            ok(h.r.repairs.damage(credit).orElseThrow().phase()==RepairBook.Phase.REPORTED&&h.world.writes==writes,"unconfirmed body and unavailable cell cannot write");
            h.run(()->h.r.people.planConfirmBody(worker,1,id(5),body));
            sweep(d,0,15);ok(h.r.repairs.damage(credit).isEmpty()&&h.r.maintenanceBudget.account(b).balance()==-2000,"other tower autonomous reception credit repair");
            ok(h.world.writes==writes+1&&h.r.repairs.damage(clearance).isPresent(),"only other tower wrote");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var a=tower(h,1);ok(h.r.repairs.activeCount()==2&&h.r.repairs.nextActive(null).orElseThrow().cell().equals(clearance),"priority index restored without new schema");
            h.world.blocks.put(clearance,"gravel");h.world.blocks.put(ordinary,"air");denied.add(clearance);
            var d=driver(h,null,0,new RepairBook.Ports(h.world,DAMAGE,(w,x)->!denied.contains(x.cell())),1);sweep(d,0,6);ok(h.world.writes==0,"missing fresh work evidence blocks");
            denied.clear();sweep(d,0,12);ok(h.world.blocks.get(clearance).equals("air")&&h.r.repairs.damage(clearance).isEmpty()&&h.r.maintenanceBudget.account(a).balance()==0,"once-only actual clearance and cost");
            h.run(()->h.r.repairs.planFund(a,2,1,(t,n,v)->true));sweep(d,0,12);ok(h.r.repairs.activeCount()==0&&h.r.maintenanceBudget.account(a).balance()==0&&h.world.writes==2,"ordinary repair after real funding, no duplicate writes");
            sweep(d,0,3);ok(d.incidentMetrics().repairsCompleted()==2&&h.world.writes==2,"terminal work leaves active index");
        }
        pass("budget-one repair driver, scoped clearance priority, funding, stale body, unload, independent credit, fresh proof and checkpoint");
    }
    private static void queuedDeadline()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            h.setup(1,4,64);var k=new Key(tower(h,1),1);h.run(()->h.r.hazards.planOpen(k,HazardBook.Kind.BOMB,new CellKey("world",32,65,2),10,x->true));
            var reads=new AtomicInteger();var d=driver(h,new HazardBook.Ports(x->false,x->{reads.incrementAndGet();return true;},x->false),1,null,0);
            ok(d.pump(0,100).state()==SimulationDriver.State.WORKING,"queued observation before due");
            sweep(d,10,3);ok(reads.get()==0&&h.r.hazards.hazard(k).orElseThrow().phase()==Phase.CONSEQUENCE_PENDING,"observation planned after due uses latest pump clock, not queued clock");
        }
        pass("queued observation crosses deadline without retroactive clearance");
    }
    private static SearchPassBook.Ports searchPorts(BusinessEconomySuite.H h,Set<TowerId> wrong,Set<UUID> denied,Set<TowerId> custody){
        return new SearchPassBook.Ports(a->{var t=wrong.contains(a.tower())?tower(h,2):a.tower();return h.r.reception.post(t,ReceptionBook.Role.GUARD).map(ReceptionBook.Post::person);},(p,n)->!denied.contains(n.id()),(t,ns)->true,t->!custody.contains(t));
    }
    private static void searchAndCases(Path dir)throws Exception{
        Path file=dir.resolve("search"),cp=dir.resolve("search-cp");TowerId a,b;UUID a0,a1,b0,b1,guard,suspect=id(9);var denied=new HashSet<UUID>();var custody=new HashSet<TowerId>();var wrong=new HashSet<TowerId>();var resolved=new HashSet<TowerId>();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);a=tower(h,1);b=tower(h,2);
            var la=h.r.reception.layout(a).orElseThrow();var lb=h.r.reception.layout(b).orElseThrow();a0=la.station(ReceptionBook.Role.GUARD);a1=la.station(ReceptionBook.Role.CASHIER);b0=lb.station(ReceptionBook.Role.GUARD);b1=lb.station(ReceptionBook.Role.CASHIER);guard=h.r.reception.post(a,ReceptionBook.Role.GUARD).orElseThrow().person();
            h.run(()->h.r.searches.planStart(a,1,List.of(a0,a1),(t,n)->true));h.run(()->h.r.searches.planStart(b,1,List.of(b0,b1),(t,n)->true));
            h.run(()->h.r.treasury.planInbound(new TreasuryRecord.Receipt(id(10),a,TreasuryRecord.Kind.INBOUND,new TreasuryRecord.Coins(2,0),"fixture"),0));
            var cell=new CellKey("world",32,65,1);h.run(()->h.r.treasuryAccess.planRegister(a,cell,s->true,m->true));var marker=h.r.treasuryAccess.marker(a).orElseThrow();
            var req=new TreasuryAccess.Request(id(11),a,marker.generation(),suspect,1,List.of(new TreasuryRecord.Slice(0,1)),cell);h.run(()->h.r.treasuryAccess.planWithdraw(req,x->true,(r,x,amount)->true));
            wrong.add(a);denied.add(a1);custody.add(b);
            var d=driver(h,new SimulationDriver.IncidentPorts(null,0,null,0,searchPorts(h,wrong,denied,custody),1,c->resolved.contains(c.key().tower()),1));
            sweep(d,1,16);sweep(d,10,16);ok(h.r.security.activeFor(a)&&h.r.security.activeCount()==1,"actual committed theft becomes one durable case");
            ok(h.r.searches.areas(a).stream().noneMatch(x->x.guard()!=null||x.checked()),"foreign guard not assigned");
            ok(h.r.searches.areas(b).stream().allMatch(SearchPassBook.Area::checked)&&h.r.searches.pass(b).orElseThrow().open(),"other tower coverage finishes but custody gate holds");
            wrong.clear();custody.clear();sweep(d,10,4);ok(h.r.searches.pass(b).orElseThrow().open()==false,"verified custody allows other tower close");
            // Wait until a new ordinary route exists, then invalidate its first edge before travel arrives.
            for(int i=0;i<20&&h.r.trips.trip(guard).isEmpty();i++)sweep(d,10,1);
            var t=h.r.trips.trip(guard).orElseThrow();var edge=h.r.routes.edge(t.current().edge()).orElseThrow();h.run(()->h.r.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));
            sweep(d,20,6);ok(d.tripRecoveryMetrics().replans()>0,"search uses ordinary route recovery");
            var held=h.r.searches.assignment(guard).orElseThrow();ok(held.node().equals(a1)&&!held.checked()&&h.r.people.require(guard).anchor().equals(a1),"arrival alone never checks area");
            denied.clear();for(int i=21;i<=35;i++)sweep(d,i,3);ok(h.r.searches.areas(a).stream().allMatch(SearchPassBook.Area::checked)&&h.r.searches.activeCount()==1,"closure candidate only, active theft blocks close");
            var area=h.r.searches.areas(a).getFirst();ok(h.run(()->h.r.searches.planReinspect(a,1,area.node(),area.generation(),1,true)),"fresh report reopens checked area");
            ok(h.r.searches.activeCount()==1&&h.r.searches.nextActive(null).orElseThrow().ordinal()!=512,"closure removed when area reopened");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.searches.activeCount()==1&&h.r.security.activeFor(a),"search and case indexes rebuilt from checkpoint");
            var d=driver(h,new SimulationDriver.IncidentPorts(null,0,null,0,searchPorts(h,wrong,denied,custody),1,c->resolved.contains(c.key().tower()),1));
            for(int i=36;i<=50;i++)sweep(d,i,3);ok(h.r.searches.pass(a).orElseThrow().open()&&h.r.searches.areas(a).stream().allMatch(SearchPassBook.Area::checked),"reinspection done but active case holds close");
            resolved.add(a);sweep(d,50,4);ok(h.r.security.activeCount()==0&&!h.r.security.activeFor(a)&&!h.r.searches.pass(a).orElseThrow().open(),"actual resolution and search closure");
            ok(h.r.searches.activeCount()==0&&h.r.searches.areas(a).isEmpty()&&d.incidentMetrics().casesResolved()==1,"closed areas retired, case once");
            ok(!h.run(()->h.r.searches.planStart(a,1,List.of(a0,a1),(t,n)->true)),"old pass cannot resurrect");
        }
        pass("autonomous search, foreign guard denial, route recovery, physical inspection, actual theft, custody and reinspection closure gates, checkpoint");
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i13b");Files.copy(Path.of("VERIFIERING/compatibility/i13b-active-incidents-checkpoint.bin"),copy);
        var c=new CellKey("world",32,65,1);TowerId tower;
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            tower=tower(h,1);var fire=new Key(tower,1);var bomb=new Key(tower,2);
            ok(h.r.repairs.activeCount()==1&&h.r.repairs.damage(c).orElseThrow().phase()==RepairBook.Phase.RESERVED&&h.r.maintenanceBudget.account(tower).reserved()==2000,"legacy reservation and repair index");
            ok(h.r.searches.activeCount()==1&&h.r.searches.nextActive(null).orElseThrow().ordinal()==1,"legacy canonical search coverage index");
            ok(h.r.hazards.activeCount()==1&&h.r.hazards.nextActive(null).orElseThrow().equals(fire)&&h.r.hazards.hazard(bomb).orElseThrow().phase()==Phase.CLEARED_AWAITING_DUE,"legacy active and cleared hazard index");
            h.world.blocks.put(c,"air");var denied=new HashSet<UUID>();var custody=new HashSet<TowerId>();
            var d=driver(h,new SimulationDriver.IncidentPorts(new HazardBook.Ports(x->false,x->true,x->false),1,new RepairBook.Ports(h.world,DAMAGE,(p,x)->true),1,searchPorts(h,Set.of(),denied,custody),1,null,0));
            for(int i=1;i<=20;i++)sweep(d,i,3);
            ok(h.r.repairs.activeCount()==0&&h.r.maintenanceBudget.account(tower).balance()==-2000&&h.world.writes==1,"legacy repair settled once");
            ok(!h.r.hazards.critical()&&h.r.hazards.hazard(bomb).isEmpty()&&!h.r.searches.pass(tower).orElseThrow().open(),"all three legacy domains complete together");
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.repairs.activeCount()==0&&r.hazards.activeCount()==0&&r.searches.activeCount()==0&&r.maintenanceBudget.account(tower).balance()==-2000,"new suffix replays over unchanged predecessor snapshot");}
        pass("actual unmodified I0.13b checkpoint, three-domain driver, derived indexes and new suffix");
    }
    private static void lostAck(boolean durable)throws Exception{
        var store=new FoundationSuite.Disk();Key k;
        try(var h=new BusinessEconomySuite.H(store)){
            h.setup(1,4,64);k=new Key(tower(h,1),1);h.run(()->h.r.hazards.planOpen(k,HazardBook.Kind.FIRE,new CellKey("world",32,65,2),-1,x->true));
            var d=driver(h,new HazardBook.Ports(x->false,x->true,x->false),1,null,0);store.ambiguous=durable;store.failOn=store.calls+1;
            ok(stable(d,0).state()==SimulationDriver.State.HALTED&&!h.r.healthy()&&d.incidentMetrics().hazardProgress()==0,"unknown ACK never reports success");
        }
        store.failOn=-1;
        try(var h=new BusinessEconomySuite.H(store)){
            ok(h.r.hazards.activeCount()==(durable?0:1),"replay knows only durable closure");var d=driver(h,new HazardBook.Ports(x->false,x->true,x->false),1,null,0);sweep(d,0,2);
            ok(!h.r.hazards.critical()&&h.r.hazards.hazard(k).isEmpty()&&d.incidentMetrics().hazardProgress()==(durable?0:1),"one closure over retry");
        }
        pass("incident driver lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-incident-driver-");try{hazards(dir);queuedDeadline();repairs(dir);searchAndCases(dir);migration(dir);lostAck(false);lostAck(true);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("INCIDENT_DRIVER_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
