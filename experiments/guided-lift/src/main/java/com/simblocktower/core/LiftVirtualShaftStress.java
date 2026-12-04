package com.simblocktower.core;

import java.util.*;
/** No Minecraft classes. Exercises actual PoC three-lane geometry with domain
 * commands, same physical stages as the projection. Not a Minecraft PASS.
 */
public final class LiftVirtualShaftStress {
    private static final class Body {
        final int id; int y,z,stage,height; long action=-1;
        boolean present=true;
        Body(int id,int floor){this.id=id;y=floor*5;z=8;}
    }
    private static boolean overlap(Body a,int y,int z,Body b){
        // Only a dock-ownership collision matters. Through-cabins are projections.
        return b.present && a.id!=b.id && y==b.y && z==8 && b.z==8;
    }
    private static boolean space(Body body,int y,int z,List<Body> bodies){
        for(Body b:bodies)if(overlap(body,y,z,b))return false;
        return true;
    }
    private static boolean shift(Body body,int dy,int dz,List<Body> bodies){
        if(!space(body,body.y+dy,body.z+dz,bodies))return false;
        body.y+=dy;body.z+=dz;return true;
    }
    private static boolean yieldDock(Body incoming,int requestedFloor,LiftKernel s,List<Body> b,ShaftTrafficGate gate){
        for(Body other:b)if(other.present&&other.id!=incoming.id&&
            other.y==requestedFloor*5&&other.z==ShaftPlan.DOCK_Z){
            LiftKernel.CarView state=s.cars().get(other.id);
            if(state.phase()!=LiftKernel.Phase.IDLE||state.pending()||state.occupied()!=0||state.reserved()!=0)return false;
            other.present=false;
            if(gate.dockOwner(other.y/5)==other.id)gate.releaseDock(other.y/5,other.id);
        }
        return true;
    }
    private static boolean ackPhysical(LiftKernel.Action action, LiftKernel engine,List<Body> bodies,Map<Long,Integer> ages,ShaftTrafficGate gate){
        Body b=bodies.get(action.carId());
        if(!b.present){
            int target=action.type()==LiftKernel.ActionType.TRAVEL_FLOOR?
                ShaftPlan.lane(Integer.compare(action.to(),action.from())):ShaftPlan.DOCK_Z;
            if(!space(b,b.y,target,bodies))return false;
            if(target==ShaftPlan.DOCK_Z&&!gate.tryDock(b.y/5,b.id))return false;
            b.z=target;b.present=true;
        }
        if(b.action!=action.id()){b.action=action.id();b.stage=0;b.height=0;}
        switch(action.type()){
            case TRAVEL_FLOOR -> {
                int desired=ShaftPlan.lane(Integer.compare(action.to(),action.from()));
                if(b.stage==0){
                    if(b.z==desired){b.stage=1;
                        if(gate.dockOwner(action.from())==b.id)gate.releaseDock(action.from(),b.id);
                    }else {
                        if(shift(b,0,Integer.compare(desired,b.z),bodies)){
                            if(b.z==desired){b.stage=1;
                                if(gate.dockOwner(action.from())==b.id)gate.releaseDock(action.from(),b.id);
                            }
                        }
                    }
                }else if(b.stage==1){
                    // Conservative floor-entry gate: if a different car owns this
                    // floor's dock, hold ONE FLOOR EARLY (prevents reversal cycles).
                    int floorOwner=gate.dockOwner(action.to());
                    if(floorOwner>=0&&floorOwner!=b.id &&
                       !yieldDock(b,action.to(),engine,bodies,gate))return false;
                    // Advance into a stopping floor only after obtaining a dock claim.
                    if(engine.cars().get(b.id).nextStop()==action.to()){
                        if(gate.dockOwner(action.to())!=b.id){
                            if(!yieldDock(b,action.to(),engine,bodies,gate) || !gate.tryDock(action.to(),b.id))return false;
                        }
                    }
                    if(shift(b,Integer.compare(action.to(),action.from()),0,bodies)){
                        b.height++;
                        if(b.height==5)b.stage=2;
                    }
                }
                return b.stage==2;
            }
            case OPEN_DOORS -> {
                if(gate.dockOwner(action.from())!=b.id){
                    if(!yieldDock(b,action.to(),engine,bodies,gate)||!gate.tryDock(action.from(),b.id))return false;
                }
                if(b.z!=ShaftPlan.DOCK_Z){
                    // Non-solid cabin visuals may cross inside the shaft.
                    if(!shift(b,0,Integer.compare(ShaftPlan.DOCK_Z,b.z),bodies))return false;
                }
                return b.z==ShaftPlan.DOCK_Z;
            }
            case BOARD_GROUP,ALIGHT_GROUP -> {return ages.merge(action.id(),1,Integer::sum)>=3+action.people().size();}
            case CLOSE_DOORS -> {return true;}
        }
        return false;
    }
    private static void run(long seed,int floors,int nCars,int nPersons,int horizon){
        int[] starts=new int[nCars];
        for(int i=0;i<nCars;i++)starts[i]=(floors-1)*i/Math.max(1,nCars-1);
        LiftKernel sim=new LiftKernel(floors,starts,21);
        List<Body> bodies=new ArrayList<>();for(int i=0;i<nCars;i++)bodies.add(new Body(i,starts[i]));
        Random random=new Random(seed);int generated=0,unproductive=0;
        Map<Long,Integer> ages=new HashMap<>();
        ShaftTrafficGate gate=new ShaftTrafficGate();
        for(Body car:bodies)if(!gate.tryDock(car.y/5,car.id))throw new AssertionError("duplicate initial dock");
        for(int tick=0;tick<horizon;tick++){
            if(tick%3==0&&generated<nPersons){
                int from=random.nextInt(floors),to=random.nextInt(floors-1);if(to>=from)to++;
                sim.call(++generated,from,to,"NPC:"+generated);
            }
            sim.tick();long previous=sim.completed();boolean moved=false;
            for(var action:sim.awaiting()){
                
                Body before=bodies.get(action.carId());int y=before.y,z=before.z;
                if(ackPhysical(action,sim,bodies,ages,gate)){
                    sim.acknowledge(action.id(),true,"headless-shaft-witness");ages.remove(action.id());moved=true;
                }
                if(y!=before.y||z!=before.z)moved=true;
            }
            for(Body a:bodies)for(Body b:bodies)if(a.present&&b.present&&a.id<b.id&&overlap(a,a.y,a.z,b))
                throw new AssertionError("CABIN OVERLAP seed="+seed+" tick="+tick+" cars="+a.id+"/"+b.id);
            sim.assertInvariants();
            if(moved||sim.completed()!=previous)unproductive=0;else unproductive++;
            if(generated==nPersons&&sim.completed()==nPersons){
                System.out.println("PASS noncolliding shaft projection seed="+seed+" floors="+floors+" cars="+nCars+
                    " passengers="+nPersons+" tick="+tick+" steps="+sim.moves()+" adaptive="+sim.adaptiveAssignments());
                return;
            }
            if(unproductive>900)throw new AssertionError("DEADLOCK seed="+seed+" tick="+tick+" persons="+generated+
                " completed="+sim.completed()+" pending="+sim.awaiting()+" simcars="+sim.cars()+" gate="+gate.status()+" physical="+
                bodies.stream().map(b->b.id+":y"+b.y+"z"+b.z+"vis"+b.present+"stage"+b.stage+"h"+b.height).toList());
        }
        throw new AssertionError("TIMEOUT seed="+seed+" completed="+sim.completed()+" cars="+sim.cars());
    }
    public static void main(String[] args){
        for(int i=0;i<100;i++)run(202611230071L+i*17,16+i%30,2+i%4,80+i%121,24000);
    }
}
