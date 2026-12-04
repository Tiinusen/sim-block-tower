package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import java.util.function.Predicate;

/** Read-only elevator damage and debris inspection. The caller remains the
 * exclusive owner of work orders, payments and world mutations. No server
 * checkpoints or menu actions are performed by these inspections. */
final class LiftStationInspection {
    private LiftStationInspection(){}
    record Damage(int missing,int blocked,boolean buttonMissing){}
    static Damage inspect(ServerLevel level,Tower tower,Room room,MinecraftWorldView view,
                         Predicate<BlockPos> backingIntact){
        int missing=0,blocked=0;
        for(var cell:tower.plan(room).entrySet()){
            Pos at=cell.getKey();Material expected=cell.getValue();
            if(expected==Material.AIR||expected==Material.FREE||expected==Material.ELEVATOR_CAR||expected==Material.ELEVATOR_DOOR)continue;
            BlockPos block=MinecraftWorldView.bp(at);
            if(!level.hasChunkAt(block))return new Damage(0,1,false);
            Material actual=view.read(at);
            if(actual==expected||TransitSystem.approvedOpening(tower,at,expected,actual)
                ||(expected==Material.ELEVATOR_DOOR&&actual==Material.AIR
                    &&view.approvedOpenElevatorDoor(at)))continue;
            if(level.getBlockState(block).isAir())missing++;
            else blocked++;
        }
        LiftIronDoorActuator.Mode doorState=LiftIronDoorActuator.mode(level,room.leftX,
            tower.core.y()+room.floor*Geometry.FLOOR_PITCH,tower.frontZ(),room.kind);
        if(doorState==LiftIronDoorActuator.Mode.DAMAGED)missing++;
        else if(doorState==LiftIronDoorActuator.Mode.OBSTRUCTED||doorState==LiftIronDoorActuator.Mode.UNLOADED)blocked++;
        else if(doorState==LiftIronDoorActuator.Mode.OPEN&&!view.approvedOpenElevatorDoor(new Pos(room.leftX+1+LiftCabinProfile.of(room.kind).standingStartX(),tower.core.y()+room.floor*Geometry.FLOOR_PITCH+1,tower.frontZ()+13)))missing++;
        BlockPos button=MinecraftWorldView.bp(LiftHallLayout.callButton(tower,room));
        boolean missingButton=level.hasChunkAt(button)
            &&level.getBlockState(button).isAir()
            &&backingIntact.test(button);
        return new Damage(missing,blocked,missingButton);
    }
    /** Read-only, exact debris inventory for a single paid lift station.
     * Complete cabin surfaces and the live moving pose are NEVER debris.
     */
    static LinkedHashMap<BlockPos,BlockState> debris(ServerLevel level,Tower tower,
                                                          Room room,ElevatorSystem.Shaft shaft,
          MinecraftWorldView view,PhysicalLiftFleet pilot,Block towerCore){
        LinkedHashMap<BlockPos,BlockState> debris=new LinkedHashMap<>();
        if(shaft.cars.stream().anyMatch(c->c.fleetMaterialized)||(pilot!=null&&!pilot.repairAccessSafe()))return debris;
        int y=tower.core.y()+room.floor*Geometry.FLOOR_PITCH;
        for(int x=room.leftX+1;x<=room.leftX+LiftCabinProfile.of(room.kind).movingFloorWidth();x++)
            for(int z=tower.frontZ()+GridLiftCabin.TRAVEL_Z;
                z<=tower.frontZ()+12;z++)
                for(int dy=0;dy<=GridLiftCabin.ROOF_DY;dy++){
                    BlockPos block=new BlockPos(x,y+dy,z);
                    if(!level.hasChunkAt(block))continue;
                    BlockState state=level.getBlockState(block);
                    if(state.isAir()||level.getBlockEntity(block)!=null)continue;
                    Pos at=new Pos(block.getX(),block.getY(),block.getZ());Material actual=view.read(at);
                    if(pilot!=null&&pilot.movingSurfaceAt(at,actual))continue;
                    boolean complete=false;
                    if(actual==Material.FLOOR||actual==Material.CEILING)
                        for(Room station:tower.rooms.values())if(station.kind==shaft.kind
                            &&LiftConstruction.anchor(station.kind,station.leftX)==shaft.anchorX
                            &&LiftConstruction.recognizedMovingSurface(tower,station,at,actual,view)){
                            complete=true;break;
                        }
                    if(complete)continue;
                    if(LiftConstruction.hatch(tower,room,at)
                        &&((dy==0&&state.is(Blocks.SMOOTH_STONE))
                           ||(dy==GridLiftCabin.ROOF_DY&&state.is(Blocks.QUARTZ_BLOCK))))continue;
                    if(ShellSystem.correctCell(tower,at,actual)
                        ||state.is(Blocks.BEDROCK)||state.is(towerCore))continue;
                    debris.put(block,state);
                }
        // Wrong blocks inside the fixed walls can also obstruct repair.
        for(var cell:tower.plan(room).entrySet()){
            Pos at=cell.getKey();Material required=cell.getValue();
            if(required==Material.AIR||required==Material.FREE||required==Material.ELEVATOR_CAR)continue;
            BlockPos block=MinecraftWorldView.bp(at);
            if(!level.hasChunkAt(block))continue;
            BlockState state=level.getBlockState(block);
            if(state.isAir()||level.getBlockEntity(block)!=null)continue;
            Material actual=view.read(at);
            if(actual==required||TransitSystem.approvedOpening(tower,at,required,actual)
                ||(required==Material.ELEVATOR_DOOR&&actual==Material.AIR
                   &&view.approvedOpenElevatorDoor(at)))continue;
            if(pilot!=null&&pilot.movingSurfaceAt(at,actual))continue;
            if(ShellSystem.correctCell(tower,at,actual)
                ||state.is(Blocks.BEDROCK)||state.is(towerCore))continue;
            debris.put(block,state);
        }
        return debris;
    }
 }
