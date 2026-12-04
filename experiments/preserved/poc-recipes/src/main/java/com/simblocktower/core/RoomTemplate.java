package com.simblocktower.core;

import java.util.*;
import static com.simblocktower.core.Geometry.*;

/** One canonical contract for ghost previews, block validation and construction. */
public final class RoomTemplate {
    private RoomTemplate() {}
    public enum Kind {
        OFFICE(9,400), HOTEL_SINGLE(4,200), HOTEL_DOUBLE(6,350), CONDO(16,800),
        FAST_FOOD(16,1000), RESTAURANT(24,2000), SHOP(12,800), SECURITY(9,700), LOBBY(12,500),
        ELEVATOR_STANDARD(4,600), ELEVATOR_SERVICE(3,800), ELEVATOR_EXPRESS(5,1200),
        ELEVATOR_STANDARD_DOUBLE(7,1100), ELEVATOR_SERVICE_DOUBLE(5,1400), ELEVATOR_EXPRESS_DOUBLE(9,2100),
        /** Appended AFTER the legacy enum values: saved ordinal data remains readable.
         * The 6-wide envelope has four ACTUALLY CLEAR X columns and two fixed
         * stone side walls. Old 4-wide shafts are never silently rewritten. */
        ELEVATOR_PHYSICAL(6,1600),
        // Append only. Existing save-file ordinals and treasury slots stay stable.
        HOTEL_SUITE(10,1000), HOUSEKEEPING(15,500), CINEMA(31,5000,2),
        PARTY_HALL(24,1000,2), MEDICAL_CENTER(26,5000), RECYCLING_CENTER(25,5000,2),
        PARKING_SPACE(4,30), PARKING_RAMP(16,500), METRO_STATION(30,10000,3),
        CATHEDRAL(28,30000,4);
        public final int originalFloors;
        Kind(int width,long price,int originalFloors){this.width=width;this.materialListPrice=price;this.originalFloors=originalFloors;}
        public final int width; public final long materialListPrice;
        Kind(int width,long price){this(width,price,1);}
        /** Deprecated identifiers remain at their original enum ordinals for legacy saves;
         * new games only offer the three single-shaft elevators. */
        public boolean legacyDoubleElevator(){return isElevator() && name().endsWith("_DOUBLE");}
        public boolean availableToBuild(){return !legacyDoubleElevator() && this!=ELEVATOR_PHYSICAL;}
        public static List<Kind> catalogue(){
            return Arrays.stream(values()).filter(Kind::availableToBuild).toList();
        }
        public boolean physicalElevator(){return isElevator()&&!legacyDoubleElevator();}
        public boolean fleetElevator(){return physicalElevator()&&this!=ELEVATOR_PHYSICAL;}
        public boolean isElevator(){return name().startsWith("ELEVATOR_");}
        public int shafts(){return name().endsWith("_DOUBLE")?2:1;}
        public int maxCars(){return isElevator()?8*shafts():0;}
    }
    public enum Material { AIR, GLASS, WALL, FLOOR, CEILING, DOOR, FURNITURE, CORE, ELEVATOR_GLASS, ELEVATOR_CAR, ELEVATOR_DOOR, FREE, STAIR, ESCALATOR, ENTRANCE_POST, ENTRANCE_BEAM }
    /** FREE means required air. AIR means unconstrained (only used for documentation). */
    public record Cell(int x,int y,int z,Material material) {}
    public static Map<Pos,Material> layout(Kind kind,int originX,int baseY,int floor) {
        int y0=floorY(baseY,floor);
        Map<Pos,Material> result=new TreeMap<>();
        if(kind.fleetElevator()){
            boolean stop=LiftStopRules.permitted(kind,floor);
            result.putAll(FleetShaftBlueprint.slice(kind,originX,0,y0,stop));
            if(stop) for(int x=originX;x<originX+kind.width;x++)for(int z=CORRIDOR_START_Z;z<=REAR_WALL_Z;z++){
                result.put(new Pos(x,y0,z),Material.FLOOR);
                result.put(new Pos(x,y0+4,z),Material.CEILING);
                for(int dy=1;dy<=3;dy++)result.put(new Pos(x,y0+dy,z),z==REAR_WALL_Z?Material.GLASS:Material.FREE);
            }
        }else if(kind.isElevator()) elevator(kind,originX,y0,result);else ordinary(kind,originX,y0,result);
        return Collections.unmodifiableMap(result);
    }
    private static void place(Map<Pos,Material> map,int x,int y,int z,Material m){map.put(new Pos(x,y,z),m);}
    /** Structural envelope and corridor remain strict; interior design is not debris.
     * The room classifier/quality scoring will be designed from actual snapshots later. */
    public static boolean decoratable(Kind kind,int dx,int dy,int dz){
        return !kind.isElevator()&&dx>0&&dx<kind.width-1&&dy>=1&&dy<=3&&dz>0&&dz<ROOM_BACK_Z;
    }
    public static boolean decoratable(TowerWorld.Tower tower,TowerWorld.Room room,Pos at){
        return decoratable(room.kind,at.x()-room.leftX,at.y()-floorY(tower.core.y(),room.floor),at.z()-tower.frontZ());
    }
    /** Preserve player-authored design materials for later classification, even if
     * the current strict structural validator marks a wall invalid. No corridor exemption. */
    public static boolean designOwned(TowerWorld.Tower tower,TowerWorld.Room room,Pos at){
        int dy=at.y()-floorY(tower.core.y(),room.floor),dz=at.z()-tower.frontZ();
        return !room.kind.isElevator()&&at.x()>=room.leftX&&at.x()<=room.rightX()
            &&dy>=0&&dy<5&&dz>=0&&dz<=ROOM_BACK_Z;
    }
    private static void ordinary(Kind k,int x0,int y0,Map<Pos,Material> m) {
        int width=k.width, middle=width/2;
        for(int x=0;x<width;x++) for(int z=0;z<=REAR_WALL_Z;z++){
            int wx=x0+x;
            place(m,wx,y0,z,Material.FLOOR);
            place(m,wx,y0+4,z,Material.CEILING);
            for(int y=1;y<=3;y++){
                Material v;
                if(z==0)v=Material.GLASS;
                else if(z==ROOM_BACK_Z)v=(x==middle && y<=2)?Material.DOOR:Material.WALL;
                else if(z==REAR_WALL_Z)v=Material.GLASS;
                else if((x==0||x==width-1)&&z<=ROOM_BACK_Z)v=Material.WALL;
                else if(z>=CORRIDOR_START_Z)v=Material.FREE;
                else v=Material.FREE;
                place(m,wx,y0+y,z,v);
            }
        }
        // Rooms reserve all 17 Z positions; z14-15 are shared free corridor, z16 is the shared GLASS rear facade.
    }
    private static final String STANDARD_WALL="VVVVVVVVVVVVVVFFV";
    private static final String STANDARD_BODY="GGKKGGKKFFFFFDFFV";
    private static final String EXPRESS_WALL="GVVVVVVVVVVVVVFFV";
    private static final String EXPRESS_BODY="GGKKGGKKFFFFFDFFV";
    private static void elevator(Kind k,int x0,int y0,Map<Pos,Material> m) {
        if(k==Kind.ELEVATOR_PHYSICAL){physicalElevator(x0,y0,m);return;}
        boolean express=k.name().contains("EXPRESS"); boolean dbl=k.shafts()==2;
        int rowHeight=express?3:k.name().contains("SERVICE")?1:2;
        String top=express?EXPRESS_WALL:STANDARD_WALL;
        String body=express?EXPRESS_BODY:STANDARD_BODY;
        List<String> rows=new ArrayList<>();rows.add(top);
        for(int section=0;section<(dbl?2:1);section++) {
            for(int i=0;i<rowHeight;i++)rows.add(body);
            rows.add(top);
        }
        if(rows.size()!=k.width)throw new IllegalStateException(k+" has "+rows.size()+" instead of "+k.width);
        for(int dx=0;dx<rows.size();dx++){
            String row=rows.get(dx);
            if(row.length()!=DEPTH)throw new IllegalStateException("wrong row length: "+row);
            for(int z=0;z<DEPTH;z++){
                char c=row.charAt(z);
                Material v=switch(c){case 'V'->Material.WALL;case 'G'->Material.ELEVATOR_GLASS;case 'K'->Material.ELEVATOR_CAR;case 'D'->Material.ELEVATOR_DOOR;case 'F'->Material.FREE;default->throw new IllegalArgumentException("cell "+c);};
                if(z==REAR_WALL_Z)v=Material.GLASS; // The common rear facade is see-through.
                for(int dy=1;dy<=3;dy++)place(m,x0+dx,y0+dy,z,(v==Material.ELEVATOR_CAR)?Material.FREE:
                    (v==Material.ELEVATOR_DOOR&&dy==3)?Material.WALL:v);
                // The 2x2 cabin passage is a void in the ROOM blueprint. The
                // registered shell provides safe end caps where no elevator
                // is connected. The batch constructor opens BOTH slabs of an
                // actual inter-floor connection, and never opens terminal ends.
                boolean movingShaft=(c=='K'&&(z==6||z==7));
                place(m,x0+dx,y0,z,movingShaft?Material.FREE:Material.FLOOR);
                place(m,x0+dx,y0+4,z,movingShaft?Material.FREE:Material.CEILING);
            }
        }
    }
    /** New collision-safe 6-X footprint, deliberately independent of the
     * historical 4-X standard shaft. 4 inner X by 2 Z cells are free for the
     * movable floor/roof. The stationary side walls occupy X edges 0 and 5.
     * A ten-block horizontal docking run reaches the corridor doors at Z13,
     * from the two rear travel rows directly behind the fixed glass at Z0.
     */
    private static void physicalElevator(int x0,int y0,Map<Pos,Material> m){
        for(int dx=0;dx<6;dx++)for(int z=0;z<DEPTH;z++){
            int x=x0+dx;
            boolean cabinLane=(dx>=1&&dx<=4&&z>=GridLiftCabin.TRAVEL_Z
                &&z<=GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+1);
            place(m,x,y0,z,cabinLane?Material.FREE:Material.FLOOR);
            place(m,x,y0+4,z,cabinLane?Material.FREE:Material.CEILING);
            for(int dy=1;dy<=3;dy++){
                Material material;
                if(z==0||z==REAR_WALL_Z)material=Material.GLASS;
                else if(z==CORRIDOR_START_Z||z==CORRIDOR_END_Z)material=Material.FREE;
                else if(dx==0||dx==5)material=Material.WALL;
                else if(z==ROOM_BACK_Z){
                    material=(dx==2||dx==3)&&dy<=2?Material.ELEVATOR_DOOR:Material.WALL;
                }else material=Material.FREE;
                place(m,x,y0+dy,z,material);
            }
        }
    }
    public static int cells(Kind k){return layout(k,0,0,0).size();}
}
