package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.simblocktower.foundation.business.RoomCommissioning.*;

/** Actual room registries; no fixture makes a logical-only room operational. */
public final class CommissioningSuite {
    private static int checks;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID room(int n){return id(99000+n);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,Set<UUID> deny){return h.r.driver(new SimulationDriver.Ports(s->!deny.contains(s.id()),(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->false,h.world,1),Set.of(Mode.WALK),256);}
    private static void sweep(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++){long target=h.now()+1,end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver "+r);Thread.yield();}}}
    private static void prepare(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(101),false);h.run(()->h.r.towers.planIssue(host,id(1),member.player()));h.run(()->h.r.towers.planPlace(member,id(1),0,"Tower 1",new Placement(new CellKey("world",32,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320))));h.run(()->h.r.towers.planStart(host,0));
        for(int i=0;i<9;i++){int j=i;h.run(()->h.r.routes.planNode(new Node(node(1,j),tower(1),new CellKey("world",32+j,64,0),NodeKind.INTERIOR)));}
    }
    private static void scenario(Path dir)throws Exception{
        Path file=dir.resolve("commission"),cp=dir.resolve("commission-cp");var denied=new HashSet<UUID>();Map<CellKey,String> world;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            prepare(h);h.setup(2,4,64);var rec=h.section(1,0,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.RECEPTION);var office=h.section(1,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);var hotel=h.section(1,2,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);var service=h.section(1,3,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);var condo=h.section(2,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);
            var reception=new ReceptionBook.Layout(tower(1),rec.id(),List.of(node(1,0),node(1,1),node(1,2),node(1,3)),node(1,4),node(1,5));
            var o=new OfficeBook.Layout(room(1),tower(1),office.id(),node(1,6));var s=new ServiceBook.Layout(room(3),tower(1),service.id(),node(1,6),node(1,7),node(1,8),List.of(node(1,5)));var sp=new ServiceBook.Profile(ServiceBook.Kind.HOTEL_OPERATOR,0,0,2,4,20,100,1000,"fixture");
            var l=new HotelBook.Layout(room(2),tower(1),hotel.id(),node(1,6),node(1,8),room(3));var hp=new HotelBook.Profile(HotelBook.Kind.SINGLE,100,20,50,1000,"fixture");var c=new CondoBook.Layout(room(4),tower(2),condo.id(),node(2,6),node(2,8));
            var intents=List.of(Intent.reception(reception),Intent.office(o),Intent.hotel(l,hp),Intent.service(s,sp),Intent.condo(c));var sections=List.of(rec,office,hotel,service,condo);
            for(int i=0;i<sections.size();i++){var sec=sections.get(i);var intent=intents.get(i);h.run(()->h.r.builds.planRegister(sec));h.run(()->h.r.commissioning.planDeclare(intent));}
            var d=driver(h,denied);sweep(h,d,10);ok(h.r.commissioning.activeCount()==5&&d.commissionMetrics().commissioned()==0,"unfinished designs do not commission");
            h.finish(rec);h.finish(office);h.finish(hotel);h.finish(condo);denied.add(rec.id());h.world.unloaded.add(office.specs().getFirst().cell());
            h.reject(()->h.r.offices.planRegister(o,x->true));sweep(h,d,30);
            ok(h.r.condos.unit(c.room()).isPresent()&&h.r.commissioning.activeCount()==4,"other tower commissions despite unavailable reception, office, operator");
            ok(h.r.reception.layout(tower(1)).isEmpty()&&h.r.offices.office(o.room()).isEmpty()&&h.r.hotels.room(l.room()).isEmpty(),"no fake proof or missing hotel operator");
            h.finish(service);h.world.unloaded.clear();h.world.blocks.put(office.specs().getFirst().cell(),"foreign");sweep(h,d,30);
            ok(h.r.services.room(s.room()).isPresent()&&h.r.hotels.room(l.room()).isPresent(),"operator then hotel commission");ok(h.r.offices.office(o.room()).isEmpty(),"historical build completion cannot bypass new foreign edit");
            ok(h.r.commissioning.activeCount()==2,"only locally blocked registrations remain");world=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.commissioning.activeCount()==2&&r.hotels.room(room(2)).isPresent(),"registration and queue survive reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){h.world.blocks.putAll(world);denied.clear();h.world.blocks.put(h.section(1,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM).specs().getFirst().cell(),"stone");var d=driver(h,denied);sweep(h,d,20);
            ok(h.r.commissioning.activeCount()==0&&d.commissionMetrics().commissioned()==2&&h.r.offices.office(room(1)).isPresent()&&h.r.reception.layout(tower(1)).isPresent(),"fresh readback and proof finish both after checkpoint");ok(h.world.writes==0,"commissioning does not build or restore blocks");
            var office=h.section(1,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.commissioning.planDeclare(Intent.office(new OfficeBook.Layout(room(1),tower(1),office.id(),node(1,6)))));ok(h.r.commissioning.activeCount()==0,"retry doesn't reopen commissioned room");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.commissioning.activeCount()==0&&r.reception.layout(tower(1)).isPresent(),"final commissioning persists");}
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-commission-");try{scenario(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("COMMISSIONING_JVM_PASS %d explicit checks / 1 group (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());}
}
