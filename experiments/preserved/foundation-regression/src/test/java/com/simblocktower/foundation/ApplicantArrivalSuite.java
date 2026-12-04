package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Actual admission/route/crew reducers; entrance and arrival observations are fixtures. */
public final class ApplicantArrivalSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID reception(int t){return id(10000+t*100+4);}
    private static UUID entrance(int t){return id(97000+t);}
    private static UUID edge(int t){return id(97100+t);}
    private static UUID returnEdge(int t){return id(97130+t);}
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_APPLICANT "+why);}
    private static Section setup(BusinessEconomySuite.H h,int t,boolean route,int size)throws Exception{
        h.setup(t,4,64);
        h.run(()->h.r.routes.planNode(new Node(entrance(t),tower(t),new CellKey("world",t*32,64,2),NodeKind.ENTRANCE)));
        h.run(()->h.r.routes.planEdge(new Edge(edge(t),entrance(t),reception(t),Mode.WALK,3,1,route)));
        h.run(()->h.r.routes.planEdge(new Edge(returnEdge(t),reception(t),entrance(t),Mode.WALK,3,1,true)));
        return order(h,t,1,size);
    }
    private static Section order(BusinessEconomySuite.H h,int t,int i,int size)throws Exception{
        var actor=new Actor(id(100+t),false);var s=new Section(id(98000+t*100+i),tower(t),Kind.ROOM,Policy.STRICT,List.of(new Spec(new CellKey("world",t*32+i,65,2),"stone",List.of())));
        var o=new CrewOrders.Order(s.id(),s.tower(),actor.player(),h.r.towers.membership(actor.player()).orElseThrow().generation(),id(99000+t*100+i),1000,size,reception(t));
        h.run(()->h.r.crewOrders.planPurchase(actor,o,s,(a,b)->true));return s;
    }
    private static final class Ports implements CrewOrders.Ports,WorksiteBook.SitePort{
        boolean admit=true,recruit=true,returnAllowed,departureAllowed;int offers;UUID override;
        public boolean mayReturn(ApplicantArrivals.Pending a,Person p){return returnAllowed;}
        public boolean departed(ApplicantArrivals.Pending a,Person p){return departureAllowed;}
        public int indexedRecruitmentBudget(){return 2;}
        public Optional<ApplicantArrivals.Offer> externalApplicant(CrewOrders.Order o){offers++;int t=o.tower().equals(tower(1))?1:2;return admit?Optional.of(new ApplicantArrivals.Offer(override==null?entrance(t):override,"Applicant "+offers)):Optional.empty();}
        public boolean canRecruit(CrewOrders.Order o,Person p){return recruit;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return false;}
        public boolean departed(CrewOrders.Order o,Person p){return false;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.empty();}
        public boolean clear(Person p,WorksiteBook.Mandate m){return false;}
    }
    private static void steps(BusinessEconomySuite.H h,Section s,Ports p,int count)throws Exception{for(int i=0;i<count;i++)h.run(()->h.r.crewOrders.planStep(s.id(),p,WALK,128));}
    private static SimulationDriver driver(BusinessEconomySuite.H h,Ports p,boolean allowFirst){return h.r.driver(new SimulationDriver.Ports(s->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(person,trip)->allowFirst||!trip.destination().equals(reception(1))),WALK,128,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(x,t)->false,(x,t)->false,2,2,100,p,p,2));}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void demandAndIsolation(Path dir)throws Exception{
        var file=dir.resolve("admit");var cp=dir.resolve("cp");UUID first,second;Section a,b,c;var p=new Ports();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            a=setup(h,1,true,1);b=setup(h,2,true,1);c=order(h,1,2,1);
            var d=driver(h,p,false);for(int i=0;i<20;i++)pump(d,h.now()+1);
            first=h.r.applicantArrivals.pending(reception(1)).orElseThrow().person();second=h.r.crewOrders.view(b.id()).orElseThrow().members().getFirst().person();
            ok(h.r.people.admittedThrough()==2,"one pending per reception despite two orders and retries");
            ok(h.r.people.require(first).anchor().equals(entrance(1))&&h.r.trips.trip(first).isPresent(),"no fake arrival without proof");
            ok(h.r.people.require(second).depth()==Depth.PERSISTENT&&h.r.people.require(second).anchor().equals(reception(2)),"other tower hires same arrived identity");
            ok(h.r.applicantArrivals.pending(reception(2)).isEmpty(),"recruitment releases pending atomically");
            var person=h.r.people.require(first);h.reject(()->h.r.population.planRetireVisitor(first,person.revision(),x->true));
            ok(!h.run(()->h.r.applicantArrivals.planDeparted(first,x->true)),"cannot release active trip");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.applicantArrivals.pending(reception(1)).orElseThrow().person().equals(first)&&h.r.trips.trip(first).isPresent(),"checkpoint keeps pending and trip");
            var d=driver(h,p,true);for(int i=0;i<20;i++)pump(d,h.now()+1);
            ok(h.r.crewOrders.member(first).isPresent()&&h.r.people.require(first).depth()==Depth.PERSISTENT,"same identity recruited after proof restoration");
            ok(h.r.crewOrders.view(a.id()).orElseThrow().members().size()==1&&h.r.crewOrders.view(c.id()).orElseThrow().members().size()==1,"two orders eventually recruit without duplicates");
            ok(h.r.people.admittedThrough()==3&&h.r.applicantArrivals.pending(reception(1)).isEmpty(),"no excess production");
        }
        pass("driver: two towers, three orders, denied arrival, checkpoint, continued recruitment");
    }
    private static void priorityAndRoute()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var a=setup(h,1,false,3);var p=new Ports();p.override=reception(1);
            steps(h,a,p,4);ok(h.r.people.admittedThrough()==0,"interior entrance denied");p.override=null;steps(h,a,p,4);ok(h.r.people.admittedThrough()==0,"no orphan person without route");
            var local=id(97601);h.run(()->h.r.people.planCreate(local,"Existing",Depth.PERSISTENT,reception(1)));var other=id(97602);var x=h.run(()->h.r.people.planCreate(other,"Existing external job",Depth.PERSISTENT,reception(1)));h.run(()->h.r.people.planEmployment(other,x.revision(),new Job(Employment.OUT_OF_TOWN,null,"")));
            h.run(()->h.r.routes.planChange(edge(1),1,3,true));int before=p.offers;steps(h,a,p,1);ok(h.r.crewOrders.member(local).isPresent()&&p.offers==before,"unemployed first");
            steps(h,a,p,2);ok(h.r.crewOrders.member(other).isPresent()&&p.offers==before,"out of town before production");
            p.admit=false;steps(h,a,p,4);ok(h.r.people.admittedThrough()==0,"policy can deny admission");p.admit=true;h.run(()->h.r.routes.planChange(returnEdge(1),1,3,false));steps(h,a,p,4);ok(h.r.people.admittedThrough()==0,"known missing egress prevents new admission");h.run(()->h.r.routes.planChange(returnEdge(1),2,3,true));steps(h,a,p,4);
            var pending=h.r.applicantArrivals.pending(reception(1)).orElseThrow();ok(h.r.people.admittedThrough()==1&&h.r.trips.trip(pending.person()).isPresent(),"route restored, new applicant admitted once");
            var trip=h.r.trips.trip(pending.person()).orElseThrow();h.run(()->h.r.trips.planCancel(trip.person(),trip.serial(),(v,n)->true));
            ok(!h.run(()->h.r.applicantArrivals.planDeparted(pending.person(),v->false)),"unproved departure cannot release");
            steps(h,a,p,4);ok(h.r.trips.trip(pending.person()).orElseThrow().serial()==2&&h.r.people.admittedThrough()==1,"safe cancellation restarts same applicant");
            h.arrive(h.r.trips.trip(pending.person()).orElseThrow());p.recruit=false;steps(h,a,p,8);ok(h.r.people.admittedThrough()==1,"denied recruitment does not flood reception");
            p.recruit=true;steps(h,a,p,3);ok(h.r.crewOrders.member(pending.person()).isPresent(),"arrived applicant eventually hired");
        }
        pass("priority, admission denial, missing route, retry same person, recruitment denial");
    }
    private static void surplus(Path dir)throws Exception{
        var file=dir.resolve("surplus");var cp=dir.resolve("surplus-cp");var p=new Ports();p.returnAllowed=true;UUID visitor,local=id(97611);
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            var s=setup(h,1,true,1);steps(h,s,p,2);visitor=h.r.applicantArrivals.pending(reception(1)).orElseThrow().person();
            h.run(()->h.r.routes.planChange(returnEdge(1),1,3,false));
            h.run(()->h.r.people.planCreate(local,"Local worker",Depth.PERSISTENT,reception(1)));steps(h,s,p,1);
            ok(h.r.crewOrders.member(local).isPresent()&&!h.r.crewOrders.needsApplicant(s.id()),"local candidate fills initiating vacancy");
            var d=driver(h,p,true);for(int i=0;i<10;i++)pump(d,h.now()+1);
            ok(h.r.applicantArrivals.pending(reception(1)).orElseThrow().returning()&&!h.r.applicantArrivals.permitsRecruitment(visitor),"durable return blocks later recruitment");
            ok(h.r.people.require(visitor).anchor().equals(reception(1))&&h.r.trips.trip(visitor).isEmpty(),"no teleport on missing return route");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.applicantArrivals.pending(reception(1)).orElseThrow().returning(),"return intent survives checkpoint");
            h.run(()->h.r.routes.planChange(returnEdge(1),2,3,true));
            var d=driver(h,p,true);for(int i=0;i<10;i++)pump(d,h.now()+1);
            ok(h.r.people.require(visitor).anchor().equals(entrance(1))&&!h.r.people.retired(visitor),"real return but departure not yet certified");
            p.departureAllowed=true;for(int i=0;i<5;i++)pump(d,h.now()+1);
            ok(h.r.people.retired(visitor)&&h.r.applicantArrivals.activeCount()==0&&h.r.crewOrders.member(local).isPresent(),"atomic retirement does not affect hired person");
        }
        pass("surplus applicant returns after vacancy filled, route restored and checkpoint");
    }
    private static void safeCancel()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            var s=setup(h,1,true,1);var p=new Ports();p.returnAllowed=true;p.departureAllowed=true;steps(h,s,p,2);
            var a=h.r.applicantArrivals.pending(reception(1)).orElseThrow();var local=id(97612);h.run(()->h.r.people.planCreate(local,"Local worker",Depth.VISITOR,reception(1)));steps(h,s,p,1);
            h.run(()->h.r.applicantArrivals.planSweep(reception(1),p,(v,n)->false,WALK,128));
            var denied=h.run(()->h.r.applicantArrivals.planSweep(reception(1),p,(v,n)->false,WALK,128));ok(!denied.progressed()&&h.r.trips.trip(a.person()).isPresent(),"cannot cancel uncertain body/origin");
            var cancel=h.run(()->h.r.applicantArrivals.planSweep(reception(1),p,(v,n)->true,WALK,128));ok(cancel.progressed()&&h.r.trips.trip(a.person()).isEmpty()&&h.r.people.require(a.person()).anchor().equals(entrance(1)),"cancel only after safe origin proof");
            h.run(()->h.r.applicantArrivals.planSweep(reception(1),p,(v,n)->true,WALK,128));ok(h.r.people.retired(a.person())&&h.r.applicantArrivals.activeCount()==0,"unused inbound identity safely retired");
        }
        pass("safe cancellation of surplus inbound walking trip, denied origin and retirement");
    }
    private static void sharedProducers()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            ServiceVisitSuite.setup(h,1,1,1000);UUID room=new UUID(906,1),corridor=id(10105);
            h.run(()->h.r.routes.planNode(new Node(entrance(1),tower(1),new CellKey("world",32,64,2),NodeKind.ENTRANCE)));
            h.run(()->h.r.routes.planEdge(new Edge(edge(1),entrance(1),reception(1),Mode.WALK,3,1,true)));
            h.run(()->h.r.routes.planEdge(new Edge(id(97151),entrance(1),corridor,Mode.WALK,3,1,true)));
            h.run(()->h.r.routes.planEdge(new Edge(id(97152),reception(1),entrance(1),Mode.WALK,3,1,true)));
            boolean[] returnAllowed={false};var p=new Ports();p.recruit=false;
            var demand=new ServiceDemand.Ports((r,n)->h.r.visits.stats(room).served()==0?Optional.of(new ServiceDemand.Offer(entrance(1),"Customer")):Optional.empty(),(v,n)->returnAllowed[0],v->true);
            var service=new ServiceVisits.Ports((v,n)->true,(v,r,w,n)->true,v->true,demand,1);
            var d=h.r.driver(new SimulationDriver.Ports(s->true,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,service,1),WALK,128,null,0,new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(x,t)->false,(x,t)->false,2,2,100,p,p,2));
            for(int i=0;i<30;i++)pump(d,h.now()+1);var customer=h.r.serviceDemand.pending(room).orElseThrow().person();
            ok(h.r.people.require(customer).anchor().equals(reception(1))&&h.r.visits.activeCount()==0,"closed service visit at common reception still has outside departure");
            var s=order(h,1,1,1);p.recruit=true;for(int i=0;i<2;i++)pump(d,h.now()+1);p.recruit=false;
            for(int i=0;i<15;i++)pump(d,h.now()+1);var applicant=h.r.applicantArrivals.pending(reception(1)).orElseThrow().person();
            ok(!applicant.equals(customer)&&h.r.people.admittedThrough()==2&&h.r.people.require(applicant).anchor().equals(reception(1)),"single identity allocator and no customer hire");
            h.reject(()->h.r.visits.planBegin(2,room,applicant,1,x->true));
            p.recruit=true;returnAllowed[0]=true;for(int i=0;i<20;i++)pump(d,h.now()+1);
            ok(h.r.crewOrders.member(applicant).isPresent()&&h.r.crewOrders.member(customer).isEmpty()&&h.r.people.retired(customer),"cross-domain guards preserve both outcomes");
            ok(h.r.applicantArrivals.activeCount()==0&&h.r.serviceDemand.activeCount()==0&&h.r.visits.stats(room).earned()==1000,"no duplicate income or obligation");
        }
        pass("same reception and runtime lane: applicant and service customer cannot consume each other's obligations");
    }
    private static void hireAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var ports=new Ports();Section s;UUID person=PersonRegistry.managedId(1);
        try(var h=new BusinessEconomySuite.H(disk)){
            s=setup(h,1,true,1);steps(h,s,ports,2);h.arrive(h.r.trips.trip(person).orElseThrow());
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.crewOrders.planStep(s.id(),ports,WALK,128)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"generated hire ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.crewOrders.member(person).isPresent()==durable&&h.r.applicantArrivals.pending(reception(1)).isPresent()!=durable&&(h.r.people.require(person).depth()==Depth.PERSISTENT)==durable,"hire, promotion and application release all or none");
            steps(h,s,ports,4);ok(h.r.crewOrders.member(person).isPresent()&&h.r.people.admittedThrough()==1&&h.r.applicantArrivals.activeCount()==0,"hire retry one identity and one member");
        }
        pass("lost generated hire ACK durable="+durable);
    }
    private static void lostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Ports();Section s;
        try(var h=new BusinessEconomySuite.H(disk)){
            s=setup(h,1,true,1);steps(h,s,p,1);disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.crewOrders.planStep(s.id(),p,WALK,128)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"admission ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            UUID person=PersonRegistry.managedId(1);ok(h.r.people.person(person).isPresent()==durable&&h.r.trips.trip(person).isPresent()==durable&&h.r.applicantArrivals.pending(reception(1)).isPresent()==durable,"all three durable or none");
            steps(h,s,p,4);ok(h.r.people.admittedThrough()==1&&h.r.applicantArrivals.pending(reception(1)).orElseThrow().person().equals(person),"retry no new identity");
        }
        pass("lost admission ACK durable="+durable);
    }
    private static void migrate(Path dir)throws Exception{
        var copy=dir.resolve("old");Files.copy(Path.of("VERIFIERING/compatibility/i12a-applicant-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.people.admittedThrough()==1&&h.r.applicantArrivals.pending(reception(1)).isEmpty()&&h.r.serviceDemand.activeCount()==0,"exact predecessor manifest, new empty module");
            var section=h.r.builds.section(id(98101)).orElseThrow();steps(h,section,new Ports(),4);
            ok(h.r.applicantArrivals.pending(reception(1)).orElseThrow().person().equals(PersonRegistry.managedId(2)),"managed watermark preserved");
        }
        pass("actual I0.12a checkpoint, pending order and managed watermark");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-applicant-");try{demandAndIsolation(dir);priorityAndRoute();surplus(dir);safeCancel();sharedProducers();hireAck(false);hireAck(true);lostAck(false);lostAck(true);migrate(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("APPLICANT_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
