package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.PopulationSystem.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

/** Real in-memory Minecraft collision and physical lift adapters, not text
 * matching. Tests identity, visible navigation, inventory and exact-once rent.
 */
public class OfficeManagerTrafficTest {
    static int checks;
    static void ok(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static final class Fixture {
        final Universe sim=new Universe();
        final Tower tower=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Lease courier tower",new Pos(0,64,8),100000,40);
        final ServerLevel level=new ServerLevel();
        final TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        final OfficeManagerTraffic courier=new OfficeManagerTraffic();
        final Room office=new Room(UUID.randomUUID(),Kind.OFFICE,-10,1);
        final ElevatorSystem.Shaft shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,1,2);
        final Map<UUID,PhysicalLiftFleet> fleet=new HashMap<>();
        final ManualLeasing.Lease lease;
        final PopulationSystem.Person person;
        final Villager actor;
        long tick;
        Fixture(){
            tower.centeredCore=true;tower.receptionBuilt=true;tower.minX=-20;tower.maxX=20;
            sim.towers.put(tower.id,tower);
            for(int floor=0;floor<=1;floor++){
                int y=Geometry.floorY(tower.core.y(),floor);
                for(int x=tower.minX;x<=tower.maxX;x++){
                    tower.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
                    for(int z=14;z<=15;z++)level.setBlock(new BlockPos(x,y,tower.frontZ()+z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                }
            }
            int y=tower.core.y();
            for(int x=tower.minX;x<=tower.maxX;x++)for(int z=tower.frontZ();z<tower.frontZ()+17;z++)
                level.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            level.setBlock(new BlockPos(0,y+1,tower.core.z()),Blocks.STONE_BRICKS.defaultBlockState(),3);
            shaft.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_STANDARD,10);
            tower.shafts.put(shaft.id,shaft);
            for(int floor=0;floor<=1;floor++){
                Room elevator=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,10,floor);elevator.status=Status.ACTIVE;elevator.everActive=true;
                tower.rooms.put(elevator.id,elevator);
                for(var e:tower.plan(elevator).entrySet()){
                    var b=switch(e.getValue()){
                        case FLOOR->Blocks.SMOOTH_STONE;case CEILING->Blocks.QUARTZ_BLOCK;case GLASS->Blocks.LIGHT_BLUE_GLASS;
                        case WALL->Blocks.STONE_BRICKS;case FREE,AIR,ELEVATOR_CAR->Blocks.AIR;default->null;
                    };
                    if(b!=null)level.setBlock(MinecraftWorldView.bp(e.getKey()),b.defaultBlockState(),3);
                }
                ok(LiftIronDoorActuator.apply(level,10,Geometry.floorY(tower.core.y(),floor),tower.frontZ(),false,Kind.ELEVATOR_STANDARD),"doors");
            }
            for(var c:shaft.cars)c.config.setHome(0,List.of(0,1));
            PhysicalLiftFleet physical=new PhysicalLiftFleet(level,tower,shaft);ok(physical.initialize(),"physical fleet");
            fleet.put(shaft.id,physical);
            office.status=Status.ACTIVE;office.everActive=true;tower.rooms.put(office.id,office);
            ManualLeasing.enable(tower);
            lease=ManualLeasing.applicant(sim,tower,office,0);
            ok(lease!=null,"applicant registered");
            UUID key=ManualLeasing.issueKey(sim,tower,office);
            actor=new Villager(level);actor.setPos(-4.5,tower.core.y()+1,tower.frontZ()+11.5);
            actor.setNoAi(true);actor.addTag(OfficeApplicants.tag(lease));
            String old=OfficeApplicants.tag(lease);
            var signed=ManualLeasing.offer(sim,tower,key,120,0);
            ok(signed.accepted(),"signed office");
            OfficeManagerTraffic.accept(sim,tower,lease,actor,old);
            person=sim.population.people.get(signed.managerId());
            ok(person.physicalEntity.equals(actor.getUUID()),"same physical identity as applicant");
            Villager cashier=new Villager(level);
            cashier.setPos(-.5,tower.core.y()+1,tower.core.z()-1.5);
            cashier.setNoAi(true);cashier.addTag(ReceptionServices.cashierTag(tower));
        }
        void steps(int max){for(int i=0;i<max;i++){
            tick++;sim.step();
            for(var f:fleet.values())f.tick(level.getServer());
            courier.prepare(level,sim,traffic);
            traffic.tick(level,sim.towers,fleet,tick);
            courier.tick(level,sim,traffic,tick,()->{});
        }}
    }
    static void realOfficeAndPayment() throws Exception {
        Fixture f=new Fixture();UUID original=f.actor.getUUID();
        for(int i=0;i<5500&&f.person.location!=Location.WORK;i++)f.steps(1);
        ok(f.person.location==Location.WORK,"physical manager reached correct office hall, actual location "+f.actor.position());
        ok(f.actor.moves>40&&f.actor.teleports>0&&f.actor.maxWalk<=.220001,"real corridor walking and physical cabin movement (cabins move riders by incremental positions)");
        ok(f.actor.isAlive()&&f.actor.getUUID().equals(original),"accepted applicant remains actual worker");
        long before=f.tower.money.balance();f.lease.debt=120;
        boolean packetObserved=false;
        for(int i=0;i<11000&&f.lease.debt>0;i++){
            f.steps(1);
            for(int slot=0;slot<f.actor.getInventory().getContainerSize();slot++)
                packetObserved|=f.actor.getInventory().getItem(slot).is(net.minecraft.world.item.Items.PAPER);
        }
        ok(packetObserved,"physical signed envelope stored in villager's vanilla inventory");
        ok(f.lease.debt==0&&f.tower.money.balance()==before+120,"physical cashier route credited exactly once, not time-based; pos="+f.actor.position());
        ok(f.courier.lastPaidX(f.person.id)!=null&&f.courier.lastPaidZ(f.person.id)!=null,"real payment location recorded");
        BlockPos desk=OfficeManagerTraffic.cashierCustomer(f.tower);
        ok(Math.abs(f.courier.lastPaidX(f.person.id)-(desk.getX()+.5))<.5&&
           Math.abs(f.courier.lastPaidZ(f.person.id)-(desk.getZ()+.5))<.5,"cashier payment at actual customer side, not distant hall");
        f.steps(200);ok(f.tower.money.balance()==before+120,"no duplicate payment on further ticks");
        ok(f.actor.maxWalk<=.220001,"cashier approach walks with bounded physical steps");
        ok(f.courier.paidTotal()==120,"account audit");
        // Server-stop style routing-controller restart: the actual owner entity
        // and its packet persist, the saved visitor journey rebinds as worker.
        f.lease.debt=90;f.steps(100);
        var snapshot=f.traffic.snapshot();f.traffic.shutdownForReload();
        var reloaded=new TowerVisitorTraffic();reloaded.loadSnapshot(snapshot,Map.of(f.tower.id,f.tower));
        OfficeManagerTraffic continued=new OfficeManagerTraffic();
        for(int i=0;i<11000&&f.lease.debt>0;i++){
            f.tick++;f.sim.step();for(var lift:f.fleet.values())lift.tick(f.level.getServer());
            continued.prepare(f.level,f.sim,reloaded);
            reloaded.tick(f.level,f.sim.towers,f.fleet,f.tick);
            continued.tick(f.level,f.sim,reloaded,f.tick,()->{});
        }
        ok(f.lease.debt==0&&f.tower.money.balance()==before+210,"unpaid receipt survives reload and settles exactly once");
        ok(f.actor.getUUID().equals(original),"no re-spawn with a new UUID after reload");
        f.level.entities.remove(f.actor.getUUID());continued.tick(f.level,f.sim,reloaded,f.tick+20,()->{});
        ok(f.person.physicalEntity.equals(original),"unloaded physical manager must not be duplicated");
    }
    static void damagedOfficeRetirement()throws Exception{
        Fixture f=new Fixture();
        for(int i=0;i<5500&&f.person.location!=Location.WORK;i++)f.steps(1);
        ok(f.person.location==Location.WORK,"manager physically reached office before damage");
        // A real tower has operational lobby exits; this isolated fixture
        // normally contains only a closed-floor transport testing shell.
        int base=f.tower.core.y(),front=f.tower.frontZ();
        for(int x=f.tower.minX;x<=8;x++)for(int z=front;z<front+17;z++)
            f.level.setBlock(new BlockPos(x,base,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for(int x=f.tower.minX;x<=8;x++)for(int z:new int[]{front,front+16})
            if(Math.abs(x-f.tower.core.x())>1)for(int dy=1;dy<=3;dy++)
                f.level.setBlock(new BlockPos(x,base+dy,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int x=-1;x<=1;x++)for(int z:new int[]{front-1,front+17})
            f.level.setBlock(new BlockPos(x,base,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        // The constructed shell stays registered when a rented office is
        // damaged; do not simulate a deleted floor with no hallway ownership.
        for(int floor=0;floor<=1;floor++)for(int x=f.tower.minX;x<=f.tower.maxX;x++)
            f.tower.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
        f.office.status=Status.INVALID;
        ManualLeasing.sync(f.sim,f.tower,f.sim.simDay());
        ok(f.lease.phase==ManualLeasing.Phase.CLOSED&&f.person.workRoom==null
            &&f.person.destinationTower.equals(f.tower.id),
            "damage revokes lease/key immediately but preserves manager for safe exit");
        for(int i=0;i<8000&&f.actor.isAlive();i++)f.steps(1);
        ok(!f.actor.isAlive(),"former manager physically evacuated after damage");
        f.steps(25); // let the manager controller consume its confirmed exit
        ok(f.person.location==Location.OUT_OF_TOWN&&f.person.physicalEntity==null,
            "confirmed exit clears identity binding, no frozen villager");
        for(int i=0;i<f.actor.getInventory().getContainerSize();i++)
            ok(!LeaseKeyItems.belongsToRoom(f.actor.getInventory().getItem(i),f.tower,f.lease.room),
                "destroyed office key invalid and removed from former manager");
    }
    static void normalReturnOfPhysicalKey()throws Exception{
        Fixture f=new Fixture();f.tower.receptionStyle=2;
        for(int i=0;i<5500&&f.person.location!=Location.WORK;i++)f.steps(1);
        ok(f.person.location==Location.WORK,"manager reached workplace before voluntary eviction");
        for(int floor=0;floor<=1;floor++)for(int x=f.tower.minX;x<=f.tower.maxX;x++)
            f.tower.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
        int base=f.tower.core.y(),front=f.tower.frontZ();
        for(int x=f.tower.minX;x<=8;x++)for(int z=front;z<front+17;z++)
            f.level.setBlock(new BlockPos(x,base,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for(int x=f.tower.minX;x<=8;x++)for(int z:new int[]{front,front+16})
            if(Math.abs(x-f.tower.core.x())>1)for(int dy=1;dy<=3;dy++)
                f.level.setBlock(new BlockPos(x,base+dy,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int x=-1;x<=1;x++)for(int z:new int[]{front-1,front+17})
            f.level.setBlock(new BlockPos(x,base,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        ok(ManualLeasing.evict(f.sim,f.tower,f.office,f.sim.simDay()),"eviction signs voluntary key return");
        for(int i=0;i<9000&&f.actor.isAlive();i++)f.steps(1);
        ok(!f.actor.isAlive(),"former tenant followed office -> cashier -> real exit");
        f.steps(25);
        ok(f.person.physicalEntity==null,"manager identity unbound only after exit");
        var barrel=ReceptionLayout.keyBarrel(f.level,f.tower,true);
        boolean found=false;for(int i=0;i<barrel.getContainerSize();i++)
            found|=LeaseKeyItems.belongsToRoom(barrel.getItem(i),f.tower,f.lease.room);
        ok(found,"old physical key deposited in Returned Keys barrel at cashier");
    }
    public static void main(String[] args)throws Exception {
        realOfficeAndPayment();damagedOfficeRetirement();normalReturnOfPhysicalKey();System.out.println("PASS "+checks+" office manager: accepted identity, physical elevator/desk, sealed rent, reload, exact-once accounting");
    }
}
