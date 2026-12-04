package com.simblocktower.probe;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * A3 v57/v64.1/v65/v69 verified primitive, extracted from the TEST MONOLITH:
 * move a real body through a loaded, solid-world-colliding path and compare
 * measured displacement. This class never assigns trips or acknowledges a
 * boarding action. One motion owner per entity, enforced by caller.
 *
 * No setPos, no noPhysics, no instant arrival, no second vanilla Brain order.
 */
final class PhysicalPassengerMotion {
    private PhysicalPassengerMotion(){}
    static boolean move(Entity body,Vec3 delta,boolean full) {
        if(body==null||!body.isAlive())return false;
        Vec3 before=body.position();
        if(body instanceof net.minecraft.server.level.ServerPlayer)body.setDeltaMovement(Vec3.ZERO);
        body.move(MoverType.SELF,delta);
        if(body instanceof net.minecraft.server.level.ServerPlayer)body.setDeltaMovement(Vec3.ZERO);
        Vec3 actual=body.position().subtract(before);
        if(actual.lengthSqr()>.001 && (Math.abs(delta.x)>1.0e-5||Math.abs(delta.z)>1.0e-5)){
            alignHeadAndBody(body,(float)(Math.atan2(-delta.x,delta.z)*180.0/Math.PI));
        }
        if(full && actual.subtract(delta).length()>0.02) return false;
        if(!full && delta.length()>0.02 && actual.length()<Math.min(0.015,delta.length()*.20))return false;
        body.resetFallDistance();
        return true;
    }
    /** Idle rider facing, computed from the next physical queue slot;
     * no hardcoded 90/180 deg orientation at serpentine bends. */
    static float face(Entity actor,double targetX,double targetZ){
        double dx=targetX-actor.getX(),dz=targetZ-actor.getZ();
        if(dx*dx+dz*dz<.0009)return actor.getYRot();
        float yaw=(float)(Math.atan2(-dx,dz)*180.0/Math.PI);
        alignHeadAndBody(actor,yaw);
        return yaw;
    }
    /** YRot alone does not rotate a Villager's rendered body/head reliably.
     * Set the three vanilla orientations together for owned physical actors.
     */
    static void alignHeadAndBody(Entity actor,float yaw){
        actor.setYRot(yaw);
        if(actor instanceof net.minecraft.world.entity.LivingEntity){
            actor.setYHeadRot(yaw);
            actor.setYBodyRot(yaw);
        }
    }
    static boolean walkPlanar(Entity body,double x,double z,double speed) {
        double dx=x-body.getX(), dz=z-body.getZ();
        if(dx*dx+dz*dz<.008)return true;
        // Only one horizontal segment per tick. This permits normal solid-
        // block collision and avoids diagonal shortcuts through a door jamb.
        Vec3 delta=Math.abs(dx)>.09
            ?new Vec3(Math.copySign(Math.min(Math.abs(dx),speed),dx),0,0)
            :new Vec3(0,0,Math.copySign(Math.min(Math.abs(dz),speed),dz));
        return move(body,delta,false);
    }
}
