package com.simblocktower.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.*;
import com.simblocktower.core.LiftCabinProfile;
import com.simblocktower.core.RoomTemplate.Kind;

/** Paired two-high IRON_DOOR facade, never a vanilla swing animation.
 * Vanilla neighbor updates can immediately delete the first half while the
 * other half has not been written yet. Apply the complete shape with client
 * notifications but deferred neighbor shape checks, then verify and rollback.
 * Coordinates are the actual two-column elevator entrance, local Y1 and Y2.
 */
public final class LiftIronDoorActuator {
    private LiftIronDoorActuator(){}
    /** Notify clients, skip intermediate shape-neighbor recalculation. */
    private static final int ATOMIC_DOOR_FLAGS=2|16;
    public enum Mode { OPEN, CLOSED, DAMAGED, OBSTRUCTED, UNLOADED }
    public static LinkedHashMap<BlockPos,BlockState> cells(ServerLevel level,int left,int floorY,int frontZ){
        return cells(level,left,floorY,frontZ,Kind.ELEVATOR_PHYSICAL);
    }
    public static LinkedHashMap<BlockPos,BlockState> cells(ServerLevel level,int left,int floorY,int frontZ,Kind kind){
        var profile=LiftCabinProfile.of(kind);
        int first=1+profile.standingStartX();
        LinkedHashMap<BlockPos,BlockState> cells=new LinkedHashMap<>();
        for(int dx=first;dx<first+profile.doorColumns();dx++)for(int dy=1;dy<=2;dy++){
            BlockPos pos=new BlockPos(left+dx,floorY+dy,frontZ+13);
            if(!level.isInWorldBounds(pos)||!level.hasChunkAt(pos))return new LinkedHashMap<>();
            cells.put(pos,level.getBlockState(pos));
        }
        return cells;
    }
    public static Mode mode(ServerLevel level,int left,int floorY,int frontZ){
        return mode(level,left,floorY,frontZ,Kind.ELEVATOR_PHYSICAL);
    }
    public static Mode mode(ServerLevel level,int left,int floorY,int frontZ,Kind kind){
        var found=cells(level,left,floorY,frontZ,kind);
        if(found.size()!=2*LiftCabinProfile.of(kind).doorColumns())return Mode.UNLOADED;
        boolean allAir=true,allDoors=true;
        for(var cell:found.entrySet()){
            BlockState state=cell.getValue();
            if(level.getBlockEntity(cell.getKey())!=null||(!state.isAir()
                &&!state.is(Blocks.IRON_DOOR)&&!state.is(Blocks.OAK_DOOR)))return Mode.OBSTRUCTED;
            allAir&=state.isAir();
            allDoors&=state.is(Blocks.IRON_DOOR)&&!Boolean.TRUE.equals(state.getValue(DoorBlock.OPEN));
        }
        if(allAir)return Mode.OPEN;
        if(allDoors)return Mode.CLOSED;
        return Mode.DAMAGED;
    }
    /** Only cells actually replaced by the door, not the public hallway. */
    public static net.minecraft.world.phys.AABB doorway(int left,int floorY,int frontZ,Kind kind){
        var profile=LiftCabinProfile.of(kind);
        int first=left+1+profile.standingStartX();
        return new net.minecraft.world.phys.AABB(first,floorY+1,frontZ+13,first+profile.doorColumns(),floorY+3,frontZ+14);
    }
    public static boolean doorwayClear(ServerLevel level,int left,int floorY,int frontZ,Kind kind){
        return level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,doorway(left,floorY,frontZ,kind),net.minecraft.world.entity.Entity::isAlive).isEmpty();
    }
    public static boolean apply(ServerLevel level,int left,int floorY,int frontZ,boolean open){
        return apply(level,left,floorY,frontZ,open,Kind.ELEVATOR_PHYSICAL);
    }
    public static boolean apply(ServerLevel level,int left,int floorY,int frontZ,boolean open,Kind kind){
        Mode beforeMode=mode(level,left,floorY,frontZ,kind);
        if(beforeMode==Mode.OBSTRUCTED||beforeMode==Mode.UNLOADED)return false;
        // Vanilla may report 'unchanged' as a failed setBlock call. A closed
        // four-half door facade already satisfies motor initialization;
        // never tear it down merely to reconstruct the same states.
        if(open&&beforeMode==Mode.OPEN ||!open&&beforeMode==Mode.CLOSED)return true;
        if(!open&&!doorwayClear(level,left,floorY,frontZ,kind))return false;
        var before=cells(level,left,floorY,frontZ,kind);
        try{
            // Block.UPDATE_ALL for HALF ONE would trigger vanilla's door
            // survival rule before HALF TWO exists and delete it again.
            // The pair is an atomic model; the motor never uses OPEN=true.
            for(var cell:before.entrySet()){
                BlockPos pos=cell.getKey();
                int dx=pos.getX()-left;
                boolean lower=pos.getY()==floorY+1;
                BlockState target=open?Blocks.AIR.defaultBlockState():Blocks.IRON_DOOR.defaultBlockState()
                    .setValue(DoorBlock.FACING,Direction.SOUTH)
                    .setValue(DoorBlock.HINGE,dx==2?DoorHingeSide.RIGHT:DoorHingeSide.LEFT)
                    .setValue(DoorBlock.HALF,lower?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
                if(!level.getBlockState(pos).equals(target)&&!level.setBlock(pos,target,ATOMIC_DOOR_FLAGS))throw new IllegalStateException("door write rejected");
            }
            // Every part must be present after the complete write. A partial
            // actuator failure must not be mistaken for an opened doorway.
            for(BlockPos pos:before.keySet()){
                BlockState state=level.getBlockState(pos);
                if(open?!state.isAir():!state.is(Blocks.IRON_DOOR))throw new IllegalStateException("door pair incomplete");
            }
            if(mode(level,left,floorY,frontZ,kind)!=(open?Mode.OPEN:Mode.CLOSED))throw new IllegalStateException("door state not stable");
            return true;
        }catch(RuntimeException failed){
            for(var cell:before.entrySet())level.setBlock(cell.getKey(),cell.getValue(),ATOMIC_DOOR_FLAGS);
            return false;
        }
    }
}
