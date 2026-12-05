package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** First reception and late tower use normal crew/worksite/route/world/commission reducers. All observations are fixtures. */
public final class ReceptionBootstrapSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID foreman(int t){return id(130000+t);}
    private static Actor member(int t){return new Actor(id(100+t),false);}
    private static final Actor HOST=new Actor(id(0),true);
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_RECEPTION_BOOTSTRAP "+why);}
    private static Section section(int t){return new Section(id(131000+t),tower(t),Kind.RECEPTION,Policy.STRICT,List.of(new Spec(new CellKey("world",t*32,65,1),"stone",List.of()),new Spec(new CellKey("world",t*32+1,65,1),"glass",List.of(new CellKey("world",t*32,65,1)))));}
    private static CrewOrders.Order order(BusinessEconomySuite.H h,int t){var s=section(t);return new CrewOrders.Order(s.id(),s.tower(),member(t).player(),h.r.towers.membership(member(t).player()).orElseThrow().generation(),s.id(),0,1,node(t,4),foreman(t));}
    private static ReceptionBook.Layout layout(int t){return new ReceptionBook.Layout(tower(t),section(t).id(),List.of(node(t,0),node(t,1),node(t,2),node(t,3)),node(t,4),node(t,5));}
    private static void place(BusinessEconomySuite.H h,int t)throws Exception{
        h.run(()->h.r.towers.planIssue(HOST,id(t),member(t).player()));h.run(()->h.r.towers.planPlace(member(t),id(t),0,"Tower "+t,new Placement(new CellKey("world",t*32,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320))));
    }
    private static void routes(BusinessEconomySuite.H h,int t)throws Exception{
        for(int i=0;i<7;i++){int n=i;h.run(()->h.r.routes.planNode(new Node(node(t,n),tower(t),new CellKey("world",t*32+n,64,0),NodeKind.INTERIOR)));}
        h.run(()->h.r.routes.planEdge(new Edge(id(140000+t*10),node(t,4),node(t,6),Mode.WALK,1,1,true)));
        h.run(()->h.r.routes.planEdge(new Edge(id(140001+t*10),node(t,6),node(t,4),Mode.WALK,1,1,true)));
    }
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static void bind(BusinessEconomySuite.H h,int t)throws Exception{var p=h.r.people.require(foreman(t));var b=p.body().state()==BodyState.NONE?h.run(()->h.r.people.planReserveBody(p.id(),p.revision(),id(150000+t),BODY)):p;h.run(()->h.r.people.planConfirmBody(p.id(),b.body().generation(),b.body().entity(),BODY));}
    private static final class Ports implements CrewOrders.Ports,WorksiteBook.SitePort{
        final Set<TowerId> denied=new HashSet<>();
        public Optional<UUID> applicant(CrewOrders.Order o){throw new AssertionError("bootstrap must not recruit via reception");}
        public boolean canRecruit(CrewOrders.Order o,Person p){throw new AssertionError("bootstrap already has foreman");}
        public boolean safeReturn(CrewOrders.Order o,Person p){return !denied.contains(o.tower());}
        public boolean departed(CrewOrders.Order o,Person p){throw new AssertionError("foreman must stay employed");}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(node(task.tower().equals(tower(1))?1:2,6));}
        public boolean clear(Person p,WorksiteBook.Mandate m){return true;}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Ports p,Set<TowerId> denied){return h.r.driver(new SimulationDriver.Ports(s->!denied.contains(s.tower()),(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true,h.world,2),WALK,256,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(person,token)->true,(person,task)->person.anchor().equals(node(task.tower().equals(tower(1))?1:2,6)),2,2,100,p,p,2));}
    private static void sweep(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++){long target=h.now()+1,end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver "+r);Thread.yield();}}}
    private static boolean closed(BusinessEconomySuite.H h,int t){return h.r.crewOrders.bootstrap(tower(t)).orElseThrow().closed();}
    private static void scenario(Path dir)throws Exception{
        Path file=dir.resolve("bootstrap"),cp=dir.resolve("bootstrap-cp");var ports=new Ports();var denied=new HashSet<TowerId>();Map<CellKey,String> world;CrewOrders.Order a,b;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){place(h,1);a=order(h,1);h.reject(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1)));ok(h.r.people.size()==0,"before Start no foreman or section");h.run(()->h.r.towers.planStart(HOST,0));routes(h,1);
            h.reject(()->h.r.planReceptionBootstrap(member(1),a,section(1),"Foreman 1",layout(1)));h.reject(()->h.r.crewOrders.planBootstrap(HOST,a,section(1),"Foreman 1"));h.reject(()->h.r.crewOrders.planPurchase(member(1),a,section(1),(x,y)->true));
            h.run(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1)));h.run(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1)));
            var p=h.r.people.require(foreman(1));ok(p.job().role().equals("FOREMAN")&&p.jobGeneration()==1&&p.depth()==Depth.PERSISTENT&&h.r.crewOrders.member(p.id()).isPresent(),"atomic foreman and first section, no reception required");
            ok(h.r.reception.layout(tower(1)).isEmpty()&&h.r.treasury.account(tower(1)).isEmpty()&&h.r.buildPayments.unresolvedCount()==0,"bootstrap is not a payment or commissioned room");
            ok(h.r.commissioning.view(section(1).id()).orElseThrow().phase()==RoomCommissioning.Phase.WAITING,"commission intent in same frame");h.reject(()->h.r.commissioning.planCancel(section(1).id()));h.reject(()->h.r.builds.planCancelPending(section(1).id(),tower(1),List.of(section(1).specs().getFirst().cell())));
            long before=h.now();place(h,2);routes(h,2);b=order(h,2);h.run(()->h.r.planReceptionBootstrap(HOST,b,section(2),"Foreman 2",layout(2)));ok(h.now()==before&&h.r.people.size()==2,"late tower no global restart or duplicate identity");
            h.reject(()->h.r.crewOrders.planBootstrap(HOST,new CrewOrders.Order(id(139999),tower(1),a.buyer(),a.membershipGeneration(),id(139999),0,1,node(1,4),id(139998)),new Section(id(139999),tower(1),Kind.RECEPTION,Policy.STRICT,section(1).specs()),"Extra"));
            var d=driver(h,ports,denied);sweep(h,d,10);ok(h.world.writes==0&&h.r.reception.layout(tower(1)).isEmpty(),"no physical body proof, no write or commissioning");
            bind(h,1);bind(h,2);h.world.unloaded.addAll(section(1).specs().stream().map(Spec::cell).toList());ports.denied.add(tower(1));denied.add(tower(1));sweep(h,d,100);
            ok(h.r.builds.summary(section(1).id()).pending()==2&&h.r.reception.layout(tower(1)).isEmpty()&&!closed(h,1),"unavailable physical reception remains unfinished");
            ok(h.r.builds.summary(section(2).id()).allSpecifiedCellsVerified()&&h.r.reception.layout(tower(2)).isPresent()&&closed(h,2),"other tower autonomously builds and commissions");
            ok(h.r.people.require(foreman(2)).anchor().equals(node(2,4))&&h.r.people.require(foreman(2)).job().role().equals("FOREMAN")&&!h.r.crewOrders.busy(foreman(2)),"foreman returns to station and stays employed");
            ok(h.world.writes==2,"exactly two loaded tower writes");
            h.world.unloaded.clear();sweep(h,d,100);ok(h.r.builds.summary(section(1).id()).allSpecifiedCellsVerified()&&h.r.reception.layout(tower(1)).isEmpty()&&h.r.crewOrders.busy(foreman(1)),"physical build alone does not release foreman before qualification");
            denied.clear();sweep(h,d,20);ok(h.r.reception.layout(tower(1)).isPresent()&&!closed(h,1),"commission done but return clearance denied");
            world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.crewOrders.bootstrap(tower(1)).orElseThrow().members().size()==1&&r.crewOrders.bootstrap(tower(2)).orElseThrow().closed(),"mixed bootstrap states persist");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(world);bind(h,1);bind(h,2);ports.denied.clear();var d=driver(h,ports,denied);sweep(h,d,30);
            ok(closed(h,1)&&closed(h,2)&&h.world.writes==0,"resume return after restart; no repeated construction");ok(h.r.people.require(foreman(1)).anchor().equals(node(1,4))&&h.r.people.require(foreman(1)).job().role().equals("FOREMAN"),"same foreman identity and job after return");
            h.run(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1)));ok(h.r.crewOrders.activeCount()==0&&h.r.people.size()==2,"duplicate bootstrap does not reopen");
            var unrelated=h.section(1,3,Kind.ROOM);h.run(()->h.r.builds.planRegister(unrelated));ok(!h.r.crewOrders.permitsWork(foreman(1),unrelated.id()),"idle foreman cannot steal later unrelated work");
        }pass("initial and late tower, real crew/worksite/route driver, blocked first tower, physical commissioning and return over checkpoint");
    }
    private static void atomic(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();CrewOrders.Order a;
        try(var h=new BusinessEconomySuite.H(disk)){place(h,1);h.run(()->h.r.towers.planStart(HOST,0));routes(h,1);a=order(h,1);disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1))).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"bootstrap ACK unknown");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.people.person(foreman(1)).isPresent()==durable&&h.r.builds.section(section(1).id()).isPresent()==durable&&h.r.crewOrders.bootstrap(tower(1)).isPresent()==durable&&h.r.commissioning.view(section(1).id()).isPresent()==durable,"foreman/section/order/commission same frame");h.run(()->h.r.planReceptionBootstrap(HOST,a,section(1),"Foreman 1",layout(1)));ok(h.r.people.size()==1&&h.r.crewOrders.activeCount()==1,"exactly one after retry");}pass("bootstrap lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-reception-bootstrap-");try{scenario(dir);atomic(false);atomic(true);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("RECEPTION_BOOTSTRAP_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
