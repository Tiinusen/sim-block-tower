package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.RoomTemplate.Kind;

/** Shared elevator-service contract, independent of Minecraft dialogs.
 * Floor zero is always the lobby. All lift kinds may serve B1, subject to
 * actual purchased stations and world limits. Express stops are lobby +
 * sky lobbies every 15 above ground; do NOT silently change this to even tens.
 */
public final class LiftStopRules {
    private LiftStopRules() {}
    public static final int EXPRESS_INTERVAL=15;
    public static boolean permitted(Kind kind,int floor){
        if(!kind.isElevator()||floor<Geometry.MIN_BASEMENT_FLOOR||floor>=Geometry.MAX_FLOORS)return false;
        if(kind.name().contains("EXPRESS"))return floor<=0||floor%EXPRESS_INTERVAL==0;
        return true;
    }
    public static SortedSet<Integer> filter(Kind kind,Collection<Integer> floors){
        TreeSet<Integer> result=new TreeSet<>();
        for(int f:floors)if(permitted(kind,f))result.add(f);
        return Collections.unmodifiableSortedSet(result);
    }
    public static int nextStop(Kind kind,int floor,int delta,int towerFloors){
        if(delta!=1&&delta!=-1)throw new IllegalArgumentException("direction");
        for(int f=floor+delta; f>=Geometry.MIN_BASEMENT_FLOOR&&f<towerFloors;f+=delta)
            if(permitted(kind,f))return f;
        throw new IllegalArgumentException("No further elevator stop");
    }
    public static boolean spanAllowed(Kind kind,int low,int high){
        return low<=high&&permitted(kind,low)&&permitted(kind,high)
            &&(kind==Kind.ELEVATOR_EXPRESS||kind==Kind.ELEVATOR_PHYSICAL||high-low+1<=30);
    }
    public static List<Integer> extension(Kind kind,int from,int delta,int towerFloors){
        if(delta==0)return List.of(from);
        int target=nextStop(kind,from,delta,towerFloors);
        List<Integer> result=new ArrayList<>();
        for(int f=from+delta;;f+=delta){result.add(f);if(f==target)break;}
        return result;
    }
    public static String label(int floor){
        if(floor<0)return "B"+(-floor);
        if(floor==0)return "LOB";
        return Integer.toString(floor);
    }
    /** Three characters maximum, even at the 100-floor world ceiling. */
    public static boolean validLabel(int floor){return label(floor).length()<=3;}
}
