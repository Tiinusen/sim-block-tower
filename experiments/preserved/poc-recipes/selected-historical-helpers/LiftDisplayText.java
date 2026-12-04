package com.simblocktower.core;

import java.util.*;

/** Compact hall labels. Floor zero is the lobby, matching the destination UI. */
public final class LiftDisplayText {
    private LiftDisplayText(){}
    public static String floorLabel(int floor){return LiftStopRules.label(floor);}
    public static String hallTitle(int floor){return floor==0?"Lobby":"Floor "+floorLabel(floor);}
    /** Legacy boards are accepted only by the adapter at a registered, waxed site. */
    public static boolean recognizedTitle(String title,int floor){return "SimTower".equals(title)||hallTitle(floor).equals(title);}
    public static String cabinLabel(char cabin,int floor){
        if(cabin<'A'||cabin>'H')throw new IllegalArgumentException("cabin letter must be A..H");
        return cabin+(floor==0?"L":floorLabel(floor));
    }
    /** Null position denotes an owned but physically dormant car, not a car at the hall. */
    public static Map<Character,Integer> carPositions(ElevatorSystem.Shaft shaft){
        Map<Character,Integer> result=new LinkedHashMap<>();
        for(int i=0;i<shaft.cars.size();i++){
            var car=shaft.cars.get(i);
            result.put((char)('A'+i),car.fleetMaterialized?car.currentFloor():null);
        }
        return result;
    }
    /** Four sign lines: fixed hall floor, two car rows, operational status. */
    public static List<String> hallLines(int hallFloor,Map<Character,Integer> cars,
                                         boolean stopActive,boolean blocked,int waiting){
        StringJoiner upper=new StringJoiner(" "),lower=new StringJoiner(" ");
        for(var entry:new TreeMap<>(cars).entrySet()){
            char car=entry.getKey();Integer floor=entry.getValue();
            String label=floor==null?car+"-":cabinLabel(car,floor);
            if(car<='D')upper.add(label);else lower.add(label);
        }
        String row2=upper.toString(),row3=lower.toString();
        if(cars.isEmpty())row2="NO CABIN";
        String status=!stopActive?"STOP OFF":blocked?"OUT OF ORDER":"Queue "+Math.max(0,waiting);
        return List.of(hallTitle(hallFloor),row2,row3,status);
    }
    /** Compatibility for old single-car display tests and callers. */
    public static List<String> hallLines(boolean installed,boolean stopActive,int floor,String state,int waiting){
        return hallLines(floor,installed?Map.of('A',floor):Map.of(),stopActive,
            "BLOCKED".equals(state),waiting);
    }
    public static List<String> hallLines(Map<Character,Integer> cars,boolean stopActive,boolean blocked,int waiting){
        return hallLines(0,cars,stopActive,blocked,waiting);
    }
}
