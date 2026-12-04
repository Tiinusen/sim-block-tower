package com.simblocktower.minecraft;
import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import java.util.*;
public final class ManualLeasingWorldTest {
 static int checks;
 static void ok(boolean v,String reason){checks++;if(!v)throw new AssertionError(reason);}
 static void floor(ServerLevel l,Tower t,int f){int y=Geometry.floorY(t.core.y(),f);
  for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()+1;z<=t.frontZ()+15;z++)l.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
 }
 public static void main(String[] args){
  var u=new Universe();Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Rent",new Geometry.Pos(0,64,8),5000,40);u.towers.put(t.id,t);t.centeredCore=true;t.minX=-20;t.maxX=32;
  ServerLevel level=new ServerLevel();floor(level,t,0);
  var office=new Room(UUID.randomUUID(),Kind.OFFICE,13,0);office.status=Status.ACTIVE;office.everActive=true;t.rooms.put(office.id,office);
  int x=office.leftX+office.kind.width/2,doorZ=t.frontZ()+Geometry.ROOM_BACK_Z;
  level.setBlock(new BlockPos(x,65,doorZ),Blocks.OAK_DOOR.defaultBlockState(),3);
  level.setBlock(new BlockPos(x,66,doorZ),Blocks.OAK_DOOR.defaultBlockState(),3);
  level.setBlock(new BlockPos(x,65,t.frontZ()+8),Blocks.CRAFTING_TABLE.defaultBlockState(),3);
  ok(RoomFunctionAudit.inspect(level,t,office).ready(),"equipped, connected office");
  ManualLeasing.enable(t);OfficeApplicants.tick(level,t,u,new TowerVisitorTraffic());
  var lease=ManualLeasing.forRoom(t,office);
  ok(lease.phase==ManualLeasing.Phase.OFFERED,"office gains a live applicant");
  var actor=OfficeApplicants.find(level,t,lease);
  ok(actor!=null&&OfficeApplicants.leaseOf(actor,t)==lease,"physical applicant is linked to room and tower");
  OfficeApplicants.tick(level,t,u,new TowerVisitorTraffic());ok(level.entities.size()==1,"never spawn a duplicate candidate");
  ManualLeasing.issueKey(u,t,office);ItemStack key=LeaseKeyItems.create(t,office,lease);
  ok(LeaseKeyItems.matches(key,t,lease),"unique UUID and generation authenticated");
  var accepted=ManualLeasing.offer(u,t,lease.key,120,0);
  ok(accepted.accepted()&&accepted.managerId()!=null,"player's accepted contract is authoritative");
  ok(LeaseKeyItems.matches(key,t,lease),"physical key remains identifiable before it is consumed");
  ManualLeasing.vacate(u,t,lease,true);ok(!LeaseKeyItems.matches(key,t,lease),"old physical key invalid after revocation");
  System.out.println("PASS "+checks+" physical leasing applicant, key and lifecycle adapter checks");
 }
}
