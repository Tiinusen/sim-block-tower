package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Room;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.Comparator;

/** Read-only lookup of already commissioned rooms, lifts and stair links.
 * Input is the selected WORLD coordinate, never a virtual marker or GUI
 * controller. This service can be shared by Room/Construction Tablet and
 * future administrative inspection tools; it cannot debit or mutate a tower.
 *
 * Selection is intentionally not a placement decision: only established
 * identities are returned and the caller still verifies player permission.
 */
public final class ExistingStructureSelection {
    private ExistingStructureSelection(){}

    public static Room room(Tower tower,Pos aim){
        int floor=Geometry.floorAt(tower.core.y(),aim.y());
        if(floor<0||floor>=tower.maxFloors||aim.x()<tower.minX||aim.x()>tower.maxX)
            return null;
        if(aim.z()<tower.frontZ()+1||aim.z()>tower.frontZ()+Geometry.CORRIDOR_END_Z)
            return null;
        for(Room room:tower.rooms.values()){
            if(room.floor==floor&&room.everActive
                &&aim.x()>=room.leftX&&aim.x()<=room.rightX())return room;
        }
        return null;
    }

    public static boolean transport(Tower tower,Pos aim){
        int floor=Geometry.floorAt(tower.core.y(),aim.y());
        int x=aim.x(),z=aim.z();
        if(z<tower.frontZ()+Geometry.CORRIDOR_START_Z-2
            ||z>tower.frontZ()+Geometry.CORRIDOR_END_Z)return false;
        for(TransitSystem.Link link:tower.transitLinks.values())
            if(link.operating()&&(floor==link.lowerFloor()||floor==link.upperFloor())
                &&Math.abs(link.x()-x)<=2)return true;
        for(ElevatorSystem.Shaft shaft:tower.shafts.values())
            if(Math.abs(shaft.anchorX-x)<=2 && floor>=shaft.minFloor
                &&floor<=shaft.maxFloor && LiftStopRules.permitted(shaft.kind,floor))return true;
        return false;
    }

    public static TransitSystem.Link stair(Tower tower,Pos aim){
        int floor=Geometry.floorAt(tower.core.y(),aim.y());
        int z=aim.z()-tower.frontZ();
        if(z<Geometry.CORRIDOR_START_Z-2||z>Geometry.CORRIDOR_END_Z)return null;
        return tower.transitLinks.values().stream()
            .filter(link->link.operating()&&(floor==link.lowerFloor()||floor==link.upperFloor()))
            .filter(link->{
                try{
                    var flight=StairwayBlueprint.plan(tower,link.lowerFloor(),link.x());
                    int left=flight.steps().getFirst().block().x();
                    return aim.x()>=left-1&&aim.x()<=left+5;
                }catch(IllegalArgumentException invalid){return false;}
            })
            .min(Comparator.comparingInt(l->Math.abs(l.x()-aim.x()))).orElse(null);
    }

    public static Room lift(Tower tower,Pos aim){
        int floor=Geometry.floorAt(tower.core.y(),aim.y());
        int z=aim.z()-tower.frontZ();
        if(z<Geometry.ROOM_BACK_Z-1||z>Geometry.CORRIDOR_END_Z)return null;
        return LiftRoomContext.sameFloor(tower,floor,aim.x())
            .filter(r->r.kind.fleetElevator()&&LiftStopRules.permitted(r.kind,floor))
            .orElse(null);
    }
}
