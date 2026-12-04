package com.simblocktower.core;

/** Standalone test: every lane/station layout is fixed; no Minecraft dependency. */
public final class ShaftPlanContract {
    private static void require(boolean v,String m){if(!v)throw new AssertionError(m);}
    public static void main(String[]args){
        ShaftPlan.verify();
        require(ShaftPlan.lane(1)==0&&ShaftPlan.lane(-1)==4&&ShaftPlan.lane(0)==8,"lane mapping");
        for(int floors:new int[]{16,30,50})for(int from=0;from<floors;from++)for(int to=0;to<floors;to++){
            int z=ShaftPlan.lane(Integer.compare(to,from));
            require(ShaftPlan.compatibleDirection(from,to,z),"direction");
            require(ShaftPlan.insideFloor(to,floors),"floor");
        }
        System.out.println("PASS shared X / three Z lanes / 3-block corridor / 16-50 floors");
    }
}
