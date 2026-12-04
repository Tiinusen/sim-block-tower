package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Production order/crew/worksite/route/build reducers. Payment, body and departure are explicit fixtures. */
public final class CrewOrderSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor actor(int t){return new Actor(id(100+t),false);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID worker(int n){return id(94000+n);}
    private static CellKey cell(int t,int n){return new CellKey("world",t*32+n,65,1);}
    private static Section section(int t,int n,Kind k,Policy p,String block,int...cells){return new Section(id(95000+n),tower(t),k,p,Arrays.stream(cells).mapToObj(c->new Spec(cell(t,c),block,List.of())).toList());}
    private static CrewOrders.Order order(BusinessEconomySuite.H h,Section s,int t,int payment,int size){return new CrewOrders.Order(s.id(),s.tower(),actor(t).player(),h.r.towers.membership(actor(t).player()).orElseThrow().generation(),id(96000+payment),1000,size,node(t,4));}
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_CREW_ORDER "+why);}
    private static void applicant(BusinessEconomySuite.H h,int id,int t)throws Exception{h.run(()->h.r.people.planCreate(worker(id),"Worker "+id,Depth.VISITOR,node(t,4)));}
    private static void bind(BusinessEconomySuite.H h,int id)throws Exception{var p=h.r.people.require(worker(id));if(p.body().state()==BodyState.NONE){var b=h.run(()->h.r.people.planReserveBody(p.id(),p.revision(),new UUID(923,id),BODY));h.run(()->h.r.people.planConfirmBody(p.id(),b.body().generation(),b.body().entity(),BODY));}else h.run(()->h.r.people.planConfirmBody(p.id(),p.body().generation(),p.body().entity(),BODY));}
    private static void unbind(BusinessEconomySuite.H h,int id)throws Exception{var p=h.r.people.require(worker(id));h.run(()->h.r.people.planUnbind(p.id(),p.body().generation(),BODY));}
    private static final class Fixture implements CrewOrders.Ports,WorksiteBook.SitePort{
        final BusinessEconomySuite.H h;final Map<UUID,List<UUID>> applicants;final Set<UUID> denyWork,denyDeparture;boolean clearance=true;
        Fixture(BusinessEconomySuite.H h,Map<UUID,List<UUID>> a,Set<UUID> work,Set<UUID> departure){this.h=h;applicants=a;denyWork=work;denyDeparture=departure;}
        public Optional<UUID> applicant(CrewOrders.Order o){return applicants.getOrDefault(o.section(),List.of()).stream().filter(id->h.r.people.require(id).job().type()==Employment.UNEMPLOYED).findFirst();}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return clearance;}
        public boolean departed(CrewOrders.Order o,Person p){return !denyDeparture.contains(p.id());}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(node(task.tower().equals(tower(1))?1:2,6));}
        public boolean clear(Person p,WorksiteBook.Mandate m){return clearance;}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Fixture f){return h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true),WALK,256,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->p.anchor().equals(node(t.tower().equals(tower(1))?1:2,6)),(p,t)->!f.denyWork.contains(p.id()),1,1,100,f,f,1));}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    private static boolean closed(BusinessEconomySuite.H h,Section s){return h.r.crewOrders.view(s.id()).orElseThrow().closed();}
    private static void lifecycle(Path dir)throws Exception{
        var shell=section(1,1,Kind.SHELL,Policy.STRICT,"stone",1,2);var room=section(1,2,Kind.ROOM,Policy.TAKE_PLANNED_SHELL,"glass",1,2);var remote=section(2,3,Kind.ROOM,Policy.STRICT,"stone",1,2);
        var file=dir.resolve("orders");var cp=dir.resolve("orders-cp");var apps=Map.of(shell.id(),List.of(worker(1)),room.id(),List.of(worker(2),worker(3)),remote.id(),List.of(worker(4)));
        var deny=new HashSet<>(Set.of(worker(1)));var depart=new HashSet<>(Set.of(worker(1),worker(2),worker(3),worker(4)));Map<CellKey,String> world;CrewOrders.Order paid;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);for(int i=1;i<=4;i++)applicant(h,i,i==4?2:1);paid=order(h,shell,1,1,1);
            h.reject(()->h.r.crewOrders.planPurchase(actor(2),paid,shell,(a,b)->true));h.reject(()->h.r.crewOrders.planPurchase(actor(1),paid,shell,(a,b)->false));ok(h.r.builds.section(shell.id()).isEmpty(),"no paid receipt, no build plan");
            h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,shell,(a,b)->true));h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,shell,(a,b)->{throw new AssertionError("duplicate must not consume again");}));
            var o=order(h,remote,2,1,1);h.reject(()->h.r.crewOrders.planPurchase(actor(2),o,remote,(a,b)->true));
            var r=order(h,remote,2,3,1);h.run(()->h.r.crewOrders.planPurchase(actor(2),r,remote,(a,b)->true));
            ok(h.r.buildAssignments.assign(worker(99),tower(1),shell.id(),cell(1,1),100).isEmpty(),"unassigned builder cannot borrow paid cell");
            var f=new Fixture(h,apps,deny,depart);var d=driver(h,f);int base=h.world.writes;
            rounds(h,d,30);ok(h.r.crewOrders.member(worker(1)).isPresent()&&h.r.worksites.mandate(worker(1)).isPresent(),"dedicated crew automatically assigned worksite");
            ok(h.r.people.require(worker(1)).anchor().equals(node(1,6)),"real route reducer arrival");
            h.reject(()->h.r.trips.planStart(worker(1),h.r.people.require(worker(1)).revision(),node(1,0),WALK,256));
            ok(h.r.buildAssignments.assign(worker(1),tower(2),remote.id(),cell(2,1),100).isEmpty(),"cross-order/tower write rejected");
            bind(h,1);bind(h,4);rounds(h,d,80);ok(h.r.builds.summary(remote.id()).verified()==2&&h.r.builds.summary(shell.id()).pending()==2,"other tower progresses during denied readiness");
            ok(h.world.writes-base==2,"old crew never writes with denied readiness");
            var newOrder=order(h,room,1,2,2);h.run(()->h.r.crewOrders.planPurchase(actor(1),newOrder,room,(a,b)->true));
            ok(h.r.builds.summary(shell.id()).superseded()==2,"approved room supersedes pending shell atomically");
            ok(h.r.buildAssignments.assign(worker(1),tower(1),room.id(),cell(1,1),100).isEmpty(),"old crew cannot acquire new order");
            rounds(h,d,30);ok(h.r.people.require(worker(1)).anchor().equals(node(1,4))&&h.r.worksites.mandate(worker(1)).isEmpty(),"old worker returns rather than taking new tasks");
            ok(h.r.crewOrders.view(room.id()).orElseThrow().members().size()==2,"separate new crew recruited");
            ok(h.r.crewOrders.busy(worker(1))&&!closed(h,shell),"body/departure keeps old order open");
            bind(h,2);bind(h,3);rounds(h,d,120);ok(h.r.builds.summary(room.id()).allSpecifiedCellsVerified(),"new room verified");
            ok(h.world.writes-base==4&&h.world.blocks.get(cell(1,1)).equals("glass")&&h.world.blocks.get(cell(1,2)).equals("glass"),"no obsolete shell write; exact four new writes");
            ok(h.r.crewOrders.activeCount()==3,"all orders still await departure proof");world=new HashMap<>(h.world.blocks);
            System.out.printf("CREW_ORDER_DRIVER attempts=%d progressed=%d verified=%d%n",d.orderMetrics().attempts(),d.orderMetrics().progressed(),d.crewMetrics().verified());
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.crewOrders.activeCount()==3&&r.crewOrders.busy(worker(1)),"pending departures survive reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(world);var f=new Fixture(h,apps,deny,depart);var d=driver(h,f);
            for(int i=1;i<=4;i++){ok(h.r.people.require(worker(i)).anchor().equals(node(i==4?2:1,4)),"worker returned to correct reception");unbind(h,i);}
            rounds(h,d,20);ok(h.r.crewOrders.activeCount()==3,"absence alone is not departure proof");depart.clear();rounds(h,d,40);
            for(int i=1;i<=4;i++)ok(!h.r.crewOrders.busy(worker(i))&&h.r.people.require(worker(i)).job().type()==Employment.OUT_OF_TOWN,"worker departed without identity reuse");
            ok(closed(h,shell)&&closed(h,room)&&closed(h,remote)&&h.r.crewOrders.activeCount()==0&&h.world.writes==0,"closed orders and no repeat writes");
            h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,shell,(a,b)->false));ok(closed(h,shell),"historical order retry cannot reopen");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.crewOrders.activeCount()==0&&r.crewOrders.view(shell.id()).orElseThrow().closed(),"closure and payment identity persist");}
        pass("exclusive paid-order receipt, dedicated recruitment, concurrent towers, supersession, routed work, return, fresh departure and checkpoint closure");
    }
    private static void atomic(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var s=section(1,4,Kind.ROOM,Policy.STRICT,"stone",1);CrewOrders.Order o;
        try(var h=new BusinessEconomySuite.H(disk)){h.setup(1,4,64);o=order(h,s,1,4,1);disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.crewOrders.planPurchase(actor(1),o,s,(a,b)->true)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"lost ACK never premature success");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.crewOrders.view(s.id()).isPresent()==durable&&h.r.builds.section(s.id()).isPresent()==durable,"order and section in same frame");h.run(()->h.r.crewOrders.planPurchase(actor(1),o,s,(a,b)->true));ok(h.r.crewOrders.activeCount()==1&&h.r.builds.summary(s.id()).pending()==1,"idempotent retry");}
        pass("paid order atomic admission durable="+durable);
    }
    private static CrewOrders.Ports indexed(Set<UUID> denied,int budget){return new CrewOrders.Ports(){
        public int indexedRecruitmentBudget(){return budget;}
        public boolean canRecruit(CrewOrders.Order o,Person p){return !denied.contains(p.id());}
        public boolean safeReturn(CrewOrders.Order o,Person p){return true;}
        public boolean departed(CrewOrders.Order o,Person p){return false;}
    };}
    private static void indexedRecruitment(Path dir)throws Exception{
        Path file=dir.resolve("indexed-recruit"),cp=dir.resolve("indexed-recruit-cp");var s=section(1,8,Kind.ROOM,Policy.STRICT,"stone",1);var other=section(2,9,Kind.ROOM,Policy.STRICT,"stone",1);var deny=Set.of(worker(2),worker(4));
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);
            for(int i=1;i<=5;i++)applicant(h,i,i==5?2:1);
            var p=h.r.people.require(worker(1));h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.OUT_OF_TOWN,null,"")));
            var paid=order(h,s,1,8,2);var remote=order(h,other,2,9,1);
            h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,s,(a,b)->true));h.run(()->h.r.crewOrders.planPurchase(actor(2),remote,other,(a,b)->true));
            var ports=indexed(deny,1);
            ok(!h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256)).progressed(),"bounded rejected first unemployed");
            ok(h.run(()->h.r.crewOrders.planStep(other.id(),ports,WALK,256)).progressed(),"other tower independent");
            ok(h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256)).progressed(),"second unemployed selected before lower-ID out-of-town");
            ok(h.r.crewOrders.member(worker(3)).isPresent()&&h.r.crewOrders.member(worker(1)).isEmpty(),"unemployed priority");
            for(int i=0;i<8;i++)h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256));
            ok(h.r.crewOrders.member(worker(1)).isPresent()&&h.r.crewOrders.view(s.id()).orElseThrow().members().size()==2,"paged fallback to out-of-town after full unemployed search");
            ok(h.r.people.require(worker(1)).jobGeneration()==2&&h.r.people.require(worker(3)).depth()==Depth.PERSISTENT,"same identities promoted, job generation fenced");
            ok(h.r.people.applicants(node(1,4),Employment.UNEMPLOYED,null,8).equals(List.of(worker(2),worker(4))),"local index excludes hired members");
        }
        try(var root=new SimulationRoot(new FileJournal(file))){root.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.people.applicants(node(1,4),Employment.UNEMPLOYED,null,8).equals(List.of(worker(2),worker(4))),"index rebuilt on checkpoint");
            ok(h.r.crewOrders.member(worker(1)).isPresent()&&h.r.crewOrders.member(worker(5)).isPresent(),"atomic membership after reopen");
            var p=h.r.people.require(worker(2));var trip=h.run(()->h.r.trips.planStart(p.id(),p.revision(),node(1,6),WALK,256));h.arrive(trip);
            ok(h.r.people.applicants(node(1,4),Employment.UNEMPLOYED,null,8).equals(List.of(worker(4)))&&h.r.people.applicants(node(1,6),Employment.UNEMPLOYED,null,8).equals(List.of(worker(2))),"arrival reindexes same person");
        }
        pass("indexed bounded recruitment priority, two towers, fallback, employment identity and checkpoint/arrival index");
    }
    private static void indexedLostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var s=section(1,10,Kind.ROOM,Policy.STRICT,"stone",1);var ports=indexed(Set.of(),1);
        try(var h=new BusinessEconomySuite.H(disk)){
            h.setup(1,4,64);applicant(h,1,1);var paid=order(h,s,1,10,1);h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,s,(a,b)->true));
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"hire lost ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.crewOrders.member(worker(1)).isPresent()==durable&&(h.r.people.require(worker(1)).job().type()==Employment.TOWER)==durable,"both hire states or neither");
            h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256));ok(h.r.crewOrders.view(s.id()).orElseThrow().members().size()==1&&h.r.people.require(worker(1)).jobGeneration()==1,"one member once on retry");
        }
        pass("indexed hire lost ACK durable="+durable);
    }
    private static void reservedBody()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            h.setup(1,4,64);applicant(h,1,1);var p=h.r.people.require(worker(1));var body=h.run(()->h.r.people.planReserveBody(p.id(),p.revision(),new UUID(991,1),BODY));
            var s=section(1,11,Kind.ROOM,Policy.STRICT,"stone",1);var paid=order(h,s,1,11,1);h.run(()->h.r.crewOrders.planPurchase(actor(1),paid,s,(a,b)->true));
            var ports=indexed(Set.of(),1);for(int i=0;i<5;i++)h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256));
            ok(h.r.crewOrders.member(p.id()).isEmpty(),"reserved body not eligible even with admission proof");
            h.run(()->h.r.people.planConfirmBody(p.id(),body.body().generation(),body.body().entity(),BODY));
            for(int i=0;i<5;i++)h.run(()->h.r.crewOrders.planStep(s.id(),ports,WALK,256));
            ok(h.r.crewOrders.member(p.id()).isPresent(),"same confirmed identity eligible");
        }
        pass("indexed recruitment requires current body authorization");
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i10a");Files.copy(Path.of("VERIFIERING/compatibility/i10a-crew-worksite-checkpoint.bin"),copy);
        var b=id(97801);var section=id(50101);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.crewOrders.activeCount()==0&&h.r.logicalBuilds.activeCount()==0&&h.r.commissioning.activeCount()==0,"additive modules empty in real predecessor checkpoint");
            var m=h.r.worksites.mandate(b).orElseThrow();ok(m.section().equals(section)&&h.r.trips.trip(b).isPresent(),"legacy trip and worksite survive migration");
            var trip=h.r.trips.trip(b).orElseThrow();h.arrive(trip);ok(h.r.people.require(b).anchor().equals(node(1,6)),"legacy trip remains functional");
            h.run(()->h.r.commissioning.planDeclare(com.simblocktower.foundation.business.RoomCommissioning.Intent.office(new com.simblocktower.foundation.business.OfficeBook.Layout(id(97901),tower(1),section,node(1,6)))));
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.worksites.mandate(b).isPresent()&&r.commissioning.activeCount()==1&&r.trips.trip(b).isEmpty(),"new suffix after exact predecessor checkpoint");}
        pass("actual I0.10a checkpoint with live worksite/trip and additive modules");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-crew-orders-");try{lifecycle(dir);atomic(false);atomic(true);migration(dir);indexedRecruitment(dir);indexedLostAck(false);indexedLostAck(true);reservedBody();}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("CREW_ORDER_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
