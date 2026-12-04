package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.Room;

/** Fixed corridor-side controls. The tower's glass facades are not part of a
 * lift cabin and must never be replaced with a hall call panel. */
public final class LiftHallLayout {
    private LiftHallLayout() {}
    /** A real, wall-mounted button in corridor z14, against the room wall z13. */
    public static Pos callButton(Tower tower,Room room){
        if(!room.kind.isElevator())throw new IllegalArgumentException("not an elevator");
        return new Pos(room.leftX+(room.kind==com.simblocktower.core.RoomTemplate.Kind.ELEVATOR_PHYSICAL?1:0),tower.core.y()+room.floor*Geometry.FLOOR_PITCH+2,
            tower.frontZ()+Geometry.CORRIDOR_START_Z);
    }
    /** Status board above the call button (local Y3), with the same backing. */
    public static Pos statusSign(Tower tower,Room room){
        Pos call=callButton(tower,room);
        return new Pos(call.x(),call.y()+1,call.z());
    }
    public static Pos backingWall(Tower tower,Room room){
        Pos p=callButton(tower,room);
        return new Pos(p.x(),p.y(),p.z()-1);
    }
    /** R7.7/R7.8 migration address only; never install new buttons here. */
    public static Pos legacyRearPanel(Tower tower,ElevatorSystem.Shaft shaft,int floor){
        return new Pos(shaft.anchorX,tower.core.y()+floor*Geometry.FLOOR_PITCH+2,
            tower.frontZ()+Geometry.REAR_WALL_Z);
    }
}
