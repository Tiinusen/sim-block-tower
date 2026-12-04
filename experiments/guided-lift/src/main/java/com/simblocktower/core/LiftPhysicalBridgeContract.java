package com.simblocktower.core;

import java.util.*;

/**
 * Fast, Minecraft-free contract for command -> measured-body -> ACK. NOT a
 * substitute for NeoForge. Uses actual common geometry methods and the real
 * LiftKernel, with plausible stepwise motion and two physical door columns.
 * This would catch the v71.1 CLOSE_DOORS false body-blocker and a domain that
 * commits a ticket before physical crossing; failures are never made PASS.
 */
public final class LiftPhysicalBridgeContract {
    private LiftPhysicalBridgeContract(){}
    private static final class Body {
        double x,z,y;
        Body(double x,double z,double y){this.x=x;this.z=z;this.y=y;}
        CabinEntranceGeometry.Body box(){return new CabinEntranceGeometry.Body(x-.29,x+.29,z-.29,z+.29,y);}
    }
    private static final class Projection {
        final int[] floors={0,7,15};
        final Map<Long,Body> bodies=new HashMap<>();
        final Map<Long,Integer> progress=new HashMap<>();
        final Map<Integer,Integer> carFloors=new HashMap<>();
        int bodySteps,travelSteps,boarded,alighted,doorClearances;
        Projection(){for(int c=0;c<floors.length;c++)carFloors.put(c,floors[c]);}
        private static void nearStep(Body b,double x,double z){
            double dx=x-b.x,dz=z-b.z;
            if(Math.abs(dx)>.08)b.x+=Math.copySign(Math.min(.19,Math.abs(dx)),dx);
            else if(Math.abs(dz)>.02)b.z+=Math.copySign(Math.min(.19,Math.abs(dz)),dz);
        }
        boolean physicallyComplete(LiftKernel.Action a,LiftKernel kernel){
            if(a.type()==LiftKernel.ActionType.TRAVEL_FLOOR){
                int step=progress.merge(a.id(),1,Integer::sum);
                if(step<5)return false;
                carFloors.put(a.carId(),a.to());
                for(var person:kernel.people())if(person.carId()==a.carId()&&person.status()==LiftKernel.Status.ONBOARD){
                    Body b=bodies.get(person.id());if(b==null)throw new AssertionError("moving a missing rider");
                    b.y=a.to()*5+1;
                }
                travelSteps+=5;return true;
            }
            if(a.type()==LiftKernel.ActionType.OPEN_DOORS)return true;
            if(a.type()==LiftKernel.ActionType.CLOSE_DOORS){
                for(var p:kernel.people())if(p.carId()==a.carId()&&p.status()==LiftKernel.Status.ONBOARD){
                    Body b=bodies.get(p.id());
                    if(!CabinEntranceGeometry.insideStandard(b.box(),0,carFloors.get(a.carId())*5+1,8))
                        throw new AssertionError("close door while rider outside");
                    if(CabinEntranceGeometry.crossesStationDoor(b.box(),0,12,carFloors.get(a.carId())*5+1))
                        throw new AssertionError("v71.1 false door threshold");
                    doorClearances++;
                }
                return true;
            }
            boolean all=true;
            for(long id:a.people()){
                var person=kernel.people().stream().filter(p->p.id()==id).findFirst().orElseThrow();
                Body b=bodies.computeIfAbsent(id,k->new Body(5.55+(id%10)*.86,15.48,a.from()*5+1));
                double doorX=(id%2==0?1.5:2.5);
                if(a.type()==LiftKernel.ActionType.BOARD_GROUP){
                    if(CabinEntranceGeometry.insideStandard(b.box(),0,a.from()*5+1,8))continue;
                    if(b.z>13.35&&Math.abs(b.x-doorX)>.14)nearStep(b,doorX,b.z);
                    else nearStep(b,doorX,10.30);
                    all=false;bodySteps++;
                }else if(a.type()==LiftKernel.ActionType.ALIGHT_GROUP){
                    // Same exit completion threshold as the real adapter:
                    // a body must be beyond the through-lane, never stranded
                    // in the door swept-volume when CLOSE_DOORS starts.
                    if(b.z-.29>14.0)continue;
                    nearStep(b,b.x,14.30);all=false;bodySteps++;
                }
            }
            if(all){if(a.type()==LiftKernel.ActionType.BOARD_GROUP)boarded+=a.people().size();
              if(a.type()==LiftKernel.ActionType.ALIGHT_GROUP)alighted+=a.people().size();}
            return all;
        }
    }
    public static void main(String[] args){
        LiftKernel core=new LiftKernel(16,new int[]{0,7,15},21);
        Projection projection=new Projection();
        Random rng=new Random(202611230072L);
        int count=0,player=0;
        for(int tick=0;tick<17000;tick++){
            if(tick%3==0&&count<72){int origin=rng.nextInt(16),dest=rng.nextInt(15);
                if(dest>=origin)dest++;core.call(1001+count,origin,dest,"NPC:"+(1001+count));count++;}
            if(tick==140){core.call(2001,0,5,"PLAYER:test");player++;}
            core.tick();
            for(var action:core.awaiting()){
                if(projection.physicallyComplete(action,core)){
                    if(!core.acknowledge(action.id(),true,"BODY_VERIFIED"))
                        throw new AssertionError("failed domain ACK after physical witness");
                }
            }
            if(count==72 && core.completed()==count+player){
                if(projection.boarded!=count+player||projection.alighted!=count+player)
                    throw new AssertionError("physical count/destination mismatch");
                System.out.println("PASS measured-body projected bridge, requests="+core.requestCount()+
                    ", complete="+core.completed()+", real-proxy-steps="+projection.bodySteps+
                    ", cab-steps="+projection.travelSteps+", door-clear="+projection.doorClearances+
                    ", ticks="+tick);return;
            }
        }
        throw new AssertionError("projected physical bridge did not complete "+core.completed()+"/"+core.requestCount()+
            " boarded="+projection.boarded+" alighted="+projection.alighted);
    }
}
