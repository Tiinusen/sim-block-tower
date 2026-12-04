import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Regressions for user-observed R5 depth and X-allocation failures. */
public final class RoomFootprintRegressionTest {
    private static int count;
    private static void check(boolean pass,String message) {
        count++;
        if(!pass)throw new AssertionError(message);
    }
    public static void main(String[] args) {
        check(Geometry.DEPTH==17,"all rooms use 17 Z cells");
        check(Geometry.ROOM_BACK_Z==13,"office back wall at 13");
        check(Geometry.CORRIDOR_START_Z==14&&Geometry.CORRIDOR_END_Z==15,"two free corridor cells");
        check(Geometry.REAR_WALL_Z==16,"outer corridor wall at 16");
        check(TransitSystem.CORRIDOR_STAIR_Z>=Geometry.CORRIDOR_START_Z
                && TransitSystem.CORRIDOR_STAIR_Z<=Geometry.CORRIDOR_END_Z,"stairs stay in corridor");
        var template=RoomTemplate.layout(Kind.OFFICE,100,60,0);
        int center=100+Kind.OFFICE.width/2;
        check(template.get(new Pos(center,61,100==0?0:0))==Material.GLASS,"front glass");
        check(template.get(new Pos(center,61,13))==Material.DOOR,"office rear-door position");
        check(template.get(new Pos(center,62,13))==Material.DOOR,"office rear-door upper half");
        check(template.get(new Pos(center,63,13))==Material.WALL,"office rear-door lintel");
        check(template.get(new Pos(center,61,14))==Material.FREE,"first corridor cell empty");
        check(template.get(new Pos(center,61,15))==Material.FREE,"second corridor cell empty");
        check(template.get(new Pos(center,61,16))==Material.GLASS,"rear external corridor glass");
        for(int z=0;z<17;z++)check(template.containsKey(new Pos(center,60,z)),"floor template at z="+z);
        for(int z=0;z<17;z++)check(template.containsKey(new Pos(center,64,z)),"roof template at z="+z);
        Universe u=new Universe();
        Tower t=u.create(UUID.randomUUID(),"Test",new Pos(0,60,0),-64,1088);
        t.minX=-20;t.maxX=40;t.entranceHalfWidth=2; // historic entrance fixture
        var already=new Room(UUID.randomUUID(),Kind.OFFICE,3,0);
        t.rooms.put(already.id,already);
        already.status=Status.ACTIVE;
        check(PlacementSearch.inspect(u,t,Kind.ELEVATOR_SERVICE,0,11,1).verdict()==PlacementSearch.Verdict.OCCUPIED,
                "one shared X column is still occupied");
        check(PlacementSearch.inspect(u,t,Kind.ELEVATOR_SERVICE,0,10,1).verdict()==PlacementSearch.Verdict.OCCUPIED,
                "whole active X span blocked");
        var right=PlacementSearch.search(u,t,Kind.ELEVATOR_SERVICE,0,11,true);
        check(right.possible()&&right.leftX()>=12,"marker next to an active office must search after it, got "+right);
        check(right.floor()==0,"search never switches floors");
        already.status=Status.INVALID;
        check(PlacementSearch.inspect(u,t,Kind.ELEVATOR_SERVICE,0,3,1).verdict()!=PlacementSearch.Verdict.OCCUPIED,
                "damaged rooms do not obstruct location search");
        System.out.println("PASS "+count+" footprint/X-allocation regressions");
    }
}
