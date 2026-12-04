package com.simblocktower.core;

import com.simblocktower.core.RoomTemplate.Kind;

/** Shared cabin geometry. X is the tower width axis (stone shaft sides),
 * Z is the horizontal travel axis (rear window to corridor doors).
 * New cars occupy 1/2/3 X by FOUR Z cells, of which the middle TWO Z cells
 * are free. The two G ends are the only moving walls. The 6-wide pilot
 * retains its original profile exclusively for legacy worlds. */
public record LiftCabinProfile(Kind kind,int roomWidth,int standingWidth,
        int movingFloorWidth,int depth,int height,int doorColumns,
        boolean movingSideGlass,int maxCars) {
    public LiftCabinProfile {
        if(kind==null||!kind.isElevator()||kind.legacyDoubleElevator()||roomWidth!=kind.width
            ||standingWidth<1||height!=5||doorColumns!=standingWidth||maxCars!=8)
            throw new IllegalArgumentException("unsupported cabin shape");
        boolean pilot=kind==Kind.ELEVATOR_PHYSICAL;
        int expectedWidth=switch(kind){
            case ELEVATOR_SERVICE->1;case ELEVATOR_STANDARD,ELEVATOR_PHYSICAL->2;
            case ELEVATOR_EXPRESS->3;default->throw new IllegalArgumentException("unsupported cabin");};
        if(standingWidth!=expectedWidth||movingSideGlass!=pilot
            ||depth!=(pilot?2:4)||movingFloorWidth!=(pilot?4:standingWidth)
            ||movingFloorWidth+2!=roomWidth)
            throw new IllegalArgumentException("invalid moving envelope vs fixed shaft walls");
    }
    public static LiftCabinProfile of(Kind kind){
        return switch(kind){
            case ELEVATOR_SERVICE -> new LiftCabinProfile(kind,3,1,1,4,5,1,false,8);
            case ELEVATOR_STANDARD -> new LiftCabinProfile(kind,4,2,2,4,5,2,false,8);
            case ELEVATOR_EXPRESS -> new LiftCabinProfile(kind,5,3,3,4,5,3,false,8);
            case ELEVATOR_PHYSICAL -> new LiftCabinProfile(kind,6,2,4,2,5,2,true,8);
            default -> throw new IllegalArgumentException("no new physical cabin profile for "+kind);
        };
    }
    /** Historical fixed vertical cadence (legacy and constructor compatibility).
     * Live fleets use maxVerticalSpeed plus LiftSpeedProfile for the entire
     * vertical leg. Docking and emergency motion remain eight ticks/block. */
    public int stepTicks(){return switch(kind){
        case ELEVATOR_SERVICE,ELEVATOR_STANDARD -> 4;
        case ELEVATOR_EXPRESS -> 2;
        default -> GridLiftCabin.STEP_TICKS;
    };}
    /** SimTower 1.1 standard/express capacities, with the deliberately smaller
     * Minecraft service cabin (11 seats). Geometry is not a passenger count. */
    public int passengerCapacity(){return switch(kind){
        case ELEVATOR_SERVICE -> 11;
        case ELEVATOR_STANDARD -> 21;
        case ELEVATOR_EXPRESS -> 42;
        default -> standingWidth;
    };}
    public int maxVerticalSpeed(){return switch(kind){
        case ELEVATOR_SERVICE,ELEVATOR_STANDARD -> 2;
        case ELEVATOR_EXPRESS -> 6;
        default -> 1;
    };}
    public int standingDepth(){return 2;}
    public int standingStartX(){return movingSideGlass?1:0;}
    public int standingStartZ(){return movingSideGlass?0:1;}
    public int dockOffset(){return movingSideGlass?GridLiftCabin.DOCK_OFFSET:8;}
    public int movingCellCount(){return movingFloorWidth*depth*2;}
    public int standingCells(){return standingWidth*standingDepth();}
    /** Always leave one fixed stone wall on each side of the cabin. */
    public int movingStart(int roomLeft){return roomLeft+1;}
    public boolean fitsRoom(Kind room){return room==kind&&room.width==roomWidth;}
}
