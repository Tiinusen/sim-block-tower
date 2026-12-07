package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/** Real owner commands and FileJournal; synthetic watch/physical observations and initial shaft proof. Setup derived from previous focused harness, not a product initializer. */
public final class StationAttachmentCheck {
    private static UUID id(long n){return new UUID(2027,n);}
    private static final UUID SERVICE=id(2), CAR=id(3);
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Layout LAYOUT=new Layout("world",40,0,Axis.Z_POS,4,5,VerticalReference.STANDING_FEET);
    private static final CabinGeometry.Palette PALETTE=new CabinGeometry.Palette("iron","iron","glass");
    private static int checks;
    private static int y(int f){return 65+5*f;}
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static UUID stop(int f){return id(10+f);}
    private static UUID corridor(int f){return id(20+f);}
    private static UUID entry(int f){return id(30+f);}
    private static UUID onward(int f){return id(40+f);}
    private static UUID section(int f){return id(50+f);}
    private static UUID room(int f){return id(60+f);}
    private static final CellKey UNOWNED=c(40,64,18);
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static StationAccessProfile.Stop access(int f,StationAccessProfile.RoomBinding binding){
        var queue=List.of(c(44,y(f),13),c(45,y(f),13),c(46,y(f),13));
        var exit=new ArrayList<CellKey>();for(int x=40;x<=46;x++)for(int z=16;z<=18;z++)exit.add(c(x,y(f),z));
        var through=new HashSet<CellKey>();for(int x=41;x<=42;x++)for(int z=13;z<=15;z++)through.add(c(x,y(f),z));
        var walk=new HashSet<CellKey>();for(int x=40;x<=46;x++)for(int z=13;z<=18;z++)walk.add(c(x,y(f),z));
        return new StationAccessProfile.Stop(stop(f),queue,exit,through,walk,new Leg(entry(f),1),new Leg(onward(f),1),binding);
    }
    private static StationAccessProfile profile(StationAccessProfile.RoomBinding a,StationAccessProfile.RoomBinding b){return new StationAccessProfile(SERVICE,PALETTE,List.of(access(0,a),access(1,b)));}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        var host=new Actor(id(0),true);var member=new Actor(id(4),false);
        h.run(()->h.r.towers.planIssue(host,TOWER.value(),member.player()));
        h.run(()->h.r.towers.planPlace(member,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(host,0));h.run(()->h.r.floors.planRegister(TOWER,1));
        for(int f=0;f<2;f++){int n=f;
            h.run(()->h.r.routes.planNode(new Node(stop(n),TOWER,c(43,y(n),13),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planNode(new Node(corridor(n),TOWER,c(43,y(n),15),NodeKind.INTERIOR)));
            h.run(()->h.r.routes.planEdge(new Edge(entry(n),corridor(n),stop(n),Mode.WALK,1,1,true)));
            h.run(()->h.r.routes.planEdge(new Edge(onward(n),stop(n),corridor(n),Mode.WALK,1,1,true)));
        }
        var s=new Service(SERVICE,TOWER,Profile.STANDARD,2,1,10,List.of(new Station(stop(0),y(0)),new Station(stop(1),y(1))));
        h.run(()->h.r.lifts.planRegister(s,CAR,stop(0),LAYOUT,(a,b,c,d)->true));
    }
    private static RoomVolumeReadback buildRoom(BusinessEconomySuite.H h,int f)throws Exception{
        var specs=new ArrayList<Spec>();var external=new HashMap<CellKey,String>();
        for(int dy=-1;dy<=1;dy++)for(int x=40;x<=46;x++)for(int z=13;z<=18;z++){
            var cell=c(x,y(f)+dy,z);String state=dy==-1?"stone":"air";
            if(cell.equals(UNOWNED))external.put(cell,state);else specs.add(new Spec(cell,state,List.of()));
        }
        external.put(c(48,y(f),13),"air");
        var s=new Section(section(f),TOWER,Kind.ROOM,Policy.STRICT,specs);
        var nodes=List.of(h.r.routes.node(stop(f)).orElseThrow(),h.r.routes.node(corridor(f)).orElseThrow());
        var edges=List.of(h.r.routes.edge(entry(f)).orElseThrow(),h.r.routes.edge(onward(f)).orElseThrow());
        var path=List.of(c(43,y(f),15),c(43,y(f),14),c(43,y(f),13));
        var p=new RoomVolumeReadback(new RoomVolumeReadback.Profile("station-fixture-v1",s,external,nodes,edges,Map.of(entry(f),path,onward(f),path.reversed())),h.r.builds,h.r.routes,h.r.world,h.world);
        h.run(()->h.r.builds.planRegister(s));h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(new OfficeBook.Layout(room(f),TOWER,section(f),corridor(f)))));
        h.world.blocks.putAll(p.expected());finish(h,s);
        if(!h.run(()->h.r.commissioning.planStep(s.id(),h.world,p)).progressed())throw new AssertionError("actual room commission");
        return p;
    }
    private static void finish(BusinessEconomySuite.H h,Section section)throws Exception{
        for(var spec:section.specs()){
            var token=h.r.buildAssignments.assign(id(99),section.tower(),section.id(),spec.cell(),1000).orElseThrow();
            for(int i=0;i<8;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED)break;if(i==7)throw new AssertionError("fixture build confirmation "+r);}
        }
    }
    private static StationAccessProfile.RoomBinding binding(RoomVolumeReadback p,int f,long generation){return new StationAccessProfile.RoomBinding(section(f),room(f),p.profileIdentity(),generation);}
    private static final class Watched implements WorldCellsPort,StationAccessAttachment.Watches {
        final FoundationSuite.World world;Set<CellKey> cells=Set.of();int leases,closed,observations;boolean loaded;
        Watched(FoundationSuite.World world){this.world=world;}
        public StationAccessAttachment.Watch retain(Set<CellKey> next){
            if(leases!=0||next.isEmpty())throw new AssertionError("duplicate or empty lease");
            leases++;cells=Set.copyOf(next);return ()->{if(leases!=1)throw new AssertionError("duplicate release");leases--;closed++;cells=Set.of();};
        }
        public Observation observe(CellKey c){
            if(leases!=1||!cells.contains(c))throw new AssertionError("outside retained observation scope: "+c);
            observations++;return loaded?world.observe(c):new Observation(Availability.UNAVAILABLE,null,0);
        }
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("attachment attempted world write");}
    }
    private static void drain(BusinessEconomySuite.H h)throws Exception{
        long end=System.nanoTime()+10_000_000_000L;
        while(!h.lane.idle()){h.lane.pump();if(System.nanoTime()>end)throw new AssertionError("lane deadline");Thread.yield();}
    }
    private static StationAccessAttachment start(BusinessEconomySuite.H h,Watched w,StationAccessProfile p,long post){
        return StationAccessAttachment.propose(h.r,h.lane,w,p,w,post).orElseThrow();
    }
    private static void cancelled(BusinessEconomySuite.H h,Watched w,StationAccessProfile expected)throws Exception{
        var a=start(h,w,expected,0);
        ok(w.leases==1&&w.observations==0&&!w.cells.isEmpty()&&a.currentPlan().isEmpty(),"logical proposal acquires scope without observing or granting access");
        boolean rejected=false;try{a.post(0);}catch(IllegalArgumentException ex){rejected=true;}
        ok(rejected&&h.lane.idle(),"same Post cannot be used as fresh observation");
        long seq=h.r.sequence();a.post(1);
        ok(w.observations>0&&a.state()==StationAccessAttachment.State.OBSERVING&&h.lane.idle()&&h.r.sequence()==seq,"unloaded observation waits without journal command");
        w.loaded=true;a.post(2);
        ok(a.state()==StationAccessAttachment.State.WAIT_ACK&&!h.lane.idle()&&a.currentPlan().isEmpty(),"loaded scope submits one existing lane command, no grant before ACK");
        a.close();a.close();drain(h);
        ok(w.leases==0&&w.closed==1&&h.r.sequence()==seq&&h.r.lifts.stationAccess(SERVICE).isEmpty(),"close before planning rejects queued registration and releases once");
    }
    private static void changedBeforePlanning(BusinessEconomySuite.H h,Watched w,StationAccessProfile expected)throws Exception{
        long seq=h.r.sequence();try(var a=start(h,w,expected,3)){
            a.post(4);w.loaded=false;drain(h);a.post(5);
            ok(a.state()==StationAccessAttachment.State.FAILED&&w.leases==0&&a.currentPlan().isEmpty()&&h.r.sequence()==seq,"unload between submission and planning rejects and releases");
            w.loaded=true;
        }
    }
    private static void committed(BusinessEconomySuite.H h,Watched w,StationAccessProfile expected)throws Exception{
        long seq=h.r.sequence();try(var a=start(h,w,expected,6)){
            a.post(7);h.lane.pump();
            ok(!h.lane.idle()&&a.state()==StationAccessAttachment.State.WAIT_ACK&&a.currentPlan().isEmpty(),"persisting journal is not physical access");
            a.post(8);drain(h);
            ok(h.r.sequence()==seq+1&&h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected)&&a.currentPlan().isEmpty(),"durable ACK alone is not attachment proof");
            a.post(9);ok(a.state()==StationAccessAttachment.State.REGISTERED&&a.currentPlan().isEmpty(),"ACK observation requires another Post");
            a.post(10);var plan=a.currentPlan().orElseThrow();
            ok(plan.access().equals(expected)&&plan.cells().equals(w.cells),"fresh exact plan after later Post");
            w.loaded=false;ok(a.currentPlan().isEmpty(),"unload revokes current plan without cached permission");
            w.loaded=true;ok(a.currentPlan().isPresent(),"fresh loaded readback can recover while scope retained");
            ok(!h.r.lifts.reconciled(SERVICE)&&h.world.writes==0,"registration never reconciles cabin or writes world");
        }
        ok(w.leases==0&&w.closed==3,"successful preparation scope closed exactly once");
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);Files.createDirectories(dir);var journal=dir.resolve("journal");
        StationAccessProfile expected;Map<CellKey,String> blocks;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            setup(h);var first=buildRoom(h,0);var second=buildRoom(h,1);
            h.run(()->h.r.roomInputs.planBindProfile(first));h.run(()->h.r.roomInputs.planBindProfile(second));
            var support=new Section(id(70),TOWER,Kind.TRANSIT,Policy.STRICT,List.of(new Spec(UNOWNED,"stone",List.of())));
            h.run(()->h.r.builds.planRegister(support));finish(h,support);
            expected=profile(binding(first,0,1),binding(second,1,1));var w=new Watched(h.world);
            ok(StationAccessAttachment.propose(h.r,h.lane,w,profile(binding(first,0,2),binding(second,1,1)),w,0).isEmpty()&&w.leases==0,"stale proposal acquires no watches");
            var queued=h.lane.submit(()->Transition.done(true)).orElseThrow();
            ok(StationAccessAttachment.propose(h.r,h.lane,w,expected,w,0).isEmpty()&&w.leases==0,"busy lane cannot acquire preparation");h.waitFor(queued);
            cancelled(h,w,expected);changedBeforePlanning(h,w,expected);committed(h,w,expected);
            blocks=Map.copyOf(h.world.blocks);
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            h.world.blocks.putAll(blocks);var w=new Watched(h.world);long seq=h.r.sequence();
            try(var a=StationAccessAttachment.restore(h.r,h.lane,w,SERVICE,w,10).orElseThrow()){
                ok(w.observations==0&&a.currentPlan().isEmpty()&&w.leases==1,"restored profile gets logical scope but no startup proof");
                a.post(11);ok(a.currentPlan().isEmpty(),"restored but unavailable world stays unavailable");
                w.loaded=true;a.post(12);ok(a.currentPlan().orElseThrow().access().equals(expected)&&h.r.sequence()==seq,"restart fresh readback without rewriting profile");
                h.run(()->h.r.roomInputs.planSuspendProfile(section(0),1));
                ok(a.currentPlan().isEmpty()&&a.state()==StationAccessAttachment.State.FAILED&&w.leases==0,"changed room generation fails closed and releases scope");
                ok(h.r.lifts.stationAccess(SERVICE).orElseThrow().equals(expected)&&!h.r.lifts.reconciled(SERVICE),"invalidation retains durable service without cabin authority");
            }
            ok(w.closed==1,"failed scope not double released by stop");
            ok(StationAccessAttachment.restore(h.r,h.lane,w,SERVICE,w,13).isEmpty()&&w.leases==0,"stale registered profile cannot regain lease");
        }
        System.out.println("STATION_ATTACHMENT_CHECKS="+checks);
    }
}
