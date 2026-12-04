package com.simblocktower.core;

import java.util.ArrayList;
import java.util.List;

/** Replays the actual v75.1 run: F1->F15 arrived on car1,
 * next request F15->F0 assigned car0 which was temporarily retired at F15.
 * Old order (revive before idle dock owner yields) stalls forever.
 */
public final class DockHandoffCoordinatorContract {
    private DockHandoffCoordinatorContract() {}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static final class World implements DockHandoffCoordinator.Port {
        final ShaftTrafficGate dock = new ShaftTrafficGate();
        final List<String> order = new ArrayList<>();
        boolean ownerIdle=true, ownerEmpty=true, physicalSafe=true, releaseLease=true, revivalSuccess=true;
        boolean car0Retired=true;
        World(){check(dock.tryDock(15,1),"initial car 1 dock");}
        @Override public int dockOwner(int floor){return dock.dockOwner(floor);}
        @Override public boolean retireIfSafe(int owner,int floor){
            order.add("retire_"+owner);
            if(owner!=1||floor!=15||!ownerIdle||!ownerEmpty||!physicalSafe)return false;
            if(releaseLease)dock.releaseDock(floor,owner);
            return true;
        }
        @Override public boolean reviveAtDock(int car,int floor){
            order.add("revive_"+car);
            if(car!=0||floor!=15||!revivalSuccess||!dock.tryDock(floor,car))return false;
            car0Retired=false;return true;
        }
    }
    public static void main(String[] args){
        World good=new World();
        check(!good.dock.tryDock(15,0),"a retired car may not preempt the existing lease");
        check(DockHandoffCoordinator.prepare(0,15,true,good)==DockHandoffCoordinator.Result.READY,"return trip handoff");
        check(good.order.equals(List.of("retire_1","revive_0")),"v75.1 regression: retire MUST precede revive");
        check(good.dock.dockOwner(15)==0&&!good.car0Retired,"car 0 owns real dock after verified transition");
        check(DockHandoffCoordinator.prepare(0,15,false,good)==DockHandoffCoordinator.Result.READY,"idempotent open");
        check(good.order.size()==2,"repeat must not retire or revive again");
        for(int mode=0;mode<3;mode++){
            World bad=new World();
            if(mode==0)bad.ownerIdle=false;
            else if(mode==1)bad.ownerEmpty=false;
            else bad.physicalSafe=false;
            check(DockHandoffCoordinator.prepare(0,15,true,bad)==DockHandoffCoordinator.Result.OWNER_BUSY,
                "busy/occupied/foreign-body owner must not retire");
            check(bad.dock.dockOwner(15)==1&&bad.car0Retired&&bad.order.equals(List.of("retire_1")),
                "no unsafe revival");
        }
        World held=new World();held.releaseLease=false;
        check(DockHandoffCoordinator.prepare(0,15,true,held)==DockHandoffCoordinator.Result.OWNER_LEASE_STILL_HELD,
            "release must be observed before revival");
        check(held.car0Retired&&held.order.equals(List.of("retire_1")),"no revival before release");
        World refused=new World();refused.revivalSuccess=false;
        check(DockHandoffCoordinator.prepare(0,15,true,refused)==DockHandoffCoordinator.Result.REVIVAL_WAIT,
            "failed revival is not a fake acknowledgement");
        check(refused.car0Retired&&refused.dock.dockOwner(15)==-1,"must remain retired and safe");
        System.out.println("PASS v75.1 F15 return: safe retire -> lease release -> revive -> dock owner; refusal/busy/idempotence");
    }
}
