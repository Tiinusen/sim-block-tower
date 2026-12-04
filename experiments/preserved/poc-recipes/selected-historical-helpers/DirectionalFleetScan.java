package com.simblocktower.core;

import java.util.*;

/** Direction changes at a completed LANDING only. A missed or cancelled
 * pickup cannot reverse an in-flight cabin, and waiting on the opposite
 * side is never promoted over already boarded destinations ahead. */
public final class DirectionalFleetScan {
    public enum Direction{IDLE,UP,DOWN}
    private Direction direction=Direction.IDLE;
    private final TreeSet<Integer> pending=new TreeSet<>();
    private Integer committedEnd;
    public Direction direction(){return direction;}
    public SortedSet<Integer> pending(){return Collections.unmodifiableSortedSet(pending);}
    public void add(int floor){
        pending.add(floor);
        if(committedEnd!=null){
            if(direction==Direction.UP)committedEnd=Math.max(committedEnd,floor);
            if(direction==Direction.DOWN)committedEnd=Math.min(committedEnd,floor);
        }
    }
    public boolean remove(int floor){return pending.remove(floor);}
    /** A new run may depart only from a real completed floor. */
    public OptionalInt leaveDock(int floor){
        if(pending.contains(floor))return OptionalInt.of(floor);
        if(pending.isEmpty()){direction=Direction.IDLE;committedEnd=null;return OptionalInt.empty();}
        SortedSet<Integer> above=pending.tailSet(floor+1),below=pending.headSet(floor);
        if(direction==Direction.UP&&above.isEmpty()||direction==Direction.DOWN&&below.isEmpty())
            direction=Direction.IDLE; // reversing is allowed HERE, at a dock
        if(direction==Direction.IDLE){
            if(above.isEmpty())direction=Direction.DOWN;
            else if(below.isEmpty())direction=Direction.UP;
            else direction=above.first()-floor<=floor-below.last()?Direction.UP:Direction.DOWN;
        }
        committedEnd=direction==Direction.UP?pending.tailSet(floor+1).last()
            :pending.headSet(floor).first();
        return nextInDirection(floor);
    }
    /** Called by a motor while moving. Never changes its direction. */
    public OptionalInt nextInDirection(int currentFloor){
        if(direction==Direction.IDLE)return OptionalInt.empty();
        if(pending.contains(currentFloor))return OptionalInt.of(currentFloor);
        SortedSet<Integer> candidates=direction==Direction.UP?pending.tailSet(currentFloor+1)
            :pending.headSet(currentFloor);
        if(!candidates.isEmpty())return OptionalInt.of(direction==Direction.UP?candidates.first():candidates.last());
        // When every live call ahead was cancelled, complete the original
        // leg rather than reversing somewhere between stations.
        return committedEnd==null||direction==Direction.UP&&committedEnd<currentFloor
            ||direction==Direction.DOWN&&committedEnd>currentFloor
            ?OptionalInt.empty():OptionalInt.of(committedEnd);
    }
    /** Completing a stop never implies teleportation or passengers exiting. */
    public void arrivedAtLanding(int floor){
        pending.remove(floor);
        if(committedEnd!=null&&floor==committedEnd)committedEnd=null;
        if(pending.isEmpty()&&committedEnd==null)direction=Direction.IDLE;
    }
}
