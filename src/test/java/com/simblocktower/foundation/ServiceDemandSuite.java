package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Real core producers and return/retirement composition; body and financial observations are explicit fixtures. */
public final class ServiceDemandSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID room(int t){return new UUID(906,t);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID entrance(int t){return id(97200+t);}
    private static UUID edge(int t,int i){return id(97300+t*10+i);}
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node n){return true;}};
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_SERVICE_DEMAND "+why);}
    private static void setup(BusinessEconomySuite.H h,int t,boolean inbound,boolean outbound)throws Exception{
        ServiceVisitSuite.setup(h,t,1,1000);
        h.run(()->h.r.routes.planNode(new Node(entrance(t),tower(t),new CellKey("world",t*32,64,2),NodeKind.ENTRANCE)));
        h.run(()->h.r.routes.planEdge(new Edge(edge(t,1),entrance(t),node(t,5),Mode.WALK,3,1,inbound)));
        h.run(()->h.r.routes.planEdge(new Edge(edge(t,2),node(t,4),entrance(t),Mode.WALK,3,1,outbound)));
    }
    private static final class Policy {
        final Set<UUID> blockedReturns=new HashSet<>(),blockedDeparture=new HashSet<>(),blockedPurchaseRooms=new HashSet<>();boolean admit=true;int calls,limit=1;UUID override;
        ServiceDemand.Ports ports(BusinessEconomySuite.H h){return new ServiceDemand.Ports((r,now)->{
            calls++;if(!admit||h.r.visits.stats(r.layout().room()).served()+h.r.visits.stats(r.layout().room()).abandoned()>=limit)return Optional.empty();
            int t=r.layout().tower().equals(tower(1))?1:2;return Optional.of(new ServiceDemand.Offer(override==null?entrance(t):override,"External "+calls));
        },(p,n)->!blockedReturns.contains(n.id()),p->!blockedDeparture.contains(p.anchor()));}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){var s=new ServiceVisits.Ports(P,(v,r,w,n)->true,v->!p.blockedPurchaseRooms.contains(v.room()),p.ports(h),2);return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,s,2),WALK,128);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    private static void isolationAndRetention(Path dir)throws Exception{
        var file=dir.resolve("external");var cp=dir.resolve("external-cp");var policy=new Policy();policy.limit=3;policy.blockedDeparture.add(entrance(1));UUID blocked;int base;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,1,true,true);setup(h,2,true,true);base=h.r.people.size();var d=driver(h,policy);rounds(h,d,100);
            blocked=h.r.serviceDemand.pending(room(1)).orElseThrow().person();var p=h.r.people.require(blocked);
            ok(h.r.visits.stats(room(1)).equals(new ServiceVisits.Stats(1,0,1000))&&p.anchor().equals(entrance(1))&&h.r.trips.trip(blocked).isEmpty(),"service exit and outside return complete, closure withheld");
            ok(h.r.visits.stats(room(2)).equals(new ServiceVisits.Stats(3,0,3000))&&h.r.serviceDemand.pending(room(2)).isEmpty(),"other tower progresses and retires all three visitors");
            ok(h.r.people.size()==base+1&&h.r.visits.retainedActivityOwners()==1&&h.r.people.admittedThrough()==4,"no flood and no terminal activity accumulation");
            ok(h.r.cash.source(new CashTypes.SourceKey(room(2),1)).orElseThrow().local()==3000,"exact income using existing cash owner");
            h.reject(()->h.r.population.planRetireVisitor(blocked,p.revision(),v->true));
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.serviceDemand.pending(room(1)).orElseThrow().person().equals(blocked)&&h.r.people.require(blocked).anchor().equals(entrance(1)),"pending departure survives checkpoint");
            var p=h.r.people.require(blocked);var b=h.run(()->h.r.people.planReserveBody(blocked,p.revision(),id(97990),BODY));h.run(()->h.r.people.planConfirmBody(blocked,b.body().generation(),b.body().entity(),BODY));
            policy.blockedDeparture.clear();var d=driver(h,policy);rounds(h,d,5);ok(h.r.people.person(blocked).isPresent(),"visible body blocks retirement even with closure policy true");
            h.run(()->h.r.people.planUnbind(blocked,b.body().generation(),BODY));rounds(h,d,100);
            ok(h.r.people.retired(blocked)&&h.r.people.size()==base&&h.r.serviceDemand.activeCount()==0&&h.r.visits.retainedActivityOwners()==0,"retire person, activity and obligation together");
            ok(h.r.visits.stats(room(1)).equals(new ServiceVisits.Stats(3,0,3000))&&h.r.people.admittedThrough()==6,"first tower catches up with new unique identities");
        }
        pass("two towers, outside return, blocked body/departure, checkpoint, exact earnings and bounded retention");
    }
    private static void deniedAndClosed()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,false,false);var p=new Policy();p.override=node(1,0);var d=driver(h,p);rounds(h,d,4);ok(h.r.people.admittedThrough()==0,"interior entrance denied");p.override=null;rounds(h,d,4);ok(h.r.people.admittedThrough()==0,"missing ingress no orphan");
            h.run(()->h.r.routes.planChange(edge(1,1),1,3,true));rounds(h,d,4);ok(h.r.people.admittedThrough()==0,"known missing egress prevents admission");
            h.run(()->h.r.routes.planChange(edge(1,2),1,3,true));p.blockedReturns.add(entrance(1));rounds(h,d,1);var a=h.r.serviceDemand.pending(room(1)).orElseThrow();h.run(()->h.r.routes.planChange(edge(1,2),2,3,false));
            var r=h.r.services.room(room(1)).orElseThrow();h.run(()->h.r.services.planDisable(room(1),r.revision(),new Actor(id(101),false)));rounds(h,d,20);
            ok(h.r.visits.stats(room(1)).equals(new ServiceVisits.Stats(0,1,0))&&h.r.visits.activeCount()==0,"disabled room abandons, no invented revenue");
            ok(h.r.people.require(a.person()).anchor().equals(node(1,4))&&h.r.serviceDemand.activeCount()==1,"closed room still retains departure mandate");
            p.blockedReturns.clear();rounds(h,d,5);ok(h.r.serviceDemand.activeCount()==1&&h.r.trips.trip(a.person()).isEmpty(),"no teleport on missing exit route");
            h.run(()->h.r.routes.planChange(edge(1,2),3,3,true));rounds(h,d,10);ok(h.r.people.retired(a.person())&&h.r.serviceDemand.activeCount()==0&&h.r.people.admittedThrough()==1,"closed room departure runs independently of active room index");
        }
        pass("admission and route denial, room disable, no purchase, restored exit and retirement");
    }
    private static void unresolvedPurchase()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,true,true);setup(h,2,true,true);var p=new Policy();p.blockedPurchaseRooms.add(room(1));p.limit=2;
            var d=driver(h,p);rounds(h,d,6);var a=h.r.serviceDemand.pending(room(1)).orElseThrow();var r=h.r.services.room(room(1)).orElseThrow();
            h.run(()->h.r.services.planDisable(room(1),r.revision(),new Actor(id(101),false)));rounds(h,d,70);
            ok(h.r.visits.interrupted(a.visit())&&h.r.serviceDemand.pending(room(1)).isPresent()&&h.r.people.person(a.person()).isPresent(),"unknown purchase retains activity and identity");
            ok(h.r.visits.stats(room(1)).earned()==0&&h.r.visits.stats(room(2)).earned()==2000&&h.r.serviceDemand.pending(room(2)).isEmpty(),"other tower progresses without fake purchase");
            p.blockedPurchaseRooms.clear();rounds(h,d,20);
            ok(h.r.people.retired(a.person())&&h.r.serviceDemand.activeCount()==0&&h.r.visits.stats(room(1)).equals(new ServiceVisits.Stats(0,1,0)),"resolved no-purchase permits real exit and retirement");
        }
        pass("uncertain purchase retains visitor while another tower continues; explicit resolution");
    }
    private static void scale()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,true,true);setup(h,2,true,true);var p=new Policy();p.limit=64;int baseline=h.r.people.size(),peak=baseline;var d=driver(h,p);
            for(int i=0;i<3000&&(h.r.people.admittedThrough()<128||h.r.serviceDemand.activeCount()>0);i++){pump(d,h.now()+1);peak=Math.max(peak,h.r.people.size());}
            ok(h.r.people.admittedThrough()==128&&h.r.visits.admittedThrough()==128,"128 unique generated identities and visits");
            ok(peak<=baseline+2&&h.r.people.size()==baseline&&h.r.visits.retainedActivityOwners()==0&&h.r.serviceDemand.activeCount()==0,"active external state bounded by two rooms");
            ok(h.r.visits.stats(room(1)).earned()==64000&&h.r.visits.stats(room(2)).earned()==64000,"128 completed service results, exact aggregate");
        }
        pass("128 sequential externally generated visits, bounded detailed visitor state, exact aggregate");
    }
    private static void promotion()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,1,true,true);var p=new Policy();var d=driver(h,p);rounds(h,d,1);var a=h.r.serviceDemand.pending(room(1)).orElseThrow();var x=h.r.people.require(a.person());h.run(()->h.r.people.planPromote(x.id(),x.revision()));rounds(h,d,50);
            ok(h.r.people.require(a.person()).depth()==Depth.PERSISTENT&&h.r.serviceDemand.activeCount()==0&&h.r.visits.activeCount()==0,"promotion retains same identity after service");
        }
        pass("promotion during external visit never retires persistent person");
    }
    private static void lostAck(boolean durable,boolean departure)throws Exception{
        var disk=new FoundationSuite.Disk();var policy=new Policy();UUID person=PersonRegistry.managedId(1);
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,1,true,true);if(departure){policy.blockedDeparture.add(entrance(1));var d=driver(h,policy);rounds(h,d,50);ok(h.r.people.require(person).anchor().equals(entrance(1))&&h.r.visits.activeCount()==0,"prepared retirement");policy.blockedDeparture.clear();}
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var ticket=h.lane.submit(()->departure?h.r.serviceDemand.planDeparture(room(1),policy.ports(h),WALK,128):h.r.serviceDemand.planIntake(room(1),Q,policy.ports(h),WALK,128)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"external frame unknown");
        }
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            if(departure){ok(h.r.people.retired(person)==durable&&h.r.serviceDemand.pending(room(1)).isPresent()!=durable&&h.r.visits.retainedActivityOwners()==(durable?0:1),"retirement all or none");h.run(()->h.r.serviceDemand.planDeparture(room(1),policy.ports(h),WALK,128));ok(h.r.people.retired(person)&&h.r.visits.stats(room(1)).earned()==1000,"retirement retry no duplicate fee");}
            else{ok(h.r.people.person(person).isPresent()==durable&&h.r.trips.trip(person).isPresent()==durable&&h.r.visits.visit(1).isPresent()==durable&&h.r.serviceDemand.pending(room(1)).isPresent()==durable,"all four admission records or none");h.run(()->h.r.serviceDemand.planIntake(room(1),Q,policy.ports(h),WALK,128));ok(h.r.people.admittedThrough()==1&&h.r.visits.admittedThrough()==1,"retry same serials");}
        }
        pass("lost ACK durable="+durable+" departure="+departure);
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-external-demand-");try{isolationAndRetention(dir);deniedAndClosed();unresolvedPurchase();scale();promotion();for(boolean departure:new boolean[]{false,true})for(boolean durable:new boolean[]{false,true})lostAck(durable,departure);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("SERVICE_DEMAND_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
