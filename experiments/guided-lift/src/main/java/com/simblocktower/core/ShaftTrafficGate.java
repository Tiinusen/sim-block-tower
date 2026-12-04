package com.simblocktower.core;

import java.util.*;
/**
 * Pure logical ownership of the ONE physical station dock per floor.
 * Cabin visuals are non-colliding: no global crossing mutex is needed.
 * Only an owned, empty, idle docked cabin may retire for another car.
 * Domain requests and physical leases belong to separate owners.
 */
public final class ShaftTrafficGate {
    private final Map<Integer,Integer> dock=new HashMap<>();
    public boolean tryDock(int floor,int car){
        Integer owner=dock.get(floor);
        if(owner!=null&&owner!=car)return false;
        dock.put(floor,car);return true;
    }
    public int dockOwner(int floor){return dock.getOrDefault(floor,-1);}
    public void releaseDock(int floor,int car){
        if(dock.getOrDefault(floor,-1)!=car)
            throw new IllegalStateException("dock lease stolen floor="+floor+" car="+car);
        dock.remove(floor);
    }
    public String status(){return new TreeMap<>(dock).toString();}
}
