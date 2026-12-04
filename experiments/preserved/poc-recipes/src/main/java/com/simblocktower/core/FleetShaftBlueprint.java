package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;

/** Shared live shaft contract: fixed outside stone walls, fixed window
 * facade and a twelve-Z passage. RoomTemplate uses this blueprint for every new fleet shaft;
 * legacy saves are not automatically rebuilt. */
public final class FleetShaftBlueprint {
    private FleetShaftBlueprint() {}
    public static Map<Pos,Material> slice(Kind kind,int roomLeft,int frontZ,int deckY,boolean stop){
        LiftCabinProfile p=LiftCabinProfile.of(kind);
        if(p.movingSideGlass())throw new IllegalArgumentException("legacy pilot");
        Map<Pos,Material> cells=new LinkedHashMap<>();
        for(int x=0;x<p.roomWidth();x++)for(int y=0;y<p.height();y++)for(int z=0;z<=Geometry.ROOM_BACK_Z;z++){
            Material m;
            if(z==0)m=y==0?Material.FLOOR:y==4?Material.CEILING:Material.GLASS;
            else if(x==0||x==p.roomWidth()-1||z==Geometry.ROOM_BACK_Z&& (y==0||y==4))m=y==0?Material.FLOOR:y==4?Material.CEILING:Material.WALL;
            else if(z==Geometry.ROOM_BACK_Z)m=stop&&y>=1&&y<=2?Material.ELEVATOR_DOOR:Material.WALL;
            else m=Material.FREE;
            cells.put(new Pos(roomLeft+x,deckY+y,frontZ+z),m);
        }
        return Collections.unmodifiableMap(cells);
    }
}
