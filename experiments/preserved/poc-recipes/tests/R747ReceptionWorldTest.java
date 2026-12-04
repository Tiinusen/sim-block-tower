package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

public final class R747ReceptionWorldTest {
 static int checks;
 static void ok(boolean v,String reason){checks++;if(!v)throw new AssertionError(reason);}
 static void floor(ServerLevel level,Tower t,int f,int fromX,int toX){int y=Geometry.floorY(t.core.y(),f);for(int x=fromX;x<=toX;x++)for(int z=t.frontZ()+1;z<=t.frontZ()+15;z++)level.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);}
 static void receptionist(){
   Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Demo",new Geometry.Pos(0,64,8),4000,40);t.centeredCore=true;
   ServerLevel l=new ServerLevel();floor(l,t,0,t.minX,t.maxX);
   ReceptionServices.ensure(l,t);var worker=ReceptionServices.find(l,t);
   ok(worker!=null&&ReceptionServices.owner(worker,Map.of(t.id,t))==t,"a real owned receptionist is spawned");
   ReceptionServices.ensure(l,t);ok(l.entities.size()==2,"no duplicate builder or cashier on another maintenance tick");
   ok(ReceptionServices.findCashier(l,t)!=null,"separate real cashier has durable tower ownership");
   BlockPos first=new BlockPos(t.core.x()+1,t.core.y()+1,t.frontZ()+12);
   BlockPos second=new BlockPos(t.core.x()+2,t.core.y()+1,t.frontZ()+12);
   l.failAt=second;
   boolean interrupted=false;
   try{ReceptionServices.placeDesk(l,t);}catch(IllegalStateException expected){interrupted=true;}
   ok(interrupted&&l.getBlockState(first).isAir()&&l.getBlockState(second).isAir(),
       "failed second counter placement rolls back the first block");
   int placed=ReceptionServices.placeDesk(l,t);ok(placed==3,"real quartz desk built on safe empty floor");
   boolean refused=false;try{ReceptionServices.placeDesk(l,t);}catch(IllegalStateException expected){refused=true;}
   ok(refused,"counter never overwrites itself or player furniture");
   worker.discard();ReceptionServices.ensure(l,t);ok(ReceptionServices.find(l,t)!=null&&l.entities.values().stream().filter(net.minecraft.world.entity.Entity::isAlive).count()==2,"builder respawns without replacing the cashier");
 }
 static void roomEquipment(){
   Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Rooms",new Geometry.Pos(0,64,8),5000,40);t.centeredCore=true;
   t.minX=-12;t.maxX=32;
   ServerLevel l=new ServerLevel();floor(l,t,1,t.minX,t.maxX);
   Room office=new Room(UUID.randomUUID(),Kind.OFFICE,-5,1);office.status=Status.ACTIVE;office.everActive=true;t.rooms.put(office.id,office);
   int oDoor=office.leftX+office.kind.width/2;
   l.setBlock(new BlockPos(oDoor,70,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   l.setBlock(new BlockPos(oDoor,71,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   ok(!RoomFunctionAudit.inspect(l,t,office).ready(),"no furniture, no operational office");
   l.setBlock(new BlockPos(-3,70,t.frontZ()+6),Blocks.CRAFTING_TABLE.defaultBlockState(),3);
   ok(RoomFunctionAudit.inspect(l,t,office).ready(),"office with one functional workstation ready for staffing");
   Room fast=new Room(UUID.randomUUID(),Kind.FAST_FOOD,1,1);fast.status=Status.ACTIVE;fast.everActive=true;t.rooms.put(fast.id,fast);
   int fDoor=fast.leftX+fast.kind.width/2;
   l.setBlock(new BlockPos(fDoor,70,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   l.setBlock(new BlockPos(fDoor,71,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   for(int i=0;i<4;i++)l.setBlock(new BlockPos(2+i,70,t.frontZ()+8),Blocks.STONECUTTER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH),3);
   ok(RoomFunctionAudit.inspect(l,t,fast).ready(),"four cashier stations have walking paths on both sides");
   l.setBlock(new BlockPos(2,70,t.frontZ()+9),Blocks.STONE_BRICKS.defaultBlockState(),3);
   ok(!RoomFunctionAudit.inspect(l,t,fast).ready(),"blocked customer side means no service");
   // Minecraft 26.3 exposes every dyed bed via Blocks.BED; both halves
   // count as one sleep place regardless of color. This covers the actual
   // RoomFunctionAudit branch, rather than a source-text-only assertion.
   Room condo=new Room(UUID.randomUUID(),Kind.CONDO,16,1);condo.status=Status.ACTIVE;condo.everActive=true;t.rooms.put(condo.id,condo);
   int cDoor=condo.leftX+condo.kind.width/2;
   l.setBlock(new BlockPos(cDoor,70,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   l.setBlock(new BlockPos(cDoor,71,t.frontZ()+13),Blocks.OAK_DOOR.defaultBlockState(),3);
   ok(!RoomFunctionAudit.inspect(l,t,condo).ready(),"empty condo must not qualify as a furnished unit");
   l.setBlock(new BlockPos(18,70,t.frontZ()+6),Blocks.BED.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState(),3);
   l.setBlock(new BlockPos(18,70,t.frontZ()+7),Blocks.BED.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState(),3);
   var white=RoomFunctionAudit.inspect(l,t,condo);
   ok(white.ready()&&white.beds()==1,"white bed pair qualifies as exactly one bed");
   l.setBlock(new BlockPos(18,70,t.frontZ()+6),Blocks.BED.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState(),3);
   l.setBlock(new BlockPos(18,70,t.frontZ()+7),Blocks.BED.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState(),3);
   ok(RoomFunctionAudit.inspect(l,t,condo).ready(),"blue bed pair qualifies without legacy Blocks.BLUE_BED");
   Room elevator=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,1,1);elevator.status=Status.ACTIVE;
   ok(!RoomFunctionAudit.inspect(l,t,elevator).ready(),"strict elevator safety never changes because props exist");
 }
 public static void main(String[] args){receptionist();roomEquipment();System.out.println("PASS "+checks+" physical reception and minimum-room-readiness adapter checks");}
}
