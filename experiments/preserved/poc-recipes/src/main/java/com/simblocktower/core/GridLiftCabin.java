package com.simblocktower.core;

import java.util.*;

/** Server-ticked, discrete 4x2 cabin for a NEW, verified 6-wide pilot shaft.
 * Each floor is five cells tall: deck Y0, three air cells Y1-Y3, roof Y4.
 * No boat, virtual travel or display-entity collision shortcuts are allowed.
 * The Minecraft port must atomically move 8 real floor blocks, 8 roof blocks,
 * 12 side-glass blocks, and the appropriate front/rear glass partitions,
 * AND the registered occupants by ONE block. The 2x2 central standing area
 * remains genuinely empty for the 3 body-height layers.
 *
 * All fixed shaft walls and glass remain stationary. The two rear Z lanes are immediately behind the fixed glass (Z1-Z2);
 * the dock lane is entered only after vertical movement has stopped.
 */
public final class GridLiftCabin {
    public static final int WIDTH=4,DEPTH=2,ROOF_DY=4,TRAVEL_Z=1,DOCK_OFFSET=10;
    public static final int STEP_TICKS=8,DWELL_TICKS=60,BOARDING_LIMIT_TICKS=240;
    /** Prevent a blocked doorway from holding an entire cabin forever. */
    public static final int DOORWAY_BLOCK_LIMIT_TICKS=400;
    public enum State { PARKED_CLOSED, BOARDING, CLOSING, UNDOCKING, TRAVELING, DOCKING, BLOCKED }
    public record Pose(int y,int zOffset) {}
    public interface WorldPort {
        boolean doorwayClear(int floor);
        /** A traffic reservation WAIT is not a mechanical failure. */
        default boolean canStep(Pose from,Pose to){return true;}
        boolean doors(int floor,boolean open);
        /** Validates loaded chunks, free volume, real platform and all riders.
         * World adapter must roll back partial mutations on failure. */
        boolean step(Pose from,Pose to,Set<UUID>riders);
    }
    private final int baseY,minFloor,maxFloor;
    private final LiftPassengerQueue queue;
    private final int dockOffset,downOffset,stepTicks; // vertical cadence; horizontal uses STEP_TICKS
    private int laneOffset;
    private final int maxVerticalSpeed;
    private int verticalSteps,walkAllowance,departureDelayTicks,departureCountdown=-1;
    private int y,zOffset,stepTimer,hold,boardingTicks,doorwayBlockedTicks;
    private State state=State.PARKED_CLOSED;
    private String error="";
    private Integer parkingFloor;
    private Deque<Integer> fixedRoute;
    public void scheduleRoute(Collection<Integer> stops){
        if(state!=State.PARKED_CLOSED||!docked())throw new IllegalStateException("Route changes only at a closed dock");
        fixedRoute=new ArrayDeque<>(); Integer prev=null;
        for(int f:stops){if(f<minFloor||f>maxFloor)throw new IllegalArgumentException("Route stop outside shaft");if(!Objects.equals(prev,f))fixedRoute.add(f);prev=f;}
    }
    /** Extra calls may use a reserved pickup/drop pair, never introduce a turn. */
    public boolean acceptsReservedRide(int from,int to){
        if(fixedRoute==null||state==State.BLOCKED||from==to)return false;
        boolean pickup=false;int last=from,dir=Integer.signum(to-from);
        for(int f:fixedRoute){
            if(!pickup){if(f==from){pickup=true;last=f;}continue;}
            if(Integer.signum(f-last)!=dir)return false;
            if(f==to)return true;last=f;
        }
        return false;
    }
    /** Offer a new same-direction pickup before the end of the current
     * monotone leg. Leave enough physical distance for staged braking. */
    public List<Integer> previewTravelInsertion(int from,int to){
        if(state!=State.TRAVELING||fixedRoute==null||fixedRoute.isEmpty()||from==to)return List.of();
        int targetY=baseY+fixedRoute.peek()*Geometry.FLOOR_PITCH,dir=Integer.signum(targetY-y);
        if(dir==0||Integer.signum(to-from)!=dir)return List.of();
        int fromY=baseY+from*Geometry.FLOOR_PITCH;
        if(dir*(fromY-y)<=0)return List.of();
        int braking=Math.max(2,2*(Math.min(Math.max(1,maxVerticalSpeed),1+verticalSteps/2)-1)+2);
        if(dir*(fromY-targetY)<0&&Math.abs(fromY-y)<braking)return List.of();
        List<Integer> original=new ArrayList<>(fixedRoute);int end=0;
        while(end+1<original.size()&&Integer.signum(original.get(end+1)-original.get(end))==dir)end++;
        if(dir*(to-original.get(end))>0)return List.of();
        SortedSet<Integer> merged=new TreeSet<>(dir>0?Comparator.<Integer>naturalOrder():Comparator.<Integer>reverseOrder());
        merged.addAll(original.subList(0,end+1));merged.add(from);merged.add(to);
        List<Integer> result=new ArrayList<>(merged);result.addAll(original.subList(end+1,original.size()));
        if(result.equals(original))return List.of();return List.copyOf(result);
    }
    /** Called only after the dispatcher has proven a replacement reservation
     * from this exact committed pose. No movement or teleport here. */
    public void installTravelInsertion(int from,int to,List<Integer> route){
        if(route.isEmpty()||!route.equals(previewTravelInsertion(from,to)))throw new IllegalStateException("Stale travel insertion");
        fixedRoute=new ArrayDeque<>(route);
    }
    /** The last service sweep is complete; continuing at a physically closed
     * dock can avoid an unnecessary return-home/despawn cycle. */
    public boolean canRenewAtDock(int oldHome){
        return fixedRoute!=null&&docked()&&(state==State.PARKED_CLOSED||state==State.UNDOCKING)
            &&queue.waitingCount()==0&&queue.riding().isEmpty()&&(fixedRoute.isEmpty()||fixedRoute.size()==1&&fixedRoute.peek()==oldHome);
    }
    public void installDockContinuation(int oldHome,List<Integer> route){
        if(!canRenewAtDock(oldHome))throw new IllegalStateException("Cannot renew a loaded or moving car");
        state=State.PARKED_CLOSED;stepTimer=0;verticalSteps=0;scheduleRoute(route);
    }
    public boolean routeComplete(){return fixedRoute!=null&&fixedRoute.isEmpty()&&state==State.PARKED_CLOSED&&docked();}
    private boolean serviceNeededHere(){return queue.riding().stream().anyMatch(t->t.to()==floor())||!queue.waitingAt(floor()).isEmpty();}
    private void finishFixedStop(){if(fixedRoute!=null&&Objects.equals(fixedRoute.peek(),floor()))fixedRoute.remove();}
    private boolean skipFixedEmptyStop(){
        if(fixedRoute==null||!Objects.equals(fixedRoute.peek(),floor())||serviceNeededHere())return false;
        finishFixedStop();state=State.PARKED_CLOSED;return true;
    }
    public GridLiftCabin(int baseY,int minFloor,int maxFloor,int initialFloor,LiftPassengerQueue queue){
        this(baseY,minFloor,maxFloor,initialFloor,queue,DOCK_OFFSET,0);
    }
    public GridLiftCabin(int baseY,int minFloor,int maxFloor,int initialFloor,LiftPassengerQueue queue,int dockOffset,int downOffset){
        this(baseY,minFloor,maxFloor,initialFloor,queue,dockOffset,downOffset,STEP_TICKS);
    }
    public GridLiftCabin(int baseY,int minFloor,int maxFloor,int initialFloor,LiftPassengerQueue queue,int dockOffset,int downOffset,int stepTicks){
        this(baseY,minFloor,maxFloor,initialFloor,queue,dockOffset,downOffset,stepTicks,0);
    }
    public GridLiftCabin(int baseY,int minFloor,int maxFloor,int initialFloor,LiftPassengerQueue queue,int dockOffset,int downOffset,int stepTicks,int maxVerticalSpeed){
        if(stepTicks<1||maxVerticalSpeed<0||maxVerticalSpeed>6)throw new IllegalArgumentException("invalid step cadence");
        this.stepTicks=stepTicks;this.maxVerticalSpeed=maxVerticalSpeed;
        this.dockOffset=dockOffset;this.downOffset=downOffset;this.zOffset=dockOffset;
        if(minFloor<Geometry.MIN_BASEMENT_FLOOR||maxFloor<=minFloor||initialFloor<minFloor||initialFloor>maxFloor)
            throw new IllegalArgumentException("unsupported physical shaft");
        this.baseY=baseY;this.minFloor=minFloor;this.maxFloor=maxFloor;
        this.y=baseY+initialFloor*Geometry.FLOOR_PITCH;
        this.queue=Objects.requireNonNull(queue);
    }
    public int stepTicks(){return stepTicks;}
    public int dockingStepTicks(){return STEP_TICKS;}
    public void setDepartureDelaySeconds(int seconds){if(seconds<0||seconds>60)throw new IllegalArgumentException("departure delay");departureDelayTicks=seconds*20;}
    public Pose pose(){return new Pose(y,zOffset);}
    public int floor(){return Math.floorDiv(y-baseY,Geometry.FLOOR_PITCH);}
    public State state(){return state;}
    public String error(){return error;}
    public boolean doorsOpen(){return state==State.BOARDING;}
    public boolean docked(){return zOffset==dockOffset&&Math.floorMod(y-baseY,Geometry.FLOOR_PITCH)==0;}
    /** Only real boarding or exit completion calls this method. Each newly
     * handled traveller deserves a full boarding window; otherwise visitor B
     * can time out because visitor A used most of the shared initial timer. */
    public void boardingActivity(){if(state==State.BOARDING){
        hold=DWELL_TICKS;boardingTicks=0;walkAllowance=0;departureCountdown=-1;
    }}
    /** A real walker passing a long queue should not lose their ticket just
     * because they are farther than the old front-of-line boarding deadline.
     * Only physical progress buys time, and every head has a finite budget. */
    public void boardingWalkProgress(){
        if(state==State.BOARDING&&fixedRoute!=null&&walkAllowance<Math.min(4096,queue.maxWaiting()*8L+100)){
            walkAllowance++;boardingTicks=Math.max(0,boardingTicks-1);
        }
    }
    /** Restore ONLY an empty, stationary dock. Never resume a mid-flight cabin
     * without a complete persisted rider manifest. */
    public void restoreParkedFloor(int floor){
        if(state!=State.PARKED_CLOSED||!queue.riding().isEmpty()||!queue.requestedStops().isEmpty()
            ||floor<minFloor||floor>maxFloor)
            throw new IllegalStateException("unsafe elevator restart");
        y=baseY+floor*Geometry.FLOOR_PITCH;
        zOffset=dockOffset;
        stepTimer=hold=boardingTicks=doorwayBlockedTicks=0;
    }
    /** Adopt a saved physical pose for rescue only, never resume its old timetable. */
    public void restoreForRecovery(Pose saved){
        if(state!=State.PARKED_CLOSED||!queue.riding().isEmpty()||!queue.requestedStops().isEmpty()
            ||saved.y()<baseY+minFloor*Geometry.FLOOR_PITCH||saved.y()>baseY+maxFloor*Geometry.FLOOR_PITCH
            ||saved.zOffset()<0||saved.zOffset()>dockOffset
            ||saved.zOffset()!=0&&saved.zOffset()!=downOffset&&Math.floorMod(saved.y()-baseY,Geometry.FLOOR_PITCH)!=0)
            throw new IllegalStateException("Invalid saved cabin pose");
        y=saved.y();zOffset=saved.zOffset();fail("Recovering saved physical cabin");
    }
    /** Move an EMPTY car away from a disabled station to an enabled one.
     * The request uses normal vertical movement and never instant reposition.
     */
    public void parkAt(int floor){
        if(floor<minFloor||floor>maxFloor)throw new IllegalArgumentException("unreachable parking floor");
        parkingFloor=floor;
    }
    /** Install a fall-back station ONCE when all live calls disappear mid-run.
     * Never overwrite an intentional parking target every server tick: changing
     * targets with the passing floor would make a car hunt indefinitely.
     */
    public void parkIfUnassigned(int floor){
        if(parkingFloor==null)parkAt(floor);
    }
    private OptionalInt nextPlannedStop(){
        if(fixedRoute!=null)return fixedRoute.isEmpty()?OptionalInt.empty():OptionalInt.of(fixedRoute.peek());
        OptionalInt next=queue.nextStop(floor(),full());
        if(next.isPresent())return next;
        if(parkingFloor!=null){
            if(docked()&&floor()==parkingFloor&&state==State.PARKED_CLOSED){parkingFloor=null;return OptionalInt.empty();}
            return OptionalInt.of(parkingFloor);
        }
        return OptionalInt.empty();
    }
    private boolean full(){return queue.riding().size()>=queue.capacity();}
    /** Called only when the door has actually been inspected; an obstructed
     * opening can eventually become clear, but NEVER spin without a deadline.
     * A failed motor is then handled by the runtime's passenger rescue logic.
     */
    private boolean doorwayBlocked(WorldPort world){
        if(world.doorwayClear(floor())){
            doorwayBlockedTicks=0;
            return false;
        }
        if(++doorwayBlockedTicks>DOORWAY_BLOCK_LIMIT_TICKS)
            fail("Doorway at floor "+floor()+" remained occupied; lift halted safely");
        return true;
    }
    /** Controller-level emergency brake; never alter physical world cells. */
    public void emergencyStop(String reason){fail(reason);}
    /** Emergency adapter commits the exact pose only AFTER a verified physical
     * transaction. Normal timetable remains permanently cancelled. */
    public void commitEmergencyStep(Pose from,Pose to){
        if(state!=State.BLOCKED||!pose().equals(from)||Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())!=1
            ||to.y()<baseY+minFloor*Geometry.FLOOR_PITCH||to.y()>baseY+maxFloor*Geometry.FLOOR_PITCH
            ||to.zOffset()<0||to.zOffset()>dockOffset)throw new IllegalStateException("Invalid emergency step");
        y=to.y();zOffset=to.zOffset();
    }
    private void fail(String why){error=why;state=State.BLOCKED;}
    public void tick(WorldPort world){
        Objects.requireNonNull(world);
        if(state==State.BLOCKED)return;
        if(state==State.PARKED_CLOSED){
            if(!docked()){fail("parked away from door");return;}
            OptionalInt next=nextPlannedStop();
            if(next.isEmpty())return;
            if(next.getAsInt()==floor()){
                if(skipFixedEmptyStop())return;
                // Opening removes blocks; ordinary corridor traffic is no obstruction.
                doorwayBlockedTicks=0;
                if(!world.doors(floor(),true)){
                    fail("door actuator failed at floor "+floor());return;
                }
                state=State.BOARDING;hold=DWELL_TICKS;boardingTicks=0;walkAllowance=0;departureCountdown=-1;return;
            }
            laneOffset=next.getAsInt()<floor()?downOffset:0;
            state=State.UNDOCKING;stepTimer=0;verticalSteps=0;return;
        }
        if(state==State.BOARDING){
            boardingTicks++;
            if(hold>0){hold--;return;}
            // The visible queue has priority; give a finite window for the
            // head passenger to walk into the cabin, but do not deadlock a
            // car indefinitely if that person is stuck.
            if(fixedRoute!=null&&queue.riding().stream().anyMatch(t->t.to()==floor())){
                if(boardingTicks>BOARDING_LIMIT_TICKS){fail("Passenger could not exit at planned stop");return;}
                hold=10;return;
            }
            if(!full()&&!queue.waitingAt(floor()).isEmpty()){
                if(boardingTicks<BOARDING_LIMIT_TICKS){hold=20;return;}
                // A blocked head cannot hold the shared physical car forever.
                // Cancel ONLY that stalled waiting ticket; everybody else
                // retains FIFO priority and can try to board immediately.
                queue.cancelWaiting(queue.waitingAt(floor()).getFirst().rider());
                boardingTicks=0;walkAllowance=0; // the NEXT eligible head gets an independent deadline
                hold=10;return;
            }
            if(departureDelayTicks>0){if(departureCountdown<0)departureCountdown=departureDelayTicks;if(departureCountdown>0){departureCountdown--;return;}}
            if(doorwayBlocked(world)){hold=1;return;}
            state=State.CLOSING;
        }
        if(state==State.CLOSING){
            if(doorwayBlocked(world)){
                if(state!=State.BLOCKED){state=State.BOARDING;hold=1;}
                return;
            }
            if(!world.doors(floor(),false)){fail("doors did not close");return;}
            finishFixedStop();
            OptionalInt next=nextPlannedStop();
            laneOffset=next.isPresent()&&next.getAsInt()<floor()?downOffset:0;
            state=next.isPresent()?State.UNDOCKING:State.PARKED_CLOSED;
            stepTimer=0;verticalSteps=0;return;
        }
        int cadence=state==State.TRAVELING?stepTicks:dockingStepTicks();
        if(state==State.TRAVELING&&maxVerticalSpeed>0){
            OptionalInt target=nextPlannedStop();
            if(target.isPresent()){
                int left=Math.abs(baseY+target.getAsInt()*Geometry.FLOOR_PITCH-y);
                if(left>0)cadence=LiftSpeedProfile.ticks(verticalSteps,left,maxVerticalSpeed);
            }
        }
        if(stepTimer++<cadence-1)return;
        stepTimer=0;
        Pose from=pose(),to;
        switch(state){
            case UNDOCKING -> {
                if(zOffset<=laneOffset){state=State.TRAVELING;return;}
                to=new Pose(y,zOffset-1);
            }
            case TRAVELING -> {
                if(zOffset!=laneOffset){fail("vertical motion while docked");return;}
                OptionalInt next=nextPlannedStop();
                if(next.isEmpty()){fail("no remaining destination during flight");return;}
                int goal=baseY+next.getAsInt()*Geometry.FLOOR_PITCH;
                if(y==goal){state=State.DOCKING;return;}
                to=new Pose(y+Integer.signum(goal-y),zOffset);
                if(to.y()<baseY+minFloor*Geometry.FLOOR_PITCH
                    ||to.y()>baseY+maxFloor*Geometry.FLOOR_PITCH){fail("out of shaft bounds");return;}
            }
            case DOCKING -> {
                OptionalInt revised=nextPlannedStop();
                if(revised.isEmpty()||revised.getAsInt()!=floor()){
                    // Stop withdrawn during horizontal approach: back out
                    // without opening its doors or inventing an arrival.
                    state=State.UNDOCKING;
                    return;
                }
                if(zOffset>=dockOffset){
                    if(skipFixedEmptyStop())return;
                    if(fixedRoute==null&&queue.nextStop(floor(),full()).isEmpty()&&Objects.equals(parkingFloor,floor())){
                        parkingFloor=null;state=State.PARKED_CLOSED;return;
                    }
                    doorwayBlockedTicks=0;
                    if(!world.doors(floor(),true)){
                        fail("door actuator failed while docking at floor "+floor());return;
                    }
                    state=State.BOARDING;hold=DWELL_TICKS;boardingTicks=0;walkAllowance=0;departureCountdown=-1;return;
                }
                to=new Pose(y,zOffset+1);
            }
            default -> {return;}
        }
        Set<UUID>riders=new LinkedHashSet<>();
        for(LiftPassengerQueue.Ticket t:queue.riding())riders.add(t.rider());
        if(!world.canStep(from,to)){stepTimer=cadence-1;return;} // cadence already elapsed; retry permit next tick
        if(!world.step(from,to,Collections.unmodifiableSet(riders))){fail("physical block step failed");return;}
        y=to.y();zOffset=to.zOffset();
        if(from.y()!=to.y())verticalSteps++;
        if(state==State.UNDOCKING&&zOffset==laneOffset)state=State.TRAVELING;
        if(state==State.TRAVELING&&Math.floorMod(y-baseY,Geometry.FLOOR_PITCH)==0){
            // Stops are determined by people who actually boarded as well as
            // unserved hallway calls, not a single passenger's destination.
            OptionalInt next=nextPlannedStop();
            if(next.isPresent()&&next.getAsInt()==floor())state=State.DOCKING;
        }
        if(state==State.DOCKING&&zOffset==dockOffset){
            if(skipFixedEmptyStop())return;
            if(fixedRoute==null&&queue.nextStop(floor(),full()).isEmpty()&&Objects.equals(parkingFloor,floor())){
                parkingFloor=null;state=State.PARKED_CLOSED;return;
            }
            // Opening removes the door blocks. Only CLOSING needs a clear threshold.
            doorwayBlockedTicks=0;
            if(!world.doors(floor(),true)){
                fail("door actuator failed at destination floor "+floor());return;
            }
            state=State.BOARDING;hold=DWELL_TICKS;boardingTicks=0;walkAllowance=0;departureCountdown=-1;
        }
    }
}
