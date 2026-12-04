import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

public final class R779ConstructionAuthorityTest {
  static int n;
  static void ok(boolean condition,String message){n++;if(!condition)throw new AssertionError(message);}
  static Tower tower(){Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Authority",new Pos(0,64,8),20000,50);t.centeredCore=true;t.minX=-40;t.maxX=40;return t;}
  static void newerLiftSupersedesOldRoof(){
    Tower t=tower();Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,8,0);t.rooms.put(room.id,room);
    int z=t.frontZ()+GridLiftCabin.TRAVEL_Z;
    Pos hatch=new Pos(room.leftX+1,t.core.y()+4,z);
    Pos unaffected=hatch.plus(4,0,0);
    var roof=ConstructionOrders.enqueue(t,Type.SHELL,null,0,1000,Map.of(hatch,Material.CEILING,unaffected,Material.CEILING));
    ok(!ConstructionCellAuthority.superseded(t,roof,roof.cells.getFirst()),"no paid lift yet");
    var lift=ConstructionOrders.enqueue(t,Type.ELEVATOR,room.id,0,2000,Map.of(hatch,Material.AIR,hatch.plus(0,1,0),Material.WALL));
    ok(ConstructionCellAuthority.validPaidLiftCut(t,lift,hatch),"canonical paid shaft cut exists");
    ok(ConstructionCellAuthority.superseded(t,roof,roof.cells.stream().filter(c->c.pos().equals(hatch)).findFirst().orElseThrow()),"new lift has priority over older roof");
    ok(!ConstructionCellAuthority.superseded(t,roof,roof.cells.stream().filter(c->c.pos().equals(unaffected)).findFirst().orElseThrow()),"adjacent roof remains paid and unaffected");
    ok(ConstructionOrders.unfinished(t).get(hatch)==Material.AIR,"draft / build authority knows hatch is AIR");
    lift.finished.add(hatch);
    ok(ConstructionCellAuthority.superseded(t,roof,roof.cells.stream().filter(c->c.pos().equals(hatch)).findFirst().orElseThrow()),"completed cut cannot be filled by old roof");
    for(ConstructionOrders.Cell cell:roof.cells)roof.finished.add(cell.pos());
    ok(ConstructionCompletionAudit.reopenMismatches(roof,c->ConstructionCellAuthority.superseded(t,roof,c)
        ||c.pos().equals(unaffected))==0,"roof closeout cannot reopen paid superseded shaft hole");
    t.constructionJobs.remove(lift.id);
    ok(!ConstructionCellAuthority.superseded(t,roof,roof.cells.stream().filter(c->c.pos().equals(hatch)).findFirst().orElseThrow()),"failed payment rolls back without orphaned preemption");
  }
  static void roofComesSecond(){
    Tower t=tower();Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,8,0);t.rooms.put(room.id,room);
    Pos hatch=new Pos(room.leftX+1,t.core.y()+4,t.frontZ()+GridLiftCabin.TRAVEL_Z);
    var lift=ConstructionOrders.enqueue(t,Type.ELEVATOR,room.id,0,2000,Map.of(hatch,Material.AIR));
    Pos other=hatch.plus(-1,0,0);
    var roof=ConstructionOrders.enqueue(t,Type.SHELL,null,0,1000,Map.of(hatch,Material.CEILING,other,Material.CEILING));
    ok(roof.cells.size()==1&&roof.cells.getFirst().pos().equals(other),"late roof omits reserved hatch but builds rest");
    ok(ConstructionCellAuthority.protectedHatches(t).contains(hatch),
        "paid roof quote must recognize hatch and never charge for excluded slab");
    boolean rejected=false;try{ConstructionOrders.enqueue(t,Type.SHELL,null,0,1000,Map.of(hatch,Material.WALL));}catch(IllegalStateException e){rejected=true;}
    ok(rejected,"paid shaft is NOT general permission for conflicting blocks");
    t.constructionJobs.remove(lift.id);
  }
  static void completedTerminalShaftSurvivesHistoryPrune(){
    Tower t=tower();Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,8,0);
    room.status=Status.ACTIVE;room.everActive=true;t.rooms.put(room.id,room);
    Pos top=new Pos(room.leftX+1,t.core.y()+4,t.frontZ()+GridLiftCabin.TRAVEL_Z);
    ok(ConstructionCellAuthority.protectedHatches(t).contains(top),
        "completed terminal lift keeps the physically owned moving roof lane open even if receipt retired");
    ok(ConstructionCellAuthority.omitNewShellSlab(t,top,Material.CEILING),
        "new roof job cannot reclaim an established lift after paid receipt retirement");
  }
  static void preDebitLiftCutoutValidation(){
    Tower t=tower();Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,8,0);
    t.rooms.put(room.id,room);
    Pos hatch=new Pos(room.leftX+1,t.core.y()+4,t.frontZ()+GridLiftCabin.TRAVEL_Z);
    Pos other=hatch.plus(6,0,0);
    ConstructionOrders.enqueue(t,Type.SHELL,null,0,100,Map.of(hatch,Material.CEILING));
    var safe=ConstructionCellAuthority.liftTasks(t,Map.of(),List.of(hatch));
    ok(safe.get(hatch)==Material.AIR,"paid roof removal is authorized BEFORE money is withdrawn");
    ConstructionOrders.enqueue(t,Type.SHELL,null,0,100,Map.of(other,Material.CEILING));
    boolean rejects=false;
    try{ConstructionCellAuthority.liftTasks(t,Map.of(),List.of(other));}
    catch(IllegalStateException expected){rejects=true;}
    ok(rejects,"foreign roof outside canonical hatch rejected before physical tender");
  }
  static void transactionalSourceGuards()throws Exception{
    String source=java.nio.file.Files.readString(java.nio.file.Path.of(
        "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
    int cut=source.indexOf("ConstructionCellAuthority.liftTasks(tower,pending,");
    int debit=source.indexOf("PhysicalCoins.adjust(player.getInventory(),0,inventoryLimit,-a)",cut);
    ok(cut>=0&&debit>cut,"lift/roof collision validated before wallet or treasury debit");
    int skip=source.indexOf("openHatches.contains(at)");
    int quote=source.indexOf("CoinTender.quote(price,wallet,stock",skip);
    ok(skip>=0&&quote>skip,"hatch cells excluded from shell price before tender");
    int provisional=source.indexOf("tower.rooms.put(room.id,room);provisional.add(room.id)");
    int payment=source.indexOf("purchaseComponent(player,tower,src.getLevel(),desired,coinsPerBlock,\"elevator construction\",cutouts)",provisional);
    int rollback=source.indexOf("for(UUID roomId:provisional)tower.rooms.remove(roomId)",payment);
    ok(provisional>=0&&payment>provisional&&rollback>payment,
        "multi-storey shaft ownership staged for preflight and removed on purchase rollback");
  }
  public static void main(String[] args)throws Exception{newerLiftSupersedesOldRoof();roofComesSecond();preDebitLiftCutoutValidation();completedTerminalShaftSurvivesHistoryPrune();transactionalSourceGuards();System.out.println("PASS "+n+" paid concurrent roof/lift authority and rollback checks");}
}
