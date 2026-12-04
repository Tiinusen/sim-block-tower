package com.simblocktower.core;

import java.util.*;

/** Shared real moving block profile. New cars use the fixed stone X walls
 * and GFFG along Z, with no outside ring. At the corridor dock, the front
 * glass at the last Z row retracts. The legacy 6-wide live motor keeps its
 * old shape and offset until a deliberate save migration is implemented. */
public final class PhysicalCabinEnvelope {
    private PhysicalCabinEnvelope() {}
    public enum Part { FLOOR, ROOF, GLASS }
    public record Cell(int dx,int dy,int dz) {}
    public static Map<Cell,Part> shape(int offset){
        return shape(LiftCabinProfile.of(RoomTemplate.Kind.ELEVATOR_PHYSICAL),offset);
    }
    public static Map<Cell,Part> shape(LiftCabinProfile profile,int offset){
        Objects.requireNonNull(profile);
        if(offset<0||offset>profile.dockOffset())throw new IllegalArgumentException("invalid dock offset");
        int w=profile.movingFloorWidth();
        LinkedHashMap<Cell,Part> result=new LinkedHashMap<>();
        for(int x=0;x<w;x++)for(int z=0;z<profile.depth();z++){
            result.put(new Cell(x,0,z),Part.FLOOR);
            result.put(new Cell(x,GridLiftCabin.ROOF_DY,z),Part.ROOF);
        }
        for(int y=1;y<GridLiftCabin.ROOF_DY;y++){
            if(profile.movingSideGlass()){
                // Legacy pilot only: side-wall columns plus external glass ends.
                for(int z=0;z<profile.depth();z++){
                    result.put(new Cell(0,y,z),Part.GLASS);
                    result.put(new Cell(w-1,y,z),Part.GLASS);
                }
                for(int x=1;x<w-1;x++){
                    if(offset>0)result.put(new Cell(x,y,-1),Part.GLASS);
                    if(offset<profile.dockOffset())result.put(new Cell(x,y,profile.depth()),Part.GLASS);
                }
            }else{
                // New shaft: rear/front glass within the FOUR-Z deck. At
                // the dock the front glass vanishes, not the supporting floor.
                for(int x=0;x<w;x++){
                    result.put(new Cell(x,y,0),Part.GLASS);
                    if(offset<profile.dockOffset())result.put(new Cell(x,y,profile.depth()-1),Part.GLASS);
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }
    public static boolean interior(LiftCabinProfile profile,int dx,int dy,int dz){
        return dx>=profile.standingStartX()&&dx<profile.standingStartX()+profile.standingWidth()
            &&dz>=profile.standingStartZ()&&dz<profile.standingStartZ()+profile.standingDepth()
            &&dy>0&&dy<GridLiftCabin.ROOF_DY;
    }
    public static boolean interior(int dx,int dy,int dz){
        return interior(LiftCabinProfile.of(RoomTemplate.Kind.ELEVATOR_PHYSICAL),dx,dy,dz);
    }
}
