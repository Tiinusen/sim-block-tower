package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.InitialShaftGeometry.Proposal;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** First supported three-stop declarative commissioning geometry. No registration,
 * purchase, construction, world read, Start or positive physical proof here. */
public record InitialMobilityPlan(Proposal shaft,List<Section> shaftSections,List<Room> rooms,List<Edge> lifts){
    public InitialMobilityPlan{shaftSections=List.copyOf(shaftSections);rooms=List.copyOf(rooms);lifts=List.copyOf(lifts);}
    public record Room(Section section,Section floor,UUID room,Node station,Node corridor,Edge entry,Edge onward,List<CellKey> path,Set<CellKey> walk,List<CellKey> queue,List<CellKey> egress,Set<CellKey> through){
        public Room{path=List.copyOf(path);walk=Set.copyOf(walk);queue=List.copyOf(queue);egress=List.copyOf(egress);through=Set.copyOf(through);}
        public RoomCommissioning.Intent intent(){return RoomCommissioning.Intent.transit(section.id(),section.tower(),room,List.of(station.id(),corridor.id()));}
        public RoomVolumeReadback.Profile profile(){return new RoomVolumeReadback.Profile("initial-mobility-transit-v1",section,floor.specs().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Spec::cell,Spec::target)),List.of(station,corridor),List.of(entry,onward),Map.of(entry.id(),path,onward.id(),path.reversed()));}
        public StationAccessProfile.Stop stop(SimulationRoot root,WorldCellsPort world){
            var read=new RoomVolumeReadback(profile(),root.builds,root.routes,root.world,world);
            return new StationAccessProfile.Stop(station.id(),queue,egress,through,walk,new Leg(entry.id(),1),new Leg(onward.id(),1),new StationAccessProfile.RoomBinding(section.id(),room,read.profileIdentity(),1));
        }
    }
    private static UUID id(UUID service,String role){return UUID.nameUUIDFromBytes(("initial-mobility-v1:"+service+":"+role).getBytes(StandardCharsets.UTF_8));}
    /** Command grammar is intentionally exact, not a balance default. Heights are standing feet. */
    public static InitialMobilityPlan parse(TowerId tower,String text){
        if(text==null||text.length()>256)throw new IllegalArgumentException("commission arguments bound");
        var a=text.strip().split(" +",-1);if(a.length!=10&&a.length!=11)throw new IllegalArgumentException("service-uuid x z axis y0 y1 y2 capacity ticks-per-block boarding-window [legacy]");
        boolean controls=a.length==10;if(!controls&&!a[10].equals("legacy"))throw new IllegalArgumentException("unknown declaration version");
        return derive(tower,UUID.fromString(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Axis.valueOf(a[3]),List.of(Integer.parseInt(a[4]),Integer.parseInt(a[5]),Integer.parseInt(a[6])),Integer.parseInt(a[7]),Long.parseLong(a[8]),Long.parseLong(a[9]),controls);
    }
    public static InitialMobilityPlan derive(TowerId tower,UUID service,int x,int z,Axis axis,List<Integer> heights,int capacity,long ticks,long window){
        return derive(tower,service,x,z,axis,heights,capacity,ticks,window,true);
    }
    private static InitialMobilityPlan derive(TowerId tower,UUID service,int x,int z,Axis axis,List<Integer> heights,int capacity,long ticks,long window,boolean controls){
        validateBounds(heights,capacity,ticks,window);
        var layout=new Layout("minecraft:overworld",x,z,axis,4,5,VerticalReference.STANDING_FEET);
        var stations=new ArrayList<Station>();var rooms=new ArrayList<Room>();
        for(int i=0;i<3;i++){var r=room(tower,service,layout,heights.get(i),i);rooms.add(r);stations.add(new Station(r.station().id(),heights.get(i)));}
        var s=new Service(service,tower,Profile.STANDARD,capacity,ticks,window,stations);var proposal=new Proposal(s,layout,id(service,"car"),stations.getFirst().node(),new CabinGeometry.Palette("iron","iron","glass"),controls);
        var shaft=InitialShaftConstructionPlan.derive(proposal);var edges=new ArrayList<Edge>();
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)if(i!=j)edges.add(new Edge(id(service,"lift:"+i+":"+j),stations.get(i).node(),stations.get(j).node(),Mode.LIFT,Math.multiplyExact(Math.abs((long)heights.get(i)-heights.get(j)),ticks),1,true));
        var all=new HashSet<>(shaft.geometry().cells());for(var r:rooms)for(var section:List.of(r.floor(),r.section()))for(var spec:section.specs())if(!all.add(spec.cell()))throw new IllegalArgumentException("overlapping commissioning cells");
        return new InitialMobilityPlan(proposal,shaft.sections(),rooms,edges);
    }
    private static void validateBounds(List<Integer> heights,int capacity,long ticks,long window){
        if(heights.size()!=3||capacity<1||capacity>21||ticks<1||ticks>100||window<1||window>12000)throw new IllegalArgumentException("bounded three-stop service");
        if((long)heights.get(1)-heights.get(0)<5||(long)heights.get(2)-heights.get(1)<5||(long)heights.get(2)-heights.get(0)>60)throw new IllegalArgumentException("bounded separated floors");
    }
    private static Room room(TowerId tower,UUID service,Layout l,int y,int i){
        var specs=new ArrayList<Spec>();var floorSpecs=new ArrayList<Spec>();var walk=new HashSet<CellKey>();var queue=new ArrayList<CellKey>();var egress=new ArrayList<CellKey>();var through=new HashSet<CellKey>();
        for(int dy=-1;dy<=1;dy++)for(int x=0;x<7;x++)for(int z=13;z<=18;z++)(dy==-1?floorSpecs:specs).add(new Spec(cell(l,x,Math.addExact(y,dy),z),dy==-1?"stone":"air",List.of()));
        for(int x=0;x<7;x++)for(int z=13;z<=18;z++){var c=cell(l,x,y,z);walk.add(c);if(z>=16)egress.add(c);if(x>=1&&x<=2&&z<=15)through.add(c);if(x>=4&&z==13)queue.add(c);}
        var section=new Section(id(service,"section:"+i),tower,Kind.TRANSIT,Policy.STRICT,specs);
        var floor=new Section(id(service,"floor:"+i),tower,Kind.TRANSIT,Policy.STRICT,floorSpecs);
        var station=new Node(id(service,"station:"+i),tower,cell(l,3,y,13),NodeKind.INTERIOR);var corridor=new Node(id(service,"corridor:"+i),tower,cell(l,3,y,15),NodeKind.INTERIOR);
        var entry=new Edge(id(service,"entry:"+i),corridor.id(),station.id(),Mode.WALK,2,1,true);var onward=new Edge(id(service,"onward:"+i),station.id(),corridor.id(),Mode.WALK,2,1,true);
        return new Room(section,floor,id(service,"room:"+i),station,corridor,entry,onward,List.of(corridor.anchor(),cell(l,3,y,14),station.anchor()),walk,queue,egress,through);
    }
    private static CellKey cell(Layout l,int across,int y,int depth){
        int a=Math.addExact(l.x(),across),b=Math.addExact(l.z(),across);
        return switch(l.axis()){
            case Z_POS->new CellKey(l.dimension(),a,y,Math.addExact(l.z(),depth));
            case Z_NEG->new CellKey(l.dimension(),a,y,Math.subtractExact(l.z(),depth));
            case X_POS->new CellKey(l.dimension(),Math.addExact(l.x(),depth),y,b);
            case X_NEG->new CellKey(l.dimension(),Math.subtractExact(l.x(),depth),y,b);
        };
    }
    public List<Section> sections(){var all=new ArrayList<>(shaftSections);rooms.forEach(r->{all.add(r.floor());all.add(r.section());});return List.copyOf(all);}
    public Set<CellKey> cells(){var all=new HashSet<CellKey>();sections().forEach(s->s.specs().forEach(t->all.add(t.cell())));return Set.copyOf(all);}
    public StationAccessProfile access(SimulationRoot root,WorldCellsPort world){return new StationAccessProfile(shaft.service().id(),shaft.palette(),rooms.stream().map(r->r.stop(root,world)).toList());}
}
