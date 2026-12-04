package com.simblocktower.minecraft;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.Geometry;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Room;

/** Selects a part of an established 17-block room blueprint, without modifying its allocation. */
public final class RoomConstructionPart {
    private RoomConstructionPart(){}
    public static boolean matches(Room room,Pos cell,Material material,String part,int frontZ){
        int z=cell.z()-frontZ;
        return switch(part){
            case "floor" -> material==Material.FLOOR;
            case "ceiling" -> material==Material.CEILING;
            case "glass" -> material==Material.GLASS||material==Material.ELEVATOR_GLASS;
            case "backwall" -> z==Geometry.ROOM_BACK_Z||z==Geometry.REAR_WALL_Z;
            case "left" -> cell.x()==room.leftX && material==Material.WALL;
            case "right" -> cell.x()==room.rightX() && material==Material.WALL;
            case "interior" -> material==Material.FURNITURE||material==Material.DOOR||material==Material.ELEVATOR_DOOR;
            default -> false;
        };
    }
}
