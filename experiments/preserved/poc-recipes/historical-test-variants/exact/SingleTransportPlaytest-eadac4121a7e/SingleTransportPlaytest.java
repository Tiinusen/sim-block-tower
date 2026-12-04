import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.ElevatorSystem.*;
import com.simblocktower.core.TransitSystem.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;

/** Reproducible server-independent transport and save-compatibility checks. */
public final class SingleTransportPlaytest {
    static int checks;
    static void ok(boolean yes,String reason){checks++;if(!yes)throw new AssertionError(reason);}
    public static void main(String[] args) throws Exception {
        var catalogue=Kind.catalogue();
        ok(catalogue.contains(Kind.ELEVATOR_STANDARD),"standard single missing");
        ok(catalogue.contains(Kind.ELEVATOR_SERVICE),"service single missing");
        ok(catalogue.contains(Kind.ELEVATOR_EXPRESS),"express single missing");
        ok(catalogue.stream().filter(Kind::isElevator).count()==3,"double elevators in shop catalogue");
        ok(Kind.ELEVATOR_STANDARD_DOUBLE.ordinal()>Kind.ELEVATOR_EXPRESS.ordinal(),"legacy ordinals changed");
        ok(!Kind.ELEVATOR_EXPRESS_DOUBLE.availableToBuild(),"legacy doubles must be unavailable");
        Universe u=new Universe();
        Tower t=u.create(UUID.randomUUID(),"Transit Test",new Pos(20,64,0),-64,2048);
        int x=t.core.x()+1;
        for(int floor=0;floor<3;floor++)t.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
        for(Kind kind:List.of(Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_EXPRESS)){
            int target=kind==Kind.ELEVATOR_EXPRESS?15:2;
            Shaft shaft=new Shaft(UUID.randomUUID(),kind,0,target,1);shaft.anchorX=x;
            ok(shaft.cars.size()==1 && shaft.dockCount==1,"single shaft must start with one car/dock");
            for(int n=1;n<8;n++)shaft.addCar();
            ok(shaft.cars.size()==8,"single shaft must accept eight cars");
            try{shaft.addCar();throw new AssertionError("ninth cab accepted");}
            catch(IllegalStateException expected){checks++;}
            Trip up=shaft.request(UUID.randomUUID(),0,target);
            for(int i=0;i<2500&&up.phase!=TripPhase.ARRIVED;i++)shaft.tick();
            ok(up.phase==TripPhase.ARRIVED,"upward trip stuck");
            Trip down=shaft.request(UUID.randomUUID(),target,0);
            for(int i=0;i<2500&&down.phase!=TripPhase.ARRIVED;i++)shaft.tick();
            ok(down.phase==TripPhase.ARRIVED,"downward trip stuck");
            ok(shaft.noDoubleDock(),"two cabins occupied same door");
            if(kind==Kind.ELEVATOR_EXPRESS){
                try{shaft.request(UUID.randomUUID(),0,2);throw new AssertionError("Express stopped at floor 2");}
                catch(IllegalArgumentException expected){checks++;}
            }
        }
        Link stair=TransitSystem.register(t,Type.STAIR,x,0,TransitSystem.Direction.BOTH,true);
        ok(stair.upperFloor()==1,"stairs must connect neighbor floor");
        ok(TransitSystem.plan(t,new Node(0,x),new Node(1,x)).reachable(),"stairs cannot route upwards");
        ok(TransitSystem.plan(t,new Node(1,x),new Node(0,x)).reachable(),"stairs cannot route downwards");
        ok(TransitSystem.approvedOpening(t,new Pos(x,t.core.y()+5,t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z),
            RoomTemplate.Material.FLOOR,RoomTemplate.Material.AIR),"stair slab opening should be valid");
        TransitSystem.setOperating(t,stair.id(),false);
        ok(!TransitSystem.plan(t,new Node(0,x),new Node(1,x)).reachable(),"broken stairs must not route");
        Link escalator=TransitSystem.register(t,Type.ESCALATOR,x,1,TransitSystem.Direction.UP,true);
        ok(TransitSystem.plan(t,new Node(1,x),new Node(2,x)).reachable(),"escalator must route up");
        ok(!TransitSystem.plan(t,new Node(2,x),new Node(1,x)).reachable(),"upward escalator must not route down");
        ok(TransitSystem.approvedCorridorCell(t,new Pos(x,t.core.y()+2*5+1,t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z),
            RoomTemplate.Material.FREE,RoomTemplate.Material.ESCALATOR),"upper landing marker must be valid");
        java.nio.file.Path snapshot=java.nio.file.Files.createTempFile("sbt-r7", ".dat");
        try{
            BinaryStore.save(snapshot,u);
            Universe loaded=BinaryStore.load(snapshot);
            Tower saved=loaded.towers.values().iterator().next();
            ok(saved.transitLinks.size()==2,"transit links lost on restart");
            ok(saved.transitLinks.values().stream().anyMatch(l->l.type()==Type.ESCALATOR),"escalator lost on restart");
        }finally{java.nio.file.Files.deleteIfExists(snapshot);}
        System.out.println("PASS "+checks+" R7 single-lift, transit and persistence checks");
    }
}
