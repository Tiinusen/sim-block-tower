package com.simblocktower.core;

/** Fail-closed zoning for a manually constructed lift inside a disabled station.
 * The rear two vertical movement rows are NEVER released for player edits.
 * The accessible dock has the complete five-level Y0..Y4 profile, so a
 * handmade cabin can actually have a roof four blocks above its floor.
 */
public final class LiftMaintenanceGeometry {
    private LiftMaintenanceGeometry(){}
    public static boolean editableDockCell(int x,int y,int z,int leftX,int frontZ,
            int baseY,int floor,boolean stopDisabled,boolean approachingOrDocked,
            boolean shutdownPending){
        return editableDockCell(x,y,z,leftX,frontZ,baseY,floor,stopDisabled,approachingOrDocked,shutdownPending,RoomTemplate.Kind.ELEVATOR_PHYSICAL);
    }
    public static boolean editableDockCell(int x,int y,int z,int leftX,int frontZ,int baseY,int floor,boolean stopDisabled,boolean approachingOrDocked,boolean shutdownPending,RoomTemplate.Kind kind){
        LiftCabinProfile profile=LiftCabinProfile.of(kind);
        if(!stopDisabled||approachingOrDocked||shutdownPending)return false;
        int floorY=baseY+floor*Geometry.FLOOR_PITCH;
        return x>=leftX+1&&x<=leftX+profile.movingFloorWidth()
            &&z>=frontZ+GridLiftCabin.TRAVEL_Z+(profile.movingSideGlass()?profile.depth():profile.dockOffset())
            &&z<=frontZ+GridLiftCabin.TRAVEL_Z+profile.dockOffset()+profile.depth()-1
            &&y>=floorY&&y<=floorY+GridLiftCabin.ROOF_DY;
    }
}
