package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;

/** Real door-block mutation, not just a policy test. No running car exists. */
public final class ConstructionLiftAccessWorldTest {
    static int n;
    static void ok(boolean b,String m){n++;if(!b)throw new AssertionError(m);}
    static Tower tower(){
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Scaffold",new Pos(0,64,8),30000,60);
        t.centeredCore=true;t.minX=-20;t.maxX=20;t.receptionBuilt=true;t.receptionStyle=1;return t;
    }
    static void lowerLobbyDoorIsTemporarilyConstructionOnly(){
        Tower t=tower();ServerLevel l=new ServerLevel();int left=8;
        Room lobby=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,0);
        lobby.status=Status.ACTIVE;lobby.everActive=true;t.rooms.put(lobby.id,lobby);
        Room upper=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,1);
        upper.status=Status.PARTIAL;t.rooms.put(upper.id,upper);
        Pos target=new Pos(left+1,Geometry.floorY(t.core.y(),1)+1,t.frontZ()+1);
        Job job=ConstructionOrders.enqueue(t,Type.ELEVATOR,upper.id,1,2200,
            Map.of(target,Material.ELEVATOR_GLASS));
        var kind=lobby.kind;int y=t.core.y();
        ok(LiftIronDoorActuator.apply(l,left,y,t.frontZ(),false,kind),"initial double iron door constructed");
        ok(LiftIronDoorActuator.mode(l,left,y,t.frontZ(),kind)==LiftIronDoorActuator.Mode.CLOSED,
            "closed lobby entrance is physically ready");
        ConstructionLiftAccess access=new ConstructionLiftAccess();
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,y,t.frontZ(),kind)==LiftIronDoorActuator.Mode.OPEN,
            "F0 station opened for F1 shaft Builders while no fleet exists");
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,y,t.frontZ(),kind)==LiftIronDoorActuator.Mode.OPEN,
            "entrance remains open throughout unfinished paid job");
        // A live builder inside the F0 shaft must keep the entrance open even
        // after the order is fully commissioned; don't trap anybody inside.
        Villager builder=new Villager(EntityTypes.VILLAGER,l);
        builder.setPos(left+1.5,y+1,t.frontZ()+11.5);l.addFreshEntity(builder);
        t.constructionWorkers.put(job.crewSlot*3,builder.getUUID());job.commissioned=true;
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,y,t.frontZ(),kind)==LiftIronDoorActuator.Mode.OPEN,
            "foreign/returning physical crew inside shaft blocks closeout");
        builder.setPos(left+1.5,y+1,t.frontZ()+15.5);
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,y,t.frontZ(),kind)==LiftIronDoorActuator.Mode.CLOSED,
            "stop closes only when known Builders leave shaft, before passenger restart");
        ok(job.commissioned&&job.paid==2200,"existing paid work and economy not altered by station access");
    }
    static void missingLowerStopMustNotOpen(){
        Tower t=tower();ServerLevel l=new ServerLevel();int left=8;
        Room lower=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,0);
        lower.status=Status.BLUEPRINT;t.rooms.put(lower.id,lower);
        Room upper=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,1);
        upper.status=Status.PARTIAL;t.rooms.put(upper.id,upper);
        Job job=ConstructionOrders.enqueue(t,Type.ELEVATOR,upper.id,1,200,
            Map.of(new Pos(left+1,70,t.frontZ()+1),Material.ELEVATOR_GLASS));
        LiftIronDoorActuator.apply(l,left,64,t.frontZ(),false,lower.kind);
        new ConstructionLiftAccess().tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,64,t.frontZ(),lower.kind)==LiftIronDoorActuator.Mode.CLOSED,
            "unbuilt lower station cannot be used as worksite access");
    }
    static void materializedCabinMustStayClosed(){
        Tower t=tower();ServerLevel l=new ServerLevel();int left=8;
        Room lobby=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,0);
        lobby.status=Status.ACTIVE;lobby.everActive=true;t.rooms.put(lobby.id,lobby);
        Room f1=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,1);
        f1.status=Status.PARTIAL;t.rooms.put(f1.id,f1);
        ConstructionOrders.enqueue(t,Type.ELEVATOR,f1.id,1,300,
            Map.of(new Pos(left+1,70,t.frontZ()+1),Material.ELEVATOR_GLASS));
        var shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),lobby.kind,0,2,1);
        shaft.anchorX=LiftConstruction.anchor(lobby.kind,left);
        shaft.cars.getFirst().fleetMaterialized=true;
        t.shafts.put(shaft.id,shaft);
        LiftIronDoorActuator.apply(l,left,64,t.frontZ(),false,lobby.kind);
        new ConstructionLiftAccess().tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,64,t.frontZ(),lobby.kind)==LiftIronDoorActuator.Mode.CLOSED,
            "materialized car forbids construction door access even when upper paid job is pending");
    }
    static void expressF0ToF15WithRestartAndWorkerAbove(){
        Tower t=tower();ServerLevel l=new ServerLevel();int left=8;
        Room lobby=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,left,0);
        lobby.status=Status.ACTIVE;lobby.everActive=true;t.rooms.put(lobby.id,lobby);
        Room top=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,left,15);
        top.status=Status.PARTIAL;t.rooms.put(top.id,top);
        int upperY=Geometry.floorY(t.core.y(),15);
        Job job=ConstructionOrders.enqueue(t,Type.ELEVATOR,top.id,15,6000,
            Map.of(new Pos(left+1,upperY+1,t.frontZ()+1),Material.ELEVATOR_GLASS));
        ok(LiftIronDoorActuator.apply(l,left,t.core.y(),t.frontZ(),false,lobby.kind),
            "F0 express station starts closed");
        ConstructionLiftAccess access=new ConstructionLiftAccess();
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,t.core.y(),t.frontZ(),lobby.kind)==LiftIronDoorActuator.Mode.OPEN,
            "F0 construction entrance opens for a paid F15 job without requiring F14 station");
        Villager worker=new Villager(EntityTypes.VILLAGER,l);
        worker.setPos(left+1.5,upperY+1,t.frontZ()+11.5);l.addFreshEntity(worker);
        t.constructionWorkers.put(job.crewSlot*ConstructionCrew.BUILDERS_PER_ORDER,worker.getUUID());
        job.commissioned=true;
        // The in-memory lease disappears on Save & Quit. The paid job and
        // worker identity survive; reconstruct the lease instead of sealing
        // this F15 Builder inside the shaft.
        access=new ConstructionLiftAccess();access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,t.core.y(),t.frontZ(),lobby.kind)==LiftIronDoorActuator.Mode.OPEN,
            "restarted access honors an unfinished crew high above F0");
        worker.setPos(left+1.5,upperY+1,t.frontZ()+15.5);
        access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,t.core.y(),t.frontZ(),lobby.kind)==LiftIronDoorActuator.Mode.CLOSED,
            "F0 exit closes once the F15 Builder is safely outside the shaft");
    }
    static void twoJobsShareOneLowerDoorWithoutClosingEarly(){
        Tower t=tower();ServerLevel l=new ServerLevel();int left=8;
        Room lower=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,0);
        lower.status=Status.ACTIVE;lower.everActive=true;t.rooms.put(lower.id,lower);
        Room f1=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,1);
        Room f2=new Room(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,left,2);
        f1.status=Status.PARTIAL;f2.status=Status.PARTIAL;
        t.rooms.put(f1.id,f1);t.rooms.put(f2.id,f2);
        Job j1=ConstructionOrders.enqueue(t,Type.ELEVATOR,f1.id,1,100,
            Map.of(new Pos(left+1,70,t.frontZ()+1),Material.ELEVATOR_GLASS));
        Job j2=ConstructionOrders.enqueue(t,Type.ELEVATOR,f2.id,2,100,
            Map.of(new Pos(left+1,75,t.frontZ()+1),Material.ELEVATOR_GLASS));
        LiftIronDoorActuator.apply(l,left,64,t.frontZ(),false,lower.kind);
        ConstructionLiftAccess access=new ConstructionLiftAccess();access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,64,t.frontZ(),lower.kind)==LiftIronDoorActuator.Mode.OPEN,
            "one F0 door shared by two different paid upper work orders");
        j1.commissioned=true;access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,64,t.frontZ(),lower.kind)==LiftIronDoorActuator.Mode.OPEN,
            "completed first job cannot seal second crew's open construction exit");
        j2.commissioned=true;access.tick(l,List.of(t),List.of());
        ok(LiftIronDoorActuator.mode(l,left,64,t.frontZ(),lower.kind)==LiftIronDoorActuator.Mode.CLOSED,
            "the last completed crew releases the shared door");
    }
    public static void main(String[] args){
        lowerLobbyDoorIsTemporarilyConstructionOnly();missingLowerStopMustNotOpen();
        materializedCabinMustStayClosed();expressF0ToF15WithRestartAndWorkerAbove();
        twoJobsShareOneLowerDoorWithoutClosingEarly();
        System.out.println("PASS "+n+" temporary F0 lift construction door and safe closeout world checks");}
}
