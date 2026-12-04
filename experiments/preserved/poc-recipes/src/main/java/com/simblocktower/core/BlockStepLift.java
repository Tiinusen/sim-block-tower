package com.simblocktower.core;

import java.util.*;

/** A deliberate, one-block-at-a-time physical elevator pilot. The world port
 * must move real colliding blocks AND every secure occupant as one transaction.
 * This controller never regards a virtual simulator position as a completed trip.
 */
public final class BlockStepLift {
    /** Total cabin footprint is 4 blocks across X by 2 along Z (8 cells).
     * The inner 2x2 is free standing room; shaft walls are fixed, not moved.
     * A complete one-block step moves 8 floor cells at Y0 plus 8 roof cells at Y4.
     */
    public static final int WIDTH=4, DEPTH=2, INTERIOR_WIDTH=2, INTERIOR_DEPTH=2, ROOF_OFFSET=4;
    public record SurfaceCell(int dx,int dy,int dz) {}
    public static Set<SurfaceCell> movingCells(){
        LinkedHashSet<SurfaceCell> cells=new LinkedHashSet<>();
        for(int x=0;x<WIDTH;x++)for(int z=0;z<DEPTH;z++){
            cells.add(new SurfaceCell(x,0,z));
            cells.add(new SurfaceCell(x,ROOF_OFFSET,z));
        }
        return Collections.unmodifiableSet(cells);
    }
    public static final int STEP_DELAY_TICKS=8, DOOR_HOLD_TICKS=80;
    public enum State { STOPPED_OPEN, STOPPED_CLOSED, MOVING, BLOCKED }
    public interface WorldPort {
        boolean setDoors(int floor,boolean open);
        boolean doorwayClear(int floor);
        boolean canStep(int fromY,int toY);
        /** Commit blocks and riders in one block-sized movement, or return false.
         * Never advance simulation if only the render moved. */
        boolean stepBlocksAndOccupants(int fromY,int toY);
    }
    private final int baseY,minFloor,maxFloor;
    private final TreeSet<Integer> stops=new TreeSet<>();
    private int floorY,ticksAtStop,stepCooldown;
    private State state=State.STOPPED_CLOSED;
    private String blockedReason="";
    public BlockStepLift(int baseY,int minFloor,int maxFloor,int initialY){
        if(minFloor<0||maxFloor<=minFloor||maxFloor>=Geometry.MAX_FLOORS
                ||initialY<baseY+minFloor*Geometry.FLOOR_PITCH
                ||initialY>baseY+maxFloor*Geometry.FLOOR_PITCH)
            throw new IllegalArgumentException("invalid pilot shaft");
        this.baseY=baseY;this.minFloor=minFloor;this.maxFloor=maxFloor;floorY=initialY;
    }
    public int floorY(){return floorY;}
    public double floor(){return (floorY-baseY)/(double)Geometry.FLOOR_PITCH;}
    public int closestFloor(){return (int)Math.round(floor());}
    public boolean docked(){return Math.floorMod(floorY-baseY,Geometry.FLOOR_PITCH)==0
        &&(state==State.STOPPED_OPEN||state==State.STOPPED_CLOSED);}
    public State state(){return state;}
    public String blockedReason(){return blockedReason;}
    public SortedSet<Integer> stops(){return Collections.unmodifiableSortedSet(stops);}
    public void call(int floor){
        if(floor<minFloor||floor>maxFloor)throw new IllegalArgumentException("unserved floor");
        stops.add(floor);
    }
    public void acknowledgeBlockage(){
        if(state==State.BLOCKED){state=State.STOPPED_CLOSED;stepCooldown=0;blockedReason="";}
    }
    private void block(String message){blockedReason=message;state=State.BLOCKED;}
    public void tick(WorldPort world){
        Objects.requireNonNull(world);
        if(state==State.BLOCKED)return;
        if(state==State.STOPPED_OPEN){
            if(!stops.isEmpty()&&stops.first()==closestFloor())stops.pollFirst();
            if(stops.isEmpty()&&ticksAtStop++<DOOR_HOLD_TICKS)return;
            if(!world.doorwayClear(closestFloor()))return;
            if(!world.setDoors(closestFloor(),false)){block("doors did not close");return;}
            state=State.STOPPED_CLOSED;ticksAtStop=0;
        }
        if(state==State.STOPPED_CLOSED){
            if(stops.isEmpty())return;
            if(stops.contains(closestFloor())&&docked()){
                if(!world.doorwayClear(closestFloor())||!world.setDoors(closestFloor(),true)){
                    block("door opening blocked");return;
                }
                stops.remove(closestFloor());state=State.STOPPED_OPEN;return;
            }
            state=State.MOVING;stepCooldown=0;
        }
        if(state!=State.MOVING)return;
        if(stepCooldown++<STEP_DELAY_TICKS-1)return;
        stepCooldown=0;
        if(stops.isEmpty()){block("lost destination");return;}
        int nearest=stops.stream().min(Comparator.<Integer>comparingInt(f->Math.abs(baseY+f*Geometry.FLOOR_PITCH-floorY))
            .thenComparingInt(f->f)).orElseThrow();
        int goal=baseY+nearest*Geometry.FLOOR_PITCH;
        if(floorY==goal){
            state=State.STOPPED_CLOSED;
            if(!world.doorwayClear(nearest)||!world.setDoors(nearest,true)){
                block("destination doorway blocked");return;
            }
            stops.remove(nearest);state=State.STOPPED_OPEN;return;
        }
        int next=floorY+Integer.signum(goal-floorY); // precisely ONE world block
        if(!world.canStep(floorY,next)){block("shaft is obstructed or unloaded");return;}
        if(!world.stepBlocksAndOccupants(floorY,next)){block("physical step was not committed");return;}
        floorY=next; // only advance after the world transaction acknowledges success
        if(floorY==goal){
            state=State.STOPPED_CLOSED;
            if(!world.doorwayClear(nearest)||!world.setDoors(nearest,true)){
                block("destination doorway blocked");return;
            }
            stops.remove(nearest);state=State.STOPPED_OPEN;
        }
    }
}
