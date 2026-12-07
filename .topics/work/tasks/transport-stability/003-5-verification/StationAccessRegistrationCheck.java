package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Targeted Foundation control, synthetic commissioning only. No Minecraft evidence. */
public final class StationAccessRegistrationCheck {
    private static UUID id(long n){return new UUID(2026,n);}
    private static final UUID SERVICE=id(2), CAR=id(3);
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Layout LAYOUT=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static int y(int f){return 64+5*f;}
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static UUID stop(int f){return id(10+f);}
    private static UUID corridor(int f){return id(20+f);}
    private static UUID entry(int f){return id(30+f);}
    private static UUID onward(int f){return id(40+f);}
    private static StationAccessProfile.Stop access(int f){
        var queue=List.of(c(44,y(f),13),c(45,y(f),13),c(46,y(f),13));
        var exit=new ArrayList<CellKey>();for(int x=40;x<=46;x++)for(int z=16;z<=18;z++)exit.add(c(x,y(f),z));
        var through=new HashSet<CellKey>();for(int x=41;x<=42;x++)for(int z=13;z<=15;z++)through.add(c(x,y(f),z));
        var walk=new HashSet<CellKey>();for(int x=40;x<=46;x++)for(int z=13;z<=18;z++)walk.add(c(x,y(f),z));
        return new StationAccessProfile.Stop(stop(f),queue,exit,through,walk,new Leg(entry(f),1),new Leg(onward(f),1));
    }
    private static StationAccessProfile profile(StationAccessProfile.Stop first){return new StationAccessProfile(SERVICE,PALETTE,List.of(first,access(1)));}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"synthetic",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));
        for(int f=0;f<2;f++){int n=f;
            h.run(()->h.r.routes.planNode(new Node(stop(n),TOWER,c(43,y(n),13),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planNode(new Node(corridor(n),TOWER,c(47,y(n),13),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planEdge(new Edge(entry(n),corridor(n),stop(n),Mode.WALK,1,1,true)));
            h.run(()->h.r.routes.planEdge(new Edge(onward(n),stop(n),corridor(n),Mode.WALK,1,1,true)));
        }
        var s=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,10,List.of(new Station(stop(0),y(0)),new Station(stop(1),y(1))));
        h.run(()->h.r.lifts.planRegister(s,CAR,stop(0),LAYOUT,(a,b,c,d)->true));
    }
    private static void reject(BusinessEconomySuite.H h,java.util.function.Supplier<Transition<?>> p,String why)throws Exception{
        long seq=h.r.sequence();h.reject(p);ok(h.r.sequence()==seq&&h.r.lifts.stationAccess(SERVICE).isEmpty(),why);
    }
    private static StationAccessProfile.Stop modified(StationAccessProfile.Stop s,List<CellKey> queue,List<CellKey> egress,Set<CellKey> through,Set<CellKey> walk,Leg entry,Leg onward){return new StationAccessProfile.Stop(s.station(),queue,egress,through,walk,entry,onward);}
    public static void main(String[] args)throws Exception{
        var root=Path.of(args[0]);Files.createDirectories(root);Path journal=root.resolve("actual"),bad=root.resolve("partial"),cp=root.resolve("checkpoint");
        var first=access(0);var expected=profile(first);List<Event> frame;long base;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h);base=h.r.sequence();ok(h.r.lifts.stationAccess(SERVICE).isEmpty()&&h.r.lifts.stationAccessProfiles().isEmpty(),"no-profile remains absent");
            reject(h,()->h.r.lifts.planStationAccess(expected,(a,b,c)->false),"denied commissioning does not write");
            var wrongOrder=new StationAccessProfile(SERVICE,PALETTE,List.of(access(1),first));
            reject(h,()->h.r.lifts.planStationAccess(wrongOrder,(a,b,c)->true),"stop order bound to service");
            var stale=profile(modified(first,first.queue(),first.egress(),first.through(),first.walk(),new Leg(entry(0),2),first.onward()));
            reject(h,()->h.r.lifts.planStationAccess(stale,(a,b,c)->true),"stale/future route reference rejected");
            var wrongEdge=profile(modified(first,first.queue(),first.egress(),first.through(),first.walk(),first.onward(),first.entry()));
            reject(h,()->h.r.lifts.planStationAccess(wrongEdge,(a,b,c)->true),"route direction rejected");
            var shortExit=profile(modified(first,first.queue(),first.egress().subList(0,20),first.through(),first.walk(),first.entry(),first.onward()));
            reject(h,()->h.r.lifts.planStationAccess(shortExit,(a,b,c)->true),"STANDARD 21 exit geometry independent of capacity");
            var cut=new HashSet<>(first.through());cut.remove(c(41,y(0),14));
            var blocked=profile(modified(first,first.queue(),first.egress(),cut,first.walk(),first.entry(),first.onward()));
            reject(h,()->h.r.lifts.planStationAccess(blocked,(a,b,c)->true),"missing door approach rejected");
            var wrongWalk=new HashSet<>(first.walk());wrongWalk.add(c(200,y(0),200));
            var disconnected=profile(modified(first,first.queue(),first.egress(),first.through(),wrongWalk,first.entry(),first.onward()));
            reject(h,()->h.r.lifts.planStationAccess(disconnected,(a,b,c)->true),"disconnected walk rejected");
            var foreign=new HashSet<>(first.walk());for(int x=47;x<=64;x++)foreign.add(c(x,y(0),13));
            var foreignProfile=profile(modified(first,first.queue(),first.egress(),first.through(),foreign,first.entry(),first.onward()));
            reject(h,()->h.r.lifts.planStationAccess(foreignProfile,(a,b,c)->true),"foreign estate rejected");
            frame=h.run(()->Transition.done(h.r.lifts.planStationAccess(expected,(a,b,c)->true).events()));
            reject(h,()->Transition.of(true,List.of(frame.getFirst())),"partial registration frame rejected before append");
            reject(h,()->Transition.of(true,List.of(frame.getFirst(),frame.getFirst())),"duplicate stop frame rejected before append");
            ok(h.r.sequence()==base,"negative controls leave journal unchanged");
        }
        Files.copy(journal,bad);
        try(var store=new FileJournal(bad)){store.readAll();store.append(new JournalStore.Transaction(base+1,List.of(frame.getFirst())));}
        boolean rejected=false;try(var r=new SimulationRoot(new FileJournal(bad))){throw new AssertionError("partial persisted frame accepted");}catch(IllegalArgumentException ex){rejected=true;}
        ok(rejected,"physical journal replay rejects partial profile");
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            ok(h.r.lifts.stationAccess(SERVICE).isEmpty(),"legacy journal reopens with no profile");
            var calls=new AtomicInteger();ok(h.run(()->h.r.lifts.planStationAccess(expected,(a,b,c)->{calls.incrementAndGet();return true;})),"full commissioned configuration appended");
            ok(h.r.sequence()==base+2&&calls.get()==1,"one profile frame plus boot event");
            ok(h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"exact geometry, ordering and palette installed");
            long seq=h.r.sequence();ok(!h.run(()->h.r.lifts.planStationAccess(expected,(a,b,c)->{throw new AssertionError("idempotent retry must not call proof");})),"exact retry is no-op");ok(h.r.sequence()==seq,"retry does not append");
            var altered=new StationAccessProfile(SERVICE,new CabinGeometry.Palette("stone","iron","glass"),expected.stops());
            h.reject(()->h.r.lifts.planStationAccess(altered,(a,b,c)->true));ok(h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"conflicting replacement cannot overwrite immutable v1");
            ok(!h.r.lifts.reconciled(SERVICE),"registration does not reconcile cabin");
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected),"complete exact journal replay");ok(!r.lifts.reconciled(SERVICE),"replay creates no physical authority");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.lifts.stationAccessProfiles().equals(List.of(expected)),"complete exact checkpoint replay");
            h.run(()->h.r.routes.planChange(onward(0),1,1,false));ok(h.r.lifts.stationAccess(SERVICE).isEmpty(),"disabled route suppresses access profile");
            h.run(()->h.r.routes.planChange(onward(0),2,1,true));ok(h.r.lifts.stationAccess(SERVICE).isEmpty(),"new route revision does not silently requalify stale geometry");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.lifts.stationAccessProfiles().isEmpty()&&r.lifts.service(SERVICE).isPresent(),"stale profile remains unavailable after reopen without destroying existing service");}
        System.out.println("STATION_ACCESS_FOUNDATION_PASS checks="+checks+"; synthetic commissioning; NATIVE_NOT_RUN");
    }
}
