import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.Geometry.Pos;
import java.util.*;

/** Geometry regression for physical lift; NO legacy save format changes. */
public final class R710PhysicalBlueprintTest {
    private static int checks;
    static void test(boolean yes,String what){checks++;if(!yes)throw new AssertionError(what);}
    static Material at(Map<Pos,Material> map,int x,int y,int z){return map.get(new Pos(x,y,z));}
    public static void main(String[] args){
        var map=RoomTemplate.layout(Kind.ELEVATOR_PHYSICAL,100,50,1);
        int y=55;
        test(Kind.ELEVATOR_PHYSICAL.width==6,"4 moving + 2 stationary stone width");
        test(Kind.ELEVATOR_PHYSICAL.isElevator(),"elevator kind registration");
        test(Kind.ELEVATOR_PHYSICAL.ordinal()==15,"append kind without reindexing saves");
        for(int x=101;x<=104;x++)for(int z=GridLiftCabin.TRAVEL_Z;z<=GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+1;z++){
            test(at(map,x,y,z)==Material.FREE,"no permanent bottom floor in moving lane");
            test(at(map,x,y+4,z)==Material.FREE,"no permanent top cap in moving lane");
            for(int dy=1;dy<=3;dy++)
                test(at(map,x,y+dy,z)==Material.FREE,"4x2 cabin clear at all heights");
        }
        for(int z=1;z<=12;z++)for(int dy=1;dy<=3;dy++){
            test(at(map,100,y+dy,z)==Material.WALL,"left stone stationary");
            test(at(map,105,y+dy,z)==Material.WALL,"right stone stationary");
        }
        for(int x=102;x<=103;x++)for(int dy=1;dy<=2;dy++)
            test(at(map,x,y+dy,13)==Material.ELEVATOR_DOOR,"paired door opening");
        for(int x=100;x<=105;x++)test(at(map,x,y+1,16)==Material.GLASS,"common rear facade glass preserved");
        for(int x=101;x<=104;x++)for(int z=GridLiftCabin.TRAVEL_Z;z<=GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+1;z++){
            test(at(map,x,y,z)!=Material.FLOOR,"no obsolete 2x2 hole left behind");
            test(at(map,x,y+4,z)!=Material.CEILING,"no partial hatch ceiling");
        }
        test(LiftShaftGeometry.intermediateOpening().size()==8,"eight cells cleared per seam");
        System.out.println("PASS "+checks+" dedicated 6-wide pilot/4x2 physical shaft blueprint assertions");
    }
}
