package com.simblocktower.core;

import java.util.*;

/** Reusable server-tick movement monitor for any NPC role. Measures progress
 * from a stable anchor instead of comparing the last two positions. Tiny
 * oscillations must never reset a stuck-worker deadline. */
public final class NpcStallMonitor {
    public static final long STUCK_TICKS=60; // ~3 seconds at 20 TPS
    private static final double PROGRESS_DISTANCE_SQUARED=.55*.55;
    private record Observation(double x,double y,double z,long lastProgress){}
    private final Map<UUID,Observation> observations=new HashMap<>();
    public void reset(){observations.clear();}
    public void retain(Set<UUID> live){observations.keySet().retainAll(live);}
    public void forget(UUID id){observations.remove(id);}
    public void moved(UUID id,double x,double y,double z,long tick){
        observations.put(id,new Observation(x,y,z,tick));
    }
    public boolean stagnant(UUID id,double x,double y,double z,long tick){
        Observation old=observations.get(id);
        if(old==null||tick<old.lastProgress){moved(id,x,y,z,tick);return false;}
        double dx=x-old.x,dy=y-old.y,dz=z-old.z;
        if(dx*dx+dy*dy+dz*dz>=PROGRESS_DISTANCE_SQUARED){
            moved(id,x,y,z,tick);return false;
        }
        return tick-old.lastProgress>=STUCK_TICKS;
    }
}
