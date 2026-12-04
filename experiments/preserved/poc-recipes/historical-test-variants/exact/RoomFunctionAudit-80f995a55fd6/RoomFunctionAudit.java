package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

/** Read-only MVP equipment check. Does not modify room kind, construction
 * state, occupancy, rents, elevators, or world blocks. A registered structural
 * room can be READY for a business only after its minimal equipment is present
 * and its interactions have physical standing space. The initial vanilla
 * props are prototypes; their custom visuals are a later asset change. */
final class RoomFunctionAudit {
    private RoomFunctionAudit(){}
    record Result(boolean ready,String reason,int registers,int stations,int beds,int seats){}
    private static boolean standing(ServerLevel l,BlockPos at){return GuidedWalk.supported(l,at);}
    /** Physical in-room reachability from the actual doorway. The closed door
     * itself is the boundary; navigating inside must never depend on pretending
     * a wall or display glass is passable. This validates only a route *after*
     * crossing the door, not the future villager door-opening animation. */
    private static Set<BlockPos> insideRoute(ServerLevel level,Tower t,Room room){
        int y=Geometry.floorY(t.core.y(),room.floor)+1,mid=room.leftX+room.kind.width/2;
        BlockPos door=new BlockPos(mid,y,t.frontZ()+Geometry.ROOM_BACK_Z);
        BlockPos start=door.relative(Direction.NORTH),outside=door.relative(Direction.SOUTH);
        if(!level.hasChunkAt(door)||!level.getBlockState(door).is(Blocks.OAK_DOOR)
            ||!level.getBlockState(door.above()).is(Blocks.OAK_DOOR)
            ||!standing(level,start)||!standing(level,outside))return Set.of();
        Set<BlockPos> visited=new HashSet<>();Deque<BlockPos> pending=new ArrayDeque<>();
        pending.add(start);visited.add(start);
        while(!pending.isEmpty()){
            BlockPos current=pending.removeFirst();
            for(Direction direction:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}){
                BlockPos next=current.relative(direction);
                if(next.getX()<=room.leftX||next.getX()>=room.rightX()
                    ||next.getZ()<=t.frontZ()||next.getZ()>=t.frontZ()+Geometry.ROOM_BACK_Z
                    ||visited.contains(next)||!standing(level,next))continue;
                visited.add(next);pending.addLast(next);
            }
        }
        return visited;
    }
    static Result inspect(ServerLevel l,Tower t,Room r){
        if(r.kind.isElevator())return new Result(false,"Elevators use their own strict inspector",0,0,0,0);
        if(r.status!=Status.ACTIVE)return new Result(false,"Complete and enable the structural blueprint first",0,0,0,0);
        int registers=0,stations=0,beds=0,seats=0,reachableRegisters=0;
        Set<BlockPos> reachable=insideRoute(l,t,r);
        if(reachable.isEmpty())return new Result(false,"Room door and corridor access are incomplete or blocked",0,0,0,0);
        int y=Geometry.floorY(t.core.y(),r.floor);
        for(int x=r.leftX+1;x<r.rightX();x++)for(int z=t.frontZ()+1;z<t.frontZ()+Geometry.ROOM_BACK_Z;z++)
            for(int dy=1;dy<=3;dy++){
                BlockPos p=new BlockPos(x,y+dy,z);
                if(!l.hasChunkAt(p))return new Result(false,"Room chunks have not loaded",0,0,0,0);
                BlockState block=l.getBlockState(p);
                if(block.is(Blocks.STONECUTTER)){
                    registers++;
                    if(block.hasProperty(BlockStateProperties.HORIZONTAL_FACING)){
                        Direction customer=block.getValue(BlockStateProperties.HORIZONTAL_FACING);
                        BlockPos ahead=p.relative(customer),behind=p.relative(customer.getOpposite());
                        if(standing(l,ahead)&&standing(l,behind)&&reachable.contains(ahead)&&reachable.contains(behind))reachableRegisters++;
                    }
                }
                if(block.is(Blocks.CRAFTING_TABLE)||block.is(Blocks.FLETCHING_TABLE)||block.is(Blocks.SMITHING_TABLE))stations++;
                if(block.getBlock() instanceof BedBlock)beds++;
                if(block.is(Blocks.OAK_STAIRS)||block.is(Blocks.BIRCH_STAIRS))seats++;
            }
        // A vanilla bed has a HEAD and a FOOT block. Count the whole bed,
        // never accidentally accept one bed as two beds in Hotel Double.
        int completeBeds=beds/2;
        String unmet=RoomActivationRules.missing(r.kind,
            new RoomActivationRules.Equipment(registers,reachableRegisters,stations,completeBeds,seats));
        if(unmet!=null)return new Result(false,unmet,registers,stations,completeBeds,seats);
        return new Result(true,"Prototype minimum present; staffing and transactions are not yet active",registers,stations,completeBeds,seats);
    }
}
