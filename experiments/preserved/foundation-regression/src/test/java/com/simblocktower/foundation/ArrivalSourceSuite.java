package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.ArrivalSources.*;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Actual external admission and departure via existing service/hotel/person/trip reducers. Physical ramp/station proofs are fixtures. */
public final class ArrivalSourceSuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID room(int t){return new UUID(906,t);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID entrance(int t){return id(98700+t);}
    private static UUID edge(int t,int n){return id(98750+t*10+n);}
    private static UUID section(int t){return id(98600+t);}
    private static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_ARRIVAL_SOURCE "+why);}
    private static Source setupSource(BusinessEconomySuite.H h,int t,Kind kind,int cap,long interval,boolean register)throws Exception{
        h.run(()->h.r.floors.planRegister(tower(t),-1));
        var anchor=new CellKey("world",t*32,60,2);
        var section=new BuildPlanRegistry.Section(section(t),tower(t),BuildPlanRegistry.Kind.TRANSIT,BuildPlanRegistry.Policy.STRICT,List.of(new BuildPlanRegistry.Spec(anchor,"air",List.of())));
        h.run(()->h.r.routes.planNode(new Node(entrance(t),tower(t),anchor,NodeKind.ENTRANCE)));
        h.run(()->h.r.routes.planEdge(new Edge(edge(t,1),entrance(t),node(t,5),Mode.WALK,3,1,true)));
        h.run(()->h.r.routes.planEdge(new Edge(edge(t,2),node(t,4),entrance(t),Mode.WALK,3,1,true)));
        var source=new Source(entrance(t),section.id(),tower(t),kind,cap,interval,1,true);
        h.run(()->h.r.builds.planRegister(section));h.reject(()->h.r.arrivalSources.planRegister(source,Q));h.finish(section);
        h.reject(()->h.r.arrivalSources.planRegister(source,s->false));
        if(register)h.run(()->h.r.arrivalSources.planRegister(source,Q));return source;
    }
    private static final class Policy {
        final Set<UUID> blockedAccess=new HashSet<>(),blockedExit=new HashSet<>();boolean evidence=true;long revision=1;int limit=1;
        ServiceDemand.Ports service(BusinessEconomySuite.H h){return new ServiceDemand.Ports((r,n)->{
            if(h.r.visits.stats(r.layout().room()).served()+h.r.visits.stats(r.layout().room()).abandoned()>=limit)return Optional.empty();
            int t=r.layout().tower().equals(tower(1))?1:2;return Optional.of(new ServiceDemand.Offer(entrance(t),"Source visitor",this::access));
        },(p,n)->true,p->!blockedExit.contains(p.anchor()));}
        boolean access(UUID e,long r,long tick){return evidence&&r==revision&&!blockedAccess.contains(e);}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){var s=new ServiceVisits.Ports(P,(v,r,w,n)->true,v->true,p.service(h),2);return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,s,2),WALK,128);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("source driver "+r);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    private static ServiceDemand.Step intake(BusinessEconomySuite.H h,Policy p,int t)throws Exception{return h.run(()->h.r.serviceDemand.planIntake(room(t),Q,p.service(h),WALK,128));}
    private static void parkingAndMetro(Path dir)throws Exception{
        Path f=dir.resolve("sources"),cp=dir.resolve("cp");UUID visitor;var p=new Policy();p.limit=4;p.blockedExit.add(entrance(1));
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            ServiceVisitSuite.setup(h,1,1,1000);ServiceVisitSuite.setup(h,2,1,1000);
            var parking=setupSource(h,1,Kind.PARKING,1,0,false);setupSource(h,2,Kind.METRO,1,1000,true);
            ok(!intake(h,p,1).progressed()&&h.r.people.admittedThrough()==0,"unregistered underground entrance denied");
            h.run(()->h.r.arrivalSources.planRegister(parking,Q));
            h.reject(()->h.r.waste.planCenter(new WasteBook.Center(tower(1),parking.section(),1),Q));
            h.reject(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(new OfficeBook.Layout(new UUID(920,101),tower(1),parking.section(),node(1,0)))));
            h.reject(()->h.r.people.planCreateManaged(1,"Bypass",Depth.VISITOR,entrance(1)));
            h.reject(()->h.r.people.planCreate(id(98901),"Legacy bypass",Depth.VISITOR,entrance(1)));
            p.evidence=false;ok(!intake(h,p,1).progressed()&&!intake(h,p,2).progressed()&&h.r.people.admittedThrough()==0,"no proof no person or capacity consumed");p.evidence=true;
            h.run(()->h.r.routes.planChange(edge(1,2),1,3,false));ok(!intake(h,p,1).progressed(),"missing return route denies admission");h.run(()->h.r.routes.planChange(edge(1,2),2,3,true));
            ok(intake(h,p,1).progressed(),"parking admission");visitor=h.r.serviceDemand.pending(room(1)).orElseThrow().person();
            ok(h.r.arrivalSources.occupied(entrance(1))==1&&h.r.arrivalSources.parking(visitor).orElseThrow().equals(entrance(1)),"parking capacity same frame as real person/trip/visit");
            h.reject(()->Transition.of(false,Event.of("arrival.parking.release.v1",visitor,entrance(1))));
            h.run(()->h.r.arrivalSources.planEnabled(entrance(1),1,false,Q));
            h.run(()->h.r.routes.planChange(edge(1,2),3,3,false));
            var d=driver(h,p);rounds(h,d,70);
            ok(h.r.visits.stats(room(1)).earned()==1000&&h.r.people.require(visitor).anchor().equals(node(1,4))&&h.r.arrivalSources.occupied(entrance(1))==1,"destroyed return route holds existing parking obligation");
            h.run(()->h.r.routes.planChange(edge(1,2),4,3,true));rounds(h,d,10);
            ok(h.r.visits.stats(room(1)).earned()==1000&&h.r.people.require(visitor).anchor().equals(entrance(1)),"existing visit and return continue despite closed entrance");
            ok(h.r.arrivalSources.occupied(entrance(1))==1&&!h.r.people.retired(visitor),"unproved outside exit retains parking");
            ok(h.r.visits.stats(room(2)).earned()==1000&&h.r.serviceDemand.pending(room(2)).isEmpty(),"metro other tower progresses once within fixed window");
            ok(h.r.arrivalSources.window(entrance(2)).orElseThrow().equals(new Window(0,1)),"metro count persists after visitor retirement");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.arrivalSources.occupied(entrance(1))==1&&h.r.arrivalSources.window(entrance(2)).orElseThrow().count()==1,"snapshot retains reservation and quota");
            p.blockedExit.clear();var d=driver(h,p);rounds(h,d,10);
            ok(h.r.people.retired(visitor)&&h.r.arrivalSources.occupied(entrance(1))==0,"verified external retirement frees closed parking");
            ok(!intake(h,p,1).progressed(),"closed source not reopened by retirement");h.run(()->h.r.arrivalSources.planEnabled(entrance(1),2,true,Q));
            ok(!intake(h,p,1).progressed(),"stale revision observation denied");p.revision=3;ok(intake(h,p,1).progressed(),"fresh source revision accepted");p.revision=1;
            h.advance(1000);ok(intake(h,p,2).progressed()&&h.r.arrivalSources.window(entrance(2)).orElseThrow().equals(new Window(1,1)),"new metro window admits without historical per-passenger rows");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.arrivalSources.occupied(entrance(1))==1&&r.arrivalSources.window(entrance(2)).orElseThrow().index()==1,"checkpoint plus suffix replay");}
        pass("underground source qualification, atomic admission, closure/return, quota, two towers, checkpoint and suffix");
    }
    private static void retained()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            ServiceVisitSuite.setup(h,1,1,1000);setupSource(h,1,Kind.PARKING,1,0,true);var p=new Policy();p.blockedExit.add(entrance(1));
            intake(h,p,1);var a=h.r.serviceDemand.pending(room(1)).orElseThrow();var x=h.r.people.require(a.person());h.run(()->h.r.people.planPromote(x.id(),x.revision()));
            var d=driver(h,p);rounds(h,d,60);
            ok(h.r.people.require(x.id()).anchor().equals(entrance(1))&&h.r.arrivalSources.occupied(entrance(1))==1&&h.r.serviceDemand.activeCount()==1,"promotion still returns and awaits exit proof");
            p.blockedExit.clear();rounds(h,d,4);ok(h.r.people.require(x.id()).depth()==Depth.PERSISTENT&&h.r.serviceDemand.activeCount()==0&&h.r.arrivalSources.occupied(entrance(1))==0,"verified retained exit releases parking without retirement");
        }
        pass("promotion preserves person, verified exit releases parking");
    }
    private static void hotelCompetition(Kind kind)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            HotelSuite.setup(h);setupSource(h,1,kind,1,kind==Kind.METRO?1000:0,true);
            var room=new UUID(920,4);var suite=new UUID(920,5);var allowExit=new boolean[]{false};var proof=new boolean[]{false};
            var hp=new HotelBook.DemandPorts((r,t)->r.stayGeneration()==0?Optional.of(new HotelBook.Offer(entrance(1),"Hotel visitor",r.layout().room().equals(suite)?new HotelVip.Terms("fixture",100,100):null,(e,rev,n)->proof[0])):Optional.empty(),(p,n)->true,p->allowExit[0],v->Optional.of(Set.of()));
            var ports=new HotelBook.Ports(P,(r,n)->true,(r,n)->true,(r,p)->true,(r,t)->true,r->Optional.of(new UUID(920,3)),r->false,r->false);
            ok(!h.run(()->h.r.hotels.planIntake(room,Q,hp,WALK,128)).progressed(),"hotel missing source proof denied");proof[0]=true;
            ok(h.run(()->h.r.hotels.planIntake(room,Q,hp,WALK,128)).progressed(),"first hotel guest admitted");var person=h.r.hotels.externalGuest(room).orElseThrow().person();
            ok(!h.run(()->h.r.hotels.planIntake(suite,Q,hp,WALK,128)).progressed(),"shared capacity denies second hotel room");
            var d=h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(a,b)->true,null,0,ports,2,null,null,new SimulationDriver.HotelDemandPorts(hp,2)),WALK,128);
            rounds(h,d,60);ok(h.r.hotels.externalCount()==1&&h.r.people.admittedThrough()==1&&h.r.people.require(person).anchor().equals(entrance(1)),"blocked outside exit and independent capacity gate");
            allowExit[0]=true;rounds(h,d,70);
            if(kind==Kind.METRO){ok(h.r.hotels.externalCount()==0&&h.r.people.admittedThrough()==1,"metro window remains consumed after retirement");pump(d,1000);rounds(h,d,70);}
            ok(h.r.hotels.externalCount()==0&&h.r.people.admittedThrough()==2&&h.r.people.retired(person)&&h.r.hotels.positiveVip(tower(1)),"second suite guest can complete VIP only after new available capacity");
            ok(h.r.cash.source(new CashTypes.SourceKey(new UUID(920,1),1)).orElseThrow().earned()==4000,"both actual stays paid exactly once");
            if(kind==Kind.PARKING)ok(h.r.arrivalSources.occupied(entrance(1))==0,"parking entirely released");
            else ok(h.r.arrivalSources.window(entrance(1)).orElseThrow().equals(new Window(1,1)),"metro latest window bounded");
        }
        pass("hotel shared capacity and completed VIP, kind="+kind);
    }
    private static void applicant()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            ServiceVisitSuite.setup(h,1,1,1000);setupSource(h,1,Kind.METRO,1,1000,true);
            var section=h.section(1,10,BuildPlanRegistry.Kind.ROOM);var actor=new com.simblocktower.foundation.tower.TowerRegistry.Actor(id(101),false);
            var order=new com.simblocktower.foundation.construction.CrewOrders.Order(section.id(),tower(1),actor.player(),h.r.towers.membership(actor.player()).orElseThrow().generation(),id(98899),1000,1,node(1,4));
            h.run(()->h.r.crewOrders.planPurchase(actor,order,section,(a,b)->true));
            var noProof=h.run(()->h.r.applicantArrivals.planDemand(tower(1),node(1,4),section.id(),()->Optional.of(new ApplicantArrivals.Offer(entrance(1),"Applicant")),WALK,128));
            ok(!noProof.progressed()&&h.r.people.admittedThrough()==0,"applicant requires metro proof");
            var proof=h.run(()->h.r.applicantArrivals.planDemand(tower(1),node(1,4),section.id(),()->Optional.of(new ApplicantArrivals.Offer(entrance(1),"Applicant",(e,r,t)->true)),WALK,128));
            ok(proof.progressed()&&h.r.arrivalSources.window(entrance(1)).orElseThrow().count()==1,"metro uses ordinary applicant owner");
            var p=h.r.applicantArrivals.pending(node(1,4)).orElseThrow();
            var d=driver(h,new Policy());rounds(h,d,10);
            ok(h.r.people.require(p.person()).anchor().equals(node(1,4)),"actual route to reception");
            ok(!intake(h,new Policy(),1).progressed(),"applicant and service share metro quota");
            h.advance(1000);ok(intake(h,new Policy(),1).progressed(),"service may use next metro window");
        }
        pass("metro applicant admission uses existing vacancy and route");
    }
    private static void migration(Path dir)throws Exception{
        var f=dir.resolve("legacy");Files.copy(Path.of("VERIFIERING/compatibility/i16a-active-pedestrian-checkpoint.bin"),f);
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            var a=h.r.serviceDemand.pending(room(1)).orElseThrow();ok(h.r.arrivalSources.source(a.entrance()).isEmpty()&&h.r.arrivalSources.parking(a.person()).isEmpty(),"legacy pedestrian not recast as parking or metro");
            var p=new Policy();rounds(h,driver(h,p),60);
            ok(h.r.people.retired(a.person())&&h.r.visits.stats(room(1)).earned()==1000&&h.r.waste.balance(tower(1)).generated()==5,"existing visit and waste generation continue on actual predecessor checkpoint");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){ok(r.waste.balance(tower(1)).generated()==5&&r.serviceDemand.activeCount()==0,"predecessor plus new suffix replays");}
        pass("actual I0.16a pedestrian/waste checkpoint, unchanged ordinary visitor semantics");
    }
    private static void ack(boolean durable,boolean departure)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Policy();UUID visitor=PersonRegistry.managedId(1);
        try(var h=new BusinessEconomySuite.H(disk)){
            ServiceVisitSuite.setup(h,1,1,1000);setupSource(h,1,Kind.PARKING,1,0,true);
            if(departure){p.blockedExit.add(entrance(1));intake(h,p,1);rounds(h,driver(h,p),50);p.blockedExit.clear();ok(h.r.people.require(visitor).anchor().equals(entrance(1)),"prepared parking departure");}
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->departure?h.r.serviceDemand.planDeparture(room(1),p.service(h),WALK,128):h.r.serviceDemand.planIntake(room(1),Q,p.service(h),WALK,128)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"parking ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            boolean active=departure?!durable:durable;ok(h.r.people.person(visitor).isPresent()==active&&h.r.serviceDemand.pending(room(1)).isPresent()==active&&h.r.arrivalSources.occupied(entrance(1))==(active?1:0),"source and person/owner all or none");
            if(departure){h.run(()->h.r.serviceDemand.planDeparture(room(1),p.service(h),WALK,128));ok(h.r.people.retired(visitor)&&h.r.arrivalSources.occupied(entrance(1))==0&&h.r.visits.stats(room(1)).earned()==1000,"idempotent exit");}
            else{intake(h,p,1);ok(h.r.people.admittedThrough()==1&&h.r.arrivalSources.occupied(entrance(1))==1,"idempotent admission");}
        }
        pass("lost ACK durable="+durable+" departure="+departure);
    }
    private static void metroAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Policy();
        try(var h=new BusinessEconomySuite.H(disk)){
            ServiceVisitSuite.setup(h,1,1,1000);setupSource(h,1,Kind.METRO,1,1000,true);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->h.r.serviceDemand.planIntake(room(1),Q,p.service(h),WALK,128)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"metro admission ACK unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.people.admittedThrough()==(durable?1:0)&&h.r.arrivalSources.window(entrance(1)).isPresent()==durable,"quota and identity same durability");
            intake(h,p,1);ok(h.r.people.admittedThrough()==1&&h.r.arrivalSources.window(entrance(1)).orElseThrow().equals(new Window(0,1)),"retry consumes quota exactly once");
        }
        pass("metro lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-arrival-source-");try{parkingAndMetro(dir);retained();hotelCompetition(Kind.PARKING);hotelCompetition(Kind.METRO);applicant();migration(dir);for(boolean departure:new boolean[]{false,true})for(boolean durable:new boolean[]{false,true})ack(durable,departure);for(boolean durable:new boolean[]{false,true})metroAck(durable);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("ARRIVAL_SOURCE_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
