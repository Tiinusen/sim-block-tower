package com.simblocktower.core;

import java.util.*;

/**
 * A collision-agnostic, deterministic motion contract for ONE future physical
 * Minecraft cabin. This never moves players or visual entities: adapters must
 * supply a collision-supporting platform and acknowledge actual world motion.
 *
 * A cabin owns a 4 x 2 floor and roof, not moving side walls. Two inner X cells
 * are clear for passengers. The shaft walls are a permanent part of the tower.
 *
 * No arrival is declared when a vertical coordinate happens to equal a floor:
 * the passenger has to physically exit at the requested level while docked.
 */
public final class PhysicalLiftMotion {
    public static final int WIDTH=4, DEPTH=2, INTERIOR_HEIGHT=2;
    public static final double VERTICAL_STEP=0.125, HORIZONTAL_STEP=0.125;
    public static final int FLOOR_HEIGHT=Geometry.FLOOR_PITCH;
    public static final int DOOR_HOLD_TICKS=40;
    public static final int MAX_HOLD_TICKS=200;
    public static final int MAX_PASSENGERS=2; // physical pilot, NOT shaft simulation capacity
    public enum State { PARKED, VERTICAL, DOCKING, OPEN, CLOSING, UNDOCKING, SUSPENDED }
    public enum PassengerState { ONBOARD, ARRIVED, CANCELLED }
    public enum BlockReason { NONE, UNLOADED, SOLID_OBSTACLE, DOOR_OBSTRUCTED, PASSENGER_UNSAFE }
    public record Position(double y, double z) {}
    /** Floor/ceiling are the ONLY 16 moving block-shaped cells. Side glazing
     * and the cabin control panel are anchored to the static shaft wall. */
    public record CabinCell(int x,int y,int z,boolean roof) {}
    public static Set<CabinCell> movingSurfaceCells(){
        Set<CabinCell> cells=new LinkedHashSet<>();
        for(int x=0;x<WIDTH;x++)for(int z=0;z<DEPTH;z++){
            cells.add(new CabinCell(x,0,z,false));
            cells.add(new CabinCell(x,INTERIOR_HEIGHT+1,z,true));
        }
        return Collections.unmodifiableSet(cells);
    }
    public record Passenger(UUID id,int destination,PassengerState state) {}
    public record Snapshot(State state,double floor,double frontOffset,int targetFloor,boolean doorsOpen,
                           SortedSet<Integer> requestedStops,Map<UUID,Passenger> passengers,
                           BlockReason blocked,long ticks) {}

    /** Source of the actual world conditions: not guessed from visual previews. */
    public interface SafetyProbe {
        boolean worldLoaded(Position from,Position to);
        boolean sweptCabinVolumeClear(Position from,Position to);
        boolean cabinRidersSecure();
        boolean doorOpeningClear(int floor);
        /** Must move the colliding physical platform, not only a block display. */
        boolean moveRealPlatform(Position from,Position to);
        /** Return true only after actual door actuation succeeded. */
        boolean actuateDoors(int floor,boolean open);
    }

    private final int minFloor,maxFloor;
    private final SortedSet<Integer> stops=new TreeSet<>();
    private final Map<UUID,Passenger> passengers=new LinkedHashMap<>();
    private State state=State.PARKED;
    private State stateBeforeSuspension=State.PARKED;
    private BlockReason blocked=BlockReason.NONE;
    private double floor,frontOffset;
    private Integer targetFloor;
    private int dwell, obstructionTicks;
    private long ticks;

    /** 0 = travel lane. 4 = dock, aligned with corridor elevator doors. */
    public PhysicalLiftMotion(int minFloor,int maxFloor,int initialFloor){
        if(minFloor<0||maxFloor<=minFloor||maxFloor>=Geometry.MAX_FLOORS
                ||initialFloor<minFloor||initialFloor>maxFloor)
            throw new IllegalArgumentException("invalid physical shaft/floor");
        this.minFloor=minFloor;this.maxFloor=maxFloor;this.floor=initialFloor;
    }
    public int minFloor(){return minFloor;}
    public int maxFloor(){return maxFloor;}
    public State state(){return state;}
    public BlockReason blocked(){return blocked;}
    public Position position(){return new Position(floor*FLOOR_HEIGHT,frontOffset);}
    public double floor(){return floor;}
    public double frontOffset(){return frontOffset;}
    public boolean doorsOpen(){return state==State.OPEN;}
    public SortedSet<Integer> stops(){return Collections.unmodifiableSortedSet(stops);}
    public Map<UUID,Passenger> passengers(){return Collections.unmodifiableMap(passengers);}
    public long ticks(){return ticks;}
    public boolean isParked(){return state==State.PARKED&&passengers.isEmpty()&&stops.isEmpty();}
    public int dockedFloor(){
        if(state!=State.OPEN||Math.abs(Math.rint(floor)-floor)>1e-7||Math.abs(frontOffset-4)>1e-7)
            throw new IllegalStateException("Cabin has not docked");
        return (int)Math.rint(floor);
    }
    private void validateFloor(int f){if(f<minFloor||f>maxFloor)throw new IllegalArgumentException("unserved floor");}
    public void hallCall(int requested){validateFloor(requested);stops.add(requested);}

    /** A physical occupancy sensor must confirm entry BEFORE any floor is assigned. */
    public void board(UUID id,boolean observedInside){
        Objects.requireNonNull(id);
        if(!observedInside||state!=State.OPEN||passengers.size()>=MAX_PASSENGERS||passengers.containsKey(id))
            throw new IllegalStateException("No physically confirmed room in a docked cabin");
        passengers.put(id,new Passenger(id,dockedFloor(),PassengerState.ONBOARD));
    }
    public void chooseDestination(UUID id,int destination){
        validateFloor(destination);
        Passenger old=passengers.get(id);
        if(old==null||old.state()!=PassengerState.ONBOARD||state!=State.OPEN||destination==dockedFloor())
            throw new IllegalStateException("Destination requires a boarded passenger and a docked car");
        passengers.put(id,new Passenger(id,destination,PassengerState.ONBOARD));
        stops.add(destination);
    }
    /** A physically observed departure, never a simulated or visual arrival. */
    public PassengerState observeExit(UUID id,int floorObserved,boolean outsideCabin){
        Passenger rider=passengers.get(id);
        if(rider==null||rider.state()!=PassengerState.ONBOARD||!outsideCabin)
            throw new IllegalStateException("Passenger is still inside the cabin");
        // No outside sensor reading may complete a trip while the doors are closed.
        boolean delivered=state==State.OPEN&&dockedFloor()==floorObserved
            &&rider.destination()==floorObserved;
        passengers.remove(id);
        return delivered?PassengerState.ARRIVED:PassengerState.CANCELLED;
    }
    public void cancel(UUID id){passengers.remove(id);}
    public Snapshot snapshot(){
        return new Snapshot(state,floor,frontOffset,targetFloor==null?Integer.MIN_VALUE:targetFloor,
            doorsOpen(),Collections.unmodifiableSortedSet(new TreeSet<>(stops)),Map.copyOf(passengers),blocked,ticks);
    }
    /** Fail closed after unload: a suspended cabin cannot move until revalidated. */
    public void suspend(BlockReason why){
        if(why==BlockReason.NONE)throw new IllegalArgumentException("suspension needs reason");
        if(state!=State.SUSPENDED)stateBeforeSuspension=state;
        state=State.SUSPENDED;blocked=why;
    }
    public void resume(SafetyProbe probe){
        if(state!=State.SUSPENDED)return;
        Position p=position();
        if(!probe.worldLoaded(p,p)||!probe.sweptCabinVolumeClear(p,p)||!probe.cabinRidersSecure())return;
        // Preserve the exact interrupted operation, including a failed door
        // actuation at z=4. Restoring OPEN just because z=4 is unsafe.
        if(stateBeforeSuspension==State.OPEN){
            if(Math.abs(frontOffset-4)>1e-7||!probe.doorOpeningClear((int)Math.rint(floor))
                ||!probe.actuateDoors((int)Math.rint(floor),true))return;
        }
        blocked=BlockReason.NONE;
        state=stateBeforeSuspension;
    }
    private static double toward(double value,double goal,double step){
        return Math.abs(goal-value)<=step?goal:value+Math.copySign(step,goal-value);
    }
    private boolean canMove(Position next,SafetyProbe probe){
        Position old=position();
        if(!probe.worldLoaded(old,next)){suspend(BlockReason.UNLOADED);return false;}
        if(!probe.sweptCabinVolumeClear(old,next)){suspend(BlockReason.SOLID_OBSTACLE);return false;}
        if(!probe.cabinRidersSecure()){suspend(BlockReason.PASSENGER_UNSAFE);return false;}
        if(!probe.moveRealPlatform(old,next)){
            suspend(BlockReason.PASSENGER_UNSAFE);return false;
        }
        return true;
    }
    /** Advance by one actual server tick. World adapter must apply the proposed
     * movement to its physical, colliding platform on this SAME tick. */
    public void tick(SafetyProbe probe){
        Objects.requireNonNull(probe);ticks++;
        if(state==State.SUSPENDED)return;
        switch(state){
            case PARKED -> {
                if(stops.isEmpty())return;
                targetFloor=stops.first();
                state=Math.abs(floor-targetFloor)<1e-7?State.DOCKING:State.VERTICAL;
            }
            case VERTICAL -> {
                if(targetFloor==null){state=State.PARKED;break;}
                if(frontOffset!=0)throw new IllegalStateException("Vertical travel while docked");
                double next=toward(floor,targetFloor,VERTICAL_STEP);
                if(canMove(new Position(next*FLOOR_HEIGHT,frontOffset),probe)){
                    floor=next;
                    if(floor==targetFloor)state=State.DOCKING;
                }
            }
            case DOCKING -> {
                double next=toward(frontOffset,4,HORIZONTAL_STEP);
                if(canMove(new Position(floor*FLOOR_HEIGHT,next),probe)){
                    frontOffset=next;
                    if(frontOffset==4){
                        int at=(int)Math.rint(floor);
                        if(!probe.doorOpeningClear(at)||!probe.actuateDoors(at,true)){
                            suspend(BlockReason.DOOR_OBSTRUCTED);break;
                        }
                        stops.remove(at);state=State.OPEN;blocked=BlockReason.NONE;
                        dwell=DOOR_HOLD_TICKS;obstructionTicks=0;
                    }
                }
            }
            case OPEN -> {
                if(!probe.doorOpeningClear(dockedFloor())){
                    if(++obstructionTicks>=MAX_HOLD_TICKS)suspend(BlockReason.DOOR_OBSTRUCTED);
                    break;
                }
                obstructionTicks=0;
                if(dwell>0){dwell--;break;}
                // Riders waiting at their destination never count as arrived,
                // but a stuck rider must not freeze the entire shaft forever.
                state=State.CLOSING;
            }
            case CLOSING -> {
                if(!probe.doorOpeningClear((int)Math.rint(floor))){state=State.OPEN;dwell=DOOR_HOLD_TICKS;break;}
                if(!probe.actuateDoors((int)Math.rint(floor),false)){
                    suspend(BlockReason.DOOR_OBSTRUCTED);break;
                }
                state=State.UNDOCKING;
            }
            case UNDOCKING -> {
                double next=toward(frontOffset,0,HORIZONTAL_STEP);
                if(canMove(new Position(floor*FLOOR_HEIGHT,next),probe)){
                    frontOffset=next;
                    if(frontOffset==0){
                        targetFloor=stops.isEmpty()?null:stops.first();
                        state=targetFloor==null?State.PARKED:State.VERTICAL;
                    }
                }
            }
            default -> throw new IllegalStateException("unrecognized state "+state);
        }
    }
}
