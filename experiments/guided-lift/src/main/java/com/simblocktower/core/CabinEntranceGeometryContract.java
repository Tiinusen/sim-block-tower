package com.simblocktower.core;

/** No fake Minecraft tests: these exercise the SAME geometry methods used by
 * LiftWorldProjection for real measured hitboxes. */
public final class CabinEntranceGeometryContract {
    private CabinEntranceGeometryContract(){}
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        ShaftPlan.verify();int checks=0;
        for(double offset:new double[]{0.0,1.0,-59.0,275.0}){
            var inside=new CabinEntranceGeometry.Body(offset+1.20,offset+1.80,8.25,8.85,74.0);
            check(CabinEntranceGeometry.insideStandard(inside,offset,74,8),"safe rider not inside");checks++;
            // v71.1 failed CLOSE_DOORS with safe onboard bodies in its wide threshold.
            var safe=new CabinEntranceGeometry.Body(offset+1.20,offset+1.80,11.20,11.80,74.0);
            check(CabinEntranceGeometry.insideStandard(safe,offset,74,8),"front cabin AABB not safe");checks++;
            check(!CabinEntranceGeometry.crossesStationDoor(safe,offset,12,74),"false door blockage v71.1");checks++;
            var crossing=new CabinEntranceGeometry.Body(offset+1.2,offset+1.8,11.85,12.45,74.0);
            check(CabinEntranceGeometry.crossesStationDoor(crossing,offset,12,74),"actual crossing ignored");checks++;
        }
        for(int i=0;i<24;i++){
            double[] slot=CabinEntranceGeometry.queueSlot(i);
            check(slot[1]>=14.45&&slot[1]<=15.55,"queue out of side lanes");checks++;
            check(slot[0]>=2.0&&slot[0]<14.2,"queue out of fixture");checks++;
        }
        check(CabinEntranceGeometry.sameDirectionPickup(3,1,5,10),"up pickup");checks++;
        check(!CabinEntranceGeometry.sameDirectionPickup(7,1,5,10),"passed pickup accepted");checks++;
        check(!CabinEntranceGeometry.sameDirectionPickup(3,1,5,0),"opposite pickup accepted");checks++;
        System.out.println("PASS geometry full-body/door-plane/queue/direction "+checks+" assertions");
    }
}
