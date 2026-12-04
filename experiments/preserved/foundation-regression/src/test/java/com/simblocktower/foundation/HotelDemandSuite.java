package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.HotelBook.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry;
import java.nio.file.*;
import java.util.*;

public final class HotelDemandSuite {
    private static int checks,groups;
    private static final UUID ROOM=new UUID(920,4),ROOM2=new UUID(920,5),OP=new UUID(920,1),CLEANER=new UUID(920,3);
    private static final TowerId T=new TowerId(new UUID(905,1));
    private static final UUID ENTRY=new UUID(905,99901),IN=new UUID(905,99902),OUT=new UUID(905,99903);
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static UUID node(int n){return new UUID(905,10100+n);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_HOTEL_DEMAND "+why);}
    private static Room room(BusinessEconomySuite.H h,UUID id){return h.r.hotels.room(id).orElseThrow();}
    private static long earned(BusinessEconomySuite.H h){return h.r.cash.source(new CashTypes.SourceKey(OP,1)).map(CashTypes.Source::earned).orElse(0L);}
    static void entry(BusinessEconomySuite.H h,boolean inbound,boolean outbound)throws Exception{
        h.run(()->h.r.routes.planNode(new Node(ENTRY,T,new CellKey("world",32,64,2),NodeKind.ENTRANCE)));
        h.run(()->h.r.routes.planEdge(new Edge(IN,ENTRY,node(5),Mode.WALK,3,1,inbound)));
        h.run(()->h.r.routes.planEdge(new Edge(OUT,node(4),ENTRY,Mode.WALK,3,1,outbound)));
    }
    private static void setup(BusinessEconomySuite.H h,boolean inbound,boolean outbound)throws Exception{HotelSuite.setup(h);entry(h,inbound,outbound);}
    private static final class Policy {
        final Set<UUID> blockedDeparture=new HashSet<>(),unpaid=new HashSet<>();
        int limit=1;boolean allowReturn=true;UUID entry=ENTRY;
        DemandPorts demand(){return new DemandPorts((r,n)->r.stayGeneration()<limit?Optional.of(new Offer(entry,"Hotel visitor")):Optional.empty(),(p,n)->allowReturn,p->!blockedDeparture.contains(p.id()));}
        Ports hotel(){return new Ports(P,(r,n)->true,(r,n)->true,(r,p)->true,(r,t)->true,r->Optional.of(CLEANER),r->unpaid.contains(r.layout().room()),r->false);}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(a,b)->true,null,0,p.hotel(),1,null,null,new SimulationDriver.HotelDemandPorts(p.demand(),1)),WALK,128);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("hotel demand driver "+r);Thread.yield();}}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    private static void lifecycle(Path dir)throws Exception{
        Path file=dir.resolve("hotel-external"),cp=dir.resolve("hotel-external-cp");var policy=new Policy();policy.limit=3;UUID blocked;int base;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h,true,true);base=h.r.people.size();var d=driver(h,policy);pump(d,0);
            blocked=h.r.hotels.externalGuest(ROOM).orElseThrow().person();policy.blockedDeparture.add(blocked);
            rounds(h,d,160);
            var p=h.r.people.require(blocked);
            ok(p.anchor().equals(ENTRY)&&h.r.trips.trip(blocked).isEmpty(),"actual entrance return before retirement");
            ok(room(h,ROOM).phase()==Phase.CLEAN&&room(h,ROOM).stayGeneration()==1&&room(h,ROOM2).stayGeneration()==3,"blocked external departure never floods room; other room completes three stays");
            ok(h.r.hotels.externalCount()==1&&h.r.people.size()==base+1&&earned(h)==8000,"exact four paid stays and one retained visitor");
            h.reject(()->h.r.population.planRetireVisitor(blocked,p.revision(),v->true));
            h.reject(()->h.r.hotels.planReserve(ROOM2,room(h,ROOM2).revision(),blocked,Q));
            h.reject(()->h.r.trips.planStart(blocked,p.revision(),node(3),WALK,128));
            ok(d.hotelDemandMetrics().progressed()>=10,"driver owns intake/return/retirement");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.hotels.externalGuest(ROOM).orElseThrow().person().equals(blocked)&&h.r.hotels.cleanCount()==2,"pending departure restored and clean index rebuilt");
            policy.blockedDeparture.clear();var d=driver(h,policy);rounds(h,d,100);
            ok(h.r.hotels.externalCount()==0&&h.r.people.size()==base&&h.r.people.admittedThrough()==6&&earned(h)==12000,"exact six paid stays; all unique managed identities retired");
        }
        pass("six self-initiated stays, same hotel/cash owner, bounded admission, blocked departure, checkpoint and guarded competing activity");
    }
    private static void routeAndAbandon()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h,true,false);var p=new Policy();int base=h.r.people.size();var d=driver(h,p);rounds(h,d,5);
            ok(h.r.hotels.externalCount()==0&&h.r.people.size()==base&&h.r.people.admittedThrough()==0,"no return route no admission");
            h.run(()->h.r.routes.planChange(OUT,1,3,true));p.entry=node(0);rounds(h,d,3);
            ok(h.r.hotels.externalCount()==0,"non-entrance offer denied");p.entry=ENTRY;p.unpaid.add(ROOM);p.allowReturn=false;
            rounds(h,d,40);var a=h.r.hotels.externalGuest(ROOM).orElseThrow();
            ok(room(h,ROOM).phase()==Phase.CLEAN&&h.r.people.require(a.person()).anchor().equals(node(4))&&earned(h)==2000,"unpaid abandoned reservation no fee; normal stay paid; return held");
            h.run(()->h.r.routes.planChange(OUT,2,3,false));p.allowReturn=true;rounds(h,d,10);
            ok(h.r.hotels.externalCount()==2&&h.r.people.size()==base+2,"destroyed exit keeps both identities");
            h.run(()->h.r.routes.planChange(OUT,3,3,true));rounds(h,d,20);
            ok(h.r.hotels.externalCount()==0&&h.r.people.size()==base&&earned(h)==2000,"restored exit releases both without second fee");
        }
        pass("invalid entrance, missing inbound/return route, unpaid cancellation, destroyed return path and safe recovery");
    }
    private static void ack(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Policy();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h,true,true);disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var t=h.lane.submit(()->h.r.hotels.planIntake(ROOM,Q,p.demand(),WALK,128)).orElseThrow();h.waitFor(t);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"admission ACK unknown");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.hotels.externalGuest(ROOM).isPresent()==durable&&h.r.people.admittedThrough()==(durable?1:0)&&room(h,ROOM).phase()==(durable?Phase.RESERVED:Phase.CLEAN),"person, trip, stay and external obligation atomic");
            var d=driver(h,p);rounds(h,d,90);
            ok(h.r.people.admittedThrough()==2&&h.r.hotels.externalCount()==0&&earned(h)==4000,"no duplicate guest or fee on retry");
        }
        pass("external intake lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-hotel-demand-");try{lifecycle(dir);routeAndAbandon();ack(false);ack(true);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("HOTEL_DEMAND_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
