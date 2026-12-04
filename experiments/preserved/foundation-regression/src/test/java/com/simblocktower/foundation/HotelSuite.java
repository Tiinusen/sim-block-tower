package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.SourceKey;
import com.simblocktower.foundation.business.HotelBook.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

public final class HotelSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static final TowerId T=new TowerId(id(1));
    private static final UUID OP=new UUID(920,1),MANAGER=new UUID(920,2),CLEANER=new UUID(920,3),ROOM=new UUID(920,4),ROOM2=new UUID(920,5);
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final CleaningAccess ACCESS=(r,p)->true;
    private static UUID node(int n){return id(10100+n);}
    private static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_HOTEL "+s);}
    private static Room room(BusinessEconomySuite.H h,UUID room){return h.r.hotels.room(room).orElseThrow();}
    private static UUID guest(long n){return com.simblocktower.foundation.person.PersonRegistry.managedId(n);}
    static void setup(BusinessEconomySuite.H h)throws Exception{
        h.setup(1,4,64);var op=h.section(1,3,BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(op));h.finish(op);
        var manager=h.run(()->h.r.people.planCreate(MANAGER,"Hotel manager",Depth.PERSISTENT,node(6)));
        h.run(()->h.r.people.planEmployment(MANAGER,manager.revision(),new Job(Employment.TOWER,T,"SERVICE_MANAGER")));
        var layout=new ServiceBook.Layout(OP,T,op.id(),node(6),node(5),node(4),List.of(node(7)));
        var profile=new ServiceBook.Profile(ServiceBook.Kind.HOTEL_OPERATOR,0,0,1,2,10,100,0,"fixture");
        var r=h.run(()->h.r.services.planRegister(layout,profile,Q));h.run(()->h.r.services.planActivate(OP,r.revision(),new Actor(id(101),false),MANAGER,(a,b,c)->true,Q,P));
        var cleaner=h.run(()->h.r.people.planCreate(CLEANER,"Cleaner",Depth.PERSISTENT,node(1)));h.run(()->h.r.people.planEmployment(CLEANER,cleaner.revision(),new Job(Employment.TOWER,T,"HOUSEKEEPER")));
        for(int i=0;i<2;i++){var section=h.section(1,4+i,BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(section));h.finish(section);
            var l=new Layout(i==0?ROOM:ROOM2,T,section.id(),node(7+i),node(4),OP);var p=new Profile(i==0?Kind.SINGLE:Kind.SUITE,20,8,100,2000,"fixture");
            h.reject(()->h.r.hotels.planRegister(l,p,s->false));h.run(()->h.r.hotels.planRegister(l,p,Q));
            h.reject(()->h.r.offices.planRegister(new OfficeBook.Layout(new UUID(921,l.room().getLeastSignificantBits()),T,section.id(),l.anchor()),Q));
        }
    }
    private static Room checkIn(BusinessEconomySuite.H h,UUID room,long person)throws Exception{
        h.run(()->h.r.people.planCreateManaged(person,"Hotel guest",Depth.VISITOR,node(0)));var r=room(h,room);
        var reserved=h.run(()->h.r.hotels.planReserve(room,r.revision(),guest(person),Q));
        h.reject(()->h.r.hotels.planCheckIn(room,reserved.revision(),Q,P));
        h.arrive(h.run(()->h.r.hotels.planGuestTrip(room,reserved.revision(),WALK,64)));
        return h.run(()->h.r.hotels.planCheckIn(room,reserved.revision(),Q,P));
    }
    private static Room checkout(BusinessEconomySuite.H h,Room occupied)throws Exception{
        UUID room=occupied.layout().room();h.advance(occupied.due());
        var dirty=h.run(()->h.r.hotels.planCheckout(room,occupied.revision(),Q,P,(r,n)->true));
        h.reject(()->h.r.hotels.planCheckout(room,occupied.revision(),Q,P,(r,n)->true));
        h.reject(()->h.r.hotels.planAssignCleaner(room,dirty.revision(),CLEANER,Q,ACCESS));
        h.arrive(h.run(()->h.r.hotels.planGuestTrip(room,dirty.revision(),WALK,64)));
        var departed=h.run(()->h.r.hotels.planGuestDeparted(room,dirty.revision(),P));
        var p=h.r.people.require(dirty.guest());h.run(()->h.r.population.planRetireVisitor(p.id(),p.revision(),v->true));return departed;
    }
    private static void flow(Path dir)throws Exception{
        Path file=dir.resolve("hotel"),cp=dir.resolve("hotel-cp");
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);var a=checkIn(h,ROOM,1);h.reject(()->h.r.hotels.planReserve(ROOM,a.revision(),guest(1),Q));
            h.reject(()->h.r.hotels.planCheckout(ROOM,a.revision(),Q,P,(r,n)->true));
            var guest=h.r.people.require(guest(1));h.reject(()->h.r.population.planRetireVisitor(guest.id(),guest.revision(),p->true));
            var dirty=checkout(h,a);ok(dirty.phase()==Phase.DIRTY&&h.balance(1)==0&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().local()==2000,"checkout earns locally but not spendable; dirty stays dirty");
            var b=checkIn(h,ROOM2,2);var dirty2=checkout(h,b);ok(h.r.cash.source(new SourceKey(OP,1)).orElseThrow().local()==4000,"shared hotel operator receivable");
            h.reject(()->h.r.hotels.planReserve(ROOM,dirty.revision(),guest(1),Q));
            h.reject(()->h.r.hotels.planAssignCleaner(ROOM,dirty.revision(),CLEANER,Q,(r,p)->false));
            var assigned=h.run(()->h.r.hotels.planAssignCleaner(ROOM,dirty.revision(),CLEANER,Q,ACCESS));
            h.reject(()->h.r.hotels.planAssignCleaner(ROOM2,dirty2.revision(),CLEANER,Q,ACCESS));
            h.reject(()->h.r.hotels.planStartCleaning(ROOM,assigned.revision(),Q,P,ACCESS));
            h.reject(()->h.r.hotels.planCleaningTrip(ROOM,assigned.revision(),WALK,64,(r,t)->false));
            h.arrive(h.run(()->h.r.hotels.planCleaningTrip(ROOM,assigned.revision(),WALK,64,(r,t)->true)));
            var cleaning=h.run(()->h.r.hotels.planStartCleaning(ROOM,assigned.revision(),Q,P,ACCESS));
            h.reject(()->h.r.hotels.planFinishCleaning(ROOM,cleaning.revision(),Q,P,ACCESS,(r,n)->true));
            ok(room(h,ROOM).phase()==Phase.CLEANING,"incomplete cleaning durable");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.hotels.room(ROOM).orElseThrow().phase()==Phase.CLEANING,"reopen cleaning");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var cleaning=room(h,ROOM);h.advance(cleaning.due());
            h.reject(()->h.r.hotels.planFinishCleaning(ROOM,cleaning.revision(),Q,P,(r,p)->false,(r,n)->true));
            var clean=h.run(()->h.r.hotels.planFinishCleaning(ROOM,cleaning.revision(),Q,P,ACCESS,(r,n)->true));
            ok(clean.phase()==Phase.CLEAN&&!h.r.hotels.obligated(CLEANER),"only verified cleaning makes available");
            var other=room(h,ROOM2);h.advance(other.dirtySince()+other.profile().infestationTicks()-1);
            h.reject(()->h.r.hotels.planInfestation(ROOM2,other.revision()));h.advance(other.dirtySince()+other.profile().infestationTicks());
            var infested=h.run(()->h.r.hotels.planInfestation(ROOM2,other.revision()));ok(infested.phase()==Phase.INFESTED,"neglect blocks re-rental");
            h.reject(()->h.r.hotels.planAssignCleaner(ROOM2,infested.revision(),CLEANER,Q,ACCESS));
            var stay=checkIn(h,ROOM,3);ok(stay.stayGeneration()==2,"new stay distinct generation");
            var source=h.r.cash.source(new SourceKey(OP,1)).orElseThrow();var assigned=h.run(()->h.r.cash.planAssignLot(source.key(),source.revision(),P));
            var carried=h.run(()->h.r.cash.planConfirmPickup(assigned.serial(),assigned.revision(),P,w->true));var queued=h.queue(carried);var service=h.start(queued);h.tick(70);h.deposit(service);
            ok(h.balance(1)==4000,"hotel earnings same manager cash chain");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.hotels.room(ROOM).orElseThrow().phase()==Phase.OCCUPIED&&r.hotels.room(ROOM2).orElseThrow().phase()==Phase.INFESTED,"checkpoint suffix");}
        pass("hotel clean/reserved/occupied/dirty/assigned/cleaning/infested, same person/route/cash, actual journal and checkpoint");
    }
    private static void lostAck(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();Room occupied;
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h);occupied=checkIn(h,ROOM,1);h.advance(occupied.due());disk.ambiguous=ambiguous;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.hotels.planCheckout(ROOM,occupied.revision(),Q,P,(r,n)->true)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"hotel lost ACK no success");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            var r=room(h,ROOM);ok(r.phase()==(ambiguous?Phase.DIRTY:Phase.OCCUPIED),"checkout or neither");
            ok(h.r.cash.source(new SourceKey(OP,1)).isPresent()==ambiguous,"checkout and cash share frame");
            if(!ambiguous)h.run(()->h.r.hotels.planCheckout(ROOM,r.revision(),Q,P,(x,n)->true));
            h.reject(()->h.r.hotels.planCheckout(ROOM,occupied.revision(),Q,P,(x,n)->true));ok(h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==2000,"no double income");
        }
        pass("checkout/cash lost ACK, durable="+ambiguous);
    }
    private static void predecessor(Path dir)throws Exception{
        Path copy=dir.resolve("i05b-original");Files.copy(Path.of("VERIFIERING/compatibility/i05b-checkpoint.bin"),copy);
        var tower=new TowerId(new UUID(93,1));
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            ok(h.r.towers.activeTowers().size()==1&&h.r.treasury.account(tower).orElseThrow().contents().value()==101000,"actual I05b world and denominations retained");
            ok(h.r.visits.activeCount()==0&&h.r.visits.admittedThrough()==0&&h.r.hotels.room(ROOM).isEmpty(),"new modules empty");
            setup(h);var a=checkIn(h,ROOM,1);checkout(h,a);
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.treasury.account(tower).orElseThrow().contents().value()==101000&&r.hotels.room(ROOM).orElseThrow().phase()==Phase.DIRTY&&r.cash.source(new SourceKey(OP,1)).orElseThrow().local()==2000,"legacy checkpoint new hotel suffix");}
        pass("actual unchanged I0.5b checkpoint, old treasury and new hotel suffix");
    }
    private static final class Policy {
        final Set<UUID> blockedStay=new HashSet<>(),unpaidAbandon=new HashSet<>(),blockedCleaning=new HashSet<>();
        final Map<UUID,Long> stayTick=new HashMap<>(),cleanTick=new HashMap<>();
        boolean allowRoute=true,allowRelease=false,allowCleaner=true;
        HotelBook.Ports ports(){return new HotelBook.Ports(P,(r,n)->{if(blockedStay.contains(r.layout().room()))return false;stayTick.put(r.layout().room(),n);return true;},(r,n)->{if(blockedCleaning.contains(r.layout().room()))return false;cleanTick.put(r.layout().room(),n);return true;},ACCESS,(r,t)->allowRoute,r->allowCleaner?Optional.of(CLEANER):Optional.empty(),r->unpaidAbandon.contains(r.layout().room()),r->allowRelease);}
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(a,b)->true,null,0,p.ports(),1),WALK,128);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("hotel driver "+r);Thread.yield();}}
    private static Room reserve(BusinessEconomySuite.H h,UUID room,long serial)throws Exception{
        h.run(()->h.r.people.planCreateManaged(serial,"Auto hotel guest",Depth.VISITOR,node(0)));var r=room(h,room);return h.run(()->h.r.hotels.planReserve(room,r.revision(),guest(serial),Q));
    }
    private static void autonomousFlow(Path dir)throws Exception{
        var file=dir.resolve("hotel-auto");var cp=dir.resolve("hotel-auto-cp");var policy=new Policy();policy.blockedStay.add(ROOM2);
        long due;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);reserve(h,ROOM,1);reserve(h,ROOM2,2);var d=driver(h,policy);ok(h.r.hotels.activeCount()==2,"active index excludes clean rooms");
            h.reject(()->h.r.trips.planStart(guest(1),h.r.people.require(guest(1)).revision(),node(3),WALK,64));
            pump(d,1);var a=room(h,ROOM);var b=room(h,ROOM2);ok(a.phase()==Phase.OCCUPIED&&b.phase()==Phase.OCCUPIED,"budget one admits both at their arrival");
            due=a.due();ok(a.due()==b.due()&&due==21&&h.r.hotels.nextFutureDue().orElseThrow()==due,"equal deadlines retained");
            pump(d,100);ok(h.now()==100&&room(h,ROOM).phase()==Phase.CLEAN&&room(h,ROOM2).phase()==Phase.OCCUPIED,"local denied checkout does not block other room or clock");
            ok(policy.stayTick.get(ROOM)==due&&policy.cleanTick.get(ROOM)==due+10,"large jump honors stay, exit, cleaner trip and cleaning deadlines");
            ok(h.r.hotels.activeCount()==1&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==2000&&h.r.people.require(guest(1)).anchor().equals(node(4)),"exact earnings, room released, guest at exit but not fabricated retirement");
            ok(!h.r.hotels.permitsTrip(guest(2)),"due guest cannot acquire competing trip");
            ok(d.hotelMetrics().progressed()>=10,"driver owns progression");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.hotels.activeCount()==1&&h.r.hotels.nextFutureDue().isEmpty(),"restore rebuilds active and future deadline indexes");
            policy.blockedStay.clear();var d=driver(h,policy);pump(d,150);
            ok(room(h,ROOM2).phase()==Phase.CLEAN&&h.r.hotels.activeCount()==0&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==4000,"resume other stay after checkpoint, no duplicate first fee");
        }
        pass("autonomous two-room lifecycle, budget one, large clock jump, local denied checkout, exact fees and active index checkpoint");
    }
    private static void routeRecoveryAndRelease()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h);var dirty=checkout(h,checkIn(h,ROOM,1));var policy=new Policy();var d=driver(h,policy);pump(d,h.now());
            var trip=h.r.trips.trip(CLEANER).orElseThrow();ok(room(h,ROOM).phase()==Phase.ASSIGNED,"driver assigns and starts cleaner trip");
            var leg=trip.current();h.run(()->h.r.routes.planChange(leg.edge(),leg.revision(),leg.duration(),false));
            h.reject(()->h.r.trips.planReplan(CLEANER,trip.serial(),WALK,64,(p,n)->true));
            policy.allowRoute=false;pump(d,trip.due());
            ok(h.r.trips.trip(CLEANER).isEmpty()&&room(h,ROOM).phase()==Phase.ASSIGNED&&h.r.people.require(CLEANER).anchor().equals(node(1)),"safe cancel, no unauthorized alternative route or teleport");
            ok(d.tripRecoveryMetrics().cancellations()==1,"owner-specific route recovery recorded");
            policy.allowRelease=true;pump(d,h.now());ok(room(h,ROOM).phase()==Phase.DIRTY&&!h.r.hotels.obligated(CLEANER),"release defers same-room reassignment for this sweep");
            policy.allowRelease=false;policy.allowRoute=true;pump(d,h.now()+30);
            ok(room(h,ROOM).phase()==Phase.CLEAN&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==2000,"new authorized route and cleaning finish without duplicate stay");
        }
        pass("changed cleaning route cannot bypass owner proof; safe cancellation, contradictory release deferral and authorized alternate route");
    }
    private static void absentCleanerAndClosedOperator()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            setup(h);var a=checkIn(h,ROOM,1);var policy=new Policy();policy.allowCleaner=false;var d=driver(h,policy);
            pump(d,a.due()+a.profile().infestationTicks());ok(room(h,ROOM).phase()==Phase.INFESTED&&h.r.hotels.activeCount()==0,"no staff yields actual infestation threshold even with jump");
            reserve(h,ROOM2,2);pump(d,h.now()+1);var b=room(h,ROOM2);ok(b.phase()==Phase.OCCUPIED,"second room admitted");
            var operator=h.r.services.room(OP).orElseThrow();h.run(()->h.r.services.planDisable(OP,operator.revision(),new Actor(id(101),false)));
            pump(d,b.due()+20);ok(room(h,ROOM2).phase()==Phase.OCCUPIED&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==2000,"closed operator cannot invent checkout or abandon payment");
            policy.unpaidAbandon.add(ROOM2);pump(d,h.now()+2);ok(room(h,ROOM2).phase()==Phase.DIRTY&&room(h,ROOM2).guest()==null&&h.r.people.require(guest(2)).anchor().equals(node(4)),"explicit unpaid cancellation safely exits occupied guest and keeps dirt");
        }
        pass("unattended dirt becomes infestation, closed operator retains unpaid obligation until explicit cancellation proof");
    }
    private static void autoLostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h);var a=checkIn(h,ROOM,1);h.advance(a.due());var p=new Policy();disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var ticket=h.lane.submit(()->h.r.hotels.planStep(ROOM,Q,p.ports(),WALK,64)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"autonomous checkout lost ACK is unknown");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(room(h,ROOM).phase()==(durable?Phase.DIRTY:Phase.OCCUPIED),"reopen durable checkout or neither");
            var p=new Policy();var d=driver(h,p);pump(d,h.now()+50);
            ok(room(h,ROOM).phase()==Phase.CLEAN&&h.r.cash.source(new SourceKey(OP,1)).orElseThrow().earned()==2000,"exactly one fee after auto recovery");
        }
        pass("autonomous checkout/earnings lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-hotel-");try{flow(dir);lostAck(false);lostAck(true);predecessor(dir);autonomousFlow(dir);routeRecoveryAndRelease();absentCleanerAndClosedOperator();autoLostAck(false);autoLostAck(true);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("HOTEL_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
